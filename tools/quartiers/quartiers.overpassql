// Extraction des limites de quartiers de Conakry depuis OpenStreetMap.
// À lancer sur https://overpass-turbo.eu puis Exporter > GeoJSON.
// ⚠️ Couverture et niveaux admin à vérifier sur place : certains quartiers
// n'existent dans OSM qu'en points (place=neighbourhood) et devront être dessinés.
[out:json][timeout:120];
area["name"="Conakry"]["boundary"="administrative"]->.cky;
(
  relation["boundary"="administrative"]["admin_level"~"^(8|9|10)$"](area.cky);
  node["place"~"^(suburb|quarter|neighbourhood)$"](area.cky);
);
out geom;
