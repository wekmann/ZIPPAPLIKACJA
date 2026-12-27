/**
 * Zipp Email OTP & Password Auth API (Vercel Serverless Function — zero npm dependencies).
 *
 * Endpoint: POST https://zippaplikacja.vercel.app/api/email-auth
 *
 * Required Vercel Environment Variables (Project -> Settings -> Environment Variables):
 *   1. FIREBASE_SERVICE_ACCOUNT_JSON  — JSON (lub Base64) klucza konta usługi z Firebase Console
 *                                       (Ustawienia projektu -> Konta usługi -> Wygeneruj nowy klucz prywatny).
 *   2. Dostawca poczty (wybierz JEDNEGO):
 *      - Opcja A (zalecana dla wp.pl / onet.pl / o2.pl bez własnej domeny):
 *          BREVO_API_KEY              — klucz API z https://app.brevo.com (darmowe 300 maili/dzień)
 *          EMAIL_FROM                 — zweryfikowany adres nadawcy, np. "Zipp <twojmail@gmail.com>"
 *      - Opcja B:
 *          RESEND_API_KEY             — klucz API z https://resend.com (darmowe 100 maili/dzień)
 *          EMAIL_FROM                 — nadawca (np. "Zipp <noreply@twojadomena.pl>" lub domyślnie onboarding@resend.dev)
 *   3. Opcjonalne:
 *      - FIRESTORE_DATABASE_ID        — domyślnie: ai-studio-android-zipp-0f2649c6-2911-4d8f-a156-1b893979aacd
 *
 * Bezpieczeństwo:
 *   - Kolekcje email_otp_challenges oraz email_accounts są całkowicie zablokowane dla klientów w firestore.rules.
 *   - Kody 6-cyfrowe (TTL 5 min, max 5 prób, limit 45s między wysyłkami, max 5/godz.) i hasła są haszowane (scrypt + losowa sól).
 *   - Porównania hashy używają crypto.timingSafeEqual.
 */

const crypto = require("crypto");

const DEFAULT_DATABASE_ID = "ai-studio-android-zipp-0f2649c6-2911-4d8f-a156-1b893979aacd";
const OTP_TTL_MS = 5 * 60 * 1000;
const OTP_RESEND_COOLDOWN_MS = 45 * 1000;
const OTP_RATE_WINDOW_MS = 60 * 60 * 1000;
const OTP_MAX_SENDS_PER_WINDOW = 5;
const OTP_MAX_VERIFY_ATTEMPTS = 5;
const LOGIN_MAX_FAILED_ATTEMPTS = 5;
const LOGIN_LOCKOUT_MS = 10 * 60 * 1000;
const MIN_PASSWORD_LENGTH = 8;
const MAX_PASSWORD_LENGTH = 128;
const MAX_BODY_BYTES = 16 * 1024;

let cachedAccessToken = null;
let cachedAccessTokenExpMs = 0;

function sendJson(res, statusCode, payload) {
  res.statusCode = statusCode;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.end(JSON.stringify(payload));
}

function isValidEmail(email) {
  if (typeof email !== "string") return false;
  if (email.length < 5 || email.length > 180) return false;
  return /^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,}$/.test(email);
}

function emailKeyHash(email) {
  return crypto.createHash("sha256").update(email).digest("hex");
}

function hashSecret(value, saltHex) {
  return crypto.scryptSync(String(value), Buffer.from(saltHex, "hex"), 64).toString("hex");
}

function timingSafeHexEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length !== b.length || a.length === 0 || a.length % 2 !== 0) return false;
  const bufA = Buffer.from(a, "hex");
  const bufB = Buffer.from(b, "hex");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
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
    throw new Error("Zmienna FIREBASE_SERVICE_ACCOUNT_JSON nie zawiera wymaganych pól (project_id, client_email, private_key).");
  }
  parsed.private_key = String(parsed.private_key).replace(/\\n/g, "\n");
  return parsed;
}

