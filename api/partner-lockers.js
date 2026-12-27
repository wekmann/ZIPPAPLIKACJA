/**
 * Zipp Partner Lockers API (Vercel Serverless Function — zero npm dependencies).
 *
 * Allows partner apps/websites (e.g., Drukarnia) with a valid Zipp Partner API Key to:
 *   - GET    /api/partner-lockers                 -> List active Zipp lockers (optional ?city=, ?zip=, ?code=, ?q=, ?includeInactive=1)
 *   - POST   /api/partner-lockers                 -> Create or replace a locker (requires key permission: canManageLockers = true)
 *   - PATCH  /api/partner-lockers                 -> Update locker fields / toggle active (requires canManageLockers = true)
 *   - DELETE /api/partner-lockers?code=KRK-01     -> Delete a locker (requires canManageLockers = true)
 *
 * Auth Header:
 *   Authorization: Bearer zipp_live_...
 *   (or X-API-Key: zipp_live_...)
 */

const crypto = require("crypto");

const DEFAULT_DATABASE_ID = "ai-studio-android-zipp-0f2649c6-2911-4d8f-a156-1b893979aacd";
const MAX_BODY_BYTES = 24 * 1024;

let cachedAccessToken = null;
let cachedAccessTokenExpMs = 0;

function sendJson(res, statusCode, payload) {
  res.statusCode = statusCode;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, X-API-Key");
  res.setHeader("Access-Control-Allow-Methods", "GET, POST, PATCH, DELETE, OPTIONS");
  res.end(JSON.stringify(payload));
}

function parseServiceAccount() {
  const raw = (process.env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim();
  if (!raw) return null;
  let parsed;
  try {
    parsed = raw.startsWith("{")
      ? JSON.parse(raw)
      : JSON.parse(Buffer.from(raw, "base64").toString("utf8"));
  } catch {
    throw new Error("Nieprawidłowy format zmiennej FIREBASE_SERVICE_ACCOUNT_JSON na serwerze.");
  }
  if (!parsed || !parsed.project_id || !parsed.client_email || !parsed.private_key) {
    throw new Error("Brak wymaganych pól w FIREBASE_SERVICE_ACCOUNT_JSON.");
  }
  parsed.private_key = String(parsed.private_key).replace(/\\n/g, "\n");
  return parsed;
}

function base64UrlJson(obj) {
  return Buffer.from(JSON.stringify(obj)).toString("base64url");
}

function signRs256Jwt(claims, privateKeyPem) {
  const header = base64UrlJson({ alg: "RS256", typ: "JWT" });
  const payload = base64UrlJson(claims);
  const input = `${header}.${payload}`;
  const signature = crypto.createSign("RSA-SHA256").update(input).sign(privateKeyPem, "base64url");
  return `${input}.${signature}`;
}

async function getGoogleAccessToken(sa) {
  const nowMs = Date.now();
  if (cachedAccessToken && nowMs < cachedAccessTokenExpMs - 60_000) {
    return cachedAccessToken;
  }
  const nowSec = Math.floor(nowMs / 1000);
  const assertion = signRs256Jwt(
    {
      iss: sa.client_email,
      scope: "https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/identitytoolkit",
      aud: "https://oauth2.googleapis.com/token",
      iat: nowSec,
      exp: nowSec + 3600,
    },
    sa.private_key,
  );
  const resp = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }).toString(),
  });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !data.access_token) {
    throw new Error(`Błąd autoryzacji serwera Firebase (${resp.status}).`);
  }
  cachedAccessToken = data.access_token;
  cachedAccessTokenExpMs = nowMs + (Number(data.expires_in) || 3600) * 1000;
  return cachedAccessToken;
}

function fsBaseUrl(sa) {
  const dbId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID).trim();
  return `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/databases/${encodeURIComponent(dbId)}/documents`;
}

function firestoreDocUrl(sa, collection, docId) {
  return `${fsBaseUrl(sa)}/${encodeURIComponent(collection)}/${encodeURIComponent(docId)}`;
}

const DOUBLE_FIELDS = new Set(["lat", "lng"]);

function toFsFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v === undefined || v === null) continue;
    if (typeof v === "object" && typeof v.__timestamp === "string") {
      fields[k] = { timestampValue: v.__timestamp };
    } else if (typeof v === "string") {
      fields[k] = { stringValue: v };
    } else if (typeof v === "boolean") {
      fields[k] = { booleanValue: v };
    } else if (typeof v === "number" && Number.isFinite(v)) {
      if (DOUBLE_FIELDS.has(k) || !Number.isInteger(v)) {
        fields[k] = { doubleValue: v };
      } else {
        fields[k] = { integerValue: String(v) };
      }
    }
  }
  return { fields };
}

