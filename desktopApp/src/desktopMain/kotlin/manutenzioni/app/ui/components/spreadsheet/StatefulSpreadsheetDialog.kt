package manutenzioni.app.ui.components.spreadsheet

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.*

/**
 * Contratto dichiarativo per mappare una collezione di entità di dominio [Domain]
 * in righe di lavoro [Draft] editabili all'interno di [StatefulSpreadsheetDialog].
 *
 * Centralizza:
 * - Conversione bidirezionale `Domain <-> Draft`
 * - Creazione di righe vuote o duplicate con auto-incremento di sigle / codici
 * - Definizione delle colonne [SpreadsheetColumn]
 * - Validazione dell'intero set di righe e riepilogo a piè di pagina
 */
data class SpreadsheetTableSpec<Domain, Draft>(
    val title: String,
    val subtitle: String? = null,
    val confirmLabel: (validCount: Int) -> String = { count -> "Salva ($count)" },
    val emptyMessage: String = "Nessuna riga inserita. Clicca '+ Aggiungi Riga' per iniziare.",
    val allowEmptyConfirm: Boolean = false,
    val showRowIndex: Boolean = true,
    val rowKey: (index: Int, row: Draft) -> Any,
    val toDraft: (index: Int, item: Domain) -> Draft,
    val fromDraft: (row: Draft) -> Domain?,
    val isDraftBlank: (row: Draft) -> Boolean,
    val createEmptyDraft: (currentRows: List<Draft>) -> Draft,
    val duplicateDraft: (source: Draft, currentRows: List<Draft>) -> Draft,
    val columns: (currentRows: List<Draft>) -> List<SpreadsheetColumn<Draft>>,
    val validate: (currentRows: List<Draft>) -> String? = { null },
    val footerSummary: (currentRows: List<Draft>, validCount: Int) -> String = { rows, valid ->
        "Righe in griglia: ${rows.size} • Valide per il salvataggio: $valid"
    },
    val headerControls: @Composable ColumnScope.(rows: MutableList<Draft>, clearError: () -> Unit) -> Unit = { _, _ -> }
)

/**
 * Valida e converte una lista di [Draft] in entità di dominio [Domain] secondo [spec].
 * Restituisce `Result.failure(IllegalArgumentException(messaggio))` in caso di errore di validazione.
 */
fun <Domain, Draft> convertAndValidateDrafts(
    rows: List<Draft>,
    spec: SpreadsheetTableSpec<Domain, Draft>
): Result<List<Domain>> {
    val nonBlankRows = rows.filterNot { spec.isDraftBlank(it) }
    val customError = spec.validate(rows)
    if (customError != null) {
        return Result.failure(IllegalArgumentException(customError))
    }
    val converted = nonBlankRows.mapNotNull { spec.fromDraft(it) }
    if (converted.isEmpty() && !spec.allowEmptyConfirm) {
        return Result.failure(IllegalArgumentException("Compila almeno una riga valida prima di salvare."))
    }
    return Result.success(converted)
}

/**
 * Controller Composable generico che incapsula lo stato mutabile delle righe [Draft]
 * (`SnapshotStateList`, aggiunta singola `+1`, multipla `+5`, duplicazione, rimozione,
 * validazione e conversione in [Domain]) delegando il rendering one-click a [SpreadsheetCreationDialog].
 */
@Composable
fun <Domain, Draft> StatefulSpreadsheetDialog(
    initialItems: List<Domain>,
    spec: SpreadsheetTableSpec<Domain, Draft>,
    onDismiss: () -> Unit,
    onConfirm: (List<Domain>) -> Unit
) {
    val initialDraftsSnapshot = remember(initialItems) {
        if (initialItems.isNotEmpty()) {
            initialItems.mapIndexed { idx, item -> spec.toDraft(idx, item) }
        } else {
            listOf(spec.createEmptyDraft(emptyList()))
        }
    }
    val drafts = remember(initialItems) {
        mutableStateListOf<Draft>().apply {
            addAll(initialDraftsSnapshot)
        }
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    val currentSnapshot = drafts.toList()
    val hasUnsavedChanges = currentSnapshot != initialDraftsSnapshot
    val columns = remember(currentSnapshot, spec) {
        spec.columns(currentSnapshot)
    }
    val validCount = currentSnapshot
        .filterNot { spec.isDraftBlank(it) }
        .count { spec.fromDraft(it) != null }

    val canConfirm = if (spec.allowEmptyConfirm) {
        true
    } else {
        validCount > 0
    }

    SpreadsheetCreationDialog(
        title = spec.title,
        subtitle = spec.subtitle,
        rows = drafts,
        rowKey = spec.rowKey,
        columns = columns,
        onUpdateRow = { idx, updated ->
            if (idx in drafts.indices) {
                drafts[idx] = updated
                validationError = null
            }
        },
        onAddRow = {
            drafts.add(spec.createEmptyDraft(drafts.toList()))
            validationError = null
        },
        onAddMultipleRows = { count ->
            repeat(count.coerceAtLeast(1)) {
                drafts.add(spec.createEmptyDraft(drafts.toList()))
            }
            validationError = null
        },
        onDuplicateRow = { idx, row ->
            val copy = spec.duplicateDraft(row, drafts.toList())
            val insertIdx = (idx + 1).coerceIn(0, drafts.size)
            drafts.add(insertIdx, copy)
            validationError = null
        },
        onRemoveRow = { idx ->
            if (idx in drafts.indices) {
                if (drafts.size > 1 || spec.allowEmptyConfirm) {
                    drafts.removeAt(idx)
                } else {
                    drafts[0] = spec.createEmptyDraft(emptyList())
                }
                validationError = null
            }
        },
        onClearAllRows = {
            drafts.clear()
            validationError = null
        },
        clearAllLabel = "Svuota Tabella",
        showRowIndex = spec.showRowIndex,
        hasUnsavedChanges = hasUnsavedChanges,
        headerControls = {
            spec.headerControls(this, drafts) { validationError = null }
        },
        footerSummary = spec.footerSummary(currentSnapshot, validCount),
        validationError = validationError,
        confirmLabel = spec.confirmLabel(validCount),
        isConfirmEnabled = canConfirm,
        emptyMessage = spec.emptyMessage,
        onDismiss = onDismiss,
        onConfirm = {
            convertAndValidateDrafts(drafts.toList(), spec)
                .onSuccess { converted ->
                    validationError = null
                    onConfirm(converted)
                }
                .onFailure { err ->
                    validationError = err.message
                }
        }
    )
}
