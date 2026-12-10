#!/usr/bin/env python3
"""Génère, à partir de quartiers_provisoires.csv :
  - app/src/main/assets/quartiers.json (embarqué dans l'appli, quelques Ko)
  - backend/supabase/referentiel/quartiers.sql (référentiel serveur)

Le fichier SQL n'est PAS une migration : il est rejoué tel quel à chaque déploiement
(psql -f), ce qui ajoute, renomme et retire les quartiers pour coller exactement au CSV.

Une seule source de vérité : modifier le CSV puis relancer ce script.
Les tests (app et serveur) vérifient que les deux sorties restent alignées.
"""
import csv
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "tools/quartiers/quartiers_provisoires.csv"
ASSET = ROOT / "app/src/main/assets/quartiers.json"
SQL = ROOT / "backend/supabase/referentiel/quartiers.sql"
ID = re.compile(r"^[a-z]+(-[a-z0-9]+)+$")


def main():
    rows = list(csv.DictReader(SRC.open(encoding="utf-8")))
    seen = set()
    for r in rows:
        assert ID.match(r["id"]), f"id invalide : {r['id']}"
        assert r["id"] not in seen, f"id en double : {r['id']}"
        seen.add(r["id"])
    data = [
        {"id": r["id"], "nom": r["nom"], "commune": r["commune"], "lat": float(r["lat"]), "lon": float(r["lon"])}
        for r in rows
    ]
    ASSET.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")

    def q(s):
        return "'" + s.replace("'", "''") + "'"

    values = ",\n".join(f"  ({q(r['id'])}, {q(r['nom'])}, {q(r['commune'])})" for r in rows)
    SQL.write_text(
        "-- Généré par tools/quartiers/build_referentiel.py : ne pas modifier à la main.\n"
        "-- Synchronisation idempotente, rejouée à chaque déploiement (ce n'est pas une migration).\n"
        "-- Référentiel provisoire (sans limites) ; les polygones OSM viendront compléter geom.\n"
        "begin;\n"
        "create temporary table ref_quartiers (id text primary key, nom text not null, commune text not null) on commit drop;\n"
        "insert into ref_quartiers (id, nom, commune) values\n"
        f"{values};\n"
        "insert into public.quartiers (id, nom, commune) select id, nom, commune from ref_quartiers\n"
        "on conflict (id) do update set nom = excluded.nom, commune = excluded.commune;\n"
        "-- Retire les quartiers sortis du référentiel s'ils ne sont référencés par aucun signalement.\n"
        "delete from public.quartiers q where not exists (select 1 from ref_quartiers r where r.id = q.id)\n"
        "  and not exists (select 1 from public.reports p where p.quartier_id = q.id);\n"
        "commit;\n",
        encoding="utf-8",
    )
    print(f"{len(rows)} quartiers -> {ASSET.relative_to(ROOT)}, {SQL.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
