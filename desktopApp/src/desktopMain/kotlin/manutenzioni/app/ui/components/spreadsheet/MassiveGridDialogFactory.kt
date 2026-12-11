package manutenzioni.app.ui.components.spreadsheet

import androidx.compose.runtime.Composable
import manutenzioni.app.ui.features.operativita.MassiveDispositivoAntincendioDialog
import manutenzioni.app.ui.features.operativita.MassiveInterruttoreSpreadsheetDialog
import manutenzioni.app.ui.features.operativita.MassiveLampadaSpreadsheetDialog
import manutenzioni.app.ui.features.operativita.MassiveQuadroCreationDialog
import manutenzioni.app.ui.features.operativita.editor.components.MassiveAttivitaSpreadsheetDialog
import manutenzioni.domain.model.Attivita
import manutenzioni.domain.model.DispositivoRilevazione
import manutenzioni.domain.model.Impianto
import manutenzioni.domain.model.ImpiantoEmergenza
import manutenzioni.domain.model.InterruttoreBT
import manutenzioni.domain.model.LampadaEmergenza
import manutenzioni.domain.model.QuadroBT
import manutenzioni.domain.model.TipoModuloAntincendio
import manutenzioni.domain.model.TipoRivelatore
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.reflect.KClass

/**
 * Richiesta polimorfica di apertura di una tabella spreadsheet.
 * È un'interfaccia aperta (non `sealed`) così da permettere l'estensione a nuovi impianti
 * secondo l'Open-Closed Principle senza modificare i chiamanti o il motore tabella.
 */
interface MassiveGridTarget {

    data class QuadroBtInterruttori(
        val quadro: QuadroBT,
        val interruttori: List<InterruttoreBT> = quadro.listaInterruttori,
        val onConfirm: (List<InterruttoreBT>) -> Unit
    ) : MassiveGridTarget

    data class EmergenzaLampade(
        val impianto: ImpiantoEmergenza,
        val lampade: List<LampadaEmergenza> = impianto.listaLampade,
        val onConfirm: (List<LampadaEmergenza>) -> Unit
    ) : MassiveGridTarget

    data class AntincendioDispositivi(
        val dispositivi: List<DispositivoRilevazione>,
        val cantiereNome: String? = null,
        val tipiRivelatore: List<String> = TipoRivelatore.DEFAULT_LABELS,
        val tipiModulo: List<String> = TipoModuloAntincendio.DEFAULT_LABELS,
        val onConfirm: (List<DispositivoRilevazione>) -> Unit
    ) : MassiveGridTarget

    data class AttivitaImpianto(
        val codIntervento: String,
        val nomeImpianto: String,
        val isGlobalTemplate: Boolean = false,
        val attivita: List<Attivita>,
        val onConfirm: (List<Attivita>) -> Unit
    ) : MassiveGridTarget

    data class NuoviQuadri(
        val cantiereId: String,
        val templateQuadro: Impianto?,
        val interruttoriDisponibili: List<InterruttoreBT> = emptyList(),
        val onConfirm: (List<QuadroBT>) -> Unit
    ) : MassiveGridTarget
}

/**
 * Provider specializzato per rendere la tabella spreadsheet di un determinato [MassiveGridTarget].
 */
interface MassiveGridProvider<T : MassiveGridTarget> {
    val targetClass: KClass<T>

    @Composable
    fun RenderDialog(target: T, onDismiss: () -> Unit)
}

/**
 * Contratto Factory per il dispatch polimorfico e la visualizzazione dei dialog tabellari.
 */
interface MassiveGridDialogFactory {
    fun supports(target: MassiveGridTarget): Boolean

    @Composable
    fun Show(target: MassiveGridTarget?, onDismiss: () -> Unit)
}

/**
 * Implementazione thread-safe a registro (OCP) della Factory per i dialog a griglia.
 *
 * Pre-registra i 5 provider standard (`QuadroBtInterruttori`, `EmergenzaLampade`,
 * `AntincendioDispositivi`, `AttivitaImpianto`, `NuoviQuadri`) e consente la registrazione
 * dinamica di nuovi provider per altri impianti via [registerProvider].
 */
