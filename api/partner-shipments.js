/**
 * Zipp Partner Shipments API (Vercel Serverless Function — zero npm dependencies).
 *
 * Allows trusted partner storefronts (e.g., Drukarnia) to automatically create Zipp
 * shipments linked to their Zipp email account upon customer checkout ("Zamów wydruk").
 *
 * Endpoint:
 *   POST https://zippaplikacja.vercel.app/api/partner-shipments
 *   GET  https://zippaplikacja.vercel.app/api/partner-shipments                  (lista paczek partnera, opcj. ?status=, ?externalOrderId=)
 *   GET  https://zippaplikacja.vercel.app/api/partner-shipments?tracking=26...   (szczegóły i status konkretnej paczki)
 *
 * Auth Header:
 *   Authorization: Bearer zipp_live_...
 *   (or X-API-Key: zipp_live_...)
 */

const crypto = require("crypto");

const DEFAULT_DATABASE_ID = "ai-studio-android-zipp-0f2649c6-2911-4d8f-a156-1b893979aacd";
const MAX_BODY_BYTES = 32 * 1024;
const ALLOWED_METHODS = new Set([
  "COURIER_STANDARD",
  "COURIER_EXPRESS",
  "LOCKER_STANDARD",
  "LOCKER_EXPRESS",
]);
const ALLOWED_SIZES = new Set(["A", "B", "C"]);
const ALLOWED_LABELS = new Set(["PRINTABLE_PDF", "DIGITAL_QR"]);

let cachedAccessToken = null;
let cachedAccessTokenExpMs = 0;

function sendJson(res, statusCode, payload) {
  res.statusCode = statusCode;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, X-API-Key");
  res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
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

function fsDocsBaseUrl(sa) {
  const dbId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID).trim();
  return `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/databases/${encodeURIComponent(dbId)}/documents`;
}

function firestoreDocUrl(sa, collection, docId) {
  return `${fsDocsBaseUrl(sa)}/${encodeURIComponent(collection)}/${encodeURIComponent(docId)}`;
}

const INT_FIELDS = new Set(["createdAtMs", "lastUsedAtMs", "shipmentsCreatedCount", "redirectCount", "lockerOpenedAtMs", "pickupDeadlineAtMs"]);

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
      if (INT_FIELDS.has(k) || Number.isInteger(v)) {
        fields[k] = { integerValue: String(Math.trunc(v)) };
      } else {
        fields[k] = { doubleValue: v };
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

async function fsSet(sa, accessToken, collection, docId, obj) {
  const resp = await fetch(firestoreDocUrl(sa, collection, docId), {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(toFsFields(obj)),
  });
  if (!resp.ok) {
    const msg = await resp.text().catch(() => "");
    throw new Error(`Błąd zapisu do bazy (${resp.status}): ${msg.slice(0, 120)}`);
  }
}

async function fsQueryShipmentsByPartner(sa, accessToken, partnerEmail) {
  const resp = await fetch(`${fsDocsBaseUrl(sa)}:runQuery`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      structuredQuery: {
        from: [{ collectionId: "shipments" }],
        where: {
          fieldFilter: {
            field: { fieldPath: "senderAccountEmail" },
            op: "EQUAL",
            value: { stringValue: partnerEmail },
          },
        },
        limit: 100,
      },
    }),
  });
  if (!resp.ok) {
    throw new Error(`Błąd pobierania listy przesyłek (${resp.status}).`);
  }
  const rows = await resp.json().catch(() => []);
  if (!Array.isArray(rows)) return [];
  return rows
    .map((r) => fromFsFields(r.document))
    .filter(Boolean);
}

