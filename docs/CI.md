# Intégration et livraison continues (CI/CD)

Tout se passe dans l'onglet **Actions** de GitHub.

## À chaque pull request et à chaque fusion dans `main` (workflow « Android »)

| Étape | Ce qui est vérifié |
|---|---|
| Tests unitaires | logique pure (calculs, formats d'échange avec le serveur) |
| Tests d'intégration | base locale Room, file d'attente hors ligne, tâches WorkManager (Robolectric, sur la JVM) |
| Tests d'écran | écrans Compose cliqués comme par un usager (Robolectric) |
| Couverture | pourcentage de lignes exécutées par les tests, affiché dans le résumé |
| Lint | erreurs Android courantes (permissions, compatibilité Android 8…) ; bloque en cas d'erreur |
| APK + taille | APK debug et release (R8) ; bloque si l'APK release dépasse 8 Mo |
| Android 8 réel | tests instrumentés dans un émulateur Android 8 (API 26) avec 2 Go de RAM |
| Serveur (workflow « Backend ») | migrations SQL + scénario de test sur Postgres/PostGIS |

L'APK de chaque exécution est téléchargeable en bas de la page de l'exécution (artefact `apk`).
Sans clé de signature configurée, l'APK release est signé avec une clé de test : installable, mais pas publiable.

## Publier une version (workflow « Release »)

1. Onglet **Actions** > **Release** > **Run workflow**, saisir le numéro (ex. `0.2.0`) ;
   ou bien créer un tag `v0.2.0`.
2. Le workflow relance les tests et le lint, signe l'APK avec la clé officielle,
   vérifie la signature et la taille, puis crée une **Release** GitHub avec l'APK et son empreinte SHA-256.

### Clé de signature (à faire une seule fois)

⚠️ Cette clé ne doit jamais être perdue : sans elle, impossible de publier une mise à jour sur Google Play.
Garder une copie hors ligne en lieu sûr.

```bash
keytool -genkeypair -v -keystore release.jks -alias conakry -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks > release.jks.b64
```

Puis dans **Settings > Secrets and variables > Actions > Secrets** :

| Secret | Valeur |
|---|---|
| `CED_KEYSTORE_BASE64` | contenu de `release.jks.b64` |
| `CED_KEYSTORE_PASSWORD` | mot de passe du fichier |
| `CED_KEY_ALIAS` | `conakry` |
| `CED_KEY_PASSWORD` | mot de passe de la clé |

## Lancer les tests en local

```bash
./gradlew testDebugUnitTest createDebugUnitTestCoverageReport lintDebug assembleRelease
./gradlew connectedDebugAndroidTest   # avec un téléphone ou un émulateur branché
```
