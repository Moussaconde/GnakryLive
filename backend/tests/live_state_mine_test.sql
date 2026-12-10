-- Chaque usager voit ses propres signalements marqués « me » (après smoke_test.sql).
\set ON_ERROR_STOP on
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-00000000000a', false);
do $$
declare r jsonb := (select e from jsonb_array_elements(public.get_live_state()->'reports') e where (e->>'id')::int = 1);
begin
  assert (r->>'me')::boolean, 'le signalement 1 est celui de A';
end $$;
select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-00000000000b', false);
do $$
declare r jsonb := (select e from jsonb_array_elements(public.get_live_state()->'reports') e where (e->>'id')::int = 1);
begin
  assert not (r->>'me')::boolean, 'le signalement 1 n''est pas celui de B';
  raise notice 'OK : « me » correct';
end $$;
