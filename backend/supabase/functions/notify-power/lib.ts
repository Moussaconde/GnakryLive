// Partie pure de notify-power (testée par lib_test.ts) : sujets, messages FCM, jeton Google.

export interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

export interface PowerPush {
  quartier_key: string;
  since: number; // secondes
}

/** Même règle que l'appli (PowerAlerts.topic) : caractères autorisés par FCM [a-zA-Z0-9-_.~%]. */
export function topicFor(quartierKey: string): string {
  return "power_" + quartierKey.replace(/[^A-Za-z0-9_.~%-]/g, "_");
}

/**
 * Message « data » (l'appli décide d'afficher ou non) en priorité haute pour traverser le mode Doze,
 * valable 30 min : un téléphone éteint plus longtemps ne recevra pas une alerte périmée.
 */
export function fcmMessage(p: PowerPush) {
  return {
    message: {
      topic: topicFor(p.quartier_key),
      data: { type: "power_on", q: p.quartier_key, since: String(p.since) },
      android: { priority: "HIGH", ttl: "1800s", collapse_key: topicFor(p.quartier_key) },
    },
  };
}

function b64url(bytes: Uint8Array | string): string {
  const raw = typeof bytes === "string" ? new TextEncoder().encode(bytes) : bytes;
  let s = "";
  for (const b of raw) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToDer(pem: string): Uint8Array<ArrayBuffer> {
  const body = pem.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  return Uint8Array.from(atob(body), (c) => c.charCodeAt(0));
}

/** JWT signé RS256 (compte de service) à échanger contre un jeton d'accès Google. */
export async function signedJwt(sa: ServiceAccount, nowSec: number): Promise<string> {
  const header = { alg: "RS256", typ: "JWT" };
  const claims = {
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: nowSec,
    exp: nowSec + 3600,
  };
  const unsigned = `${b64url(JSON.stringify(header))}.${b64url(JSON.stringify(claims))}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  return `${unsigned}.${b64url(sig)}`;
}

/** Comparaison à temps constant du secret partagé avec pg_cron. */
export function sameSecret(a: string | null, b: string | undefined): boolean {
  if (!a || !b || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}
