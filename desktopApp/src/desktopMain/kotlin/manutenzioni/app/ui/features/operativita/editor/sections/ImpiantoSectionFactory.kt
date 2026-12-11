package manutenzioni.app.ui.features.operativita.editor.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import manutenzioni.app.ui.components.spreadsheet.MassiveGridTarget
import manutenzioni.app.ui.features.operativita.AggiungiDispositivoDialog
import manutenzioni.app.ui.features.operativita.ModificaComponenteDialog
import manutenzioni.app.ui.features.operativita.ModificaLampadaDialog
import manutenzioni.domain.model.*
import manutenzioni.domain.service.rules.Uni11224RiCatalog
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Contesto unificato passato ai [ImpiantoSectionProvider] durante il rendering di [ImpiantoEditor].
 */
data class ImpiantoSectionRenderState(
    val impianto: Impianto,
    val catalogoApprovato: List<ComponenteApprovato>,
    val isDatabaseMasterMode: Boolean = false,
    val onUpdateImpianto: (Impianto) -> Unit,
    val onOpenGrid: (MassiveGridTarget) -> Unit,
    val onCloseGrid: () -> Unit = {},
    val onEditSingleComponent: (Any) -> Unit,
    val onPersistImmediate: ((Impianto, String) -> Unit)? = null,
    val onRegistraComponenteCatalogo: ((InterruttoreBT) -> Unit)? = null,
    val onExportStandaloneTechnicalSheet: ((Impianto) -> Unit)? = null
)

/**
 * Callback contestuali per i controlli rapidi inline nella vista Cantiere ([CantiereImpiantiTab]).
 */
data class CantiereInlineSectionCallbacks(
    val onUpdateMqtSwitchType: ((String, MqtSwitchType) -> Unit)? = null,
    val onUpdateEmergenzaSiglaDocumentale: ((String, EmergenzaSiglaDoc) -> Unit)? = null,
    val onPersistImpiantoUpdate: ((Impianto, String) -> Unit)? = null
)

/**
 * Provider registrabile secondo l'Open-Closed Principle per fornire:
 * 1. La sezione specifica dentro l'editor impianto
 * 2. L'Alert Dialog di modifica puntuale del singolo componente
 * 3. Eventuali controlli rapidi inline nella scheda di cantiere
 */
interface ImpiantoSectionProvider {
    val priority: Int get() = 0

    fun supportsEditor(impianto: Impianto): Boolean = false

    fun supportsSingleItemDialog(item: Any, impianto: Impianto): Boolean = false

    fun supportsCantiereInlineControls(impianto: Impianto): Boolean = false

    @Composable
    fun RenderEditorSection(state: ImpiantoSectionRenderState) {}

    @Composable
    fun RenderSingleItemDialog(item: Any, state: ImpiantoSectionRenderState, onDismiss: () -> Unit) {}

    @Composable
    fun RenderCantiereInlineControls(impianto: Impianto, callbacks: CantiereInlineSectionCallbacks) {}
}

/**
 * Contratto Factory per il dispatch polimorfico delle sezioni UI e dei dialog singoli per impianto.
 */
interface ImpiantoSectionFactory {
    fun providersForEditor(impianto: Impianto): List<ImpiantoSectionProvider>

    fun supportsCantiereInlineControls(impianto: Impianto): Boolean

    @Composable
    fun RenderSingleItemDialog(item: Any?, state: ImpiantoSectionRenderState, onDismiss: () -> Unit)

    @Composable
    fun RenderCantiereInlineControls(impianto: Impianto, callbacks: CantiereInlineSectionCallbacks)
}

/**
 * Factory thread-safe a registro (OCP) per sezioni editor, Alert singoli e controlli rapidi cantiere.
 */
