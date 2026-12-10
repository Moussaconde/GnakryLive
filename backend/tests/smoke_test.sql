-- Scénario : 2 motards signalent un bouchon au même endroit -> confirmé, axe rouge ;
-- 3 voisins signalent « courant revenu » -> quartier allumé ; doublons et positions absurdes ignorés.
\set ON_ERROR_STOP on
insert into public.axes values ('route-le-prince', 'Route Le Prince',
  extensions.st_geomfromtext('LINESTRING(-13.66 9.60, -13.62 9.62)', 4326));
insert into auth.users values ('00000000-0000-0000-0000-00000000000a'), ('00000000-0000-0000-0000-00000000000b'),
  ('00000000-0000-0000-0000-00000000000c');

create function pg_temp.as_user(u text) returns void language sql as
$$ select set_config('request.jwt.claim.sub', u, false) $$;

select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select public.submit_reports(jsonb_build_array(
  jsonb_build_object('client_id', '10000000-0000-0000-0000-000000000001', 'type', 'traffic_jam',
                     'lat', 9.6101, 'lon', -13.6401, 'reported_at', extract(epoch from now())),
  -- doublon (même usager, même endroit) : ignoré
  jsonb_build_object('client_id', '10000000-0000-0000-0000-000000000002', 'type', 'traffic_jam',
                     'lat', 9.6102, 'lon', -13.6402, 'reported_at', extract(epoch from now())),
  -- position à Dakar : ignorée
  jsonb_build_object('client_id', '10000000-0000-0000-0000-000000000003', 'type', 'accident',
                     'lat', 14.69, 'lon', -17.44, 'reported_at', extract(epoch from now())),
  jsonb_build_object('client_id', '10000000-0000-0000-0000-000000000004', 'type', 'power_on',
                     'quartier', 'Madina', 'reported_at', extract(epoch from now()))
)) as traites_a;

select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select public.submit_reports(jsonb_build_array(
  jsonb_build_object('client_id', '20000000-0000-0000-0000-000000000001', 'type', 'traffic_jam',
                     'lat', 9.6105, 'lon', -13.6395, 'reported_at', extract(epoch from now())),
  jsonb_build_object('client_id', '20000000-0000-0000-0000-000000000002', 'type', 'power_on',
                     'quartier', 'Madina', 'reported_at', extract(epoch from now()))
));
-- renvoi du même lot (coupure réseau pendant la réponse) : idempotent
select public.submit_reports(jsonb_build_array(
  jsonb_build_object('client_id', '20000000-0000-0000-0000-000000000001', 'type', 'traffic_jam',
                     'lat', 9.6105, 'lon', -13.6395, 'reported_at', extract(epoch from now()))));

select pg_temp.as_user('00000000-0000-0000-0000-00000000000c');
select public.submit_reports(jsonb_build_array(
  jsonb_build_object('client_id', '30000000-0000-0000-0000-000000000002', 'type', 'power_on',
                     'quartier', 'Madina', 'reported_at', extract(epoch from now()))));
select public.submit_measurements(jsonb_build_array(
  jsonb_build_object('operator', 'Orange GN', 'tech', '4G', 'dbm', -95, 'level', 3, 'quartier', 'Madina',
                     'measured_at', extract(epoch from now()))));
select public.submit_votes(jsonb_build_array(jsonb_build_object('report_id', 1, 'agree', true)));

select type, status, axis_id, quartier_txt from public.reports order by id;
select public.get_live_state() - 't' as etat;

do $$
declare s jsonb := public.get_live_state();
begin
  assert (select count(*) from public.reports) = 5, 'attendu 5 signalements (doublon, Dakar et renvoi ignorés)';
  assert s->'axes'->>'route-le-prince' = 'red', 'axe attendu rouge';
  assert s->'power'->'Madina'->>'s' = 'on', 'Madina attendu avec courant';
  assert (select count(*) from public.reports where status = 'confirmed') = 5, 'tout doit être confirmé';
  raise notice 'OK : scénario de base validé';
end $$;
