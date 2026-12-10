#!/usr/bin/env python3
"""Génère, à partir de quartiers_provisoires.csv :
  - app/src/main/assets/quartiers.json (embarqué dans l'appli, quelques Ko)
  - backend/supabase/migrations/20261210000200_quartiers_seed.sql (référentiel serveur)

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
SQL = ROOT / "backend/supabase/migrations/20261210000200_quartiers_seed.sql"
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
        "-- Référentiel provisoire (sans limites) ; les polygones OSM viendront compléter geom.\n"
        "insert into public.quartiers (id, nom, commune) values\n"
        f"{values}\n"
        "on conflict (id) do update set nom = excluded.nom, commune = excluded.commune;\n",
        encoding="utf-8",
    )
    print(f"{len(rows)} quartiers -> {ASSET.relative_to(ROOT)}, {SQL.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
