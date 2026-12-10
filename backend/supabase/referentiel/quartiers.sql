-- Généré par tools/quartiers/build_referentiel.py : ne pas modifier à la main.
-- Synchronisation idempotente, rejouée à chaque déploiement (ce n'est pas une migration).
-- Référentiel provisoire (sans limites) ; les polygones OSM viendront compléter geom.
begin;
create temporary table ref_quartiers (id text primary key, nom text not null, commune text not null) on commit drop;
insert into ref_quartiers (id, nom, commune) values
  ('kaloum-almamya', 'Almamya', 'Kaloum'),
  ('kaloum-boulbinet', 'Boulbinet', 'Kaloum'),
  ('kaloum-coronthie', 'Coronthie', 'Kaloum'),
  ('kaloum-koulewondy', 'Kouléwondy', 'Kaloum'),
  ('kaloum-manquepas', 'Manquepas', 'Kaloum'),
  ('kaloum-sandervalia', 'Sandervalia', 'Kaloum'),
  ('kaloum-tombo', 'Tombo', 'Kaloum'),
  ('kaloum-temenetaye', 'Téménétaye', 'Kaloum'),
  ('kaloum-sans-fil', 'Sans-Fil', 'Kaloum'),
  ('dixinn-dixinn', 'Dixinn', 'Dixinn'),
  ('dixinn-belle-vue', 'Belle-Vue', 'Dixinn'),
  ('dixinn-camayenne', 'Camayenne', 'Dixinn'),
  ('dixinn-landreah', 'Landréah', 'Dixinn'),
  ('dixinn-hafia', 'Hafia', 'Dixinn'),
  ('dixinn-kenien', 'Kénien', 'Dixinn'),
  ('dixinn-miniere', 'Minière', 'Dixinn'),
  ('matam-matam', 'Matam', 'Matam'),
  ('matam-madina', 'Madina', 'Matam'),
  ('matam-bonfi', 'Bonfi', 'Matam'),
  ('matam-hermakonon', 'Hermakonon', 'Matam'),
  ('matam-coleah', 'Coléah', 'Matam'),
  ('matam-boussoura', 'Boussoura', 'Matam'),
  ('matam-carriere', 'Carrière', 'Matam'),
  ('matam-touguiwondy', 'Touguiwondy', 'Matam'),
  ('ratoma-kipe', 'Kipé', 'Ratoma'),
  ('ratoma-taouyah', 'Taouyah', 'Ratoma'),
  ('ratoma-ratoma-centre', 'Ratoma Centre', 'Ratoma'),
  ('ratoma-hamdallaye', 'Hamdallaye', 'Ratoma'),
  ('ratoma-bambeto', 'Bambeto', 'Ratoma'),
  ('ratoma-cosa', 'Cosa', 'Ratoma'),
  ('ratoma-koloma', 'Koloma', 'Ratoma'),
  ('ratoma-nongo', 'Nongo', 'Ratoma'),
  ('ratoma-lambanyi', 'Lambanyi', 'Ratoma'),
  ('ratoma-kaporo', 'Kaporo', 'Ratoma'),
  ('ratoma-sonfonia', 'Sonfonia', 'Ratoma'),
  ('ratoma-kobaya', 'Kobaya', 'Ratoma'),
  ('ratoma-wanindara', 'Wanindara', 'Ratoma'),
  ('ratoma-dar-es-salam', 'Dar-es-Salam', 'Ratoma'),
  ('ratoma-simbaya', 'Simbaya', 'Ratoma'),
  ('ratoma-kakimbo', 'Kakimbo', 'Ratoma'),
  ('matoto-matoto', 'Matoto', 'Matoto'),
  ('matoto-gbessia', 'Gbessia', 'Matoto'),
  ('matoto-tombolia', 'Tombolia', 'Matoto'),
  ('matoto-enta', 'Enta', 'Matoto'),
  ('matoto-yimbaya', 'Yimbaya', 'Matoto'),
  ('matoto-dabompa', 'Dabompa', 'Matoto'),
  ('matoto-sangoyah', 'Sangoyah', 'Matoto'),
  ('matoto-kissosso', 'Kissosso', 'Matoto'),
  ('matoto-lansanaya', 'Lansanaya', 'Matoto');
insert into public.quartiers (id, nom, commune) select id, nom, commune from ref_quartiers
on conflict (id) do update set nom = excluded.nom, commune = excluded.commune;
-- Retire les quartiers sortis du référentiel s'ils ne sont référencés par aucun signalement.
delete from public.quartiers q where not exists (select 1 from ref_quartiers r where r.id = q.id)
  and not exists (select 1 from public.reports p where p.quartier_id = q.id);
commit;
