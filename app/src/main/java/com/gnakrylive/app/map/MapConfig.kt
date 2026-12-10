package com.gnakrylive.app.map

import android.content.Context
import com.gnakrylive.app.BuildConfig
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import java.io.File

/**
 * Carte OpenStreetMap via osmdroid (Java pur, pas de bibliothèque native) :
 * ≈ 1 Mo dans l'APK contre 8+ Mo pour un moteur vectoriel OpenGL.
 *
 * Hors ligne : un « pack Conakry » (fichier .mbtiles de tuiles déjà rendues)
 * est téléchargé une seule fois dans [packFile]. S'il est présent, la carte
 * ne consomme plus aucune data.
 */
object MapConfig {

    val CONAKRY_CENTER = GeoPoint(9.5900, -13.6200)
    /** Presqu'île de Kaloum jusqu'à Coyah/Dubréka : limite de défilement de la carte. */
    val CONAKRY_BOUNDS = BoundingBox(9.85, -13.40, 9.40, -13.85)
    const val MIN_ZOOM = 11.0
    const val MAX_ZOOM = 18.0
    /** Zoom maximal présent dans le pack ; au-delà osmdroid agrandit les tuiles. */
    const val PACK_MAX_ZOOM = 16

    fun init(context: Context) {
        val conf = Configuration.getInstance()
        conf.userAgentValue = BuildConfig.APPLICATION_ID
        conf.osmdroidBasePath = File(context.filesDir, "osmdroid")
        conf.osmdroidTileCache = File(context.cacheDir, "osmdroid-tiles")
        // Cache disque limité : on reste raisonnable sur les téléphones à 16 Go.
        conf.tileFileSystemCacheMaxBytes = 40L * 1024 * 1024
        conf.tileFileSystemCacheTrimBytes = 30L * 1024 * 1024
        // Peu de tuiles en mémoire : important sur 2 Go de RAM.
        conf.cacheMapTileCount = 9
    }

    fun packFile(context: Context) = File(context.filesDir, "maps/conakry.mbtiles")

    /**
     * Source en ligne, utilisée seulement tant que le pack n'est pas téléchargé.
     * ⚠️ En production, pointer cedTileUrl vers notre propre serveur ou un fournisseur
     * payant : la politique d'usage de tile.openstreetmap.org interdit l'usage intensif par une appli.
     */
    val onlineSource: OnlineTileSourceBase = XYTileSource(
        "conakry-online", 0, 19, 256, ".png", arrayOf(BuildConfig.TILE_URL),
        "© OpenStreetMap contributors",
    )
}
