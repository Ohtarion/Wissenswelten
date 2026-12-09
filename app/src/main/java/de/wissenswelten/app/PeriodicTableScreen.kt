package de.wissenswelten.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ElementInk = Color(0xFF251D38)
private val ElementPurple = Color(0xFF7856D8)
private val ElementBackground = Color(0xFFFFF8EE)

private fun familyColor(family: String): Color = when (family) {
    "Alkalimetall" -> Color(0xFFFFD6A5)
    "Erdalkalimetall" -> Color(0xFFFFE7A8)
    "Übergangsmetall" -> Color(0xFFFFD1D1)
    "Nachübergangsmetall" -> Color(0xFFD8D5FA)
    "Halbmetall" -> Color(0xFFBDE7D8)
    "Nichtmetall" -> Color(0xFFBFE4FF)
    "Halogen" -> Color(0xFFC9D2FF)
    "Edelgas" -> Color(0xFFE6C9FF)
    "Lanthanoid" -> Color(0xFFFFCDE5)
    "Actinoid" -> Color(0xFFFFBFAE)
    else -> Color(0xFFEAE5EF)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodicTableScreen(onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Alle") }
    var selected by remember { mutableStateOf<ChemicalElement?>(allElements.first()) }

    val filters = listOf("Alle", "Metalle", "Halbmetalle", "Nichtmetalle", "Halogene", "Edelgase")
    val matches: List<ChemicalElement> = allElements.filter { element ->
        val q = query.trim().lowercase()
        val textMatch = q.isEmpty() || element.name.lowercase().contains(q) ||
            element.symbol.lowercase().contains(q) || element.number.toString() == q
        val categoryMatch = when (filter) {
            "Metalle" -> element.family in setOf("Alkalimetall", "Erdalkalimetall", "Übergangsmetall", "Nachübergangsmetall", "Lanthanoid", "Actinoid")
            "Halbmetalle" -> element.family == "Halbmetall"
            "Nichtmetalle" -> element.family == "Nichtmetall"
            "Halogene" -> element.family == "Halogen"
            "Edelgase" -> element.family == "Edelgas"
            else -> true
        }
        textMatch && categoryMatch
    }

    Surface(modifier = Modifier.fillMaxSize(), color = ElementBackground) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(ElementInk).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Zurück", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text("CHEMIE-LABOR", color = Color(0xFFFFC857), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Periodensystem", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                }
                Text("⚗️", fontSize = 28.sp)
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Element, Symbol oder Ordnungszahl suchen") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Suche löschen")
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                filters.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option) }
                    )
                }
            }

            if (query.isBlank() && filter == "Alle") {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("WÄHLE EIN ELEMENT AUS", modifier = Modifier.padding(horizontal = 16.dp), color = ElementInk, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text("Gruppen (Spalten) · Perioden (Zeilen)", modifier = Modifier.padding(horizontal = 16.dp), color = Color.Gray, fontSize = 10.sp)
                    GroupHeaderRow()
                    (1..7).forEach { period ->
                        Text("Periode $period", modifier = Modifier.padding(start = 12.dp), color = ElementInk, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        PeriodRow(period = period, selected = selected, onSelect = { selected = it })
                    }
                    SeriesRow(title = "Lanthanoide", elements = allElements.filter { it.number in 58..71 }, selected = selected, onSelect = { selected = it })
                    SeriesRow(title = "Actinoide", elements = allElements.filter { it.number in 90..103 }, selected = selected, onSelect = { selected = it })
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FamilyLegend("Alkalimetalle", familyColor("Alkalimetall"))
                        FamilyLegend("Übergangsmetalle", familyColor("Übergangsmetall"))
                        FamilyLegend("Halbmetalle", familyColor("Halbmetall"))
                        FamilyLegend("Halogene", familyColor("Halogen"))
                        FamilyLegend("Edelgase", familyColor("Edelgas"))
                    }
                    Spacer(Modifier.height(6.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text("${matches.size} TREFFER", color = ElementInk, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    }
                    items(matches, key = { it.number }) { element ->
                        Surface(
                            onClick = { selected = element },
                            color = Color.White,
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, if (selected?.number == element.number) ElementPurple else Color(0xFFECE7F0))
                        ) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                ElementBadge(element, Modifier.size(52.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(element.name, color = ElementInk, fontWeight = FontWeight.Bold)
                                    Text("${element.symbol} · Ordnungszahl ${element.number}", color = Color.Gray, fontSize = 12.sp)
                                }
                                Text(element.family, color = ElementPurple, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (matches.isEmpty()) item {
                        Text("Kein Element gefunden. Prüfe Schreibweise oder Symbol.", color = Color.Gray)
                    }
                }
            }

            selected?.let { ElementDetailCard(it) }
        }
    }
}


@Composable
private fun GroupHeaderRow() {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        (1..18).forEach { group ->
            Box(Modifier.width(43.dp).height(18.dp), contentAlignment = Alignment.Center) {
                Text(group.toString(), color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PeriodRow(period: Int, selected: ChemicalElement?, onSelect: (ChemicalElement) -> Unit) {
    val elements = allElements.filter { it.period == period && !it.isFBlock }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (group in 1..18) {
            val element = elements.firstOrNull { it.group == group }
            if (element == null) {
                Spacer(Modifier.width(43.dp).height(48.dp))
            } else {
                ElementTile(element, selected?.number == element.number, onClick = { onSelect(element) })
            }
        }
    }
}

@Composable
private fun SeriesRow(title: String, elements: List<ChemicalElement>, selected: ChemicalElement?, onSelect: (ChemicalElement) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, modifier = Modifier.padding(start = 12.dp), color = ElementInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            elements.forEach { element -> ElementTile(element, selected?.number == element.number, onClick = { onSelect(element) }) }
        }
    }
}

@Composable
private fun ElementTile(element: ChemicalElement, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(width = 43.dp, height = 48.dp),
        color = familyColor(element.family),
        shape = RoundedCornerShape(8.dp),
        border = if (selected) BorderStroke(2.dp, ElementPurple) else null
    ) {
        Column(Modifier.fillMaxSize().padding(3.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(element.number.toString(), color = ElementInk, fontSize = 8.sp, lineHeight = 9.sp)
            Text(element.symbol, modifier = Modifier.fillMaxWidth(), color = ElementInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(element.name.take(7), modifier = Modifier.fillMaxWidth(), color = ElementInk, fontSize = 6.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun ElementBadge(element: ChemicalElement, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = familyColor(element.family), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(element.number.toString(), color = ElementInk, fontSize = 9.sp)
            Text(element.symbol, color = ElementInk, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ElementDetailCard(element: ChemicalElement) {
    Surface(color = Color.White, shadowElevation = 8.dp, shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ElementBadge(element, Modifier.size(68.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(element.name, color = ElementInk, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${element.symbol} · ${element.family}", color = ElementPurple, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Text("#${element.number}", color = Color.Gray, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = Color(0xFFECE7F0))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DetailValue("Ordnungszahl", element.number.toString(), Modifier.weight(1f))
                DetailValue("Atommasse", "${element.atomicMass} u", Modifier.weight(1f))
                DetailValue("Periode", element.period.toString(), Modifier.weight(1f))
                DetailValue("Gruppe", if (element.isFBlock) "f-Block" else element.group.toString(), Modifier.weight(1f))
            }
            Text(
                "So liest du das Elementfeld: Oben steht die Ordnungszahl, in der Mitte das Elementsymbol und darunter der Name. Die Atommasse ist ein gewichteter Mittelwert der natürlich vorkommenden Isotope; Angaben in eckigen Klammern bezeichnen bei vielen radioaktiven Elementen eine Massenzahl.",
                color = Color(0xFF5F5969), fontSize = 11.sp, lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun DetailValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Color.Gray, fontSize = 9.sp, maxLines = 1)
        Text(value, color = ElementInk, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun FamilyLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(Modifier.size(9.dp), color = color, shape = RoundedCornerShape(3.dp)) {}
        Text(label, color = Color.Gray, fontSize = 9.sp, maxLines = 1)
    }
}
