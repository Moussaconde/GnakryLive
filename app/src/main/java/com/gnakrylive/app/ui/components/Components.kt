package com.gnakrylive.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Ink
import com.gnakrylive.app.ui.theme.InkSoft
import com.gnakrylive.app.ui.theme.Line
import com.gnakrylive.app.ui.theme.Navy

/** Pictogramme (décoratif : le texte à côté dit la même chose). */
@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Icon(glyph.vector, contentDescription = null, tint = tint, modifier = modifier.size(size))
}

/** Pastille ronde colorée avec un pictogramme blanc : se reconnaît sans lire. */
@Composable
fun CircleGlyph(glyph: Glyph, color: Color, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        GlyphIcon(glyph, Color.White, size * 0.56f)
    }
}

/** Bouton principal : pleine largeur, 60 dp de haut, bleu nuit (ou [color]). */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Navy,
    glyph: Glyph? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) {
        glyph?.let { GlyphIcon(it, Color.White, 22.dp, Modifier.padding(end = 10.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Carte blanche à bord fin, coins arrondis. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
        content = content,
    )
}

/**
 * Grande ligne touchable (≥ 72 dp) : pastille, titre, sous-titre, et un élément à droite.
 * Utilisée pour les signalements, les lieux, les alertes et les réglages.
 */
@Composable
fun BigRow(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    titleColor: Color = Ink,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Panel(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
                .heightIn(min = 72.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = InkSoft) }
            }
            trailing?.invoke(this)
        }
    }
}

/** Barre de titre blanche : retour éventuel, titre centré, action à droite. */
@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    backLabel: String? = null,
    action: (@Composable () -> Unit)? = null,
    backTag: String = "back",
) {
    Surface(color = Color.White, shadowElevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(52.dp).testTag(backTag)) {
                        Icon(Glyph.BACK.vector, contentDescription = backLabel, tint = Ink)
                    }
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.widthIn(min = 56.dp), contentAlignment = Alignment.Center) { action?.invoke() }
        }
    }
}

/** Points de progression (« ● ○ ○ ○ ») de la première ouverture. */
@Composable
fun StepDots(current: Int, count: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (i == current) com.gnakrylive.app.ui.theme.PowerGreen else Line)
            )
        }
    }
}

/** Petit repère de légende : pastille de couleur + mot. */
@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(color).border(1.dp, Color.White, RoundedCornerShape(4.dp)))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Titre de section en petites capitales grises. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