class DefaultImpiantoSectionFactory(
    customProviders: List<ImpiantoSectionProvider>? = null
) : ImpiantoSectionFactory {

    private val providers = CopyOnWriteArrayList<ImpiantoSectionProvider>(
        customProviders ?: createDefaultProviders()
    )

    fun registerProvider(provider: ImpiantoSectionProvider) {
        providers.add(provider)
    }

    fun resetToDefaults() {
        providers.clear()
        providers.addAll(createDefaultProviders())
    }

    override fun providersForEditor(impianto: Impianto): List<ImpiantoSectionProvider> =
        providers.sortedByDescending { it.priority }.filter { it.supportsEditor(impianto) }

    override fun supportsCantiereInlineControls(impianto: Impianto): Boolean =
        providers.any { it.supportsCantiereInlineControls(impianto) }

    @Composable
    override fun RenderSingleItemDialog(
        item: Any?,
        state: ImpiantoSectionRenderState,
        onDismiss: () -> Unit
    ) {
        if (item == null) return
        val provider = providers
            .sortedByDescending { it.priority }
            .firstOrNull { it.supportsSingleItemDialog(item, state.impianto) }
            ?: return
        provider.RenderSingleItemDialog(item = item, state = state, onDismiss = onDismiss)
    }

    @Composable
    override fun RenderCantiereInlineControls(
        impianto: Impianto,
        callbacks: CantiereInlineSectionCallbacks
    ) {
        providers
            .sortedByDescending { it.priority }
            .filter { it.supportsCantiereInlineControls(impianto) }
            .forEach { provider ->
                provider.RenderCantiereInlineControls(impianto = impianto, callbacks = callbacks)
            }
    }

    companion object {
        fun createDefaultProviders(): List<ImpiantoSectionProvider> = listOf(
            QuadroMqtSectionProvider(),
            QuadroBtSectionProvider(),
            EmergenzaSectionProvider(),
            AntincendioSectionProvider()
        )

        val shared: DefaultImpiantoSectionFactory by lazy {
            DefaultImpiantoSectionFactory()
        }
    }
}

private class QuadroMqtSectionProvider : ImpiantoSectionProvider {
    override fun supportsEditor(impianto: Impianto): Boolean = impianto is QuadroMQT

    override fun supportsCantiereInlineControls(impianto: Impianto): Boolean = impianto is QuadroMQT

    @Composable
    override fun RenderEditorSection(state: ImpiantoSectionRenderState) {
        val mqt = state.impianto as? QuadroMQT ?: return
        QuadroMqtEditorSection(
            tipoInterruttore = mqt.tipoInterruttore ?: MqtSwitchType.SF6,
            onTipoInterruttoreChange = { nextSwitch ->
                state.onUpdateImpianto(mqt.withTipoInterruttore(nextSwitch))
            }
        )
    }

