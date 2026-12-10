-- Le référentiel des quartiers est chargé et rejouable sans erreur.
\set ON_ERROR_STOP on
\ir ../supabase/migrations/20261210000200_quartiers_seed.sql
do $$
declare n int;
begin
  select count(*) into n from public.quartiers;
  if n < 40 then raise exception 'référentiel incomplet : % quartiers', n; end if;
  if not exists (select 1 from public.quartiers where id = 'matam-madina' and nom = 'Madina' and commune = 'Matam') then
    raise exception 'Madina absent du référentiel';
  end if;
end $$;
