package manutenzioni.app.ui.features.operativita

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import manutenzioni.domain.model.ImpiantoEmergenza
import manutenzioni.domain.model.LampadaEmergenza
import manutenzioni.domain.service.DateValidationUtils
import manutenzioni.app.ui.components.ItalianDateInputField
import manutenzioni.app.ui.components.SiglaCloneHelper
import manutenzioni.app.ui.components.spreadsheet.SpreadsheetColumn
import manutenzioni.app.ui.components.spreadsheet.SpreadsheetTableSpec
import manutenzioni.app.ui.components.spreadsheet.StatefulSpreadsheetDialog
import java.util.UUID

private val BRAND_SUGGESTIONS_EMERGENZA = listOf("Beghelli", "Schneider", "Lovato", "ABB", "Legrand", "CAME", "Linergy")
private val MODELLI_SUGGERITI_BEGHELLI = listOf("Formula 65 LED", "Ecoled SE 1h", "Ecoled 3h", "Pratica IP42", "Astriled")
private val AUTONOMIA_SUGGESTIONS = listOf("1h", "2h", "3h", "8h")
private val QUANTITA_PRESETS = listOf(1, 5, 10, 20, 50)

object LampadaGeneratorHelper {
    /**
     * Calcola la prossima sigla iniziale suggerita analizzando le lampade esistenti.
     * Se ci sono lampade con numeri (es. EM-01, EM-05), prende il massimo + 1.
     */
    fun calculateNextStartSigla(existing: List<LampadaEmergenza>, defaultPrefix: String): String {
        val cleanPrefix = defaultPrefix.ifBlank { "EM" }
        val maxNum = existing.mapNotNull { lampada ->
            Regex("""\d+""").findAll(lampada.sigla).lastOrNull()?.value?.toIntOrNull()
        }.maxOrNull() ?: existing.size
        val nextNum = maxNum + 1
        return "$cleanPrefix-${nextNum.toString().padStart(2, '0')}"
    }

    /**
     * Genera un elenco di sigle sequenziali partendo da [baseSigla] per una certa [quantita].
     * Es: "EM-01" con q=3 -> ["EM-01", "EM-02", "EM-03"]
     * Es: "L1" con q=2 -> ["L1", "L2"]
     * Es: "EM" con q=2 -> ["EM-01", "EM-02"]
     */
    fun generateSigle(baseSigla: String, defaultPrefix: String, quantita: Int): List<String> {
        val q = quantita.coerceAtLeast(1)
        val clean = baseSigla.trim()
        val match = Regex("""^(.*?)(\d+)$""").matchEntire(clean)
        val (prefix, startNum, padding) = if (match != null) {
            val p = match.groupValues[1]
            val num = match.groupValues[2].toIntOrNull() ?: 1
            val pad = match.groupValues[2].length
            Triple(p, num, pad)
        } else {
            val p = when {
                clean.isEmpty() -> "${defaultPrefix.ifBlank { "EM" }}-"
                clean.endsWith("-") || clean.endsWith(" ") -> clean
                else -> "$clean-"
            }
            Triple(p, 1, 2)
        }

        return (0 until q).map { offset ->
            val currentNum = startNum + offset
            "$prefix${currentNum.toString().padStart(padding, '0')}"
        }
    }

    /**
     * Trova la prossima sigla disponibile clonando una singola lampada.
     */
    fun findNextSiglaForClone(baseSigla: String, existing: List<LampadaEmergenza>, defaultPrefix: String): String {
        return manutenzioni.app.ui.components.SiglaCloneHelper.findNextSiglaForClone(
            baseSigla = baseSigla,
            existingSigle = existing.map { it.sigla },
            defaultPrefix = defaultPrefix
        )
    }
}

@Composable
fun ModificaLampadaDialog(
    impianto: ImpiantoEmergenza,
    lampada: LampadaEmergenza,
    onDismiss: () -> Unit,
    onConferma: (LampadaEmergenza) -> Unit
) {
    AggiungiLampadaDialog(
        impianto = impianto,
        lampadaDaModificare = lampada,
        onDismiss = onDismiss,
        onConferma = { list ->
            list.firstOrNull()?.let(onConferma)
        }
    )
}