function cleanEnvValue(name) {
  return (process.env[name] || "").trim().replace(/^["']|["']$/g, "").trim();
}

function getEmailProviderConfig() {
  const brevoKey = cleanEnvValue("BREVO_API_KEY");
  const resendKey = cleanEnvValue("RESEND_API_KEY");
  const emailFrom = cleanEnvValue("EMAIL_FROM");

  if (brevoKey) {
    if (brevoKey.startsWith("xsmtpsib-")) {
      return {
        error:
          "W BREVO_API_KEY wklejono klucz SMTP (xsmtpsib-...). W Brevo wejdź w Settings -> SMTP & API -> zakładka API Keys i wygeneruj klucz zaczynający się od xkeysib-...",
      };
    }
    if (!emailFrom) {
      return { error: "Brak zmiennej EMAIL_FROM na Vercel (wymagana dla Brevo — wpisz swój zweryfikowany adres e-mail)." };
    }
    return { provider: "brevo", apiKey: brevoKey, fromRaw: emailFrom };
  }
  if (resendKey) {
    return { provider: "resend", apiKey: resendKey, fromRaw: emailFrom || "Zipp <onboarding@resend.dev>" };
  }
  return null;
}

function parseSenderAddress(fromRaw) {
  const m = String(fromRaw).match(/^\s*(.*?)\s*<([^<>]+)>\s*$/);
  if (m) {
    const name = m[1].replace(/^"|"$/g, "").trim() || "Zipp";
    return { name, email: m[2].trim() };
  }
  return { name: "Zipp", email: String(fromRaw).trim() };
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
    throw new Error(`Błąd autoryzacji serwera Firebase (${resp.status}). Sprawdź FIREBASE_SERVICE_ACCOUNT_JSON.`);
  }
  cachedAccessToken = data.access_token;
  cachedAccessTokenExpMs = nowMs + (Number(data.expires_in) || 3600) * 1000;
  return cachedAccessToken;
}

function firestoreDocUrl(sa, collection, docId) {
  const dbId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID).trim();
  return `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/databases/${encodeURIComponent(dbId)}/documents/${encodeURIComponent(collection)}/${encodeURIComponent(docId)}`;
}

function toFsFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v && typeof v === "object" && typeof v.__timestamp === "string") {
      fields[k] = { timestampValue: v.__timestamp };
    } else if (typeof v === "string") {
      fields[k] = { stringValue: v };
    } else if (typeof v === "boolean") {
      fields[k] = { booleanValue: v };
    } else if (typeof v === "number" && Number.isFinite(v)) {
      fields[k] = { integerValue: String(Math.trunc(v)) };
    }
  }
  return { fields };
}

function fromFsFields(doc) {
  if (!doc || !doc.fields) return null;
  const out = {};
  for (const [k, v] of Object.entries(doc.fields)) {
    if ("stringValue" in v) out[k] = v.stringValue;
    else if ("booleanValue" in v) out[k] = v.booleanValue;
    else if ("integerValue" in v) out[k] = Number(v.integerValue);
    else if ("doubleValue" in v) out[k] = Number(v.doubleValue);
  }
  return out;
}

async function fsGet(sa, accessToken, collection, docId) {
  const resp = await fetch(firestoreDocUrl(sa, collection, docId), {
    method: "GET",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (resp.status === 404) return null;
  if (!resp.ok) {
    throw new Error(`Błąd odczytu bazy danych (${resp.status}).`);
  }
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
    throw new Error(`Błąd zapisu do bazy danych (${resp.status}).`);
  }
}

async function fsDelete(sa, accessToken, collection, docId) {
  const resp = await fetch(firestoreDocUrl(sa, collection, docId), {
    method: "DELETE",
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!resp.ok && resp.status !== 404) {
    throw new Error(`Błąd usuwania danych z bazy (${resp.status}).`);
  }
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
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok) {
    throw new Error(`Błąd sprawdzania konta w Firebase (${resp.status}).`);
  }
  return Array.isArray(data.users) && data.users.length > 0 ? data.users[0] : null;
}

async function createFirebaseVerifiedUser(sa, accessToken, uid, email, displayName) {
  const resp = await fetch(
    `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/accounts`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        localId: uid,
        email,
        emailVerified: true,
        displayName,
      }),
    },
  );
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !data.localId) {
    const code = data?.error?.message || resp.status;
    throw new Error(`Nie udało się utworzyć konta w Firebase (${code}).`);
  }
  return data.localId;
}

