package manutenzioni.app.ui.features.operativita.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import manutenzioni.app.ui.components.spreadsheet.DefaultMassiveGridDialogFactory
import manutenzioni.app.ui.components.spreadsheet.MassiveGridDialogFactory
import manutenzioni.app.ui.components.spreadsheet.MassiveGridTarget
import manutenzioni.app.ui.features.operativita.editor.components.AttivitaCard
import manutenzioni.app.ui.features.operativita.editor.components.ModificaAttivitaDialog
import manutenzioni.app.ui.features.operativita.editor.sections.*
import manutenzioni.domain.model.*
import manutenzioni.domain.service.DefaultImpiantoFactory
import manutenzioni.domain.service.ImpiantoFactory

@Composable
fun ImpiantoEditor(
    @Suppress("UNUSED_PARAMETER") componentiStandard: List<ComponenteStandard> = emptyList(),
    impianto: Impianto,
    isNew: Boolean = impianto.codIntervento.isBlank(),
    isReadOnlyAdminFields: Boolean = false,
    catalogoApprovato: List<ComponenteApprovato> = emptyList(),
    gridDialogFactory: MassiveGridDialogFactory = DefaultMassiveGridDialogFactory.shared,
    sectionFactory: ImpiantoSectionFactory = DefaultImpiantoSectionFactory.shared,
    impiantoFactory: ImpiantoFactory = DefaultImpiantoFactory.shared,
    onPersistImpiantoImmediate: ((Impianto, String) -> Unit)? = null,
    onRegistraComponenteCatalogo: ((InterruttoreBT) -> Unit)? = null,
    onExportStandaloneTechnicalSheet: ((Impianto) -> Unit)? = null,
    onSave: (Impianto, Boolean) -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeMassiveGrid by remember { mutableStateOf<MassiveGridTarget?>(null) }
    var singleComponentInModifica by remember { mutableStateOf<Any?>(null) }
    var attivitaInModificaIndex by remember { mutableStateOf<Int?>(null) }

    var editingImpianto by remember(impianto) {
        mutableStateOf(impiantoFactory.normalize(impianto))
    }
    var codIntervento by remember(impianto) { mutableStateOf(impianto.codIntervento) }
    var nomeCompleto by remember(impianto) { mutableStateOf(impianto.nomeCompleto) }
    var premessa by remember(impianto) { mutableStateOf(impianto.premessa ?: "") }
    var noteSpecifiche by remember(impianto) { mutableStateOf(impianto.noteSpecifiche ?: "") }

    var propagaModifiche by remember { mutableStateOf(false) }
    var codInterventoError by remember { mutableStateOf(false) }
    var nomeCompletoError by remember { mutableStateOf(false) }

    val sectionRenderState = ImpiantoSectionRenderState(
        impianto = editingImpianto,
        catalogoApprovato = catalogoApprovato,
        onUpdateImpianto = { updated ->
            editingImpianto = updated
            codIntervento = updated.codIntervento
            nomeCompleto = updated.nomeCompleto
            premessa = updated.premessa ?: ""
            noteSpecifiche = updated.noteSpecifiche ?: ""
        },
        onOpenGrid = { target -> activeMassiveGrid = target },
        onCloseGrid = { activeMassiveGrid = null },
        onEditSingleComponent = { item -> singleComponentInModifica = item },
        onPersistImmediate = onPersistImpiantoImmediate,
        onRegistraComponenteCatalogo = onRegistraComponenteCatalogo,
        onExportStandaloneTechnicalSheet = onExportStandaloneTechnicalSheet
    )

    // Dispatch polimorfico via Factory per Alert singolo componente
    sectionFactory.RenderSingleItemDialog(
        item = singleComponentInModifica,
        state = sectionRenderState,
        onDismiss = { singleComponentInModifica = null }
    )

    // Dispatch polimorfico via Factory per tutte le viste tabellari unificate
    gridDialogFactory.Show(
        target = activeMassiveGrid,
        onDismiss = { activeMassiveGrid = null }
    )

    val editIndex = attivitaInModificaIndex
    val attivitaToEdit = editIndex?.let { editingImpianto.listaAttivita.getOrNull(it) }
    if (editIndex != null && attivitaToEdit != null) {
        ModificaAttivitaDialog(
            numeroAttivita = if (attivitaToEdit.nAttivita > 0) attivitaToEdit.nAttivita else editIndex + 1,
            attivita = attivitaToEdit,
            onDismiss = { attivitaInModificaIndex = null },
            onConfirm = { updated ->
                val nextList = editingImpianto.listaAttivita.toMutableList().also { it[editIndex] = updated }
                editingImpianto = editingImpianto.copyWithBasicParams(listaAttivita = nextList)
                attivitaInModificaIndex = null
            }
        )
    }

    val sectionProviders = remember(editingImpianto, sectionFactory) {
        sectionFactory.providersForEditor(editingImpianto)
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            GeneralEditorSection(
                codIntervento = codIntervento,
                onCodInterventoChange = { nextCod ->
                    codIntervento = nextCod
                    codInterventoError = false
                    editingImpianto = impiantoFactory.createFromBasicParams(
                        base = editingImpianto,
                        codIntervento = nextCod,
                        nomeCompleto = nomeCompleto,
                        premessa = premessa.ifBlank { null },
                        noteSpecifiche = noteSpecifiche.ifBlank { null }
                    )
                },
                nomeCompleto = nomeCompleto,
                onNomeCompletoChange = { nextNome ->
                    nomeCompleto = nextNome
                    nomeCompletoError = false
                    editingImpianto = editingImpianto.copyWithBasicParams(nomeCompleto = nextNome)
                },
                premessa = premessa,
                onPremessaChange = { nextPrem ->
                    premessa = nextPrem
                    editingImpianto = editingImpianto.copyWithBasicParams(premessa = nextPrem.ifBlank { null })
                },
                siglaQuadro = (editingImpianto as? QuadroBT)?.sigla ?: "",
                onSiglaQuadroChange = { nextSigla ->
                    val q = editingImpianto as? QuadroBT
                    if (q != null) editingImpianto = q.copy(sigla = nextSigla)
                },
                descrizioneQuadro = (editingImpianto as? QuadroBT)?.descrizioneQuadro ?: "",
                onDescrizioneQuadroChange = { nextDesc ->
                    val q = editingImpianto as? QuadroBT
                    if (q != null) editingImpianto = q.copy(descrizioneQuadro = nextDesc)
                },
                isQuadro = editingImpianto.isQuadro,
                isEmergenza = editingImpianto.isEmergenza,
                isNew = isNew,
                isReadOnlyAdminFields = isReadOnlyAdminFields,
                codInterventoError = codInterventoError,
                nomeCompletoError = nomeCompletoError,
                propagaModifiche = propagaModifiche,
                onPropagaModificheChange = { propagaModifiche = it },
                onSaveClick = {
                    val hasError = codIntervento.isBlank() || nomeCompleto.isBlank()
                    codInterventoError = codIntervento.isBlank()
                    nomeCompletoError = nomeCompleto.isBlank()
                    if (!hasError) {
                        val trimmedBase = when (val curr = editingImpianto) {
                            is QuadroBT -> curr.copy(
                                sigla = curr.sigla.trim(),
                                descrizioneQuadro = curr.descrizioneQuadro.trim()
                            )
                            else -> curr
                        }
                        val updated = impiantoFactory.createFromBasicParams(
                            base = trimmedBase,
                            codIntervento = codIntervento.trim().uppercase(),
                            nomeCompleto = nomeCompleto.trim(),
                            premessa = premessa.ifBlank { null },
                            listaAttivita = editingImpianto.listaAttivita,
                            quantita = 1,
                            noteSpecifiche = noteSpecifiche.ifBlank { null }
                        )
                        onSave(updated, propagaModifiche)
                    }
                },
                onCancelClick = onCancel
            )
        }

        // Sezioni specializzate risolte dinamicamente via ImpiantoSectionFactory (OCP)
        items(sectionProviders, key = { it::class.qualifiedName ?: it.hashCode() }) { provider ->
            provider.RenderEditorSection(state = sectionRenderState)
        }

        // Sezione Attività (header unificato: apre direttamente la tabella pre-caricata via Factory)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attività di Manutenzione (${editingImpianto.listaAttivita.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colors.primary
                )
                Button(
                    onClick = {
                        activeMassiveGrid = MassiveGridTarget.AttivitaImpianto(
                            codIntervento = codIntervento,
                            nomeImpianto = nomeCompleto,
                            isGlobalTemplate = !isReadOnlyAdminFields,
                            attivita = editingImpianto.listaAttivita,
                            onConfirm = { nuoveAttivita ->
                                editingImpianto = editingImpianto.copyWithBasicParams(listaAttivita = nuoveAttivita)
                                activeMassiveGrid = null
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = MaterialTheme.colors.primary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Gestisci Attività in Tabella", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            if (editingImpianto.listaAttivita.isEmpty()) {
                Text(
                    text = "Nessuna attività presente. Clicca 'Gestisci Attività in Tabella' per inserirle.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    editingImpianto.listaAttivita.forEachIndexed { index, att ->
                        AttivitaCard(
                            numeroAttivita = if (att.nAttivita > 0) att.nAttivita else index + 1,
                            attivita = att,
                            onEdit = { attivitaInModificaIndex = index },
                            onDelete = {
                                val nextList = editingImpianto.listaAttivita.toMutableList().also { it.removeAt(index) }
                                editingImpianto = editingImpianto.copyWithBasicParams(listaAttivita = nextList)
                            }
                        )
                    }
                }
            }
        }
    }
}
