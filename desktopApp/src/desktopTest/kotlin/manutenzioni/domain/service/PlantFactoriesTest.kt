package manutenzioni.domain.service

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.unit.Density
import manutenzioni.app.service.attachments.DefaultTechnicalAttachmentRegistry
import manutenzioni.app.service.html.DefaultHtmlDocumentBuilderFactory
import manutenzioni.app.service.html.HtmlDocumentBuilderProvider
import manutenzioni.app.ui.features.operativita.editor.sections.CantiereInlineSectionCallbacks
import manutenzioni.app.ui.features.operativita.editor.sections.DefaultImpiantoSectionFactory
import manutenzioni.app.ui.features.operativita.editor.sections.ImpiantoSectionProvider
import manutenzioni.app.ui.features.operativita.editor.sections.ImpiantoSectionRenderState
import manutenzioni.app.ui.theme.ManutenzioniTheme
import manutenzioni.domain.model.*
import manutenzioni.domain.service.attachments.TechnicalAttachmentRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlantFactoriesTest {

    @Test
    fun `DefaultImpiantoFactory normalize converte e rinumera attivita in modo deterministico`() {
        val factory = DefaultImpiantoFactory()
        val raw = ImpiantoStandard(
            id = "imp-1",
            codIntervento = "q",
            nomeCompleto = "Quadro Principale",
            listaAttivita = listOf(
                Attivita(nAttivita = 99, descrizione = "Prima", frequenza = Periodo(TipoPeriodo.M, 6)),
                Attivita(nAttivita = 42, descrizione = "Seconda", frequenza = Periodo(TipoPeriodo.A, 1))
            )
        )

        val normalized = factory.normalize(raw)
        assertIs<QuadroBT>(normalized)
        assertEquals(listOf(1, 2), normalized.listaAttivita.map { it.nAttivita })
        assertEquals("q", normalized.filePrefix)
        assertEquals("QG1", normalized.copy(sigla = "QG1").pdfFileBasePrefix)
    }

    @Test
    fun `DefaultImpiantoFactory createFromBasicParams materializza sottotipo da nuovo codice`() {
        val factory = DefaultImpiantoFactory()
        val base = ImpiantoStandard(id = "new-1", codIntervento = "", nomeCompleto = "")

        val created = factory.createFromBasicParams(
            base = base,
            codIntervento = "QMT",
            nomeCompleto = "Cabina MT",
            quantita = 2
        )

        assertIs<QuadroMQT>(created)
        assertEquals("QMT", created.codIntervento)
        assertEquals(2, created.quantita)
    }

    @Test
    fun `DefaultImpiantoFactory normalize applica switch type su QuadroMQT ed espone selectionBadgeLabel e calendarioDescrizione`() {
        val factory = DefaultImpiantoFactory()
        val qmt = QuadroMQT(
            id = "qmt-norm-1",
            codIntervento = "QMT",
            nomeCompleto = "Quadro Media Tensione",
            tipoInterruttore = MqtSwitchType.ISV,
            listaAttivita = listOf(Attivita(nAttivita = 5, zona = "Interruttore", descrizione = "Controllo", frequenza = Periodo(TipoPeriodo.A, 1)))
        )

        val normalized = factory.normalize(qmt)
        assertIs<QuadroMQT>(normalized)
        assertEquals("ISV", normalized.listaAttivita.single().zona)
        assertEquals(1, normalized.listaAttivita.single().nAttivita)
        assertEquals("Interruttore: ISV", normalized.selectionBadgeLabel)

        val qbt = QuadroBT(
            id = "qbt-cal-1",
            codIntervento = "Q",
            nomeCompleto = "Quadri BT",
            descrizioneQuadro = "Quadro Pompe",
            sigla = ""
        )
        assertEquals("Quadro Pompe", qbt.calendarioDescrizione)
    }

    @Test
    fun `DefaultImpiantoFactory supporta estensione OCP con custom provider`() {
        val factory = DefaultImpiantoFactory()
        factory.registerProvider(object : ImpiantoTypeProvider {
            override val priority: Int = 500
            override fun matches(codIntervento: String, source: Impianto?): Boolean =
                codIntervento.equals("CUSTOM_PV", ignoreCase = true)

            override fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto =
                source.copyWithBasicParams(
                    nomeCompleto = "[OCP] ${source.nomeCompleto}",
                    listaAttivita = numberedAttivita
                )
        })

        val result = factory.normalize(
            ImpiantoStandard(id = "pv-1", codIntervento = "CUSTOM_PV", nomeCompleto = "Fotovoltaico")
        )
        assertIs<ImpiantoStandard>(result)
        assertEquals("[OCP] Fotovoltaico", result.nomeCompleto)
    }

    @Test
    fun `DefaultHtmlDocumentBuilderFactory risolve provider standard, RI e custom OCP`() {
        val factory = DefaultHtmlDocumentBuilderFactory()
        val attachments = DefaultTechnicalAttachmentRegistry()

        val quadroContext = HtmlRenderContext(
            impianto = QuadroBT(id = "q-1", codIntervento = "Q", nomeCompleto = "Quadro Generale"),
            frequenza = Periodo(TipoPeriodo.M, 6),
            attivita = listOf(
                Attivita(nAttivita = 1, descrizione = "Controllo visivo", frequenza = Periodo(TipoPeriodo.M, 6))
            ),
            clienteNome = "Cliente Test",
            cantiereNome = "Sede Test",
            templateHtml = null
        )
        val quadroHtml = factory.resolve(quadroContext).buildHtml(quadroContext, attachments)
        assertTrue(quadroHtml.contains("Cliente Test"))
        assertTrue(quadroHtml.contains("Controllo visivo"))

        val riContext = HtmlRenderContext(
            impianto = RilevazioneAntincendio(id = "ri-1", codIntervento = "RI", nomeCompleto = "Rivelazione"),
            frequenza = Periodo(TipoPeriodo.M, 6),
            attivita = emptyList(),
            clienteNome = "Cliente Test",
            cantiereNome = "Sede Test",
            templateHtml = null
        )
        val riHtml = factory.resolve(riContext).buildHtml(riContext, attachments)
        assertTrue(riHtml.isNotBlank())

        factory.registerProvider(object : HtmlDocumentBuilderProvider {
            override val priority: Int = 200
            override fun supports(context: HtmlRenderContext): Boolean =
                context.impianto.codIntervento == "CUSTOM_DOC"

            override fun buildHtml(
                context: HtmlRenderContext,
                attachmentRegistry: TechnicalAttachmentRegistry
            ): String = "<html>CUSTOM:${context.clienteNome}</html>"
        })

        val customContext = quadroContext.copy(
            impianto = ImpiantoStandard(id = "x", codIntervento = "CUSTOM_DOC", nomeCompleto = "Custom")
        )
        val customHtml = factory.resolve(customContext).buildHtml(customContext, attachments)
        assertEquals("<html>CUSTOM:Cliente Test</html>", customHtml)
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun `DefaultImpiantoSectionFactory dispatcha sezioni, alert singoli, controlli cantiere ed estensioni OCP`() {
        val factory = DefaultImpiantoSectionFactory()
        val quadro = QuadroBT(
            id = "q-1",
            codIntervento = "Q",
            nomeCompleto = "Quadro Test",
            listaInterruttori = listOf(
                InterruttoreBT(id = "int-1", nome = "Diff 1", siglaCircuito = "QF1", quantita = 1)
            )
        )
        val emergenza = ImpiantoEmergenza(
            id = "em-1",
            codIntervento = "EM",
            nomeCompleto = "Emergenza Test",
            listaLampade = listOf(LampadaEmergenza(id = "l-1", sigla = "EM1", modello = "LED"))
        )
        val mqt = QuadroMQT(
            id = "mqt-1",
            codIntervento = "QMT",
            nomeCompleto = "QMT Test",
            tipoInterruttore = MqtSwitchType.SF6
        )
        val standard = ImpiantoStandard(id = "std-1", codIntervento = "GE", nomeCompleto = "Gruppo")

        assertEquals(1, factory.providersForEditor(quadro).size)
        assertEquals(1, factory.providersForEditor(emergenza).size)
        assertEquals(1, factory.providersForEditor(mqt).size)
        assertTrue(factory.providersForEditor(standard).isEmpty())

        assertTrue(factory.supportsCantiereInlineControls(mqt))
        assertTrue(factory.supportsCantiereInlineControls(emergenza))
        assertFalse(factory.supportsCantiereInlineControls(quadro))

        var customEditorRendered = false
        var customDialogRendered = false
        var customInlineRendered = false

        factory.registerProvider(object : ImpiantoSectionProvider {
            override val priority: Int = 50
            override fun supportsEditor(impianto: Impianto): Boolean = impianto.codIntervento == "GE"
            override fun supportsSingleItemDialog(item: Any, impianto: Impianto): Boolean =
                item is String && impianto.codIntervento == "GE"

            override fun supportsCantiereInlineControls(impianto: Impianto): Boolean =
                impianto.codIntervento == "GE"

            @Composable
            override fun RenderEditorSection(state: ImpiantoSectionRenderState) {
                customEditorRendered = true
            }

            @Composable
            override fun RenderSingleItemDialog(
                item: Any,
                state: ImpiantoSectionRenderState,
                onDismiss: () -> Unit
            ) {
                customDialogRendered = item == "SINGLE_ITEM_MARKER"
            }

            @Composable
            override fun RenderCantiereInlineControls(
                impianto: Impianto,
                callbacks: CantiereInlineSectionCallbacks
            ) {
                customInlineRendered = true
            }
        })

        val scene = ImageComposeScene(width = 1024, height = 768, density = Density(1f)) {
            ManutenzioniTheme {
                val geState = ImpiantoSectionRenderState(
                    impianto = standard,
                    catalogoApprovato = emptyList(),
                    onUpdateImpianto = {},
                    onOpenGrid = {},
                    onEditSingleComponent = {}
                )
                factory.providersForEditor(standard).forEach { it.RenderEditorSection(geState) }
                factory.RenderSingleItemDialog(
                    item = "SINGLE_ITEM_MARKER",
                    state = geState,
                    onDismiss = {}
                )
                factory.RenderCantiereInlineControls(
                    impianto = standard,
                    callbacks = CantiereInlineSectionCallbacks()
                )
                factory.RenderCantiereInlineControls(
                    impianto = mqt,
                    callbacks = CantiereInlineSectionCallbacks(onUpdateMqtSwitchType = { _, _ -> })
                )
                factory.RenderCantiereInlineControls(
                    impianto = emergenza,
                    callbacks = CantiereInlineSectionCallbacks(onUpdateEmergenzaSiglaDocumentale = { _, _ -> })
                )
            }
        }
        try {
            scene.render(0L)
            assertTrue(customEditorRendered)
            assertTrue(customDialogRendered)
            assertTrue(customInlineRendered)
        } finally {
            scene.close()
        }
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun `AttivitaCard compatta e ModificaAttivitaDialog renderizzano e aggiornano senza errori`() {
        var editedCount = 0
        var deletedCount = 0
        var updatedAttivita: Attivita? = null
        val sample = Attivita(
            nAttivita = 1,
            tipoAttivita = "VISIVA",
            descrizione = "Controllo integrità involucro e serraggi",
            frequenza = Periodo(TipoPeriodo.M, 6),
            zona = "Q.M.T."
        )

        val scene = ImageComposeScene(width = 1024, height = 768, density = Density(1f)) {
            ManutenzioniTheme {
                manutenzioni.app.ui.features.operativita.editor.components.AttivitaCard(
                    numeroAttivita = 1,
                    attivita = sample,
                    onEdit = { editedCount++ },
                    onDelete = { deletedCount++ }
                )
                manutenzioni.app.ui.features.operativita.editor.components.ModificaAttivitaDialog(
                    numeroAttivita = 1,
                    attivita = sample,
                    onDismiss = {},
                    onConfirm = { updatedAttivita = it }
                )
            }
        }
        try {
            scene.render(0L)
            assertEquals(0, editedCount)
            assertEquals(0, deletedCount)
            assertEquals(null, updatedAttivita)
        } finally {
            scene.close()
        }
    }
}