function serializeShipmentView(s) {
  return {
    trackingNumber: s.trackingNumber || s.id || "",
    trackingFormatted: String(s.trackingNumber || s.id || "").replace(/(.{4})/g, "$1 ").trim(),
    status: s.status || "AWAITING_DROPOFF",
    currentLocationText: s.currentLocationText || "",
    deliveryMethod: s.deliveryMethod || "",
    destinationCode: s.destinationCode || "",
    regionCode: s.regionCode || "",
    externalOrderId: s.externalOrderId || s.referenceNumber || "",
    recipientName: s.recipientName || "",
    recipientCity: s.recipientCity || "",
    recipientZip: s.recipientZip || "",
    recipientStreet: s.recipientStreet || "",
    recipientEmail: s.recipientEmail || "",
    pricePln: Number(s.pricePln || 0),
    labelFormat: s.labelFormat || "PRINTABLE_PDF",
    digitalCode: s.digitalCode || "",
    notes: s.notes || "",
    redirectCount: Number(s.redirectCount || 0),
    pickupDeadlineAtMs: s.pickupDeadlineAtMs ? Number(s.pickupDeadlineAtMs) : null,
    lockerOpenedAtMs: s.lockerOpenedAtMs ? Number(s.lockerOpenedAtMs) : null,
    createdAt: s.createdAt || null,
    updatedAt: s.updatedAt || null,
  };
}

async function lookupFirebaseUserByEmail(sa, accessToken, email) {
  const resp = await fetch(
    `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/accounts:lookup`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ email: [email] }),
    },
  );
  if (!resp.ok) return null;
  const data = await resp.json().catch(() => ({}));
  return Array.isArray(data.users) && data.users.length > 0 ? data.users[0] : null;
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