class DefaultMassiveGridDialogFactory(
    customProviders: List<MassiveGridProvider<*>>? = null
) : MassiveGridDialogFactory {

    private val providers = CopyOnWriteArrayList<MassiveGridProvider<*>>(
        customProviders ?: createDefaultProviders()
    )

    fun <T : MassiveGridTarget> registerProvider(provider: MassiveGridProvider<T>) {
        providers.removeAll { it.targetClass == provider.targetClass }
        providers.add(provider)
    }

    fun registeredTargetClasses(): Set<KClass<out MassiveGridTarget>> =
        providers.map { it.targetClass }.toSet()

    fun resetToDefaults() {
        providers.clear()
        providers.addAll(createDefaultProviders())
    }

    override fun supports(target: MassiveGridTarget): Boolean =
        findProvider(target) != null

    @Composable
    override fun Show(target: MassiveGridTarget?, onDismiss: () -> Unit) {
        if (target == null) return
        val provider = findProvider(target) ?: return
        renderWithTypedProvider(provider, target, onDismiss)
    }

    private fun findProvider(target: MassiveGridTarget): MassiveGridProvider<*>? =
        providers.lastOrNull { it.targetClass == target::class }
            ?: providers.lastOrNull { it.targetClass.isInstance(target) }

    @Suppress("UNCHECKED_CAST")
    @Composable
    private fun <T : MassiveGridTarget> renderWithTypedProvider(
        provider: MassiveGridProvider<T>,
        target: MassiveGridTarget,
        onDismiss: () -> Unit
    ) {
        provider.RenderDialog(target as T, onDismiss)
    }

    companion object {
        fun createDefaultProviders(): List<MassiveGridProvider<*>> = listOf(
            QuadroBtInterruttoriGridProvider(),
            EmergenzaLampadeGridProvider(),
            AntincendioDispositiviGridProvider(),
            AttivitaImpiantoGridProvider(),
            NuoviQuadriGridProvider()
        )

        val shared: DefaultMassiveGridDialogFactory by lazy {
            DefaultMassiveGridDialogFactory()
        }
    }
}

private class QuadroBtInterruttoriGridProvider : MassiveGridProvider<MassiveGridTarget.QuadroBtInterruttori> {
    override val targetClass = MassiveGridTarget.QuadroBtInterruttori::class

    @Composable
    override fun RenderDialog(target: MassiveGridTarget.QuadroBtInterruttori, onDismiss: () -> Unit) {
        MassiveInterruttoreSpreadsheetDialog(
            quadro = target.quadro,
            interruttoriEsistenti = target.interruttori,
            onDismiss = onDismiss,
            onConfirm = target.onConfirm
        )
    }
}

private class EmergenzaLampadeGridProvider : MassiveGridProvider<MassiveGridTarget.EmergenzaLampade> {
    override val targetClass = MassiveGridTarget.EmergenzaLampade::class

    @Composable
    override fun RenderDialog(target: MassiveGridTarget.EmergenzaLampade, onDismiss: () -> Unit) {
        MassiveLampadaSpreadsheetDialog(
            impianto = target.impianto,
            lampadeEsistenti = target.lampade,
            onDismiss = onDismiss,
            onConfirm = target.onConfirm
        )
    }
}

private class AntincendioDispositiviGridProvider : MassiveGridProvider<MassiveGridTarget.AntincendioDispositivi> {
    override val targetClass = MassiveGridTarget.AntincendioDispositivi::class

    @Composable
    override fun RenderDialog(target: MassiveGridTarget.AntincendioDispositivi, onDismiss: () -> Unit) {
        MassiveDispositivoAntincendioDialog(
            dispositiviEsistenti = target.dispositivi,
            cantiereNome = target.cantiereNome,
            tipiRivelatoreDisponibili = target.tipiRivelatore,
            tipiModuloDisponibili = target.tipiModulo,
            onDismiss = onDismiss,
            onConfirmBatch = target.onConfirm
        )
    }
}

private class AttivitaImpiantoGridProvider : MassiveGridProvider<MassiveGridTarget.AttivitaImpianto> {
    override val targetClass = MassiveGridTarget.AttivitaImpianto::class

    @Composable
    override fun RenderDialog(target: MassiveGridTarget.AttivitaImpianto, onDismiss: () -> Unit) {
        MassiveAttivitaSpreadsheetDialog(
            codIntervento = target.codIntervento,
            nomeImpianto = target.nomeImpianto,
            isGlobalTemplate = target.isGlobalTemplate,
            attivitaEsistenti = target.attivita,
            onDismiss = onDismiss,
            onConfirm = target.onConfirm
        )
    }
}

private class NuoviQuadriGridProvider : MassiveGridProvider<MassiveGridTarget.NuoviQuadri> {
    override val targetClass = MassiveGridTarget.NuoviQuadri::class

    @Composable
    override fun RenderDialog(target: MassiveGridTarget.NuoviQuadri, onDismiss: () -> Unit) {
        MassiveQuadroCreationDialog(
            cantiereId = target.cantiereId,
            templateQuadro = target.templateQuadro,
            interruttoriDisponibili = target.interruttoriDisponibili,
            onDismiss = onDismiss,
            onSave = target.onConfirm
        )
    }
}
