package manutenzioni.app.ui.features.operativita

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import manutenzioni.app.ui.components.ItalianDateInputField
import manutenzioni.domain.model.DispositivoRilevazione
import manutenzioni.domain.model.TipoComponenteComuneAntincendio
import manutenzioni.domain.model.TipoModuloAntincendio
import manutenzioni.domain.model.TipoRivelatore
import manutenzioni.domain.service.DateValidationUtils

/**
 * Dialog di modifica puntuale per un singolo componente già registrato
 * ([DispositivoRilevazione.ComponenteComune], [DispositivoRilevazione.RivelatoreLoop], [DispositivoRilevazione.ModuloLoop]).
 */
@Composable
fun AggiungiDispositivoDialog(
    dispositivoIniziale: DispositivoRilevazione,
    dispositiviEsistenti: List<DispositivoRilevazione> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (DispositivoRilevazione) -> Unit
) {
    var selectedLoop by remember {
        mutableStateOf(
            when (dispositivoIniziale) {
                is DispositivoRilevazione.RivelatoreLoop -> dispositivoIniziale.loop
                is DispositivoRilevazione.ModuloLoop -> dispositivoIniziale.loop
                is DispositivoRilevazione.ComponenteComune -> 1
            }
        )
    }
    var indirizzoComune by remember {
        mutableStateOf((dispositivoIniziale as? DispositivoRilevazione.ComponenteComune)?.indirizzo ?: "")
    }
    var numeroIndirizzoLoop by remember {
        mutableStateOf(
            when (dispositivoIniziale) {
                is DispositivoRilevazione.RivelatoreLoop -> dispositivoIniziale.numeroIndirizzo.toString()
                is DispositivoRilevazione.ModuloLoop -> dispositivoIniziale.numeroIndirizzo.toString()
                is DispositivoRilevazione.ComponenteComune -> "1"
            }
        )
    }
    var tipoComune by remember {
        mutableStateOf((dispositivoIniziale as? DispositivoRilevazione.ComponenteComune)?.tipo ?: TipoComponenteComuneAntincendio.CENTRALE_INCENDIO)
    }
    var tipoCustomComune by remember {
        mutableStateOf((dispositivoIniziale as? DispositivoRilevazione.ComponenteComune)?.tipoCustom ?: "")
    }
    var tipoRivelatore by remember {
        mutableStateOf((dispositivoIniziale as? DispositivoRilevazione.RivelatoreLoop)?.tipo ?: TipoRivelatore.FUMO)
    }
    var tipoModulo by remember {
        mutableStateOf((dispositivoIniziale as? DispositivoRilevazione.ModuloLoop)?.tipo ?: TipoModuloAntincendio.PULSANTE)
    }
    var tipoCustomModulo by remember {
        mutableStateOf((dispositivoIniziale as? DispositivoRilevazione.ModuloLoop)?.tipoCustom ?: "")
    }

    var installazione by remember { mutableStateOf(dispositivoIniziale.installazione ?: "") }
    var descrizione by remember { mutableStateOf(dispositivoIniziale.descrizione) }
    var zona by remember { mutableStateOf(dispositivoIniziale.zona ?: "") }
    var dataInstallazione by remember { mutableStateOf(dispositivoIniziale.dataInstallazione ?: "") }
    var note by remember { mutableStateOf(dispositivoIniziale.note ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            elevation = 8.dp,
            modifier = Modifier.width(600.dp).wrapContentHeight()
        ) {
            Column(modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colors.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = when (dispositivoIniziale) {
                            is DispositivoRilevazione.ComponenteComune -> "Modifica Componente Comune"
                            is DispositivoRilevazione.RivelatoreLoop -> "Modifica Rivelatore (Loop)"
                            is DispositivoRilevazione.ModuloLoop -> "Modifica Modulo (Loop)"
                        },
                        style = MaterialTheme.typography.h6,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(16.dp))

                when (dispositivoIniziale) {
                    is DispositivoRilevazione.ComponenteComune -> {
                        Text("Tipologia Componente Comune:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        EnumDropdownSelector(
                            selectedLabel = tipoComune.label,
                            options = TipoComponenteComuneAntincendio.values().toList(),
                            optionLabel = { it.label },
                            onSelected = { tipoComune = it }
                        )
                        if (tipoComune == TipoComponenteComuneAntincendio.ALTRO) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = tipoCustomComune,
                                onValueChange = { tipoCustomComune = it },
                                label = { Text("Specifica Tipologia") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = indirizzoComune,
                            onValueChange = { indirizzoComune = it; validationError = null },
                            label = { Text("Indirizzo Specifico *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    is DispositivoRilevazione.RivelatoreLoop, is DispositivoRilevazione.ModuloLoop -> {
                        Text("Loop Centrale (1..8):", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            (1..4).forEach { loopNum ->
                                SectionSelectorChip(
                                    label = "LOOP $loopNum",
                                    selected = selectedLoop == loopNum,
                                    onClick = { selectedLoop = loopNum },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            (5..8).forEach { loopNum ->
                                SectionSelectorChip(
                                    label = "LOOP $loopNum",
                                    selected = selectedLoop == loopNum,
                                    onClick = { selectedLoop = loopNum },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = numeroIndirizzoLoop,
                                onValueChange = { v ->
                                    numeroIndirizzoLoop = v.filter { it.isDigit() }
                                    validationError = null
                                },
                                label = { Text("Indirizzo (1..150) *") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Column(modifier = Modifier.weight(1.4f)) {
                                Text("Tipologia:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Spacer(Modifier.height(6.dp))
                                if (dispositivoIniziale is DispositivoRilevazione.RivelatoreLoop) {
                                    EnumDropdownSelector(
                                        selectedLabel = tipoRivelatore.label,
                                        options = TipoRivelatore.values().toList(),
                                        optionLabel = { it.label },
                                        onSelected = { tipoRivelatore = it }
                                    )
                                } else {
                                    EnumDropdownSelector(
                                        selectedLabel = tipoModulo.label,
                                        options = TipoModuloAntincendio.values().toList(),
                                        optionLabel = { it.label },
                                        onSelected = { tipoModulo = it }
                                    )
                                }
                            }
                        }

                        if (dispositivoIniziale is DispositivoRilevazione.ModuloLoop && tipoModulo == TipoModuloAntincendio.ALTRO) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = tipoCustomModulo,
                                onValueChange = { tipoCustomModulo = it },
                                label = { Text("Modello / Sigla Modulo Custom") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = descrizione,
                    onValueChange = { descrizione = it; validationError = null },
                    label = { Text("Descrizione / Ubicazione Locale *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = installazione,
                        onValueChange = { installazione = it },
                        label = { Text("Installazione") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = zona,
                        onValueChange = { zona = it },
                        label = { Text("Zona / Piano") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Row(modifier = Modifier.padding(top = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    INSTALLAZIONI_SUGGERITE.forEach { inst ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (installazione.equals(inst, ignoreCase = true)) MaterialTheme.colors.primary.copy(alpha = 0.15f) else Color(0xFFF1F5F9),
                            modifier = Modifier.clickable { installazione = inst }
                        ) {
                            Text(
                                text = inst,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (installazione.equals(inst, ignoreCase = true)) MaterialTheme.colors.primary else Color.DarkGray,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ItalianDateInputField(
                        value = dataInstallazione,
                        onValueChange = { dataInstallazione = it },
                        label = "Data Inst. / Sostituzione",
                        placeholder = "es. 15/10/2024",
                        modifier = Modifier.weight(1f),
                        isRequired = false,
                        isError = validationError != null && dataInstallazione.isNotBlank() && !DateValidationUtils.isValidItalianDate(dataInstallazione)
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note di verifica") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colors.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                Spacer(Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Annulla")
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            if (descrizione.isBlank()) {
                                validationError = "La descrizione/ubicazione è obbligatoria."
                                return@Button
                            }
                            if (dataInstallazione.isNotBlank() && !DateValidationUtils.isValidItalianDate(dataInstallazione)) {
                                validationError = "Inserisci una data valida (GG/MM/AAAA)."
                                return@Button
                            }

                            val result: DispositivoRilevazione = when (dispositivoIniziale) {
                                is DispositivoRilevazione.ComponenteComune -> {
                                    if (indirizzoComune.isBlank()) {
                                        validationError = "L'indirizzo del componente comune è obbligatorio."
                                        return@Button
                                    }
                                    dispositivoIniziale.copy(
                                        tipo = tipoComune,
                                        tipoCustom = tipoCustomComune.trim().ifBlank { null },
                                        indirizzo = indirizzoComune.trim().uppercase(),
                                        descrizione = descrizione.trim().uppercase(),
                                        installazione = installazione.trim().ifBlank { null }?.uppercase(),
                                        zona = zona.trim().ifBlank { null }?.uppercase(),
                                        dataInstallazione = dataInstallazione.trim().ifBlank { null },
                                        note = note.trim().ifBlank { null }
                                    )
                                }

                                is DispositivoRilevazione.RivelatoreLoop -> {
                                    val num = numeroIndirizzoLoop.toIntOrNull()
                                    if (num == null || num !in 1..150) {
                                        validationError = "L'indirizzo del rivelatore deve essere compreso tra 1 e 150."
                                        return@Button
                                    }
                                    val dup = dispositiviEsistenti
                                        .filterIsInstance<DispositivoRilevazione.RivelatoreLoop>()
                                        .any { it.id != dispositivoIniziale.id && it.loop == selectedLoop && it.numeroIndirizzo == num }
                                    if (dup) {
                                        validationError = "Esiste già un rivelatore con indirizzo $num nel Loop $selectedLoop."
                                        return@Button
                                    }
                                    dispositivoIniziale.copy(
                                        loop = selectedLoop,
                                        numeroIndirizzo = num,
                                        tipo = tipoRivelatore,
                                        descrizione = descrizione.trim().uppercase(),
                                        installazione = installazione.trim().ifBlank { null }?.uppercase(),
                                        zona = zona.trim().ifBlank { null }?.uppercase(),
                                        dataInstallazione = dataInstallazione.trim().ifBlank { null },
                                        note = note.trim().ifBlank { null }
                                    )
                                }

                                is DispositivoRilevazione.ModuloLoop -> {
                                    val num = numeroIndirizzoLoop.toIntOrNull()
                                    if (num == null || num !in 1..150) {
                                        validationError = "L'indirizzo del modulo deve essere compreso tra 1 e 150."
                                        return@Button
                                    }
                                    val dup = dispositiviEsistenti
                                        .filterIsInstance<DispositivoRilevazione.ModuloLoop>()
                                        .any { it.id != dispositivoIniziale.id && it.loop == selectedLoop && it.numeroIndirizzo == num }
                                    if (dup) {
                                        validationError = "Esiste già un modulo con indirizzo $num nel Loop $selectedLoop."
                                        return@Button
                                    }
                                    dispositivoIniziale.copy(
                                        loop = selectedLoop,
                                        numeroIndirizzo = num,
                                        tipo = tipoModulo,
                                        tipoCustom = tipoCustomModulo.trim().ifBlank { null },
                                        descrizione = descrizione.trim().uppercase(),
                                        installazione = installazione.trim().ifBlank { null }?.uppercase(),
                                        zona = zona.trim().ifBlank { null }?.uppercase(),
                                        dataInstallazione = dataInstallazione.trim().ifBlank { null },
                                        note = note.trim().ifBlank { null }
                                    )
                                }
                            }
                            onConfirm(result)
                        },
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = MaterialTheme.colors.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salva Modifiche")
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> EnumDropdownSelector(
    selectedLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(selectedLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFF0F172A))
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color(0xFF64748B))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(onClick = { onSelected(opt); expanded = false }) {
                    Text(optionLabel(opt), fontSize = 13.sp)
                }
            }
        }
    }
}
