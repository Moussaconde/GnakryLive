# Référentiel des quartiers

1. Lancer `quartiers.overpassql` dans Overpass Turbo et exporter en GeoJSON.
2. Nettoyer dans QGIS : un polygone par quartier, attributs `id` (ex. `ratoma-kipe`), `nom`, `commune`.
   Les quartiers présents seulement en points doivent être dessinés (avec l'animateur terrain).
3. Simplifier pour l'appli (≈ 15 m de tolérance) :
   `ogr2ogr -simplify 0.00015 -lco COORDINATE_PRECISION=5 app/src/main/assets/quartiers.geojson quartiers_propres.geojson`
   Objectif : < 300 Ko embarqués dans l'APK.
4. Charger la version complète dans Supabase :
   `ogr2ogr -f PostgreSQL "PG:$SUPABASE_DB_URL" quartiers_propres.geojson -nln quartiers_import`
   puis `insert into public.quartiers select id, nom, commune, ST_Multi(geom) from quartiers_import;`

Même démarche pour `public.axes` (grands axes : Route Le Prince, Autoroute Fidel Castro, Route de Donka, Corniches…) à partir des `highway=trunk|primary` d'OSM.

Données © contributeurs OpenStreetMap, licence ODbL : la mention doit apparaître dans l'appli.