function generateTrackingNumber() {
  const d = new Date();
  const yy = String(d.getUTCFullYear()).slice(-2);
  const mm = String(d.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(d.getUTCDate()).padStart(2, "0");
  let tail = "";
  for (let i = 0; i < 9; i++) tail += String(crypto.randomInt(0, 10));
  return `2${yy}${mm}${dd}${tail}`;
}

function generateDigitalCode() {
  let code = "";
  for (let i = 0; i < 9; i++) code += String(crypto.randomInt(0, 10));
  return code;
}

function regionCode(zip) {
  const digits = String(zip || "").replace(/\D/g, "");
  return "R" + digits.slice(0, 2).padEnd(2, "0");
}

function destinationCode(city, zip) {
  const normalized = String(city || "")
    .trim()
    .toUpperCase()
    .replace(/Ą/g, "A")
    .replace(/Ć/g, "C")
    .replace(/Ę/g, "E")
    .replace(/Ł/g, "L")
    .replace(/Ń/g, "N")
    .replace(/Ó/g, "O")
    .replace(/Ś/g, "S")
    .replace(/[ŹŻ]/g, "Z")
    .replace(/[^A-Z]/g, "");
  const letters = normalized.slice(0, 2).padEnd(2, "X");
  const firstDigit = (String(zip || "").match(/\d/) || ["0"])[0];
  return `PL/${letters}${firstDigit}`;
}

function calculatePricePln(method, size, weightKg, fragile, codAmountPln) {
  const baseByMethod = {
    LOCKER_STANDARD: 9.99,
    COURIER_STANDARD: 12.99,
    LOCKER_EXPRESS: 15.99,
    COURIER_EXPRESS: 19.99,
  };
  const sizeExtra = { A: 0.0, B: 2.5, C: 6.0 };
  const base = (baseByMethod[method] ?? 9.99) + (sizeExtra[size] ?? 0.0);
  const weightExtra = weightKg > 5.0 ? (weightKg - 5.0) * 1.5 : 0.0;
  const fragileExtra = fragile ? 5.0 : 0.0;
  const codExtra = codAmountPln > 0 ? 4.5 : 0.0;
  return Math.max(9.99, Math.round((base + weightExtra + fragileExtra + codExtra) * 100) / 100);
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

    if (req.method === "GET") {
      const urlObj = new URL(req.url, "https://zippaplikacja.vercel.app");
      const tracking = String(urlObj.searchParams.get("tracking") || "").replace(/\D/g, "");
      if (tracking) {
        const shipment = await fsGet(sa, accessToken, "shipments", tracking);
        if (!shipment || shipment.senderAccountEmail !== keyDoc.partnerEmail) {
          return sendJson(res, 404, { error: "Nie znaleziono przesyłki dla tego konta partnera." });
        }
        return sendJson(res, 200, {
          ok: true,
          ...serializeShipmentView(shipment),
        });
      }

      const statusFilter = String(urlObj.searchParams.get("status") || "").trim().toUpperCase();
      const orderFilter = String(urlObj.searchParams.get("externalOrderId") || "").trim().toLowerCase();
      const rawShipments = await fsQueryShipmentsByPartner(sa, accessToken, keyDoc.partnerEmail);
      const list = rawShipments
        .map(serializeShipmentView)
        .filter((s) => !statusFilter || s.status === statusFilter)
        .filter((s) => !orderFilter || String(s.externalOrderId || "").toLowerCase().includes(orderFilter))
        .sort((a, b) => String(b.updatedAt || b.createdAt || "").localeCompare(String(a.updatedAt || a.createdAt || "")));

      return sendJson(res, 200, {
        ok: true,
        partnerName: keyDoc.partnerName,
        partnerEmail: keyDoc.partnerEmail,
        canManageLockers: keyDoc.canManageLockers === true,
        count: list.length,
        shipments: list,
      });
    }

    if (req.method !== "POST") {
      return sendJson(res, 405, { error: "Obsługiwane są tylko żądania POST i GET." });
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

    const baseName = String(body.recipientName || body.name || body.imieNazwisko || "").trim();
    const company = String(body.recipientCompany || body.company || body.firma || "").trim();
    const recipientName = (company ? `${baseName} (${company})` : baseName).slice(0, 120);
    const recipientStreet = String(body.recipientStreet || body.street || body.ulica || "").trim().slice(0, 180);
    const recipientZip = String(body.recipientZip || body.zip || body.kodPocztowy || "").trim().slice(0, 20);
    const recipientCity = String(body.recipientCity || body.city || body.miasto || "").trim().slice(0, 80);
    const recipientPhone = String(body.recipientPhone || body.phone || body.telefon || "").trim().slice(0, 40);
    const recipientEmail = String(body.recipientEmail || body.email || "").trim().toLowerCase().slice(0, 180);
    const notes = String(body.notes || body.uwagiKurier || body.uwagi || "").trim().slice(0, 300);
    const externalOrderId = String(body.externalOrderId || body.orderId || body.referenceNumber || "").trim().slice(0, 80);
    const lockerCode = String(body.lockerCode || "").trim().toUpperCase().slice(0, 32);

    let matchedLocker = null;
    if (lockerCode) {
      matchedLocker = await fsGet(sa, accessToken, "lockers", lockerCode).catch(() => null);
    }
    const finalStreet = recipientStreet || (matchedLocker ? String(matchedLocker.street || "") : "");
    const finalZip = recipientZip || (matchedLocker ? String(matchedLocker.zip || "") : "");
    const finalCity = recipientCity || (matchedLocker ? String(matchedLocker.city || "") : "");

    if (recipientName.length < 2) {
      return sendJson(res, 400, { error: "Wymagane pole: recipientName (imię i nazwisko odbiorcy)." });
    }
    if (finalCity.length < 2) {
      return sendJson(res, 400, { error: "Wymagane pole: recipientCity (miasto odbiorcy) lub poprawny kod automatu (lockerCode)." });
    }
    if (!isValidEmail(recipientEmail)) {
      return sendJson(res, 400, { error: "Wymagany poprawny adres recipientEmail odbiorcy." });
    }
    if (finalStreet.length < 2 && !lockerCode) {
      return sendJson(res, 400, { error: "Podaj ulicę odbiorcy (recipientStreet) lub kod automatu (lockerCode)." });
    }

    const rawMethod = String(body.deliveryMethod || (lockerCode ? "LOCKER_STANDARD" : "COURIER_STANDARD")).trim().toUpperCase();
    const deliveryMethod = ALLOWED_METHODS.has(rawMethod) ? rawMethod : "COURIER_STANDARD";
    const rawSize = String(body.parcelSize || "B").trim().toUpperCase();
    const parcelSize = ALLOWED_SIZES.has(rawSize) ? rawSize : "B";
    const rawLabel = String(body.labelFormat || "PRINTABLE_PDF").trim().toUpperCase();
    const labelFormat = ALLOWED_LABELS.has(rawLabel) ? rawLabel : "PRINTABLE_PDF";
    const weightKg = Math.min(100, Math.max(0.1, Number(body.weightKg) || 1.5));
    const fragile = Boolean(body.fragile);
    const codAmountPln = Math.min(10000, Math.max(0, Number(body.codAmountPln) || 0));
    const explicitPrice = Number(body.pricePln);
    const pricePln = Number.isFinite(explicitPrice) && explicitPrice > 0 && explicitPrice <= 10000
      ? Math.round(explicitPrice * 100) / 100
      : calculatePricePln(deliveryMethod, parcelSize, weightKg, fragile, codAmountPln);

    const trackingNumber = generateTrackingNumber();
    const digitalCode = labelFormat === "DIGITAL_QR" ? generateDigitalCode() : "";
    const nowMs = Date.now();
    const isoNow = new Date(nowMs).toISOString();

    const partnerFbUser = await lookupFirebaseUserByEmail(sa, accessToken, keyDoc.partnerEmail);
    const partnerEmailHash = crypto.createHash("sha256").update(keyDoc.partnerEmail).digest("hex");
    const senderUid = partnerFbUser && partnerFbUser.localId
      ? String(partnerFbUser.localId)
      : `partner_${partnerEmailHash.slice(0, 24)}`;

    const destCode = lockerCode || destinationCode(finalCity, finalZip);
    const regCode = regionCode(finalZip);

    const shipmentPayload = {
      trackingNumber,
      senderUid,
      senderAccountEmail: keyDoc.partnerEmail,
      senderName: (keyDoc.senderName || keyDoc.partnerName || "Partner Zipp").slice(0, 120),
      senderStreet: (keyDoc.senderStreet || "").slice(0, 180),
      senderZip: (keyDoc.senderZip || "").slice(0, 20),
      senderCity: (keyDoc.senderCity || "Polska").slice(0, 80),
      senderPhone: (keyDoc.senderPhone || "").slice(0, 40),
      senderEmail: keyDoc.partnerEmail,
      recipientName,
      recipientStreet: finalStreet,
      recipientZip: finalZip,
      recipientCity: finalCity,
      recipientPhone,
      recipientEmail,
      shipmentType: "PARCEL",
      deliveryMethod,
      parcelSize,
      weightKg,
      fragile,
      codAmountPln,
      pricePln,
      labelFormat,
      digitalCode,
      physicalLabelAttached: false,
      status: "AWAITING_DROPOFF",
      currentLocationText: `Zamówienie ${keyDoc.partnerName} (${keyDoc.senderCity || "Partner"})`,
      destinationCode: destCode,
      regionCode: regCode,
      notes,
      referenceNumber: externalOrderId,
      externalOrderId,
      sourcePartner: keyDoc.partnerName,
      maskRecipientPhone: true,
      createdAt: { __timestamp: isoNow },
      updatedAt: { __timestamp: isoNow },
    };

    await fsSet(sa, accessToken, "shipments", trackingNumber, shipmentPayload);
    await fsSet(sa, accessToken, "partner_api_keys", keyId, {
      ...keyDoc,
      lastUsedAtMs: nowMs,
      shipmentsCreatedCount: Number(keyDoc.shipmentsCreatedCount || 0) + 1,
    });

    return sendJson(res, 201, {
      ok: true,
      trackingNumber,
      trackingFormatted: trackingNumber.replace(/(.{4})/g, "$1 ").trim(),
      status: "AWAITING_DROPOFF",
      deliveryMethod,
      destinationCode: destCode,
      regionCode: regCode,
      pricePln,
      labelFormat,
      digitalCode,
      partnerName: keyDoc.partnerName,
      partnerEmail: keyDoc.partnerEmail,
      externalOrderId,
      lockerName: matchedLocker ? String(matchedLocker.name || "") : "",
      createdAt: isoNow,
    });
  } catch (err) {
    console.error("partner-shipments error:", err && err.message ? err.message : err);
    return sendJson(res, 502, {
      error: (err && err.message) || "Błąd serwera podczas tworzenia przesyłki partnera.",
    });
  }
};
