package com.bbb.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Full-screen chooser for a "Check before adding" item: readable rows with photo, brand and
 * calories, brand products and generic foods in separate sections, plus a search box to find
 * a different product.
 */
@Composable
fun MatchPicker(
    said: String,
    candidates: List<FoodCandidate>,
    selected: Int,
    search: suspend (String) -> List<FoodCandidate>,
    onPick: (Int) -> Unit,
    onPickNew: (FoodCandidate) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val found by produceState(emptyList<FoodCandidate>(), query) {
        value = emptyList()
        if (query.trim().length >= 2) { delay(150); value = search(query) }
    }
    val isBrand = { c: FoodCandidate -> c.source.endsWith("Branded") || c.source.startsWith("Open Food Facts") }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Lofi.Night).systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CHOOSE A MATCH", style = MaterialTheme.typography.titleLarge, color = Lofi.Peach)
                    Text("for “$said”", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = onClose) { Text("CLOSE", style = MaterialTheme.typography.titleSmall) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Search for a different product…") },
                leadingIcon = { Sprite(Sprites.SEARCH, Modifier.size(20.dp), tint = Lofi.Muted) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
            )
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (query.trim().length >= 2) {
                    item { Section(if (found.isEmpty()) "NO MATCHES YET" else "SEARCH RESULTS") }
                    items(found, key = { "f_" + Picks.keyOf(it) }) { c -> Choice(c, current = false, onClick = { onPickNew(c); onClose() }) }
                } else {
                    val mainBrand = candidates.firstOrNull { isBrand(it) }?.brand
                    val brands = candidates.withIndex().filter { isBrand(it.value) }
                    val same = brands.filter { SearchRank.sameBrand(it.value.brand, mainBrand) }
                    val other = brands.filter { it !in same }
                    val generic = candidates.withIndex().filter { !isBrand(it.value) }
                    if (same.isNotEmpty()) {
                        item { Section("${mainBrand.orEmpty().uppercase()} PRODUCTS") }
                        items(same, key = { "b_${it.index}" }) { (i, c) -> Choice(c, current = i == selected, onClick = { onPick(i); onClose() }) }
                    }
                    if (other.isNotEmpty()) {
                        item { Section("OTHER BRANDS") }
                        items(other, key = { "o_${it.index}" }) { (i, c) -> Choice(c, current = i == selected, onClick = { onPick(i); onClose() }) }
                    }
                    if (generic.isNotEmpty()) {
                        item { Section("GENERIC FOODS (USDA)") }
                        items(generic, key = { "g_${it.index}" }) { (i, c) -> Choice(c, current = i == selected, onClick = { onPick(i); onClose() }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text("▸ $title", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Choice(c: FoodCandidate, current: Boolean, onClick: () -> Unit) {
    val serving = c.portions.firstOrNull { it.label.lowercase().startsWith("1 serving") }
    Row(
        Modifier
            .fillMaxWidth()
            .pixelBox(fill = if (current) Lofi.PanelHi else Lofi.Panel, border = if (current) Lofi.Peach else Lofi.Border, pixel = 2.dp)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, top = 8.dp, end = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FoodThumb(c.name, c.imageUrl, c.gtin, size = 64.dp, per100 = c.per100)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!c.brand.isNullOrBlank()) {
                Text(c.brand, style = MaterialTheme.typography.bodyMedium, color = Lofi.Lavender, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val line = if (serving != null) {
                "${c.per100.forGrams(serving.grams).kcal.roundToInt()} kcal per ${serving.label.removePrefix("1 serving").trim().removeSurrounding("(", ")").ifBlank { "serving" }}"
            } else "${c.per100.kcal.roundToInt()} kcal per 100 g"
            Text(line, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (current) Text("✓", style = MaterialTheme.typography.titleLarge, color = Lofi.Peach)
    }
}