@Composable
fun AggiungiLampadaDialog(
    impianto: ImpiantoEmergenza,
    lampadaDaModificare: LampadaEmergenza? = null,
    onDismiss: () -> Unit,
    onConferma: (List<LampadaEmergenza>) -> Unit
) {
    val isEditMode = lampadaDaModificare != null

    var quantita by remember { mutableStateOf(1) }
    var sigla by remember { mutableStateOf(lampadaDaModificare?.sigla ?: "") }
    var modello by remember { mutableStateOf(lampadaDaModificare?.modello ?: "") }
    var produttore by remember { mutableStateOf(lampadaDaModificare?.produttore ?: "Beghelli") }
    var autonomia by remember { mutableStateOf(lampadaDaModificare?.autonomia ?: "1h") }
    var posizione by remember { mutableStateOf(lampadaDaModificare?.posizione ?: "") }
    var dataUltimaCambio by remember { mutableStateOf(lampadaDaModificare?.dataUltimoCambioBatteria ?: "") }
    var note by remember { mutableStateOf(lampadaDaModificare?.note ?: "") }
    var dataError by remember { mutableStateOf(false) }

    // Suggerisci sigla automatica progressiva se creazione da zero
    val defaultPrefix = if (impianto.codIntervento.isNotBlank()) impianto.codIntervento else "EM"
    val nextSigla = remember(impianto.listaLampade) {
        LampadaGeneratorHelper.calculateNextStartSigla(impianto.listaLampade, defaultPrefix)
    }
    LaunchedEffect(lampadaDaModificare) {
        if (!isEditMode && sigla.isBlank()) sigla = nextSigla
    }

    val generatedSigle = remember(sigla, quantita, defaultPrefix, isEditMode) {
        if (isEditMode) listOf(sigla.trim())
        else LampadaGeneratorHelper.generateSigle(sigla, defaultPrefix, quantita)
    }

    val scrollState = rememberScrollState()

    fun submit() {
        if (dataUltimaCambio.isNotBlank() && !DateValidationUtils.isValidItalianDate(dataUltimaCambio)) {
            dataError = true
            return
        }
        dataError = false
        if (modello.isNotBlank() && sigla.isNotBlank()) {
            if (lampadaDaModificare != null) {
                val modificata = lampadaDaModificare.copy(
                    sigla = sigla.trim(),
                    modello = modello.trim(),
                    produttore = produttore.trim().ifBlank { null },
                    autonomia = autonomia.trim().ifBlank { "1h" },
                    posizione = posizione.trim().ifBlank { null },
                    dataUltimoCambioBatteria = dataUltimaCambio.trim().ifBlank { null },
                    note = note.trim().ifBlank { null }
                )
                onConferma(listOf(modificata))
            } else {
                val lista = generatedSigle.map { currSigla ->
                    LampadaEmergenza(
                        id = UUID.randomUUID().toString(),
                        sigla = currSigla,
                        modello = modello.trim(),
                        produttore = produttore.trim().ifBlank { null },
                        autonomia = autonomia.trim().ifBlank { "1h" },
                        posizione = posizione.trim().ifBlank { null },
                        dataUltimoCambioBatteria = dataUltimaCambio.trim().ifBlank { null },
                        note = note.trim().ifBlank { null }
                    )
                }
                onConferma(lista)
            }
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = when {
                        isEditMode -> "Modifica Lampada (${lampadaDaModificare?.sigla})"
                        quantita > 1 -> "Aggiunta Massiva Lampade ($quantita)"
                        else -> "Aggiungi Lampada di Emergenza"
                    },
                    style = MaterialTheme.typography.h6,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Impianto: ${impianto.codIntervento} — ${impianto.nomeCompleto}",
                    style = MaterialTheme.typography.caption,
                    color = MaterialTheme.colors.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Quantità e modalità massiva (visibile solo in creazione)
                if (!isEditMode) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Quantità:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    OutlinedButton(
                                        onClick = { if (quantita > 1) quantita-- },
                                        modifier = Modifier.size(32.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("-", fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        text = "$quantita",
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    OutlinedButton(
                                        onClick = { if (quantita < 200) quantita++ },
                                        modifier = Modifier.size(32.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("+", fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Preset rapidi
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QUANTITA_PRESETS.forEach { preset ->
                                        val isSelected = quantita == preset
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) MaterialTheme.colors.primary else Color(0xFFF1F5F9),
                                            border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colors.primary else Color(0xFFCBD5E1)),
                                            modifier = Modifier.clickable { quantita = preset }
                                        ) {
                                            Text(
                                                text = "$preset",
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) Color.White else Color(0xFF334155),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Banner info se modalità massiva (> 1)
                            if (quantita > 1 && generatedSigle.isNotEmpty()) {
                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = null,
                                            tint = Color(0xFF2563EB),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Verranno create $quantita lampade con sigle da '${generatedSigle.first()}' a '${generatedSigle.last()}'",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1D4ED8)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Sigla Base + Modello
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = sigla,
                        onValueChange = { sigla = it },
                        label = { Text(if (isEditMode) "Sigla *" else "Sigla Iniziale *") },
                        placeholder = { Text("es. EM-01") },
                        modifier = Modifier.width(130.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    OutlinedTextField(
                        value = modello,
                        onValueChange = { modello = it },
                        label = { Text("Modello *") },
                        placeholder = { Text("es. Formula 65 LED, Ecoled 3h...") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        trailingIcon = {
                            if (modello.isNotEmpty()) {
                                IconButton(onClick = { modello = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Cancella")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                }

                // Modelli frequenti
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Modelli tipici:", fontSize = 11.sp, color = Color.Gray)
                    MODELLI_SUGGERITI_BEGHELLI.take(3).forEach { mod ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (modello == mod) MaterialTheme.colors.primary.copy(alpha = 0.15f) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, if (modello == mod) MaterialTheme.colors.primary else Color(0xFFCBD5E1)),
                            modifier = Modifier.clickable { modello = mod }
                        ) {
                            Text(
                                text = mod,
                                fontSize = 10.sp,
                                fontWeight = if (modello == mod) FontWeight.Bold else FontWeight.Normal,
                                color = if (modello == mod) MaterialTheme.colors.primary else Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // 3. Produttore con chip suggerimenti
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = produttore,
                        onValueChange = { produttore = it },
                        label = { Text("Produttore / Marca") },
                        placeholder = { Text("es. Beghelli, Schneider...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Marchi frequenti:", fontSize = 11.sp, color = Color.Gray)
                        BRAND_SUGGESTIONS_EMERGENZA.forEach { brand ->
                            val isSelected = produttore.equals(brand, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colors.primary else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colors.primary else Color(0xFFCBD5E1)),
                                modifier = Modifier.clickable {
                                    produttore = if (isSelected) "" else brand
                                }
                            ) {
                                Text(
                                    text = brand,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Autonomia con chip rapidi
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = autonomia,
                        onValueChange = { autonomia = it },
                        label = { Text("Autonomia dichiarata") },
                        placeholder = { Text("es. 1h, 2h, 3h, 8h") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rapida:", fontSize = 11.sp, color = Color.Gray)
                        AUTONOMIA_SUGGESTIONS.forEach { option ->
                            val isSelected = autonomia.equals(option, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) Color(0xFF2E7D32) else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (isSelected) Color(0xFF2E7D32) else Color(0xFFCBD5E1)),
                                modifier = Modifier.clickable { autonomia = option }
                            ) {
                                Text(
                                    text = option,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // 5. Posizione
                OutlinedTextField(
                    value = posizione,
                    onValueChange = { posizione = it },
                    label = { Text(if (isEditMode) "Posizione / Ubicazione" else "Posizione / Ubicazione (comune)") },
                    placeholder = { Text("es. Corridoio Piano 1, Uscite di Sicurezza, Sala Quadri") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )

                // 6. Data ultimo cambio batteria
                ItalianDateInputField(
                    value = dataUltimaCambio,
                    onValueChange = {
                        dataUltimaCambio = it
                        if (dataError) dataError = false
                    },
                    label = "Data ultimo cambio batteria",
                    placeholder = "es. 15/03/2024",
                    modifier = Modifier.fillMaxWidth(),
                    isRequired = false,
                    isError = dataError,
                    errorMessage = if (dataError) "Inserisci una data valida nel formato GG/MM/AAAA" else null
                )

                // 7. Note Aggiuntive
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note aggiuntive / Dettagli") },
                    placeholder = { Text("es. Batteria sostituita con ricambio originale, test positivo...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = modello.isNotBlank() && sigla.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = MaterialTheme.colors.primary,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    if (isEditMode) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isEditMode -> "Salva Modifiche"
                        quantita > 1 -> "Aggiungi $quantita Lampade"
                        else -> "Aggiungi Lampada"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        },
        modifier = Modifier.fillMaxWidth(0.85f)
    )
}

data class LampadaDraft(
    val id: String = UUID.randomUUID().toString(),
    val sigla: String = "",
    val produttore: String = "Beghelli",
    val modello: String = "",
    val autonomia: String = "1h",
    val posizione: String = "",
    val dataUltimoCambioBatteria: String = "",
    val note: String = ""
)

private val AUTONOMIA_GRID_OPTIONS = listOf("1h", "1.5h", "2h", "3h", "4h", "8h")

fun buildLampadaTableSpec(
    defaultPrefix: String = "EM",
    impiantoTitolo: String = "Registro Lampade di Emergenza (UNI 11222)",
    allowEmptyConfirm: Boolean = true
): SpreadsheetTableSpec<LampadaEmergenza, LampadaDraft> {
    val cleanPrefix = defaultPrefix.trim().ifBlank { "EM" }.uppercase()

    return SpreadsheetTableSpec(
        title = "MODIFICA MASSIVA — ${impiantoTitolo.uppercase()}",
        subtitle = "Modifica tabellare rapida con 1 click per apparecchi di illuminazione, autonomie, ubicazioni e batterie (Foglio 2)",
        confirmLabel = { count -> "Salva Modifiche ($count)" },
        allowEmptyConfirm = allowEmptyConfirm,
        rowKey = { _, row -> row.id },
        toDraft = { _, lampada ->
            val currentAutonomia = lampada.autonomia.trim().ifBlank { "1h" }
            LampadaDraft(
                id = lampada.id,
                sigla = lampada.sigla,
                produttore = lampada.produttore.orEmpty(),
                modello = lampada.modello,
                autonomia = currentAutonomia,
                posizione = lampada.posizione.orEmpty(),
                dataUltimoCambioBatteria = lampada.dataUltimoCambioBatteria.orEmpty(),
                note = lampada.note.orEmpty()
            )
        },
        isDraftBlank = { row ->
            row.modello.isBlank() &&
                row.posizione.isBlank() &&
                row.dataUltimoCambioBatteria.isBlank() &&
                row.note.isBlank()
        },
        fromDraft = { row ->
            if (row.sigla.isBlank() || row.modello.isBlank()) {
                null
            } else {
                LampadaEmergenza(
                    id = row.id,
                    sigla = row.sigla.trim(),
                    modello = row.modello.trim(),
                    produttore = row.produttore.trim().ifBlank { null },
                    autonomia = row.autonomia.trim().ifBlank { "1h" },
                    posizione = row.posizione.trim().ifBlank { null },
                    dataUltimoCambioBatteria = row.dataUltimoCambioBatteria.trim().ifBlank { null },
                    note = row.note.trim().ifBlank { null }
                )
            }
        },
        createEmptyDraft = { currentRows ->
            val lastSigla = currentRows.lastOrNull { it.sigla.isNotBlank() }?.sigla
            val nextSigla = if (lastSigla != null) {
                SiglaCloneHelper.findNextSiglaForClone(
                    baseSigla = lastSigla,
                    existingSigle = currentRows.map { it.sigla },
                    defaultPrefix = cleanPrefix
                )
            } else {
                "$cleanPrefix-01"
            }
            LampadaDraft(
                sigla = nextSigla,
                produttore = currentRows.lastOrNull()?.produttore?.ifBlank { "Beghelli" } ?: "Beghelli",
                autonomia = currentRows.lastOrNull()?.autonomia?.ifBlank { "1h" } ?: "1h"
            )
        },
        duplicateDraft = { source, currentRows ->
            val nextSigla = SiglaCloneHelper.findNextSiglaForClone(
                baseSigla = source.sigla.ifBlank { "$cleanPrefix-01" },
                existingSigle = currentRows.map { it.sigla },
                defaultPrefix = cleanPrefix
            )
            source.copy(
                id = UUID.randomUUID().toString(),
                sigla = nextSigla
            )
        },
        columns = { _ ->
            listOf(
                SpreadsheetColumn.Text(
                    header = "Sigla *",
                    weight = 0.12f,
                    placeholder = "$cleanPrefix-01",
                    uppercase = true,
                    getter = { it.sigla },
                    setter = { row, v -> row.copy(sigla = v) },
                    isError = { it.sigla.isBlank() && it.modello.isNotBlank() }
                ),
                SpreadsheetColumn.Text(
                    header = "Produttore",
                    weight = 0.14f,
                    placeholder = "Beghelli",
                    getter = { it.produttore },
                    setter = { row, v -> row.copy(produttore = v) }
                ),
                SpreadsheetColumn.Text(
                    header = "Modello *",
                    weight = 0.22f,
                    placeholder = "es. Formula 65 LED",
                    getter = { it.modello },
                    setter = { row, v -> row.copy(modello = v) },
                    isError = {
                        it.modello.isBlank() &&
                            (it.posizione.isNotBlank() || it.dataUltimoCambioBatteria.isNotBlank() || it.note.isNotBlank())
                    }
                ),
                SpreadsheetColumn.Dropdown(
                    header = "Autonomia",
                    weight = 0.10f,
                    options = AUTONOMIA_GRID_OPTIONS,
                    optionLabel = { it },
                    getter = { row ->
                        val curr = row.autonomia.ifBlank { "1h" }
                        if (curr in AUTONOMIA_GRID_OPTIONS) curr else AUTONOMIA_GRID_OPTIONS.first()
                    },
                    setter = { row, opt -> row.copy(autonomia = opt) }
                ),
                SpreadsheetColumn.Text(
                    header = "Posizione / Ubicazione",
                    weight = 0.20f,
                    placeholder = "es. Corridoio P1 / Uscita Nord",
                    getter = { it.posizione },
                    setter = { row, v -> row.copy(posizione = v) }
                ),
                SpreadsheetColumn.Text(
                    header = "Cambio Batteria",
                    weight = 0.11f,
                    placeholder = "gg/mm/aaaa",
                    getter = { it.dataUltimoCambioBatteria },
                    setter = { row, v -> row.copy(dataUltimoCambioBatteria = v) },
                    isError = {
                        it.dataUltimoCambioBatteria.isNotBlank() &&
                            !DateValidationUtils.isValidItalianDate(it.dataUltimoCambioBatteria)
                    }
                ),
                SpreadsheetColumn.Text(
                    header = "Note",
                    weight = 0.11f,
                    placeholder = "Opzionale",
                    getter = { it.note },
                    setter = { row, v -> row.copy(note = v) }
                )
            )
        },
        validate = { rows ->
            var errorMsg: String? = null
            for ((idx, row) in rows.withIndex()) {
                val isBlank = row.modello.isBlank() &&
                    row.posizione.isBlank() &&
                    row.dataUltimoCambioBatteria.isBlank() &&
                    row.note.isBlank()
                if (isBlank) continue
                if (row.sigla.isBlank() || row.modello.isBlank()) {
                    errorMsg = "Riga ${idx + 1}: Sigla e Modello sono obbligatori."
                    break
                }
                if (row.dataUltimoCambioBatteria.isNotBlank() &&
                    !DateValidationUtils.isValidItalianDate(row.dataUltimoCambioBatteria)
                ) {
                    errorMsg = "Riga ${idx + 1} (${row.sigla}): Data cambio batteria non valida (formato gg/mm/aaaa)."
                    break
                }
            }
            errorMsg
        }
    )
}

@Composable
fun MassiveLampadaSpreadsheetDialog(
    impianto: ImpiantoEmergenza,
    lampadeEsistenti: List<LampadaEmergenza> = impianto.listaLampade,
    onDismiss: () -> Unit,
    onConfirm: (List<LampadaEmergenza>) -> Unit
) {
    val isSicurezza = impianto.codIntervento.equals("IS", ignoreCase = true)
    val titolo = if (isSicurezza) {
        "Registro Lampade di Sicurezza (UNI 11222)"
    } else {
        "Registro Lampade di Emergenza (UNI 11222)"
    }
    val spec = remember(impianto.codIntervento, titolo) {
        buildLampadaTableSpec(
            defaultPrefix = impianto.codIntervento.ifBlank { "EM" },
            impiantoTitolo = titolo,
            allowEmptyConfirm = true
        )
    }

    StatefulSpreadsheetDialog(
        initialItems = lampadeEsistenti,
        spec = spec,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