    @Composable
    override fun RenderCantiereInlineControls(
        impianto: Impianto,
        callbacks: CantiereInlineSectionCallbacks
    ) {
        val mqt = impianto as? QuadroMQT ?: return
        Text(
            text = "Tecnologia Interruttore MT:",
            style = MaterialTheme.typography.caption,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colors.primary,
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MqtSwitchType.values().forEach { st ->
                val applyChange: () -> Unit = {
                    if (callbacks.onUpdateMqtSwitchType != null) {
                        callbacks.onUpdateMqtSwitchType.invoke(mqt.id, st)
                    } else {
                        callbacks.onPersistImpiantoUpdate?.invoke(
                            mqt.withTipoInterruttore(st),
                            "✓ Tecnologia interruttore MT aggiornata a ${st.label}"
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { applyChange() }
                ) {
                    RadioButton(
                        selected = (mqt.tipoInterruttore ?: MqtSwitchType.SF6) == st,
                        onClick = applyChange,
                        colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colors.primary),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(st.label, fontSize = 12.sp)
                }
            }
        }
    }
}

private class QuadroBtSectionProvider : ImpiantoSectionProvider {
    override fun supportsEditor(impianto: Impianto): Boolean = impianto is QuadroBT

    override fun supportsSingleItemDialog(item: Any, impianto: Impianto): Boolean =
        impianto is QuadroBT && item is InterruttoreBT

    @Composable
    override fun RenderEditorSection(state: ImpiantoSectionRenderState) {
        val quadro = state.impianto as? QuadroBT ?: return
        QuadroBtEditorSection(
            quadro = quadro,
            interruttori = quadro.listaInterruttori,
            onInterruttoriChange = { updatedList ->
                state.onUpdateImpianto(quadro.copy(listaInterruttori = updatedList))
            },
            catalogoApprovato = state.catalogoApprovato,
            onOpenGrid = {
                state.onOpenGrid(
                    MassiveGridTarget.QuadroBtInterruttori(
                        quadro = quadro,
                        interruttori = quadro.listaInterruttori,
                        onConfirm = { nuoviInterruttori ->
                            val updatedQuadro = quadro.copy(listaInterruttori = nuoviInterruttori)
                            state.onUpdateImpianto(updatedQuadro)
                            state.onPersistImmediate?.invoke(
                                updatedQuadro,
                                "✓ Aggiornati ${nuoviInterruttori.size} interruttori in ${updatedQuadro.siglaCartiglio}"
                            )
                            state.onCloseGrid()
                        }
                    )
                )
            },
            onEditInterruttore = { state.onEditSingleComponent(it) },
            onPersistImmediate = { updatedQuadro, msg ->
                state.onPersistImmediate?.invoke(updatedQuadro, msg)
            },
            onRegistraComponenteCatalogo = state.onRegistraComponenteCatalogo,
            onExportStandalonePdf = {
                state.onExportStandaloneTechnicalSheet?.invoke(quadro)
            }
        )
    }

    @Composable
    override fun RenderSingleItemDialog(
        item: Any,
        state: ImpiantoSectionRenderState,
        onDismiss: () -> Unit
    ) {
        val quadro = state.impianto as? QuadroBT ?: return
        val interruttore = item as? InterruttoreBT ?: return
        ModificaComponenteDialog(
            quadro = quadro,
            interruttore = interruttore,
            onDismiss = onDismiss,
            onConferma = { interruttoreAggiornato ->
                val updatedList = quadro.listaInterruttori.map {
                    if (it.id == interruttoreAggiornato.id) interruttoreAggiornato else it
                }
                val updatedQuadro = quadro.copy(listaInterruttori = updatedList)
                state.onUpdateImpianto(updatedQuadro)
                state.onPersistImmediate?.invoke(
                    updatedQuadro,
                    "✓ Componente '${interruttoreAggiornato.nome}' aggiornato"
                )
                onDismiss()
            }
        )
    }
}

private class EmergenzaSectionProvider : ImpiantoSectionProvider {
    override fun supportsEditor(impianto: Impianto): Boolean = impianto is ImpiantoEmergenza

    override fun supportsSingleItemDialog(item: Any, impianto: Impianto): Boolean =
        impianto is ImpiantoEmergenza && item is LampadaEmergenza

    override fun supportsCantiereInlineControls(impianto: Impianto): Boolean = impianto is ImpiantoEmergenza

    @Composable
    override fun RenderEditorSection(state: ImpiantoSectionRenderState) {
        val emergenza = state.impianto as? ImpiantoEmergenza ?: return
        EmergenzaEditorSection(
            currentEmergenza = emergenza,
            lampade = emergenza.listaLampade,
            onLampadeChange = { updatedList ->
                state.onUpdateImpianto(emergenza.copy(listaLampade = updatedList))
            },
            codIntervento = emergenza.codIntervento,
            onOpenGrid = {
                state.onOpenGrid(
                    MassiveGridTarget.EmergenzaLampade(
                        impianto = emergenza,
                        lampade = emergenza.listaLampade,
                        onConfirm = { nuoveLampade ->
                            val updatedEmergenza = emergenza.copy(listaLampade = nuoveLampade)
                            state.onUpdateImpianto(updatedEmergenza)
                            state.onPersistImmediate?.invoke(
                                updatedEmergenza,
                                "✓ Aggiornate ${nuoveLampade.size} lampade in ${updatedEmergenza.siglaCartiglio}"
                            )
                            state.onCloseGrid()
                        }
                    )
                )
            },
            onEditLampada = { state.onEditSingleComponent(it) },
            onPersistImmediate = { updatedEmergenza, msg ->
                state.onPersistImmediate?.invoke(updatedEmergenza, msg)
            },
            onExportStandalonePdf = {
                state.onExportStandaloneTechnicalSheet?.invoke(emergenza)
            }
        )
    }

    @Composable
    override fun RenderSingleItemDialog(
        item: Any,
        state: ImpiantoSectionRenderState,
        onDismiss: () -> Unit
    ) {
        val emergenza = state.impianto as? ImpiantoEmergenza ?: return
        val lampada = item as? LampadaEmergenza ?: return
        ModificaLampadaDialog(
            impianto = emergenza,
            lampada = lampada,
            onDismiss = onDismiss,
            onConferma = { lampadaAggiornata ->
                val updatedList = emergenza.listaLampade.map {
                    if (it.id == lampadaAggiornata.id) lampadaAggiornata else it
                }
                val updatedEmergenza = emergenza.copy(listaLampade = updatedList)
                state.onUpdateImpianto(updatedEmergenza)
                val label = lampadaAggiornata.sigla.ifBlank { lampadaAggiornata.modello }
                state.onPersistImmediate?.invoke(
                    updatedEmergenza,
                    "✓ Lampada '$label' modificata con successo"
                )
                onDismiss()
            }
        )
    }

    @Composable
    override fun RenderCantiereInlineControls(
        impianto: Impianto,
        callbacks: CantiereInlineSectionCallbacks
    ) {
        val emergenza = impianto as? ImpiantoEmergenza ?: return
        Text(
            text = "Sigla Documentale:",
            style = MaterialTheme.typography.caption,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colors.primary,
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmergenzaSiglaDoc.values().forEach { sigla ->
                val applyChange: () -> Unit = {
                    if (callbacks.onUpdateEmergenzaSiglaDocumentale != null) {
                        callbacks.onUpdateEmergenzaSiglaDocumentale.invoke(emergenza.id, sigla)
                    } else {
                        callbacks.onPersistImpiantoUpdate?.invoke(
                            emergenza.withSiglaDocumentale(sigla),
                            "✓ Sigla documentale aggiornata a ${sigla.codIntervento}"
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { applyChange() }
                ) {
                    RadioButton(
                        selected = emergenza.siglaDocumentale == sigla,
                        onClick = applyChange,
                        colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colors.primary),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(sigla.displayLabel, fontSize = 12.sp)
                }
            }
        }
    }
}

private class AntincendioSectionProvider : ImpiantoSectionProvider {
    override fun supportsEditor(impianto: Impianto): Boolean = impianto is RilevazioneAntincendio

    override fun supportsSingleItemDialog(item: Any, impianto: Impianto): Boolean =
        impianto is RilevazioneAntincendio && item is DispositivoRilevazione

    @Composable
    override fun RenderEditorSection(state: ImpiantoSectionRenderState) {
        val ri = state.impianto as? RilevazioneAntincendio ?: return
        AntincendioEditorSection(
            impianto = ri,
            onImpiantoConfigChange = { updatedConfig ->
                val verbaleChanged = updatedConfig.tipoVerbale != ri.tipoVerbale
                val nextAttivita = if (verbaleChanged) {
                    when (updatedConfig.tipoVerbale) {
                        TipoVerbaleRi.VERIFICA_INIZIALE_A -> Uni11224RiCatalog.LISTA_A3_CONTROLLI_SISTEMA
                        TipoVerbaleRi.VERIFICA_PERIODICA_B -> Uni11224RiCatalog.LISTA_B2_VERIFICA_PERIODICA_SISTEMA
                    }
                } else {
                    updatedConfig.listaAttivita
                }
                state.onUpdateImpianto(updatedConfig.copy(listaAttivita = nextAttivita))
            },
            dispositivi = ri.listaDispositivi,
            onDispositiviChange = { updatedDispositivi ->
                state.onUpdateImpianto(ri.copy(listaDispositivi = updatedDispositivi))
            },
            onOpenGrid = {
                state.onOpenGrid(
                    MassiveGridTarget.AntincendioDispositivi(
                        dispositivi = ri.listaDispositivi,
                        tipiRivelatore = ri.tipiRivelatoreEffettivi,
                        tipiModulo = ri.tipiModuloEffettivi,
                        onConfirm = { listaAggiornata ->
                            val updatedRi = ri.copy(listaDispositivi = listaAggiornata)
                            state.onUpdateImpianto(updatedRi)
                            state.onPersistImmediate?.invoke(
                                updatedRi,
                                "✓ Aggiornati ${listaAggiornata.size} componenti in Rilevazione Incendi"
                            )
                            state.onCloseGrid()
                        }
                    )
                )
            },
            onEditDispositivo = { disp -> state.onEditSingleComponent(disp) },
            onExportStandalonePdf = {
                state.onExportStandaloneTechnicalSheet?.invoke(ri)
            },
            canManageTipiCatalogo = state.isDatabaseMasterMode
        )
    }

    @Composable
    override fun RenderSingleItemDialog(
        item: Any,
        state: ImpiantoSectionRenderState,
        onDismiss: () -> Unit
    ) {
        val ri = state.impianto as? RilevazioneAntincendio ?: return
        val dispositivo = item as? DispositivoRilevazione ?: return
        AggiungiDispositivoDialog(
            dispositivoIniziale = dispositivo,
            dispositiviEsistenti = ri.listaDispositivi,
            tipiRivelatoreDisponibili = ri.tipiRivelatoreEffettivi,
            tipiModuloDisponibili = ri.tipiModuloEffettivi,
            onDismiss = onDismiss,
            onConfirm = { dispSalvato ->
                val updatedList = ri.listaDispositivi.map {
                    if (it.id == dispSalvato.id) dispSalvato else it
                }
                val updatedRi = ri.copy(listaDispositivi = updatedList)
                state.onUpdateImpianto(updatedRi)
                state.onPersistImmediate?.invoke(
                    updatedRi,
                    "✓ Dispositivo '${dispSalvato.indirizzo}' aggiornato"
                )
                onDismiss()
            }
        )
    }
}
