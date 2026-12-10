-- get_power_status : seulement les quartiers demandés, états de moins de 24 h (après smoke_test.sql).
\set ON_ERROR_STOP on
insert into public.power_status (quartier_key, is_on, since, updated_at) values
  ('pw-a', true,  now() - interval '1 hour', now()),
  ('pw-b', false, now() - interval '2 hours', now()),
  ('pw-old', true, now() - interval '3 days', now() - interval '2 days');
do $$
declare r jsonb := public.get_power_status(array['pw-a', 'pw-b', 'pw-old', 'inconnu']);
begin
  assert r->'pw-a'->>'s' = 'on', 'pw-a allumé';
  assert r->'pw-b'->>'s' = 'off', 'pw-b coupé';
  assert not r ? 'pw-old', 'état trop ancien ignoré';
  assert not r ? 'inconnu', 'quartier inconnu absent';
  assert (select count(*) from jsonb_object_keys(r)) = 2, 'seulement les quartiers demandés';
  assert public.get_power_status(null) = '{}'::jsonb, 'liste vide';
  assert not has_function_privilege('anon', 'public.get_power_status(text[])', 'execute'), 'anon refusé';
  raise notice 'OK : get_power_status correct';
end $$;
