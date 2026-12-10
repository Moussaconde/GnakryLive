# Conakry en direct (Android)

Trafic, électricité et réseau mobile en temps réel, quartier par quartier, à Conakry.
Ce dépôt contient le **socle technique** de l'appli Android (MVP) et de son serveur.

| Contrainte du cahier des charges | Ce que fait le socle |
|---|---|
| Android 8+ et 2 Go de RAM | `minSdk 26`, aucune bibliothèque native, peu de tuiles en mémoire |
| Moins de 15 Mo installés | Pas de Google Play Services, pas de bibliothèque réseau, R8 activé, budget contrôlé en CI (APK ≤ 8 Mo) |
| Moins de 5 Mo de data par mois | Carte hors ligne (pack téléchargé une fois), réponses JSON compactes et gzip, envois groupés |
| Hors ligne d'abord | Tout signalement va d'abord dans une base locale (Room), puis WorkManager l'envoie au retour du réseau |
| Mesure réseau toutes les 30 min, avec accord | WorkManager périodique, sans permission de localisation en arrière-plan |
| Données personnelles minimales | Compte anonyme, aucun nom ni numéro, mesures réseau stockées sans identifiant |

## Structure

```
app/                    Appli Android (Kotlin + Jetpack Compose)
  src/main/java/com/gnakrylive/app/
    data/local/         Base Room : file d'attente, mesures, favoris
    data/remote/        Client HTTP minimal vers Supabase
    work/               Synchronisation et mesure réseau en arrière-plan
    network/            Lecture opérateur / 2G-3G-4G / signal, test de débit léger
    map/                Carte OpenStreetMap (osmdroid) + mode hors ligne
    ui/                 Écrans Compose (première ouverture, carte + gros boutons)
backend/
  supabase/migrations/  Schéma PostGIS, règles de confirmation, expiration, anti-abus
  tests/                Scénario de test SQL (lancé en CI)
tools/                  Fabrication du pack de carte et du référentiel des quartiers
docs/                   Architecture, API, feuille de route du MVP
.github/workflows/      CI : build APK + contrôle de taille ; tests SQL
```

## Démarrer (développeur Android)

Prérequis : Android Studio récent (compatible AGP 9.5), JDK 17+.

1. Ouvrir le dossier dans Android Studio et laisser Gradle se synchroniser.
2. Renseigner la configuration serveur dans `~/.gradle/gradle.properties` (jamais dans le dépôt) :
   ```properties
   cedApiUrl=https://<projet>.supabase.co
   cedAnonKey=<clé anon publique du projet>
   cedSpeedTestUrl=https://<stockage>/speedtest-256k.bin
   cedMapPackUrl=https://<stockage>/conakry.mbtiles
   cedTileUrl=https://<serveur de tuiles>/
   ```
   Sans ces valeurs l'appli démarre quand même : la carte s'affiche, les signalements
   s'accumulent dans la file locale.
3. Lancer sur un **vrai téléphone d'entrée de gamme** (Android 8, 2 Go) dès que possible :
   c'est la cible, l'émulateur ne dit rien de la fluidité réelle.

Commandes utiles :

```bash
./gradlew assembleDebug          # APK de test
./gradlew assembleRelease        # APK optimisé (R8) : vérifier sa taille
./gradlew testDebugUnitTest lintDebug
CED_SCREENSHOTS=docs/captures ./gradlew testDebugUnitTest --tests '*ScreenshotsTest'   # captures de chaque écran
```

## Démarrer (développeur serveur)

1. Créer un projet sur [supabase.com](https://supabase.com) (région la plus proche : Europe).
2. *Authentication > Sign In / Providers* : activer **Anonymous sign-ins**.
3. Installer la [CLI Supabase](https://supabase.com/docs/guides/local-development/cli/getting-started), puis :
   ```bash
   cd backend
   supabase init            # crée supabase/config.toml (à committer)
   supabase link --project-ref <ref>
   supabase db push         # applique supabase/migrations/
   ```
4. Charger les quartiers et les grands axes (voir `tools/quartiers/README.md`).
5. Déposer un fichier de 256 Ko pour le test de débit et le pack de carte dans Supabase Storage (bucket public).

Tests SQL en local : `backend/tests/run.sh` (Postgres 16 + PostGIS installés).

## CI

* **Android** : tests, lint, APK debug + release, contrôle du budget de taille, APK téléchargeables
  dans l'onglet *Actions*. Variables à créer dans *Settings > Secrets and variables > Actions* :
  `CED_API_URL`, `CED_SPEEDTEST_URL` (variables) et `CED_ANON_KEY` (secret).
* **Backend** : applique les migrations sur un PostGIS jetable et rejoue le scénario de test.

Voir aussi [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/API.md](docs/API.md) et [docs/ROADMAP.md](docs/ROADMAP.md).

Carte : © contributeurs OpenStreetMap (ODbL).
