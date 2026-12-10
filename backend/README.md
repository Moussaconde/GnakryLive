# Serveur (Supabase)

## Mise en service (sans ligne de commande)

1. Créer un projet sur supabase.com (région : Europe de l'Ouest).
2. Authentication > Sign In / Providers : activer « Allow anonymous sign-ins ».
3. Dans GitHub, Settings > Secrets and variables > Actions :
   * secrets : `SUPABASE_ACCESS_TOKEN` (supabase.com > Account > Access Tokens),
     `SUPABASE_DB_PASSWORD` (mot de passe choisi à la création), `CED_ANON_KEY` (clé publique du projet),
     et pour les alertes push `FCM_SERVICE_ACCOUNT` (fichier JSON de la clé privée Firebase, collé tel quel) ;
   * variables : `SUPABASE_PROJECT_REF` (identifiant du projet, dans son adresse), `CED_API_URL`
     (`https://<identifiant>.supabase.co`), et `CED_FIREBASE_*` (voir plus bas).
4. Actions > « Déployer le serveur » > Run workflow. Rejouable à tout moment.

Le bouton applique les migrations, synchronise les quartiers, déploie la fonction `notify-power`
et, si `FCM_SERVICE_ACCOUNT` est présent, pose ses secrets (dont le secret partagé avec la tâche planifiée).


* `supabase/migrations/` : schéma et règles métier, appliqués avec `supabase db push`.
* `supabase/referentiel/quartiers.sql` : liste des quartiers, générée par `tools/quartiers/build_referentiel.py`.
  Ce n'est pas une migration : la rejouer après chaque `db push` (`psql "$SUPABASE_DB_URL" -f supabase/referentiel/quartiers.sql`).
* `tests/run.sh` : applique les migrations sur un Postgres + PostGIS jetable et rejoue un scénario
  (bouchon confirmé par 2 motards → axe rouge ; 3 voisins → courant revenu ; doublons et positions absurdes ignorés).

Après `supabase init`, vérifier dans `supabase/config.toml` : `[auth] enable_anonymous_sign_ins = true`.

Les règles (seuils, durées) sont dans `public.report_ttl`, `public.confirmations_needed` et `public.evaluate_report`.
Voir `docs/ARCHITECTURE.md` pour le détail.

## Alerte « 💡 Le courant est revenu » (notifications push)

Quand le courant d'un quartier passe de coupé à revenu, une ligne entre dans `power_push_queue`.
Chaque minute, s'il y a quelque chose à envoyer, `pg_cron` appelle la fonction Edge `notify-power`
qui publie sur le sujet Firebase `power_<quartier>` ; les téléphones dont un favori est dans ce
quartier y sont abonnés. Aucun identifiant de téléphone n'est stocké chez nous.

Mise en place (une fois) :
1. Firebase : créer un projet, y ajouter l'appli Android `com.gnakrylive.app`, puis
   *Paramètres du projet > Comptes de service > Générer une nouvelle clé privée* (fichier JSON, secret).
2. `supabase functions deploy notify-power --no-verify-jwt`
3. `supabase secrets set NOTIFY_POWER_SECRET=<long secret aléatoire> FCM_SERVICE_ACCOUNT="$(cat cle.json)"`
4. Dans l'éditeur SQL : `select vault.create_secret('https://<projet>.supabase.co/functions/v1/notify-power', 'notify_power_url');`
   et `select vault.create_secret('<le même secret qu''à l''étape 3>', 'notify_power_secret');`
5. Dans GitHub, variables `CED_FIREBASE_APP_ID`, `CED_FIREBASE_API_KEY`, `CED_FIREBASE_PROJECT_ID`,
   `CED_FIREBASE_SENDER_ID` (valeurs publiques du fichier `google-services.json`).

Tests : `backend/tests/power_push_test.sql` (file) et `deno test` dans `supabase/functions` (messages, jeton Google).
