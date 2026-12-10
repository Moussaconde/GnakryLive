# Pack de carte hors ligne « Conakry »

L'appli lit un fichier `conakry.mbtiles` (tuiles raster déjà rendues) téléchargé **une seule fois**
dans `files/maps/`. Ensuite, la carte ne consomme plus aucune data.

⚠️ On ne peut **pas** aspirer les tuiles de `tile.openstreetmap.org` (interdit par sa politique d'usage).
Il faut les générer nous-mêmes à partir des données OSM.

## Fabrication (une fois par trimestre, sur un PC)

1. Extrait OSM de la Guinée : https://download.geofabrik.de/africa/guinea.html (`guinea-latest.osm.pbf`).
2. Tuiles vectorielles avec [Planetiler](https://github.com/onthegomap/planetiler) :
   `java -jar planetiler.jar --osm-path=guinea-latest.osm.pbf --output=guinea.mbtiles`
3. Rendu raster avec [tileserver-gl](https://github.com/maptiler/tileserver-gl) et un style clair et lisible
   (gros libellés de quartiers, axes bien visibles), puis export de l'emprise
   `-13.85,9.40,-13.40,9.85` des zooms **11 à 16** en `conakry.mbtiles` (format PNG 8 bits ou WebP).
4. Mesurer le fichier. Cible : **≤ 10 Mo**. Si c'est trop, livrer d'abord z11–15
   (vue quartier), puis z16 en option.
5. Héberger le fichier sur un stockage avec CDN (Supabase Storage ou Cloudflare R2) et renseigner
   `cedMapPackUrl`.

Le téléchargement dans l'appli (WorkManager, reprise après coupure, proposé en Wi-Fi) est une tâche du MVP :
voir `docs/ROADMAP.md`.
