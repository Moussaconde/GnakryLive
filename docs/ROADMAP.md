# Feuille de route du MVP (≈ 3 mois)

Le socle est en place (✅). Les tâches suivantes sont découpées pour 1 dev Android + 1 dev serveur.

## Socle (fait)
- ✅ Projet Android : Compose, Room, WorkManager, osmdroid, R8, budget de taille en CI
- ✅ File d'attente hors ligne + synchronisation automatique par lots
- ✅ Mesure réseau périodique avec accord (sans permission sensible) + test de débit léger
- ✅ Écran de première ouverture (version courte) et écran carte avec gros boutons
- ✅ Schéma PostGIS, confirmation, expiration, score de confiance, anti-abus, état de la ville en 1 requête
- ✅ CI GitHub Actions (APK + tests SQL)

## Sprint 1 (semaines 1–3) : la carte
- [ ] Référentiel des quartiers et des grands axes (tools/quartiers), chargé en base et embarqué dans l'APK
- [ ] Fabrication du pack `conakry.mbtiles` (tools/map-pack) + téléchargement dans l'appli (reprise après coupure)
- [ ] Coloration des axes (vert/orange/rouge) et des quartiers (courant oui/non) à partir de `get_live_state`
- [ ] Choix du quartier dans une liste à la première ouverture
- [ ] Hébergement : projet Supabase, stockage + CDN pour le pack et le fichier de test de débit

## Sprint 2 (semaines 4–6) : signaler et confirmer
- [ ] Bulle sur un signalement : « Toujours bouché ? oui / non » (votes)
- [ ] Retour visuel et sonore au signalement, points gagnés
- [ ] Favoris : maison, travail, boutique (écran + stockage local + envoi des quartiers suivis au serveur)
- [ ] Mode « moto » : écran à 2–3 boutons géants, utilisable d'une main

## Sprint 3 (semaines 7–9) : alertes
- [ ] Notifications « Le courant est revenu à Madina » : Edge Function déclenchée au changement de `power_status`
      + Firebase Cloud Messaging (≈ +1 Mo ; à valider contre le budget) — objectif < 15 min
- [ ] Couche réseau : note de chaque opérateur dans le quartier sur 7 jours
- [ ] Paramètres : arrêter la mesure automatique, effacer mes données

## Sprint 4 (semaines 10–12) : qualité et pilote
- [ ] Tests sur 3 téléphones d'entrée de gamme (Android 8, 2 Go) : démarrage < 2 s, mémoire, batterie sur 24 h
- [ ] Mesure réelle de la data consommée sur 1 semaine
- [ ] Baseline Profile (démarrage plus rapide), signature de release, publication en test fermé sur Google Play
- [ ] Fiche Play Store : déclaration claire de la mesure réseau et des données collectées
- [ ] Tableau de suivi des indicateurs du pilote (utilisateurs actifs, signalements/jour, % confirmés, délai d'alerte)

## Points ouverts
- Nom définitif de l'appli et identifiant Android (`com.gnakrylive.app` : non modifiable après publication)
- Source et qualité des limites de quartiers dans OSM (vérification terrain)
- Avis juridique sur la loi de protection des données avant le lancement