function fromFsFields(doc) {
  if (!doc || !doc.fields) return null;
  const out = {};
  if (doc.name) {
    const parts = doc.name.split("/");
    out.id = parts[parts.length - 1];
  }
  for (const [k, v] of Object.entries(doc.fields)) {
    if ("stringValue" in v) out[k] = v.stringValue;
    else if ("booleanValue" in v) out[k] = v.booleanValue;
    else if ("integerValue" in v) out[k] = Number(v.integerValue);
    else if ("doubleValue" in v) out[k] = Number(v.doubleValue);
    else if ("timestampValue" in v) out[k] = v.timestampValue;
  }
  return out;
}

async function fsGet(sa, accessToken, collection, docId) {
  const resp = await fetch(firestoreDocUrl(sa, collection, docId), {
    method: "GET",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (resp.status === 404) return null;
  if (!resp.ok) throw new Error(`Błąd odczytu bazy danych (${resp.status}).`);
  const data = await resp.json();
  return fromFsFields(data);
}

async function fsList(sa, accessToken, collection, pageSize = 300) {
  const url = `${fsBaseUrl(sa)}/${encodeURIComponent(collection)}?pageSize=${pageSize}`;
  const resp = await fetch(url, {
    method: "GET",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!resp.ok) throw new Error(`Błąd odczytu listy z bazy (${resp.status}).`);
  const data = await resp.json().catch(() => ({}));
  const docs = Array.isArray(data.documents) ? data.documents : [];
  return docs.map(fromFsFields).filter(Boolean);
}

async function fsSet(sa, accessToken, collection, docId, obj) {
  const resp = await fetch(firestoreDocUrl(sa, collection, docId), {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(toFsFields(obj)),
  });
  if (!resp.ok) throw new Error(`Błąd zapisu do bazy danych (${resp.status}).`);
}

async function fsDelete(sa, accessToken, collection, docId) {
  const resp = await fetch(firestoreDocUrl(sa, collection, docId), {
    method: "DELETE",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!resp.ok && resp.status !== 404) throw new Error(`Błąd usuwania z bazy (${resp.status}).`);
}

function timingSafeHexEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length !== b.length || a.length === 0 || a.length % 2 !== 0) return false;
  const bufA = Buffer.from(a, "hex");
  const bufB = Buffer.from(b, "hex");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function extractApiKey(req) {
  const auth = String(req.headers.authorization || "").trim();
  const bearer = auth.match(/^Bearer\s+(.+)$/i);
  if (bearer) return bearer[1].trim();
  const headerKey = String(req.headers["x-api-key"] || "").trim();
  if (headerKey) return headerKey;
  return "";
}

function sanitizeLockerCode(raw) {
  return String(raw || "")
    .trim()
    .toUpperCase()
    .replace(/\s+/g, "-")
    .replace(/[^A-Z0-9_-]/g, "")
    .slice(0, 32);
}

function formatLocker(lk) {
  return {
    code: String(lk.code || lk.id || ""),
    name: String(lk.name || ""),
    city: String(lk.city || ""),
    zip: String(lk.zip || ""),
    street: String(lk.street || ""),
    lat: Number.isFinite(Number(lk.lat)) ? Number(lk.lat) : 52.069,
    lng: Number.isFinite(Number(lk.lng)) ? Number(lk.lng) : 19.48,
    active: lk.active !== false,
    updatedAt: lk.updatedAt || null,
  };
}

async function readJsonBody(req) {
  if (req.body && typeof req.body === "object") return req.body;
  if (typeof req.body === "string") {
    if (Buffer.byteLength(req.body, "utf8") > MAX_BODY_BYTES) throw new Error("BODY_TOO_LARGE");
    return JSON.parse(req.body || "{}");
  }
  const chunks = [];
  let total = 0;
  for await (const chunk of req) {
    total += chunk.length;
    if (total > MAX_BODY_BYTES) throw new Error("BODY_TOO_LARGE");
    chunks.push(chunk);
  }
  const raw = Buffer.concat(chunks).toString("utf8").trim();
  return raw ? JSON.parse(raw) : {};
}

function validateLatLng(latRaw, lngRaw) {
  const lat = Number(latRaw);
  const lng = Number(lngRaw);
  if (!Number.isFinite(lat) || lat < -90 || lat > 90) return null;
  if (!Number.isFinite(lng) || lng < -180 || lng > 180) return null;
  return {
    lat: Math.round(lat * 1_000_000) / 1_000_000,
    lng: Math.round(lng * 1_000_000) / 1_000_000,
  };
}

module.exports = async function handler(req, res) {
  if (req.method === "OPTIONS") {
    return sendJson(res, 204, {});
  }

  let sa;
  try {
    sa = parseServiceAccount();
  } catch (err) {
    return sendJson(res, 503, { error: err.message });
  }
  if (!sa) {
    return sendJson(res, 503, { error: "Brak konfiguracji FIREBASE_SERVICE_ACCOUNT_JSON na Vercel." });
  }

  const rawKey = extractApiKey(req);
  if (!rawKey || !rawKey.startsWith("zipp_live_")) {
    return sendJson(res, 401, {
      error: "Brak lub nieprawidłowy klucz API Zipp (nagłówek Authorization: Bearer zipp_live_...).",
    });
  }

  try {
    const accessToken = await getGoogleAccessToken(sa);
    const keyHash = crypto.createHash("sha256").update(rawKey).digest("hex");
    const keyId = keyHash.slice(0, 24);
    const keyDoc = await fsGet(sa, accessToken, "partner_api_keys", keyId);

    if (!keyDoc || !timingSafeHexEqual(keyHash, keyDoc.keyHash) || keyDoc.active === false) {
      return sendJson(res, 401, { error: "Klucz API jest nieprawidłowy lub został wyłączony." });
    }

    const canManageLockers = keyDoc.canManageLockers === true;
    const urlObj = new URL(req.url, "https://zippaplikacja.vercel.app");

    if (req.method === "GET") {
      const codeParam = sanitizeLockerCode(urlObj.searchParams.get("code") || "");
      const cityParam = String(urlObj.searchParams.get("city") || "").trim().toLowerCase();
      const zipParam = String(urlObj.searchParams.get("zip") || "").trim().toLowerCase();
      const qParam = String(urlObj.searchParams.get("q") || "").trim().toLowerCase();
      const includeInactive = canManageLockers && urlObj.searchParams.get("includeInactive") === "1";

      if (codeParam) {
        const one = await fsGet(sa, accessToken, "lockers", codeParam);
        if (!one || (!includeInactive && one.active === false)) {
          return sendJson(res, 404, { error: "Nie znaleziono automatu o podanym kodzie." });
        }
        return sendJson(res, 200, {
          ok: true,
          canManageLockers,
          locker: formatLocker(one),
        });
      }

      const rawList = await fsList(sa, accessToken, "lockers", 300);
      const filtered = rawList
        .map(formatLocker)
        .filter((lk) => (includeInactive ? true : lk.active))
        .filter((lk) => !cityParam || lk.city.toLowerCase().includes(cityParam))
        .filter((lk) => !zipParam || lk.zip.toLowerCase().includes(zipParam))
        .filter((lk) => {
          if (!qParam) return true;
          return (
            lk.code.toLowerCase().includes(qParam) ||
            lk.name.toLowerCase().includes(qParam) ||
            lk.city.toLowerCase().includes(qParam) ||
            lk.zip.toLowerCase().includes(qParam) ||
            lk.street.toLowerCase().includes(qParam)
          );
        })
        .sort((a, b) => a.city.localeCompare(b.city, "pl") || a.code.localeCompare(b.code));

      return sendJson(res, 200, {
        ok: true,
        canManageLockers,
        count: filtered.length,
        lockers: filtered,
      });
    }

    if (!canManageLockers) {
      return sendJson(res, 403, {
        error: "Ten klucz API ma dostęp tylko do odczytu automatów. Aby dodawać/edytować automaty, Administrator musi włączyć uprawnienie „Zarządzanie automatami” w panelu Zipp.",
      });
    }

    if (req.method === "POST") {
      let body;
      try {
        body = await readJsonBody(req);
      } catch (err) {
        if (err && err.message === "BODY_TOO_LARGE") {
          return sendJson(res, 413, { error: "Żądanie jest zbyt duże." });
        }
        return sendJson(res, 400, { error: "Nieprawidłowy format JSON." });
      }

      const code = sanitizeLockerCode(body.code);
      const name = String(body.name || "").trim().slice(0, 120);
      const city = String(body.city || "").trim().slice(0, 80);
      const zip = String(body.zip || "").trim().slice(0, 20);
      const street = String(body.street || "").trim().slice(0, 180);
      const coords = validateLatLng(body.lat, body.lng);
      const active = typeof body.active === "boolean" ? body.active : true;

      if (code.length < 2) {
        return sendJson(res, 400, { error: "Wymagane pole: code (np. KRK-02, min. 2 znaki A-Z, 0-9, -, _)." });
      }
      if (name.length < 2 || city.length < 2 || street.length < 2) {
        return sendJson(res, 400, { error: "Wymagane pola: name, city oraz street (min. 2 znaki)." });
      }
      if (!coords) {
        return sendJson(res, 400, { error: "Wymagane poprawne współrzędne geograficzne: lat (-90..90) i lng (-180..180)." });
      }

      const isoNow = new Date().toISOString();
      const record = {
        code,
        name,
        city,
        zip,
        street,
        lat: coords.lat,
        lng: coords.lng,
        active,
        updatedAt: { __timestamp: isoNow },
      };
      await fsSet(sa, accessToken, "lockers", code, record);
      return sendJson(res, 201, {
        ok: true,
        locker: formatLocker({ ...record, updatedAt: isoNow }),
      });
    }

    if (req.method === "PATCH") {
      let body;
      try {
        body = await readJsonBody(req);
      } catch (err) {
        if (err && err.message === "BODY_TOO_LARGE") {
          return sendJson(res, 413, { error: "Żądanie jest zbyt duże." });
        }
        return sendJson(res, 400, { error: "Nieprawidłowy format JSON." });
      }

      const code = sanitizeLockerCode(body.code || urlObj.searchParams.get("code") || "");
      if (code.length < 2) {
        return sendJson(res, 400, { error: "Podaj kod automatu (code)." });
      }
      const existing = await fsGet(sa, accessToken, "lockers", code);
      if (!existing) {
        return sendJson(res, 404, { error: "Nie znaleziono automatu o podanym kodzie." });
      }

      const nextName = body.name !== undefined ? String(body.name || "").trim().slice(0, 120) : existing.name;
      const nextCity = body.city !== undefined ? String(body.city || "").trim().slice(0, 80) : existing.city;
      const nextZip = body.zip !== undefined ? String(body.zip || "").trim().slice(0, 20) : (existing.zip || "");
      const nextStreet = body.street !== undefined ? String(body.street || "").trim().slice(0, 180) : existing.street;
      const nextActive = typeof body.active === "boolean" ? body.active : existing.active !== false;

      let nextLat = Number(existing.lat);
      let nextLng = Number(existing.lng);
      if (body.lat !== undefined || body.lng !== undefined) {
        const coords = validateLatLng(
          body.lat !== undefined ? body.lat : existing.lat,
          body.lng !== undefined ? body.lng : existing.lng,
        );
        if (!coords) {
          return sendJson(res, 400, { error: "Nieprawidłowe współrzędne lat/lng." });
        }
        nextLat = coords.lat;
        nextLng = coords.lng;
      }

      const isoNow = new Date().toISOString();
      const updated = {
        code,
        name: nextName,
        city: nextCity,
        zip: nextZip,
        street: nextStreet,
        lat: nextLat,
        lng: nextLng,
        active: nextActive,
        updatedAt: { __timestamp: isoNow },
      };
      await fsSet(sa, accessToken, "lockers", code, updated);
      return sendJson(res, 200, {
        ok: true,
        locker: formatLocker({ ...updated, updatedAt: isoNow }),
      });
    }

    if (req.method === "DELETE") {
      const code = sanitizeLockerCode(urlObj.searchParams.get("code") || "");
      if (code.length < 2) {
        return sendJson(res, 400, { error: "Podaj parametr ?code=KOD_AUTOMATU." });
      }
      await fsDelete(sa, accessToken, "lockers", code);
      return sendJson(res, 200, { ok: true, deletedCode: code });
    }

    return sendJson(res, 405, { error: "Obsługiwane są żądania GET, POST, PATCH i DELETE." });
  } catch (err) {
    console.error("partner-lockers error:", err && err.message ? err.message : err);
    return sendJson(res, 502, {
      error: (err && err.message) || "Błąd serwera podczas obsługi automatów paczkowych.",
    });
  }
};
