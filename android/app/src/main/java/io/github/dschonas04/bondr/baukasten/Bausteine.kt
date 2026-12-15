// Aus Dschonas04/baukasten android/oberflaeche/Bausteine.kt, Stand 8d55d62.
// Nicht hier ändern: im Baukasten ändern und mit werkzeug/android-uebernehmen.sh neu übernehmen.
package io.github.dschonas04.bondr.baukasten

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Eine Zeile: Titel, Unterzeile, rechts ein Schalter oder Text. Mit klick antippbar. */
@Composable
fun Zeile(titel: String, unter: String? = null, klick: (() -> Unit)? = null, farbe: Color = Color.Unspecified, rechts: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (klick != null) Modifier.clickable(onClick = klick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.bodyLarge, color = farbe)
            if (unter != null) Text(unter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        rechts()
    }
}

/** Kleine Abschnittsüberschrift in Großbuchstaben statt eines Kastens, rechts Platz für einen Knopf. */
@Composable
fun Abschnitt(titel: String, rechts: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titel.uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.6.sp)
        rechts()
    }
}

/** Feine Trennlinie zwischen zwei Zeilen, links eingerückt wie der Text. */
@Composable
fun Linie() = HorizontalDivider(Modifier.padding(start = 20.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
