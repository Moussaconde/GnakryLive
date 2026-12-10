-- Tâches planifiées (extension pg_cron, disponible sur Supabase).
create extension if not exists pg_cron;

select cron.schedule('expire-reports', '*/5 * * * *', $$select public.expire_reports()$$);

-- Données brutes de mesures réseau conservées 13 mois puis supprimées
-- (les agrégats mensuels sont calculés avant ; voir docs/ROADMAP.md).
select cron.schedule('purge-measurements', '30 3 * * *',
  $$delete from public.network_measurements where measured_at < now() - interval '13 months'$$);
