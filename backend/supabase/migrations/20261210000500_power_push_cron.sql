-- Chaque minute : s'il y a des alertes « courant revenu » en attente, appelle la fonction Edge notify-power.
-- Extensions Supabase : pg_cron, pg_net, Vault. Les deux secrets sont créés une fois (voir backend/README.md) :
--   select vault.create_secret('https://<projet>.supabase.co/functions/v1/notify-power', 'notify_power_url');
--   select vault.create_secret('<long secret aléatoire>', 'notify_power_secret');
create extension if not exists pg_net;

select cron.schedule('notify-power', '* * * * *', $$
  select net.http_post(
    url := (select decrypted_secret from vault.decrypted_secrets where name = 'notify_power_url'),
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'x-notify-secret', (select decrypted_secret from vault.decrypted_secrets where name = 'notify_power_secret')),
    body := '{}'::jsonb)
  where public.power_pushes_pending()
    -- secrets pas encore créés : on n'appelle rien (sinon erreur chaque minute)
    and exists (select 1 from vault.decrypted_secrets where name = 'notify_power_url')
$$);
