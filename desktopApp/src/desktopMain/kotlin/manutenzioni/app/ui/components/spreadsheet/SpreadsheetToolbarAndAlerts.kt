package manutenzioni.app.ui.components.spreadsheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import manutenzioni.app.ui.theme.ErrorRed
import manutenzioni.app.ui.theme.PrimaryBlue
import manutenzioni.app.ui.theme.TextSecondary
import manutenzioni.app.ui.theme.TextTertiary

@Composable
internal fun SpreadsheetClearConfirmAlert(
    rowCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conferma svuotamento", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Vuoi davvero svuotare tutte le $rowCount righe attualmente presenti in tabella? Potrai comunque annullare uscendo senza salvare."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = ErrorRed,
                    contentColor = Color.White
                )
            ) {
                Text("Svuota tutto", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@Composable
internal fun SpreadsheetDiscardChangesAlert(
    onDismiss: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifiche non salvate", fontWeight = FontWeight.Bold) },
        text = {
            Text("Hai apportato modifiche alla tabella che non sono ancora state salvate. Vuoi uscire scartando le modifiche?")
        },
        confirmButton = {
            Button(
                onClick = onDiscard,
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = ErrorRed,
                    contentColor = Color.White
                )
            ) {
                Text("Esci senza salvare", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Continua modifica")
            }
        }
    )
}

@Composable
internal fun SpreadsheetHeader(
    title: String,
    subtitle: String?,
    rowCount: Int,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.h6,
                fontWeight = FontWeight.Bold,
                color = TextTertiary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.caption,
                    color = TextSecondary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = PrimaryBlue.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "$rowCount ${if (rowCount == 1) "riga" else "righe"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Chiudi", tint = TextSecondary)
            }
        }
    }
}

@Composable
internal fun SpreadsheetToolbar(
    hasAddMultiple: Boolean,
    hasClearAll: Boolean,
    clearAllLabel: String,
    onAddRow: () -> Unit,
    onAddMultipleRows: () -> Unit,
    onClearAllClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onAddRow,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, PrimaryBlue)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Aggiungi Riga", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            if (hasAddMultiple) {
                OutlinedButton(
                    onClick = onAddMultipleRows,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("+5 Righe", fontSize = 12.sp)
                }
            }

            if (hasClearAll) {
                OutlinedButton(
                    onClick = onClearAllClick,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ErrorRed
                    ),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(clearAllLabel, fontSize = 12.sp, color = ErrorRed, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Text(
            text = "Suggerimento: click sulla cella per modificare; Tab / Invio / Frecce per spostarti; doppio click sull'intestazione per ordinare",
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}