function createFirebaseCustomToken(sa, uid) {
  const nowSec = Math.floor(Date.now() / 1000);
  return signRs256Jwt(
    {
      iss: sa.client_email,
      sub: sa.client_email,
      aud: "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit",
      iat: nowSec,
      exp: nowSec + 3600,
      uid,
    },
    sa.private_key,
  );
}

async function sendOtpEmail(emailCfg, toEmail, code, isReset = false) {
  const subject = isReset
    ? `${code} — Reset hasła w aplikacji Zipp`
    : `${code} — Twój kod weryfikacyjny Zipp`;
  const textBody = isReset
    ? [
        "Cześć!",
        "",
        `Twój 6-cyfrowy kod do zresetowania hasła w aplikacji Zipp to: ${code}`,
        "",
        "Kod jest ważny przez 5 minut.",
        "Jeśli to nie Ty prosiłeś o zmianę hasła, zignoruj tę wiadomość.",
        "",
        "Zespół Zipp",
      ].join("\n")
    : [
        "Cześć!",
        "",
        `Twój 6-cyfrowy kod weryfikacyjny do założenia konta w aplikacji Zipp to: ${code}`,
        "",
        "Kod jest ważny przez 5 minut.",
        "Jeśli to nie Ty prosiłeś o rejestrację, zignoruj tę wiadomość.",
        "",
        "Zespół Zipp",
      ].join("\n");

  const heading = isReset ? "Reset hasła Zipp" : "Kod weryfikacyjny Zipp";
  const intro = isReset
    ? "Wpisz poniższy 6-cyfrowy kod w aplikacji, aby ustawić nowe hasło do konta:"
    : "Wpisz poniższy 6-cyfrowy kod w aplikacji, aby potwierdzić swój adres e-mail i ustawić hasło:";

  const htmlBody = [
    '<div style="font-family:Arial,Helvetica,sans-serif;max-width:480px;margin:0 auto;padding:24px;border:1px solid #d8dee6;border-radius:10px;background:#ffffff;color:#14181f;">',
    '<div style="height:4px;background:#ff5a1f;border-radius:2px;margin-bottom:18px;"></div>',
    `<h2 style="margin:0 0 12px 0;font-size:20px;">${heading}</h2>`,
    `<p style="margin:0 0 16px 0;font-size:14px;color:#475467;">${intro}</p>`,
    `<div style="font-size:28px;font-weight:700;letter-spacing:6px;font-family:monospace;padding:14px 16px;text-align:center;background:#f2f4f7;border:1px solid #d8dee6;border-radius:8px;color:#14181f;">${code}</div>`,
    '<p style="margin:16px 0 0 0;font-size:12px;color:#667085;">Kod jest ważny przez 5 minut. Jeśli to nie Twoja akcja, zignoruj tę wiadomość.</p>',
    "</div>",
  ].join("");

  if (emailCfg.provider === "brevo") {
    const sender = parseSenderAddress(emailCfg.fromRaw);
    const resp = await fetch("https://api.brevo.com/v3/smtp/email", {
      method: "POST",
      headers: {
        "api-key": emailCfg.apiKey,
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: JSON.stringify({
        sender: { name: sender.name, email: sender.email },
        to: [{ email: toEmail }],
        subject,
        textContent: textBody,
        htmlContent: htmlBody,
      }),
    });
    if (!resp.ok) {
      const errData = await resp.json().catch(() => ({}));
      const rawMsg = String(errData?.message || "");
      if (rawMsg.toLowerCase().includes("key not found") || resp.status === 401) {
        throw new Error(
          "Brevo odrzuciło klucz (Key not found). Sprawdź zmienną BREVO_API_KEY na Vercel — użyj klucza z zakładki API Keys (xkeysib-...), bez cudzysłowów i spacji, a potem kliknij Redeploy.",
        );
      }
      throw new Error(rawMsg || `Błąd wysyłki e-maila przez Brevo (${resp.status}).`);
    }
    return;
  }

  const resp = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${emailCfg.apiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      from: emailCfg.fromRaw,
      to: [toEmail],
      subject,
      text: textBody,
      html: htmlBody,
    }),
  });
  if (!resp.ok) {
    const errData = await resp.json().catch(() => ({}));
    const rawMsg = errData?.message || "";
    if (rawMsg.toLowerCase().includes("only send testing emails")) {
      throw new Error(
        "Resend w trybie testowym wysyła tylko na Twój własny adres. Zweryfikuj domenę w Resend lub ustaw BREVO_API_KEY + EMAIL_FROM na Vercel.",
      );
    }
    throw new Error(rawMsg || `Błąd wysyłki e-maila przez Resend (${resp.status}).`);
  }
}

