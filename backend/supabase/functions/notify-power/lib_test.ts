import { fcmMessage, sameSecret, signedJwt, topicFor } from "./lib.ts";

function assertEquals(a: unknown, b: unknown) {
  if (JSON.stringify(a) !== JSON.stringify(b)) throw new Error(`${JSON.stringify(a)} != ${JSON.stringify(b)}`);
}

Deno.test("sujet identique à l'appli", () => {
  assertEquals(topicFor("ratoma-kipe"), "power_ratoma-kipe");
  assertEquals(topicFor("Kipé Centre"), "power_Kip__Centre");
});

Deno.test("message data, priorité haute, valable 30 min", () => {
  assertEquals(fcmMessage({ quartier_key: "madina", since: 1796900000 }), {
    message: {
      topic: "power_madina",
      data: { type: "power_on", q: "madina", since: "1796900000" },
      android: { priority: "HIGH", ttl: "1800s", collapse_key: "power_madina" },
    },
  });
});

Deno.test("secret partagé", () => {
  assertEquals(sameSecret("abc", "abc"), true);
  assertEquals(sameSecret("abd", "abc"), false);
  assertEquals(sameSecret(null, "abc"), false);
  assertEquals(sameSecret("abc", undefined), false);
  assertEquals(sameSecret("", ""), false);
});

Deno.test("JWT RS256 vérifiable avec la clé publique", async () => {
  const pair = await crypto.subtle.generateKey(
    { name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" },
    true,
    ["sign", "verify"],
  );
  const der = new Uint8Array(await crypto.subtle.exportKey("pkcs8", pair.privateKey));
  const pem = `-----BEGIN PRIVATE KEY-----\n${btoa(String.fromCharCode(...der))}\n-----END PRIVATE KEY-----\n`;
  const jwt = await signedJwt({ project_id: "p", client_email: "svc@p.iam.gserviceaccount.com", private_key: pem }, 1000);
  const [h, c, s] = jwt.split(".");
  const dec = (x: string) => Uint8Array.from(atob(x.replace(/-/g, "+").replace(/_/g, "/")), (ch) => ch.charCodeAt(0));
  const claims = JSON.parse(new TextDecoder().decode(dec(c)));
  assertEquals([claims.iss, claims.aud, claims.exp - claims.iat], ["svc@p.iam.gserviceaccount.com", "https://oauth2.googleapis.com/token", 3600]);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", pair.publicKey, dec(s), new TextEncoder().encode(`${h}.${c}`));
  assertEquals(ok, true);
});
