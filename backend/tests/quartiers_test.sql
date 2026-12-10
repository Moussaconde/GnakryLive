-- Le référentiel des quartiers est chargé, rejouable, et retire les quartiers supprimés du CSV.
\set ON_ERROR_STOP on
insert into public.quartiers (id, nom, commune) values ('test-ancien', 'Ancien', 'Test');
\ir ../supabase/referentiel/quartiers.sql
do $$
declare n int;
begin
  select count(*) into n from public.quartiers;
  if n < 40 then raise exception 'référentiel incomplet : % quartiers', n; end if;
  if not exists (select 1 from public.quartiers where id = 'matam-madina' and nom = 'Madina' and commune = 'Matam') then
    raise exception 'Madina absent du référentiel';
  end if;
  if exists (select 1 from public.quartiers where id = 'test-ancien') then
    raise exception 'quartier retiré du référentiel encore présent';
  end if;
end $$;
