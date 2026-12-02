package manutenzioni.app.ui.features.amministrazione

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.UUID
import manutenzioni.app.ui.components.ConfirmDeleteEntityDialog
import manutenzioni.app.ui.components.ItemListCard
import manutenzioni.domain.model.Cliente

@Composable
fun AdminClientiTab(
    clienti: List<Cliente>,
    onAddCliente: (Cliente) -> Unit,
    onUpdateCliente: (Cliente) -> Unit,
    onDeleteCliente: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var clienteInModifica by remember { mutableStateOf<Cliente?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var clienteInEliminazione by remember { mutableStateOf<Cliente?>(null) }

    if (showDialog) {
        ClienteDialog(
            initialCliente = null,
            onDismiss = { showDialog = false },
            onConfirm = { cliente ->
                onAddCliente(cliente)
                showDialog = false
            }
        )
    }

    clienteInModifica?.let { cliente ->
        // key(id): forza la reinizializzazione dello stato del dialog quando cambia il cliente
        key(cliente.id) {
            ClienteDialog(
                initialCliente = cliente,
                onDismiss = { clienteInModifica = null },
                onConfirm = { aggiornato ->
                    onUpdateCliente(aggiornato)
                    clienteInModifica = null
                }
            )
        }
    }

    if (showDeleteConfirmDialog && clienteInEliminazione != null) {
        ConfirmDeleteEntityDialog(
            title = "Elimina Cliente",
            message = "Sei sicuro di voler eliminare il cliente '${clienteInEliminazione!!.nome}'?\n\n" +
                "Questa operazione eliminerà definitivamente a cascata tutti i suoi cantieri e impianti associati. L'azione non è reversibile.",
            onDismiss = { showDeleteConfirmDialog = false },
            onConfirm = {
                onDeleteCliente(clienteInEliminazione!!.id)
                showDeleteConfirmDialog = false
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Gestione Clienti", style = MaterialTheme.typography.h6)
            Button(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Nuovo Cliente")
            }
        }

        if (clienti.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nessun cliente inserito.", color = MaterialTheme.colors.secondary)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(clienti, key = { it.id }) { cliente ->
                    val dettagli = listOfNotNull(
                        cliente.indirizzo?.let { "📍 $it" },
                        cliente.partitaIva?.let { "P.IVA $it" }
                    ).joinToString("   ·   ").ifBlank { null }
                    ItemListCard(
                        title = cliente.nome,
                        subtitle = dettagli,
                        onEdit = { clienteInModifica = cliente },
                        onDelete = {
                            clienteInEliminazione = cliente
                            showDeleteConfirmDialog = true
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ClienteDialog(
    initialCliente: Cliente? = null,
    onDismiss: () -> Unit,
    onConfirm: (Cliente) -> Unit
) {
    var nome by remember { mutableStateOf(initialCliente?.nome ?: "") }
    var indirizzo by remember { mutableStateOf(initialCliente?.indirizzo ?: "") }
    var partitaIva by remember { mutableStateOf(initialCliente?.partitaIva ?: "") }
    var nomeError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialCliente == null) "Nuovo Cliente" else "Modifica Cliente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; nomeError = false },
                    label = { Text("Nome *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = nomeError
                )
                if (nomeError) {
                    Text("Il nome è obbligatorio", color = MaterialTheme.colors.error, style = MaterialTheme.typography.caption)
                }
                OutlinedTextField(
                    value = indirizzo,
                    onValueChange = { indirizzo = it },
                    label = { Text("Indirizzo") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = partitaIva,
                    onValueChange = { partitaIva = it },
                    label = { Text("Partita I.V.A.") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (nome.isBlank()) {
                    nomeError = true
                } else {
                    val cliente = initialCliente?.copy(
                        nome = nome,
                        indirizzo = indirizzo.takeIf { it.isNotBlank() },
                        partitaIva = partitaIva.takeIf { it.isNotBlank() }
                    ) ?: Cliente(
                        id = UUID.randomUUID().toString(),
                        nome = nome,
                        indirizzo = indirizzo.takeIf { it.isNotBlank() },
                        partitaIva = partitaIva.takeIf { it.isNotBlank() }
                    )
                    onConfirm(cliente)
                }
            }) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
