package manutenzioni.app.ui.features.operativita.editor.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import manutenzioni.app.ui.components.ItemListCard
import manutenzioni.domain.model.Attivita
import manutenzioni.domain.model.Periodo
import manutenzioni.domain.model.TipoPeriodo

/**
 * Riga/card sintetica per una singola attività nell'editor impianto, basata sul componente unificato [ItemListCard].
 * La modifica massiva avviene tramite tabella dedicata; la singola attività resta
 * modificabile on-demand tramite [ModificaAttivitaDialog] o eliminabile rapidamente.
 */
@Composable
fun AttivitaCard(
    numeroAttivita: Int,
    attivita: Attivita,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metadataLine = remember(attivita.tipoAttivita, attivita.zona, attivita.targetImpiantoCod) {
        listOfNotNull(
            attivita.tipoAttivita?.trim()?.takeIf { it.isNotEmpty() }?.let { "Tipo: $it" },
            attivita.zona?.trim()?.takeIf { it.isNotEmpty() }?.let { "Zona: $it" },
            attivita.targetImpiantoCod?.trim()?.takeIf { it.isNotEmpty() }?.let { "Target: $it" }
        ).joinToString(" • ").ifBlank { null }
    }

    ItemListCard(
        title = attivita.descrizione?.trim().orEmpty().ifBlank { "(Nessuna descrizione)" },
        subtitle = metadataLine,
        titleStyle = LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        titleColor = Color(0xFF0F172A),
        cornerRadius = 6.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        actionButtonSize = 28.dp,
        actionIconSize = 16.dp,
        onClick = onEdit,
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colors.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "#$numeroAttivita",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colors.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = attivita.frequenza.label(),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color(0xFF334155),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        onEdit = onEdit,
        editContentDescription = "Modifica attività",
        onDelete = onDelete,
        deleteContentDescription = "Elimina attività",
        modifier = modifier
    )
}

/**
 * Dialog compatto per la modifica puntuale di una singola attività dall'editor.
 */
@Composable
fun ModificaAttivitaDialog(
    numeroAttivita: Int,
    attivita: Attivita,
    onDismiss: () -> Unit,
    onConfirm: (Attivita) -> Unit
) {
    var tipoAttivita by remember(attivita) { mutableStateOf(attivita.tipoAttivita ?: "") }
    var zona by remember(attivita) { mutableStateOf(attivita.zona ?: "") }
    var descrizione by remember(attivita) { mutableStateOf(attivita.descrizione ?: "") }
    var tipoPeriodo by remember(attivita) { mutableStateOf(attivita.frequenza.tipo) }
    var valorePeriodo by remember(attivita) { mutableStateOf(attivita.frequenza.valore.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Modifica Attività #$numeroAttivita",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.widthIn(min = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tipoAttivita,
                        onValueChange = { tipoAttivita = it },
                        label = { Text("Tipo", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                    OutlinedTextField(
                        value = zona,
                        onValueChange = { zona = it },
                        label = { Text("Zona/Componente", fontSize = 11.sp) },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Periodo:", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = tipoPeriodo == TipoPeriodo.M,
                            onClick = { tipoPeriodo = TipoPeriodo.M },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("Mesi (M)", fontSize = 12.sp)
                        Spacer(Modifier.width(10.dp))
                        RadioButton(
                            selected = tipoPeriodo == TipoPeriodo.A,
                            onClick = { tipoPeriodo = TipoPeriodo.A },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("Anni (A)", fontSize = 12.sp)
                    }
                    OutlinedTextField(
                        value = valorePeriodo,
                        onValueChange = { valorePeriodo = it },
                        label = { Text("Val.", fontSize = 11.sp) },
                        modifier = Modifier.width(72.dp),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                }

                OutlinedTextField(
                    value = descrizione,
                    onValueChange = { descrizione = it },
                    label = { Text("Descrizione", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = (valorePeriodo.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
                    onConfirm(
                        attivita.copy(
                            tipoAttivita = tipoAttivita.trim().ifBlank { null },
                            zona = zona.trim().ifBlank { null },
                            descrizione = descrizione,
                            frequenza = Periodo(tipoPeriodo, v)
                        )
                    )
                }
            ) {
                Text("Salva", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
