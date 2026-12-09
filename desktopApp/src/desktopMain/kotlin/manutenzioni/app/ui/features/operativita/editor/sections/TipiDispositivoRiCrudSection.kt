package manutenzioni.app.ui.features.operativita.editor.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import manutenzioni.domain.model.DispositivoRilevazione
import manutenzioni.domain.model.RilevazioneAntincendio

/**
 * Sezione CRUD per le tipologie configurabili di Rivelatori e Moduli su Loop RI.
 *
 * Modificabile esclusivamente dalla vista Database -> Master Schede di Verifica (`canEdit == true`),
 * mentre nei singoli cantieri mostra in sola lettura il catalogo ereditato dal Master.
 */
@Composable
fun TipiDispositivoRiCrudSection(
    impianto: RilevazioneAntincendio,
    canEdit: Boolean,
    onImpiantoConfigChange: (RilevazioneAntincendio) -> Unit,
    modifier: Modifier = Modifier
) {
    val rivCounts = remember(impianto.listaDispositivi) {
        impianto.listaDispositivi
            .filterIsInstance<DispositivoRilevazione.RivelatoreLoop>()
            .groupingBy { it.labelTipo }
            .eachCount()
    }
    val modCounts = remember(impianto.listaDispositivi) {
        impianto.listaDispositivi
            .filterIsInstance<DispositivoRilevazione.ModuloLoop>()
            .groupingBy { it.labelTipo }
            .eachCount()
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = 2.dp,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tipologie Rivelatori & Moduli Loop",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colors.primary
                    )
                    Text(
                        text = if (canEdit) {
                            "Configura dal Database Master le tipologie selezionabili sui cantieri. Rinomine e sostituzioni aggiornano tutti gli impianti RI esistenti al salvataggio."
                        } else {
                            "Elenco gestito centralmente da Database → Master Schede di Verifica (sola lettura lato cantiere)."
                        },
                        style = MaterialTheme.typography.caption,
                        color = Color(0xFF64748B)
                    )
                }
                if (!canEdit) {
                    Surface(
                        color = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Sola lettura",
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "SOLO DATABASE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CatalogoTipiDispositivoPanel(
                    title = "Tipi di Rivelatore",
                    categoryKey = "rivelatore",
                    accentColor = Color(0xFF0369A1),
                    accentBg = Color(0xFFE0F2FE),
                    labels = impianto.tipiRivelatoreEffettivi,
                    usageCounts = rivCounts,
                    canEdit = canEdit,
                    addPlaceholder = "Nuovo tipo rivelatore (es. MULTISENSORE)",
                    onAdd = { nuovo -> onImpiantoConfigChange(impianto.aggiungiTipoRivelatore(nuovo)) },
                    onRename = { vecchio, nuovo -> onImpiantoConfigChange(impianto.rinominaTipoRivelatore(vecchio, nuovo)) },
                    onDelete = { target, replacement -> onImpiantoConfigChange(impianto.eliminaTipoRivelatore(target, replacement)) },
                    modifier = Modifier.weight(1f)
                )

                CatalogoTipiDispositivoPanel(
                    title = "Tipi di Modulo",
                    categoryKey = "modulo",
                    accentColor = Color(0xFFB45309),
                    accentBg = Color(0xFFFEF3C7),
                    labels = impianto.tipiModuloEffettivi,
                    usageCounts = modCounts,
                    canEdit = canEdit,
                    addPlaceholder = "Nuovo tipo modulo (es. MODULO RADIO)",
                    onAdd = { nuovo -> onImpiantoConfigChange(impianto.aggiungiTipoModulo(nuovo)) },
                    onRename = { vecchio, nuovo -> onImpiantoConfigChange(impianto.rinominaTipoModulo(vecchio, nuovo)) },
                    onDelete = { target, replacement -> onImpiantoConfigChange(impianto.eliminaTipoModulo(target, replacement)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CatalogoTipiDispositivoPanel(
    title: String,
    categoryKey: String,
    accentColor: Color,
    accentBg: Color,
    labels: List<String>,
    usageCounts: Map<String, Int>,
    canEdit: Boolean,
    addPlaceholder: String,
    onAdd: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var newTypeInput by remember { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }

    renameTarget?.let { oldLabel ->
        RenameTipoDialog(
            categoryTitle = title,
            oldLabel = oldLabel,
            onDismiss = { renameTarget = null },
            onConfirm = { nextLabel ->
                onRename(oldLabel, nextLabel)
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        val alternatives = labels.filterNot { it.equals(target, ignoreCase = true) }
        DeleteTipoDialog(
            categoryTitle = title,
            targetLabel = target,
            alternatives = alternatives,
            localUsageCount = usageCounts[target] ?: 0,
            onDismiss = { deleteTarget = null },
            onConfirm = { replacement ->
                onDelete(target, replacement)
                deleteTarget = null
            }
        )
    }

    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$title (${labels.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = accentColor
                )
            }

            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTypeInput,
                        onValueChange = {
                            newTypeInput = it
                            inlineError = null
                        },
                        placeholder = { Text(addPlaceholder, fontSize = 11.5.sp) },
                        singleLine = true,
                        isError = inlineError != null,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            try {
                                onAdd(newTypeInput)
                                newTypeInput = ""
                                inlineError = null
                            } catch (e: IllegalArgumentException) {
                                inlineError = e.message
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = MaterialTheme.colors.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Aggiungi tipo $categoryKey",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Aggiungi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                inlineError?.let { msg ->
                    Text(msg, color = MaterialTheme.colors.error, fontSize = 11.sp)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                labels.forEach { label ->
                    val count = usageCounts[label] ?: 0
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(color = accentBg, shape = RoundedCornerShape(3.dp)) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (count > 0) {
                                    Text(
                                        text = "$count in uso",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }

                            if (canEdit) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = { renameTarget = label },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Rinomina tipo $label",
                                            tint = MaterialTheme.colors.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = label },
                                        enabled = labels.size > 1,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Elimina tipo $label",
                                            tint = if (labels.size > 1) Color(0xFFDC2626) else Color(0xFFCBD5E1),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameTipoDialog(
    categoryTitle: String,
    oldLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draftLabel by remember(oldLabel) { mutableStateOf(oldLabel) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            elevation = 8.dp,
            modifier = Modifier.width(420.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Rinomina $categoryTitle",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "La rinomina di '$oldLabel' aggiornerà automaticamente tutti i dispositivi collegati su tutti gli impianti RI esistenti al salvataggio.",
                    fontSize = 12.sp,
                    color = Color(0xFF475569)
                )
                OutlinedTextField(
                    value = draftLabel,
                    onValueChange = {
                        draftLabel = it
                        errorMsg = null
                    },
                    label = { Text("Nuova etichetta *") },
                    singleLine = true,
                    isError = errorMsg != null,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colors.error, fontSize = 11.5.sp) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Annulla") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            try {
                                onConfirm(draftLabel)
                            } catch (e: IllegalArgumentException) {
                                errorMsg = e.message
                            }
                        }
                    ) { Text("Conferma Rinomina") }
                }
            }
        }
    }
}

@Composable
private fun DeleteTipoDialog(
    categoryTitle: String,
    targetLabel: String,
    alternatives: List<String>,
    localUsageCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selectedReplacement by remember(targetLabel, alternatives) {
        mutableStateOf(alternatives.firstOrNull().orEmpty())
    }
    var dropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            elevation = 8.dp,
            modifier = Modifier.width(440.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Elimina $categoryTitle '$targetLabel'",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFFB91C1C)
                )
                val usageHint = if (localUsageCount > 0) {
                    "Attualmente in uso da $localUsageCount dispositivi nel modello."
                } else {
                    "Eventuali dispositivi presenti nei cantieri che utilizzano questa tipologia saranno riassegnati automaticamente."
                }
                Text(
                    text = "$usageHint\nSeleziona la tipologia sostitutiva da applicare agli impianti esistenti:",
                    fontSize = 12.sp,
                    color = Color(0xFF475569)
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selectedReplacement, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    }
                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        alternatives.forEach { alt ->
                            DropdownMenuItem(
                                onClick = {
                                    selectedReplacement = alt
                                    dropdownExpanded = false
                                }
                            ) {
                                Text(alt, fontSize = 13.sp)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Annulla") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { if (selectedReplacement.isNotBlank()) onConfirm(selectedReplacement) },
                        enabled = selectedReplacement.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Elimina e Riassegna")
                    }
                }
            }
        }
    }
}
