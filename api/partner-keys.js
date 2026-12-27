/**
 * Zipp Partner API Key Management (Vercel Serverless Function — zero npm dependencies).
 *
 * Endpoint: POST https://zippaplikacja.vercel.app/api/partner-keys
 * Auth: Firebase Auth ID Token (Admin only, verified server-side via Identity Toolkit + Firestore).
 *
 * Actions:
 *   - list_keys
 *   - create_key { partnerName, partnerEmail, senderName, senderStreet, senderZip, senderCity, senderPhone, canManageLockers }
 *   - toggle_key { keyId, active }
 *   - toggle_lockers_permission { keyId, canManageLockers }
 *   - delete_key { keyId }
 */

const crypto = require("crypto");

const DEFAULT_DATABASE_ID = "ai-studio-android-zipp-0f2649c6-2911-4d8f-a156-1b893979aacd";
const BOOTSTRAP_ADMIN_EMAILS = new Set([
  "polsatsejmwojtaszko1@gmail.com",
  "wekman613@gmail.com",
]);
const MAX_BODY_BYTES = 24 * 1024;

let cachedAccessToken = null;
let cachedAccessTokenExpMs = 0;

function sendJson(res, statusCode, payload) {
  res.statusCode = statusCode;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("X-Content-Type-Options", "nosniff");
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
      fields[k] = Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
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

async function fsList(sa, accessToken, collection, pageSize = 100) {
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

async function verifyAdminCaller(sa, accessToken, authHeader) {
  const raw = String(authHeader || "").trim();
  const match = raw.match(/^Bearer\s+(.+)$/i);
  if (!match) {
    return { ok: false, status: 401, error: "Brak tokenu autoryzacji Administratora." };
  }
  const idToken = match[1].trim();
  const resp = await fetch(
    `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/accounts:lookup`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ idToken }),
    },
  );
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !Array.isArray(data.users) || data.users.length === 0) {
    return { ok: false, status: 401, error: "Sesja wygasła lub token jest nieprawidłowy. Odśwież panel." };
  }
  const fbUser = data.users[0];
  const uid = String(fbUser.localId || "");
  const email = String(fbUser.email || "").trim().toLowerCase();
  const verified = Boolean(fbUser.emailVerified);
  if (!uid) {
    return { ok: false, status: 401, error: "Niepoprawny identyfikator konta." };
  }
  if (verified && BOOTSTRAP_ADMIN_EMAILS.has(email)) {
    return { ok: true, uid, email };
  }
  const profile = await fsGet(sa, accessToken, "users", uid);
  const isAdminProfile = Boolean(
    profile &&
    profile.accountActive !== false &&
    (profile.adminAccess === true || profile.role === "ADMIN"),
  );
  if (!isAdminProfile) {
    return { ok: false, status: 403, error: "Tylko Administrator może zarządzać kluczami API partnerów." };
  }
  return { ok: true, uid, email };
}

function sanitizeKeyView(rec) {
  return {
    id: rec.id,
    partnerName: rec.partnerName || "",
    partnerEmail: rec.partnerEmail || "",
    senderName: rec.senderName || "",
    senderStreet: rec.senderStreet || "",
    senderZip: rec.senderZip || "",
    senderCity: rec.senderCity || "",
    senderPhone: rec.senderPhone || "",
    keyPrefix: rec.keyPrefix || "",
    active: rec.active !== false,
    canManageLockers: rec.canManageLockers === true,
    createdByEmail: rec.createdByEmail || "",
    createdAtMs: Number(rec.createdAtMs || 0),
    lastUsedAtMs: Number(rec.lastUsedAtMs || 0),
    shipmentsCreatedCount: Number(rec.shipmentsCreatedCount || 0),
  };
}

