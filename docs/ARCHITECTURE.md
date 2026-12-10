# Architecture et choix techniques

## Vue d'ensemble

```
 Téléphone Android                                   Supabase (cloud)
┌───────────────────────────────┐                ┌──────────────────────────────┐
│ Compose UI (carte + boutons)  │                │ Auth anonyme (JWT)           │
│        │            ▲         │   HTTPS/gzip   │ PostgREST : fonctions RPC    │
│        ▼            │         │ ─────────────▶ │  submit_reports / votes      │
│ Room : file d'attente, mesures│                │  submit_measurements         │
│        │                      │ ◀───────────── │  get_live_state (≈ 3 Ko)     │
│ WorkManager : sync, mesure    │                │ Postgres + PostGIS           │
│ osmdroid + pack .mbtiles      │                │ pg_cron : expiration         │
└───────────────────────────────┘                │ (MVP) Edge Function + FCM    │
                                                 └──────────────────────────────┘
```

## Choix côté Android, et pourquoi

| Choix | Pourquoi (au regard du cahier des charges) | Alternative écartée |
|---|---|---|
| **Kotlin + Jetpack Compose** | Standard actuel d'Android, plus rapide à développer, facile de trouver des freelances. ≈ 2 Mo après R8. | Vues XML : un peu plus léger mais plus lent à écrire ; Flutter / React Native : +5 à 8 Mo et moins fluide sur 2 Go de RAM |
| **osmdroid** (OpenStreetMap) | Java pur, ≈ 1 Mo, aucune bibliothèque native, lit directement un fichier `.mbtiles` hors ligne | MapLibre : très joli mais ≈ 8 Mo de code natif par architecture, ce qui fait sauter le budget de 15 Mo ; Google Maps : payant, pas de vrai hors ligne |
| **Room** (SQLite) | File d'attente fiable des signalements et mesures, survit aux redémarrages | |
| **WorkManager** | Envoi automatique au retour du réseau, mesure toutes les 30 min, respecte le mode économie de batterie | Services maison : tués par les surcouches constructeurs (Tecno, Infinix, Itel…) |
| **HttpURLConnection + org.json** | Fournis par Android : 0 octet ajouté, gzip automatique | Retrofit/OkHttp/Ktor : +0,5 à 1,5 Mo pour quelques appels |
| **LocationManager** d'Android | Position sans Google Play Services | Fused Location : impose Play Services (+ taille, absent sur certains téléphones) |
| **Pas d'injection de dépendances** | Un petit conteneur dans `App` suffit | Hilt : code généré, démarrage plus lent |
| **Icônes emoji** | Compréhensibles sans savoir lire, 0 octet d'image | Pack d'icônes : à reprendre par le designer si besoin |

### Mesure réseau sans permission sensible

* Android 10+ : `TelephonyManager.getSignalStrength().cellSignalStrengths` donne le type (2G/3G/4G/5G) et le dBm, sans permission.
* Android 8–9 : `getNetworkType()` (autorisé sans permission sur ces versions) + niveau global.
* La SIM lue est celle des données mobiles (téléphones double SIM très courants).
* **Pas de localisation en arrière-plan** : la mesure est rattachée au quartier choisi par l'usager.
  Cela évite la permission `ACCESS_BACKGROUND_LOCATION`, que Google Play contrôle sévèrement
  (formulaire, vidéo de démonstration, refus fréquents), et protège la vie privée.
  Une mesure plus fine (position approximative au moment de la mesure) pourra être ajoutée
  quand l'appli est ouverte.

### Budget data (estimation à vérifier pendant le pilote)

| Usage | Volume |
|---|---|
| Pack de carte (une seule fois) | 5 à 10 Mo, proposé en Wi-Fi ou à la demande |
| État de la ville, appli ouverte (≈ 3 Ko gzip, toutes les 2 min) | ≈ 10 ouvertures × 3 rafraîchissements × 3 Ko × 30 j ≈ 2,7 Mo/mois |
| Mesures réseau (48/jour, envoyées par paquets de 12) | ≈ 0,2 Mo/mois |
| Signalements et votes | < 0,1 Mo/mois |
| Tests de débit (≈ 0,25 Mo chacun) | 4 par mois ≈ 1 Mo |

Le rafraîchissement de l'état sera la variable d'ajustement (intervalle, ou envoi des seules différences).

## Choix côté serveur : Supabase (Postgres + PostGIS)

* **Base géographique** demandée : PostGIS gère « quel quartier ? », « quel axe à moins de 150 m ? ».
* **Pas de serveur à maintenir** au démarrage : auth anonyme, API, tâches planifiées et fonctions sont fournies.
  Coût : gratuit pour le prototype, puis ≈ 25 $/mois (offre Pro), dans le budget de 50 à 200 $/mois.
* **Portable** : c'est du Postgres standard. Si besoin, on migre vers n'importe quel hébergeur Postgres + une petite API.
* **Sécurité** : RLS activée partout, l'appli n'écrit jamais directement dans les tables ; tout passe
  par des fonctions qui valident, limitent et dédoublonnent.

## Fiabilité des signalements (déjà codée dans `backend/supabase/migrations`)

| Règle | Valeur initiale (à ajuster pendant le pilote) |
|---|---|
| Confirmation trafic | 2 usagers différents à moins de 300 m |
| Confirmation courant | 3 usagers différents du même quartier |
| Contributeur de confiance | ≥ 20 signalements confirmés et score ≥ 0,8 : confirmé tout de suite |
| Score de confiance | (confirmés + 1) / (confirmés + rejetés + 2) |
| Expiration | bouchon 30 min, contrôle 45 min, accident 1 h, inondation 3 h, courant 12 h |
| Rejet | ≥ 3 « non » et plus de « non » que de « oui » |
| Anti-abus | 10 signalements max / 10 min / usager ; doublons à 200 m ignorés ; positions hors Grand Conakry ignorées ; signalements de plus de 6 h refusés |

## Données personnelles

* Compte anonyme (identifiant aléatoire) ; numéro de téléphone seulement en V2, chiffré, et facultatif.
* Mesures réseau : aucun identifiant d'usager, rattachées au quartier.
* Positions des signalements : conservées pour le calcul en direct ; à agréger par quartier
  avant tout partage externe (rapports V2). Durée de conservation à valider avec le juriste.
* Pas de sauvegarde cloud Android des données de l'appli (`data_extraction_rules.xml`).