async function sendResetOtpEmail(emailCfg, toEmail, code) {
  return sendOtpEmail(emailCfg, toEmail, code, true);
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

function defaultDisplayNameFromEmail(email) {
  const localPart = email.split("@")[0].replace(/[._\-+]+/g, " ").trim();
  if (!localPart) return "Użytkownik Zipp";
  return localPart
    .split(/\s+/)
    .slice(0, 3)
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ")
    .slice(0, 80);
}

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    return sendJson(res, 405, { error: "Dozwolone są wyłącznie żądania POST." });
  }

  let body;
  try {
    body = await readJsonBody(req);
  } catch (err) {
    if (err && err.message === "BODY_TOO_LARGE") {
      return sendJson(res, 413, { error: "Żądanie jest zbyt duże." });
    }
    return sendJson(res, 400, { error: "Nieprawidłowe dane JSON." });
  }

  const action = typeof body.action === "string" ? body.action.trim() : "";
  const email = typeof body.email === "string" ? body.email.trim().toLowerCase() : "";

  if (!isValidEmail(email)) {
    return sendJson(res, 400, { error: "Podaj poprawny adres e-mail." });
  }

  let sa;
  try {
    sa = parseServiceAccount();
  } catch (err) {
    return sendJson(res, 503, { error: err.message });
  }

  const missingVars = [];
  if (!sa) missingVars.push("FIREBASE_SERVICE_ACCOUNT_JSON");

  const needsEmailSend = action === "send_code" || action === "send_reset_code";
  const emailCfg = needsEmailSend ? getEmailProviderConfig() : { provider: "unused" };
  if (needsEmailSend) {
    if (!emailCfg) missingVars.push("BREVO_API_KEY (z EMAIL_FROM) lub RESEND_API_KEY");
    else if (emailCfg.error) {
      return sendJson(res, 503, { error: emailCfg.error });
    }
  }

  if (missingVars.length > 0) {
    return sendJson(res, 503, {
      error: `Wysyłka e-mail nie jest jeszcze aktywna na serwerze. Uzupełnij w Vercel (Environment Variables): ${missingVars.join(", ")}.`,
    });
  }

  try {
    const accessToken = await getGoogleAccessToken(sa);
    const keyHash = emailKeyHash(email);
    const nowMs = Date.now();

    if (action === "send_code") {
      const existingAcc = await fsGet(sa, accessToken, "email_accounts", keyHash);
      if (existingAcc) {
        return sendJson(res, 409, {
          error: "Konto z tym adresem e-mail już istnieje. Przełącz na zakładkę „Zaloguj się”.",
        });
      }

      const existingFb = await lookupFirebaseUserByEmail(sa, accessToken, email);
      if (existingFb) {
        return sendJson(res, 409, {
          error: "Ten adres e-mail jest już zarejestrowany (np. przez Google). Użyj przycisku „Kontynuuj przez Google” powyżej.",
        });
      }

      const prevChallenge = await fsGet(sa, accessToken, "email_otp_challenges", keyHash);
      let windowStartMs = nowMs;
      let sentCount = 0;

      if (prevChallenge) {
        if (nowMs - Number(prevChallenge.createdAtMs || 0) < OTP_RESEND_COOLDOWN_MS) {
          const waitSec = Math.max(1, Math.ceil((OTP_RESEND_COOLDOWN_MS - (nowMs - Number(prevChallenge.createdAtMs || 0))) / 1000));
          return sendJson(res, 429, {
            error: `Poczekaj ${waitSec} s przed wysłaniem kolejnego kodu.`,
          });
        }
        if (nowMs - Number(prevChallenge.windowStartMs || 0) < OTP_RATE_WINDOW_MS) {
          windowStartMs = Number(prevChallenge.windowStartMs || nowMs);
          sentCount = Number(prevChallenge.sentCount || 0);
          if (sentCount >= OTP_MAX_SENDS_PER_WINDOW) {
            return sendJson(res, 429, {
              error: "Przekroczono limit wysłanych kodów dla tego adresu. Spróbuj ponownie za godzinę.",
            });
          }
        }
      }

      const code = String(crypto.randomInt(100000, 1000000));
      const salt = crypto.randomBytes(16).toString("hex");
      const codeHash = hashSecret(code, salt);
      const expiresAtMs = nowMs + OTP_TTL_MS;

      await sendOtpEmail(emailCfg, email, code);

      await fsSet(sa, accessToken, "email_otp_challenges", keyHash, {
        email,
        codeHash,
        salt,
        attempts: 0,
        sentCount: sentCount + 1,
        windowStartMs,
        createdAtMs: nowMs,
        expiresAtMs,
        verified: false,
      });

      return sendJson(res, 200, { ok: true, email, expiresAtMs });
    }

    if (action === "send_reset_code") {
      const account = await fsGet(sa, accessToken, "email_accounts", keyHash);
      if (!account) {
        const existingFb = await lookupFirebaseUserByEmail(sa, accessToken, email);
        if (existingFb) {
          return sendJson(res, 409, {
            error: "To konto zostało utworzone przez Google. Zaloguj się przyciskiem „Kontynuuj przez Google” powyżej.",
          });
        }
        return sendJson(res, 404, {
          error: "Nie znaleziono konta e-mail dla tego adresu.",
        });
      }

      const prevChallenge = await fsGet(sa, accessToken, "email_reset_challenges", keyHash);
      let windowStartMs = nowMs;
      let sentCount = 0;

      if (prevChallenge) {
        if (nowMs - Number(prevChallenge.createdAtMs || 0) < OTP_RESEND_COOLDOWN_MS) {
          const waitSec = Math.max(1, Math.ceil((OTP_RESEND_COOLDOWN_MS - (nowMs - Number(prevChallenge.createdAtMs || 0))) / 1000));
          return sendJson(res, 429, {
            error: `Poczekaj ${waitSec} s przed wysłaniem kolejnego kodu resetu.`,
          });
        }
        if (nowMs - Number(prevChallenge.windowStartMs || 0) < OTP_RATE_WINDOW_MS) {
          windowStartMs = Number(prevChallenge.windowStartMs || nowMs);
          sentCount = Number(prevChallenge.sentCount || 0);
          if (sentCount >= OTP_MAX_SENDS_PER_WINDOW) {
            return sendJson(res, 429, {
              error: "Przekroczono limit wysłanych kodów resetu. Spróbuj za godzinę.",
            });
          }
        }
      }

      const code = String(crypto.randomInt(100000, 1000000));
      const salt = crypto.randomBytes(16).toString("hex");
      const codeHash = hashSecret(code, salt);
      const expiresAtMs = nowMs + OTP_TTL_MS;

      await sendResetOtpEmail(emailCfg, email, code);

      await fsSet(sa, accessToken, "email_reset_challenges", keyHash, {
        email,
        codeHash,
        salt,
        attempts: 0,
        sentCount: sentCount + 1,
        windowStartMs,
        createdAtMs: nowMs,
        expiresAtMs,
      });

      return sendJson(res, 200, { ok: true, email, expiresAtMs });
    }

    if (action === "reset_password") {
      const code = typeof body.code === "string" ? body.code.trim() : "";
      const newPassword = typeof body.newPassword === "string" ? body.newPassword : "";
      if (!/^\d{6}$/.test(code)) {
        return sendJson(res, 400, { error: "Kod resetu musi mieć dokładnie 6 cyfr." });
      }
      if (newPassword.length < MIN_PASSWORD_LENGTH || newPassword.length > MAX_PASSWORD_LENGTH) {
        return sendJson(res, 400, {
          error: `Nowe hasło musi mieć od ${MIN_PASSWORD_LENGTH} do ${MAX_PASSWORD_LENGTH} znaków.`,
        });
      }

      const challenge = await fsGet(sa, accessToken, "email_reset_challenges", keyHash);
      if (!challenge || nowMs > Number(challenge.expiresAtMs || 0)) {
        if (challenge) await fsDelete(sa, accessToken, "email_reset_challenges", keyHash);
        return sendJson(res, 400, { error: "Kod wygasł lub nie istnieje. Wyślij nowy kod resetu." });
      }
      const attempts = Number(challenge.attempts || 0);
      if (attempts >= OTP_MAX_VERIFY_ATTEMPTS) {
        await fsDelete(sa, accessToken, "email_reset_challenges", keyHash);
        return sendJson(res, 429, { error: "Przekroczono liczbę prób. Wyślij nowy kod resetu." });
      }
      if (!timingSafeHexEqual(hashSecret(code, challenge.salt), challenge.codeHash)) {
        await fsSet(sa, accessToken, "email_reset_challenges", keyHash, {
          ...challenge,
          attempts: attempts + 1,
        });
        return sendJson(res, 400, { error: "Niepoprawny kod resetu." });
      }

      const account = await fsGet(sa, accessToken, "email_accounts", keyHash);
      if (!account) {
        await fsDelete(sa, accessToken, "email_reset_challenges", keyHash);
        return sendJson(res, 404, { error: "Nie znaleziono konta e-mail." });
      }

      const passwordSalt = crypto.randomBytes(16).toString("hex");
      const passwordHash = hashSecret(newPassword, passwordSalt);
      await fsSet(sa, accessToken, "email_accounts", keyHash, {
        ...account,
        passwordSalt,
        passwordHash,
        failedAttempts: 0,
        lockedUntilMs: 0,
        updatedAtMs: nowMs,
      });

      await fsDelete(sa, accessToken, "email_reset_challenges", keyHash);
      return sendJson(res, 200, { ok: true, email });
    }

    if (action === "verify_code") {
      const code = typeof body.code === "string" ? body.code.trim() : "";
      if (!/^\d{6}$/.test(code)) {
        return sendJson(res, 400, { error: "Kod weryfikacyjny musi mieć dokładnie 6 cyfr." });
      }
      const challenge = await fsGet(sa, accessToken, "email_otp_challenges", keyHash);
      if (!challenge) {
        return sendJson(res, 400, { error: "Brak aktywnego kodu dla tego adresu. Wyślij nowy kod." });
      }
      if (nowMs > Number(challenge.expiresAtMs || 0)) {
        await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
        return sendJson(res, 400, { error: "Kod wygasł. Wyślij nowy kod." });
      }
      const attempts = Number(challenge.attempts || 0);
      if (attempts >= OTP_MAX_VERIFY_ATTEMPTS) {
        await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
        return sendJson(res, 429, { error: "Przekroczono liczbę prób. Wyślij nowy kod." });
      }

      const expectedHash = hashSecret(code, challenge.salt);
      if (!timingSafeHexEqual(expectedHash, challenge.codeHash)) {
        await fsSet(sa, accessToken, "email_otp_challenges", keyHash, {
          ...challenge,
          attempts: attempts + 1,
        });
        return sendJson(res, 400, { error: "Niepoprawny kod weryfikacyjny." });
      }

      await fsSet(sa, accessToken, "email_otp_challenges", keyHash, {
        ...challenge,
        verified: true,
      });
      return sendJson(res, 200, { ok: true });
    }

    if (action === "complete_registration") {
      const code = typeof body.code === "string" ? body.code.trim() : "";
      const password = typeof body.password === "string" ? body.password : "";
      if (!/^\d{6}$/.test(code)) {
        return sendJson(res, 400, { error: "Kod weryfikacyjny musi mieć dokładnie 6 cyfr." });
      }
      if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
        return sendJson(res, 400, {
          error: `Hasło musi mieć od ${MIN_PASSWORD_LENGTH} do ${MAX_PASSWORD_LENGTH} znaków.`,
        });
      }

      const challenge = await fsGet(sa, accessToken, "email_otp_challenges", keyHash);
      if (!challenge || nowMs > Number(challenge.expiresAtMs || 0)) {
        if (challenge) await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
        return sendJson(res, 400, { error: "Kod wygasł lub nie istnieje. Rozpocznij rejestrację od nowa." });
      }
      const attempts = Number(challenge.attempts || 0);
      if (attempts >= OTP_MAX_VERIFY_ATTEMPTS) {
        await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
        return sendJson(res, 429, { error: "Przekroczono liczbę prób. Wyślij nowy kod." });
      }
      if (!timingSafeHexEqual(hashSecret(code, challenge.salt), challenge.codeHash)) {
        await fsSet(sa, accessToken, "email_otp_challenges", keyHash, {
          ...challenge,
          attempts: attempts + 1,
        });
        return sendJson(res, 400, { error: "Niepoprawny kod weryfikacyjny." });
      }

      const existingAcc = await fsGet(sa, accessToken, "email_accounts", keyHash);
      if (existingAcc) {
        await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
        return sendJson(res, 409, { error: "Konto z tym adresem e-mail już istnieje. Zaloguj się." });
      }

      const existingFb = await lookupFirebaseUserByEmail(sa, accessToken, email);
      if (existingFb) {
        await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
        return sendJson(res, 409, {
          error: "Ten adres e-mail jest już połączony z kontem Google. Zaloguj się przyciskiem Google powyżej.",
        });
      }

      const uid = `email_${keyHash.slice(0, 28)}`;
      const displayName = defaultDisplayNameFromEmail(email);
      await createFirebaseVerifiedUser(sa, accessToken, uid, email, displayName);

      const passwordSalt = crypto.randomBytes(16).toString("hex");
      const passwordHash = hashSecret(password, passwordSalt);
      await fsSet(sa, accessToken, "email_accounts", keyHash, {
        uid,
        email,
        passwordSalt,
        passwordHash,
        failedAttempts: 0,
        lockedUntilMs: 0,
        createdAtMs: nowMs,
        updatedAtMs: nowMs,
      });

      const isoNow = new Date(nowMs).toISOString();
      await fsSet(sa, accessToken, "users", uid, {
        userId: uid,
        fullName: displayName,
        email,
        role: "CUSTOMER",
        canSort: false,
        canDeliver: false,
        adminAccess: false,
        accountActive: true,
        createdAt: { __timestamp: isoNow },
        updatedAt: { __timestamp: isoNow },
      });

      await fsDelete(sa, accessToken, "email_otp_challenges", keyHash);
      return sendJson(res, 200, { ok: true, email, uid });
    }

    if (action === "sign_in") {
      const password = typeof body.password === "string" ? body.password : "";
      if (!password || password.length > MAX_PASSWORD_LENGTH) {
        return sendJson(res, 400, { error: "Wpisz poprawne hasło." });
      }

      const account = await fsGet(sa, accessToken, "email_accounts", keyHash);
      if (!account) {
        return sendJson(res, 401, { error: "Nieprawidłowy adres e-mail lub hasło." });
      }
      if (nowMs < Number(account.lockedUntilMs || 0)) {
        const waitMin = Math.max(1, Math.ceil((Number(account.lockedUntilMs) - nowMs) / 60000));
        return sendJson(res, 429, {
          error: `Konto tymczasowo zablokowane po zbyt wielu błędnych próbach. Spróbuj za ${waitMin} min.`,
        });
      }

      const ok = timingSafeHexEqual(hashSecret(password, account.passwordSalt), account.passwordHash);
      if (!ok) {
        const fails = Number(account.failedAttempts || 0) + 1;
        const lockedUntilMs = fails >= LOGIN_MAX_FAILED_ATTEMPTS ? nowMs + LOGIN_LOCKOUT_MS : 0;
        await fsSet(sa, accessToken, "email_accounts", keyHash, {
          ...account,
          failedAttempts: fails >= LOGIN_MAX_FAILED_ATTEMPTS ? 0 : fails,
          lockedUntilMs,
          updatedAtMs: nowMs,
        });
        return sendJson(res, 401, { error: "Nieprawidłowy adres e-mail lub hasło." });
      }

      if (Number(account.failedAttempts || 0) > 0 || Number(account.lockedUntilMs || 0) > 0) {
        await fsSet(sa, accessToken, "email_accounts", keyHash, {
          ...account,
          failedAttempts: 0,
          lockedUntilMs: 0,
          updatedAtMs: nowMs,
        });
      }

      const customToken = createFirebaseCustomToken(sa, account.uid);
      return sendJson(res, 200, { ok: true, customToken, uid: account.uid, email: account.email });
    }

    return sendJson(res, 400, { error: "Nieznana akcja autoryzacji." });
  } catch (err) {
    console.error("email-auth error:", err && err.message ? err.message : err);
    return sendJson(res, 502, {
      error: (err && err.message) || "Wystąpił błąd serwera podczas komunikacji z usługą e-mail.",
    });
  }
};
