-- File d'alertes « courant revenu » (après smoke_test.sql).
\set ON_ERROR_STOP on
delete from public.power_push_queue;
insert into public.power_status (quartier_key, is_on, since) values ('pp-a', false, now() - interval '2 hours');
insert into public.power_status (quartier_key, is_on, since) values ('pp-b', true, now());     -- 1er état : pas d'alerte
update public.power_status set is_on = true,  since = now() where quartier_key = 'pp-a';      -- revenu : alerte
update public.power_status set is_on = true,  updated_at = now() where quartier_key = 'pp-b'; -- toujours là : rien
update public.power_status set is_on = false, since = now() where quartier_key = 'pp-b';      -- coupé : rien
do $$
declare r record; n int;
begin
  assert (select count(*) from public.power_push_queue) = 1, 'une seule alerte (pp-a)';
  assert public.power_pushes_pending(), 'alerte en attente';
  select count(*) into n from public.take_power_pushes(10);
  assert n = 1, 'lot de 1';
  assert not public.power_pushes_pending(), 'plus rien en attente';
  select count(*) into n from public.take_power_pushes(10);
  assert n = 0, 'pas envoyée deux fois';

  -- Alerte trop ancienne (> 30 min) : abandonnée.
  insert into public.power_push_queue (quartier_key, since, created_at) values ('pp-old', now() - interval '1 hour', now() - interval '1 hour');
  assert not public.power_pushes_pending(), 'ancienne ignorée';
  select count(*) into n from public.take_power_pushes(10);
  assert n = 0, 'ancienne non envoyée';

  assert not has_function_privilege('authenticated', 'public.take_power_pushes(int)', 'execute'), 'appareils refusés';
  assert not has_function_privilege('anon', 'public.take_power_pushes(int)', 'execute'), 'anon refusé';
  assert has_function_privilege('service_role', 'public.take_power_pushes(int)', 'execute'), 'serveur autorisé';
  assert not has_table_privilege('authenticated', 'public.power_push_queue', 'select')
      or exists (select 1 from pg_class where relname = 'power_push_queue' and relrowsecurity), 'file protégée';
  -- Quartier déclaré en texte libre par une ancienne version : publié sous l'id du référentiel.
  delete from public.power_push_queue;
  insert into public.power_status (quartier_key, is_on, since)
    select upper(nom), false, now() from public.quartiers order by id limit 1;
  update public.power_status set is_on = true, since = now()
    where quartier_key = (select upper(nom) from public.quartiers order by id limit 1);
  assert (select quartier_key from public.power_push_queue) = (select id from public.quartiers order by id limit 1),
    'nom libre -> id';
  raise notice 'OK : file d''alertes « courant revenu »';
end $$;
