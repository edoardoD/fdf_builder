package manutenzioni.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import manutenzioni.app.ui.theme.SlateBorder

/**
 * Blocco unificato di azioni riga (azioni extra + matita modifica + cestino elimina).
 */
@Composable
fun ItemActionButtons(
    modifier: Modifier = Modifier,
    buttonSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    extraActions: (@Composable RowScope.() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    editContentDescription: String = "Modifica",
    onDelete: (() -> Unit)? = null,
    deleteContentDescription: String = "Elimina"
) {
    if (extraActions == null && onEdit == null && onDelete == null) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        extraActions?.invoke(this)
        if (onEdit != null) {
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(buttonSize)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = editContentDescription,
                    tint = MaterialTheme.colors.primary,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(buttonSize)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = deleteContentDescription,
                    tint = MaterialTheme.colors.error,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/**
 * Card unificata per tutte le voci in elenco dell'applicazione (Clienti, Cantieri, Modelli Impianto,
 * Impianti di Cantiere, Utenti, Attività e Technical Attachments).
 *
 * Centralizza stile, bordi (`SlateBorder` / evidenziazione attiva), layout responsive con slot
 * `leadingContent`, `titleBadges`, `subtitleContent`, `trailingContent` e azioni uniformi
 * matita (`onEdit`) e cestino (`onDelete`).
 */
@Composable
fun ItemListCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    secondarySubtitle: String? = null,
    secondarySubtitleColor: Color = MaterialTheme.colors.primary,
    titleStyle: TextStyle = MaterialTheme.typography.body1.copy(fontWeight = FontWeight.SemiBold),
    titleColor: Color = Color.Unspecified,
    titleMaxLines: Int = 2,
    highlighted: Boolean = false,
    backgroundColor: Color = MaterialTheme.colors.surface,
    borderColor: Color = if (highlighted) MaterialTheme.colors.primary else SlateBorder,
    borderWidth: Dp = if (highlighted) 2.dp else 1.dp,
    cornerRadius: Dp = 8.dp,
    elevation: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    actionButtonSize: Dp = 36.dp,
    actionIconSize: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
    titleBadges: (@Composable RowScope.() -> Unit)? = null,
    subtitleContent: (@Composable ColumnScope.() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    editContentDescription: String = "Modifica",
    onDelete: (() -> Unit)? = null,
    deleteContentDescription: String = "Elimina"
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = elevation,
        backgroundColor = backgroundColor,
        border = BorderStroke(borderWidth, borderColor),
        shape = RoundedCornerShape(cornerRadius)
    ) {
        val rowModifier = if (onClick != null) {
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(contentPadding)
        } else {
            Modifier.fillMaxWidth().padding(contentPadding)
        }

        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                if (title.isNotBlank() || titleBadges != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (title.isNotBlank()) {
                            Text(
                                text = title,
                                style = titleStyle,
                                color = titleColor,
                                maxLines = titleMaxLines,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        titleBadges?.invoke(this)
                    }
                }

                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colors.secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!secondarySubtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = secondarySubtitle,
                        fontSize = 12.sp,
                        color = secondarySubtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                subtitleContent?.invoke(this)
            }

            if (trailingContent != null || onEdit != null || onDelete != null) {
                Spacer(modifier = Modifier.width(8.dp))
                ItemActionButtons(
                    buttonSize = actionButtonSize,
                    iconSize = actionIconSize,
                    extraActions = trailingContent,
                    onEdit = onEdit,
                    editContentDescription = editContentDescription,
                    onDelete = onDelete,
                    deleteContentDescription = deleteContentDescription
                )
            }
        }
    }
}

/**
 * Dialog di conferma eliminazione riusabile per tutte le entità anagrafiche e modelli.
 */
@Composable
fun ConfirmDeleteEntityDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = "Elimina"
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = MaterialTheme.colors.error,
                    contentColor = MaterialTheme.colors.onError
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