function isValidEmail(email) {
  return typeof email === "string" && /^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,}$/.test(email);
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

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    return sendJson(res, 405, { error: "Dozwolone są wyłącznie żądania POST." });
  }

  let sa;
  try {
    sa = parseServiceAccount();
  } catch (err) {
    return sendJson(res, 503, { error: err.message });
  }
  if (!sa) {
    return sendJson(res, 503, {
      error: "Brak konfiguracji FIREBASE_SERVICE_ACCOUNT_JSON na Vercel.",
    });
  }

  let body;
  try {
    body = await readJsonBody(req);
  } catch (err) {
    if (err && err.message === "BODY_TOO_LARGE") {
      return sendJson(res, 413, { error: "Żądanie jest zbyt duże." });
    }
    return sendJson(res, 400, { error: "Nieprawidłowy format JSON." });
  }

  try {
    const accessToken = await getGoogleAccessToken(sa);
    const caller = await verifyAdminCaller(sa, accessToken, req.headers.authorization);
    if (!caller.ok) {
      return sendJson(res, caller.status, { error: caller.error });
    }

    const action = typeof body.action === "string" ? body.action.trim() : "";

    if (action === "list_keys") {
      const items = await fsList(sa, accessToken, "partner_api_keys", 100);
      items.sort((a, b) => Number(b.createdAtMs || 0) - Number(a.createdAtMs || 0));
      return sendJson(res, 200, { ok: true, keys: items.map(sanitizeKeyView) });
    }

    if (action === "create_key") {
      const partnerName = String(body.partnerName || "").trim().slice(0, 100);
      const partnerEmail = String(body.partnerEmail || "").trim().toLowerCase().slice(0, 180);
      const senderName = (String(body.senderName || "").trim() || partnerName).slice(0, 120);
      const senderStreet = String(body.senderStreet || "").trim().slice(0, 180);
      const senderZip = String(body.senderZip || "").trim().slice(0, 20);
      const senderCity = String(body.senderCity || "").trim().slice(0, 80);
      const senderPhone = String(body.senderPhone || "").trim().slice(0, 40);
      const canManageLockers = body.canManageLockers === true;

      if (partnerName.length < 2) {
        return sendJson(res, 400, { error: "Podaj nazwę partnera (np. Drukarnia)." });
      }
      if (!isValidEmail(partnerEmail)) {
        return sendJson(res, 400, { error: "Podaj poprawny adres e-mail konta Zipp partnera." });
      }
      if (senderCity.length < 2 || senderStreet.length < 2) {
        return sendJson(res, 400, { error: "Podaj adres nadania partnera (ulica, kod i miasto)." });
      }

      const rawKey = `zipp_live_${crypto.randomBytes(20).toString("hex")}`;
      const keyHash = crypto.createHash("sha256").update(rawKey).digest("hex");
      const keyId = keyHash.slice(0, 24);
      const keyPrefix = `${rawKey.slice(0, 14)}••••${rawKey.slice(-4)}`;
      const nowMs = Date.now();

      const record = {
        partnerName,
        partnerEmail,
        senderName,
        senderStreet,
        senderZip,
        senderCity,
        senderPhone,
        keyHash,
        keyPrefix,
        active: true,
        canManageLockers,
        createdByEmail: caller.email,
        createdAtMs: nowMs,
        lastUsedAtMs: 0,
        shipmentsCreatedCount: 0,
      };
      await fsSet(sa, accessToken, "partner_api_keys", keyId, record);
      return sendJson(res, 201, {
        ok: true,
        apiKey: rawKey,
        keyRecord: sanitizeKeyView({ id: keyId, ...record }),
      });
    }

    if (action === "toggle_key") {
      const keyId = String(body.keyId || "").trim();
      if (!/^[a-f0-9]{16,48}$/.test(keyId)) {
        return sendJson(res, 400, { error: "Nieprawidłowy identyfikator klucza." });
      }
      const existing = await fsGet(sa, accessToken, "partner_api_keys", keyId);
      if (!existing) {
        return sendJson(res, 404, { error: "Nie znaleziono klucza API." });
      }
      const nextActive = typeof body.active === "boolean" ? body.active : existing.active === false;
      await fsSet(sa, accessToken, "partner_api_keys", keyId, {
        ...existing,
        active: nextActive,
      });
      return sendJson(res, 200, {
        ok: true,
        keyRecord: sanitizeKeyView({ ...existing, id: keyId, active: nextActive }),
      });
    }

    if (action === "toggle_lockers_permission") {
      const keyId = String(body.keyId || "").trim();
      if (!/^[a-f0-9]{16,48}$/.test(keyId)) {
        return sendJson(res, 400, { error: "Nieprawidłowy identyfikator klucza." });
      }
      const existing = await fsGet(sa, accessToken, "partner_api_keys", keyId);
      if (!existing) {
        return sendJson(res, 404, { error: "Nie znaleziono klucza API." });
      }
      const nextCanManage =
        typeof body.canManageLockers === "boolean"
          ? body.canManageLockers
          : existing.canManageLockers !== true;
      await fsSet(sa, accessToken, "partner_api_keys", keyId, {
        ...existing,
        canManageLockers: nextCanManage,
      });
      return sendJson(res, 200, {
        ok: true,
        keyRecord: sanitizeKeyView({ ...existing, id: keyId, canManageLockers: nextCanManage }),
      });
    }

    if (action === "delete_key") {
      const keyId = String(body.keyId || "").trim();
      if (!/^[a-f0-9]{16,48}$/.test(keyId)) {
        return sendJson(res, 400, { error: "Nieprawidłowy identyfikator klucza." });
      }
      await fsDelete(sa, accessToken, "partner_api_keys", keyId);
      return sendJson(res, 200, { ok: true, keyId });
    }

    return sendJson(res, 400, { error: "Nieznana akcja zarządzania kluczami." });
  } catch (err) {
    console.error("partner-keys error:", err && err.message ? err.message : err);
    return sendJson(res, 502, {
      error: (err && err.message) || "Błąd serwera podczas operacji na kluczach API.",
    });
  }
};
