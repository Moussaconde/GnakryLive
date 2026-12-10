# Serveur (Supabase)

* `supabase/migrations/` : schéma et règles métier, appliqués avec `supabase db push`.
* `tests/run.sh` : applique les migrations sur un Postgres + PostGIS jetable et rejoue un scénario
  (bouchon confirmé par 2 motards → axe rouge ; 3 voisins → courant revenu ; doublons et positions absurdes ignorés).

Après `supabase init`, vérifier dans `supabase/config.toml` : `[auth] enable_anonymous_sign_ins = true`.

Les règles (seuils, durées) sont dans `public.report_ttl`, `public.confirmations_needed` et `public.evaluate_report`.
Voir `docs/ARCHITECTURE.md` pour le détail.
