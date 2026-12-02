package manutenzioni.app.ui.features.operativita.editor.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import manutenzioni.app.ui.components.SiglaCloneHelper
import manutenzioni.app.ui.components.spreadsheet.SpreadsheetColumn
import manutenzioni.app.ui.components.spreadsheet.SpreadsheetTableSpec
import manutenzioni.app.ui.components.spreadsheet.StatefulSpreadsheetDialog
import manutenzioni.domain.model.Attivita
import manutenzioni.domain.model.ImpiantoCodici
import manutenzioni.domain.model.Periodo
import manutenzioni.domain.model.TipoPeriodo
import java.util.UUID

data class AttivitaDraft(
    val id: String = UUID.randomUUID().toString(),
    val nAttivita: Int? = 1,
    val tipoAttivita: String = "",
    val zona: String = "",
    val descrizione: String = "",
    val tipoPeriodo: TipoPeriodo = TipoPeriodo.A,
    val valorePeriodo: Int? = 1,
    val obbligatoria: Boolean = true,
    val notaPrecompilata: String = "",
    val targetImpiantoCod: String = "",
    val visibile: Boolean = true,
    val componentRef: String? = null
)

fun buildAttivitaTableSpec(
    codIntervento: String = "",
    nomeImpianto: String = "Impianto",
    isGlobalTemplate: Boolean = false,
    allowEmptyConfirm: Boolean = true
): SpreadsheetTableSpec<Attivita, AttivitaDraft> {
    val isRi = ImpiantoCodici.isAntincendio(codIntervento)
    val defaultPeriodo = if (isRi) Periodo(TipoPeriodo.M, 6) else Periodo(TipoPeriodo.A, 1)
    val contextLabel = if (isGlobalTemplate) "Template Database Master" else "Configurazione Cantiere"
    val plantHeader = listOf(codIntervento.trim(), nomeImpianto.trim())
        .filter { it.isNotBlank() }
        .joinToString(" — ")
        .ifBlank { "Impianto" }

    return SpreadsheetTableSpec(
        title = "GESTIONE TABELLARE ATTIVITÀ DI MANUTENZIONE ($plantHeader)",
        subtitle = "$contextLabel — Inserimento, modifica e pulizia righe con 1 click per descrizioni, zone, frequenze e note operative",
        confirmLabel = { count -> "Salva Attività ($count)" },
        allowEmptyConfirm = allowEmptyConfirm,
        showRowIndex = false,
        rowKey = { _, row -> row.id },
        toDraft = { index, att ->
            AttivitaDraft(
                nAttivita = if (att.nAttivita > 0) att.nAttivita else index + 1,
                tipoAttivita = att.tipoAttivita.orEmpty(),
                zona = att.zona.orEmpty(),
                descrizione = att.descrizione.orEmpty(),
                tipoPeriodo = att.frequenza.tipo,
                valorePeriodo = att.frequenza.valore.coerceAtLeast(1),
                obbligatoria = att.obbligatoria,
                notaPrecompilata = att.notaPrecompilata.orEmpty(),
                targetImpiantoCod = att.targetImpiantoCod.orEmpty(),
                visibile = att.visibile,
                componentRef = att.componentRef
            )
        },
        isDraftBlank = { row ->
            row.descrizione.isBlank() &&
                row.notaPrecompilata.isBlank() &&
                row.targetImpiantoCod.isBlank()
        },
        fromDraft = { row ->
            val valFreq = row.valorePeriodo
            if (row.descrizione.isBlank() || valFreq == null || valFreq !in 1..120) {
                null
            } else {
                Attivita(
                    nAttivita = (row.nAttivita ?: 1).coerceAtLeast(1),
                    tipoAttivita = row.tipoAttivita.trim().ifBlank { "Controllo" },
                    zona = row.zona.trim().ifBlank { null },
                    descrizione = row.descrizione.trim(),
                    frequenza = Periodo(row.tipoPeriodo, valFreq),
                    visibile = row.visibile,
                    componentRef = row.componentRef,
                    targetImpiantoCod = row.targetImpiantoCod.trim().uppercase().ifBlank { null },
                    obbligatoria = row.obbligatoria,
                    notaPrecompilata = row.notaPrecompilata.trim().ifBlank { null }
                )
            }
        },
        createEmptyDraft = { currentRows ->
            val nextNum = (currentRows.mapNotNull { it.nAttivita }.maxOrNull() ?: currentRows.size) + 1
            val lastRow = currentRows.lastOrNull()
            val nextTipo = if (lastRow != null && lastRow.tipoAttivita.any { it.isDigit() }) {
                SiglaCloneHelper.findNextSiglaForClone(
                    baseSigla = lastRow.tipoAttivita,
                    existingSigle = currentRows.map { it.tipoAttivita },
                    defaultPrefix = ""
                )
            } else {
                lastRow?.tipoAttivita?.ifBlank { "Controllo" } ?: "Controllo"
            }
            AttivitaDraft(
                nAttivita = nextNum,
                tipoAttivita = nextTipo,
                zona = lastRow?.zona.orEmpty(),
                tipoPeriodo = lastRow?.tipoPeriodo ?: defaultPeriodo.tipo,
                valorePeriodo = lastRow?.valorePeriodo ?: defaultPeriodo.valore,
                obbligatoria = lastRow?.obbligatoria ?: true
            )
        },
        duplicateDraft = { source, currentRows ->
            val nextNum = (currentRows.mapNotNull { it.nAttivita }.maxOrNull() ?: currentRows.size) + 1
            val nextTipo = if (source.tipoAttivita.any { it.isDigit() }) {
                SiglaCloneHelper.findNextSiglaForClone(
                    baseSigla = source.tipoAttivita,
                    existingSigle = currentRows.map { it.tipoAttivita },
                    defaultPrefix = ""
                )
            } else {
                source.tipoAttivita
            }
            source.copy(
                id = UUID.randomUUID().toString(),
                nAttivita = nextNum,
                tipoAttivita = nextTipo
            )
        },
        columns = { _ ->
            listOf(
                SpreadsheetColumn.NumericInt(
                    header = "N.",
                    weight = 0.06f,
                    range = 1..999,
                    placeholder = "1",
                    getter = { it.nAttivita },
                    setter = { row, num -> row.copy(nAttivita = num) },
                    isError = { it.nAttivita == null || it.nAttivita !in 1..999 }
                ),
                SpreadsheetColumn.Text(
                    header = "Tipo / Rif.",
                    weight = 0.11f,
                    placeholder = "es. Controllo / B.2.1",
                    getter = { it.tipoAttivita },
                    setter = { row, v -> row.copy(tipoAttivita = v) }
                ),
                SpreadsheetColumn.Text(
                    header = "Zona / Componente",
                    weight = 0.13f,
                    placeholder = "es. Centrale / Quadro",
                    getter = { it.zona },
                    setter = { row, v -> row.copy(zona = v) }
                ),
                SpreadsheetColumn.Text(
                    header = "Descrizione Attività *",
                    weight = 0.27f,
                    placeholder = "Inserisci la descrizione della verifica periodica...",
                    getter = { it.descrizione },
                    setter = { row, v -> row.copy(descrizione = v) },
                    isError = {
                        it.descrizione.isBlank() &&
                            (it.notaPrecompilata.isNotBlank() || it.targetImpiantoCod.isNotBlank())
                    }
                ),
                SpreadsheetColumn.Dropdown(
                    header = "Unità Freq.",
                    weight = 0.09f,
                    options = listOf(TipoPeriodo.M, TipoPeriodo.A),
                    optionLabel = { if (it == TipoPeriodo.M) "Mesi (M)" else "Anni (A)" },
                    getter = { it.tipoPeriodo },
                    setter = { row, opt -> row.copy(tipoPeriodo = opt) }
                ),
                SpreadsheetColumn.NumericInt(
                    header = "Val. Freq. *",
                    weight = 0.07f,
                    range = 1..120,
                    placeholder = "1..12",
                    getter = { it.valorePeriodo },
                    setter = { row, num -> row.copy(valorePeriodo = num) },
                    isError = { it.valorePeriodo == null || it.valorePeriodo !in 1..120 }
                ),
                SpreadsheetColumn.Dropdown(
                    header = "Obblig.",
                    weight = 0.07f,
                    options = listOf(true, false),
                    optionLabel = { if (it) "Sì (X)" else "No" },
                    getter = { it.obbligatoria },
                    setter = { row, opt -> row.copy(obbligatoria = opt) }
                ),
                SpreadsheetColumn.Text(
                    header = "Nota Precompilata",
                    weight = 0.12f,
                    placeholder = "Opzionale",
                    getter = { it.notaPrecompilata },
                    setter = { row, v -> row.copy(notaPrecompilata = v) }
                ),
                SpreadsheetColumn.Text(
                    header = "Target Imp.",
                    weight = 0.08f,
                    placeholder = "es. CAB, GE",
                    uppercase = true,
                    getter = { it.targetImpiantoCod },
                    setter = { row, v -> row.copy(targetImpiantoCod = v) }
                )
            )
        },
        validate = { rows ->
            var errorMsg: String? = null
            for ((idx, row) in rows.withIndex()) {
                val isBlank = row.descrizione.isBlank() &&
                    row.notaPrecompilata.isBlank() &&
                    row.targetImpiantoCod.isBlank()
                if (isBlank) continue
                if (row.descrizione.isBlank()) {
                    errorMsg = "Riga ${idx + 1}: la Descrizione dell'attività è obbligatoria."
                    break
                }
                val freqVal = row.valorePeriodo
                if (freqVal == null || freqVal !in 1..120) {
                    errorMsg = "Riga ${idx + 1}: il valore della frequenza deve essere tra 1 e 120."
                    break
                }
            }
            errorMsg
        }
    )
}

@Composable
fun MassiveAttivitaSpreadsheetDialog(
    codIntervento: String,
    nomeImpianto: String,
    isGlobalTemplate: Boolean = false,
    attivitaEsistenti: List<Attivita>,
    onDismiss: () -> Unit,
    onConfirm: (List<Attivita>) -> Unit
) {
    val spec = remember(codIntervento, nomeImpianto, isGlobalTemplate) {
        buildAttivitaTableSpec(
            codIntervento = codIntervento,
            nomeImpianto = nomeImpianto,
            isGlobalTemplate = isGlobalTemplate,
            allowEmptyConfirm = true
        )
    }

    StatefulSpreadsheetDialog(
        initialItems = attivitaEsistenti,
        spec = spec,
        onDismiss = onDismiss,
        onConfirm = { updatedList ->
            val renumbered = updatedList.mapIndexed { idx, att ->
                att.copy(nAttivita = if (att.nAttivita > 0) att.nAttivita else idx + 1)
            }
            onConfirm(renumbered)
        }
    )
}
