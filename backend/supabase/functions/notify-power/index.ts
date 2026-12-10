// Fonction Edge appelée chaque minute par pg_cron (seulement s'il y a des alertes en attente) :
// vide la file power_push_queue et publie chaque « courant revenu » sur le sujet FCM du quartier.
//
// Secrets (supabase secrets set) : NOTIFY_POWER_SECRET (même valeur que le secret Vault notify_power_secret)
// et FCM_SERVICE_ACCOUNT (contenu JSON du compte de service Firebase). SUPABASE_URL et
// SUPABASE_SERVICE_ROLE_KEY sont fournis par Supabase.
import { fcmMessage, type PowerPush, sameSecret, type ServiceAccount, signedJwt } from "./lib.ts";

async function accessToken(sa: ServiceAccount): Promise<string> {
  const jwt = await signedJwt(sa, Math.floor(Date.now() / 1000));
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: jwt }),
  });
  if (!res.ok) throw new Error(`jeton Google refusé : ${res.status}`);
  return (await res.json()).access_token;
}

async function takePushes(): Promise<PowerPush[]> {
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const res = await fetch(`${Deno.env.get("SUPABASE_URL")}/rest/v1/rpc/take_power_pushes`, {
    method: "POST",
    headers: { "Content-Type": "application/json", apikey: key, Authorization: `Bearer ${key}` },
    body: JSON.stringify({ max_rows: 50 }),
  });
  if (!res.ok) throw new Error(`file illisible : ${res.status}`);
  return await res.json();
}

Deno.serve(async (req) => {
  if (!sameSecret(req.headers.get("x-notify-secret"), Deno.env.get("NOTIFY_POWER_SECRET"))) {
    return new Response("refusé", { status: 401 });
  }
  const sa: ServiceAccount = JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "{}");
  // Jeton Google d'abord : si Firebase est mal configuré, les alertes restent dans la file
  // (take_power_pushes les marque « envoyées » dès qu'on les prend).
  const token = await accessToken(sa);
  const pushes = await takePushes();
  if (pushes.length === 0) return Response.json({ sent: 0 });

  let sent = 0;
  for (const p of pushes) {
    const res = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
      body: JSON.stringify(fcmMessage(p)),
    });
    if (res.ok) sent++;
    else console.error(`échec ${p.quartier_key} : ${res.status} ${await res.text()}`);
  }
  return Response.json({ sent, total: pushes.length });
});
