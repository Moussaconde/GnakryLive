# API (fonctions RPC Supabase)

Toutes les requêtes : `POST {API_URL}/rest/v1/rpc/<fonction>` avec les en-têtes
`apikey: <clé anon>` et `Authorization: Bearer <jeton de la session anonyme>`.
Session anonyme : `POST /auth/v1/signup` avec `{"data":{}}` ; renouvellement : `POST /auth/v1/token?grant_type=refresh_token`.

## submit_reports

```json
{ "items": [ { "client_id": "uuid", "type": "traffic_jam", "lat": 9.61, "lon": -13.64,
               "quartier": "Kipé", "reported_at": 1796915300 } ] }
```
`type` : `traffic_jam | accident | flooded | police | road_clear | power_off | power_on`.
Position obligatoire pour le trafic, facultative pour le courant (le quartier suffit).
Réponse : tableau des `client_id` traités (acceptés ou refusés définitivement) que le téléphone peut retirer de sa file.

## submit_votes

```json
{ "items": [ { "report_id": 42, "agree": false, "voted_at": 1796915300 } ] }
```
Réponse : nombre de votes enregistrés.

## submit_measurements

```json
{ "items": [ { "operator": "Orange GN", "mcc_mnc": "61101", "tech": "4G", "dbm": -95, "level": 3,
               "quartier": "Madina", "down_kbps": null, "latency_ms": null, "measured_at": 1796915300 } ] }
```

## get_live_state

Réponse (exemple) :

```json
{
  "t": 1796915300,
  "axes":   { "route-le-prince": "red" },
  "power":  { "Madina": { "s": "on", "since": 1796915300 } },
  "reports": [ { "id": 3, "type": "traffic_jam", "lat": 9.6105, "lon": -13.6395, "ok": true, "me": false } ],
  "network": { "Madina": { "Orange GN": { "lvl": 3.1, "n": 140, "kbps": 2300 } } }
}
```

`ok` : signalement confirmé ; `me` : signalement de l'appelant (on ne lui propose pas de le confirmer).

## `get_power_status(keys text[])`

Appelée en arrière-plan (≈ 1 fois par heure, seulement avec réseau) pour l'alerte « 💡 Le courant est revenu ».
`keys` : ids des quartiers favoris (10 au plus). Réponse : uniquement les quartiers demandés ayant un état de moins de 24 h.

```json
{ "madina": { "s": "on", "since": 1796915300 } }
```
