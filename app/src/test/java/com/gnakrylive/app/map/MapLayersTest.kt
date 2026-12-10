package com.gnakrylive.app.map

import com.gnakrylive.app.domain.Layer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapLayersTest {
    private val all = MapLayers()

    @Test
    fun allLayersVisibleByDefaultWithTrafficInFront() {
        assertEquals(Layer.entries.toSet(), all.visible)
        assertEquals(Layer.TRAFFIC, all.focus)
    }

    @Test
    fun tappingAVisibleLayerBringsItToFront() {
        val l = all.select(Layer.POWER)
        assertEquals(Layer.POWER, l.focus)
        assertEquals(Layer.entries.toSet(), l.visible)
    }

    @Test
    fun tappingTheFrontLayerHidesItAndFocusMovesOn() {
        val l = all.select(Layer.TRAFFIC)
        assertEquals(setOf(Layer.POWER, Layer.NETWORK), l.visible)
        assertEquals(Layer.POWER, l.focus)
    }

    @Test
    fun tappingAHiddenLayerShowsItInFront() {
        val l = all.select(Layer.TRAFFIC).select(Layer.TRAFFIC)
        assertEquals(Layer.entries.toSet(), l.visible)
        assertEquals(Layer.TRAFFIC, l.focus)
    }

    @Test
    fun hidingEverythingLeavesNoFocus() {
        val l = MapLayers(setOf(Layer.NETWORK), Layer.NETWORK).select(Layer.NETWORK)
        assertEquals(emptySet<Layer>(), l.visible)
        assertNull(l.focus)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val l = MapLayers(setOf(Layer.POWER, Layer.NETWORK), Layer.NETWORK)
        assertEquals(l, MapLayers.decode(l.encode()))
        val none = MapLayers(emptySet(), null)
        assertEquals(none, MapLayers.decode(none.encode()))
    }

    @Test
    fun decodeToleratesGarbage() {
        assertEquals(MapLayers(), MapLayers.decode(null))
        assertEquals(MapLayers(setOf(Layer.POWER), Layer.POWER), MapLayers.decode("POWER,UNKNOWN|TRAFFIC"))
    }
}
