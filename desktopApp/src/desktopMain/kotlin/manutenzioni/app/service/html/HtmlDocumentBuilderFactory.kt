package manutenzioni.app.service.html

import manutenzioni.app.service.attachments.TechnicalSheetHtmlRenderer
import manutenzioni.domain.model.RilevazioneAntincendio
import manutenzioni.domain.service.HtmlRenderContext
import manutenzioni.domain.service.attachments.TechnicalAttachmentRegistry
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Provider registrabile secondo l'Open-Closed Principle per la generazione HTML/AcroForm
 * di una famiglia documentale o libretto normativo (es. Libretto RI UNI 11224:2026, Schede Standard).
 */
interface HtmlDocumentBuilderProvider {
    val priority: Int get() = 0

    fun supports(context: HtmlRenderContext): Boolean

    fun buildHtml(
        context: HtmlRenderContext,
        attachmentRegistry: TechnicalAttachmentRegistry
    ): String
}

/**
 * Contratto Factory per risolvere il builder documentale HTML adatto al contesto corrente.
 */
interface HtmlDocumentBuilderFactory {
    fun resolve(context: HtmlRenderContext): HtmlDocumentBuilderProvider
}

/**
 * Factory thread-safe a registro (OCP) per i builder documentali HTML/PDF.
 *
 * Pre-registra:
 * 1. [RiLibrettoDocumentProvider]: Libretto multipagina Rilevazione Incendi UNI 11224:2026
 * 2. [StandardSchedaDocumentProvider]: Scheda standard + allegati tecnici Foglio 2+
 */
class DefaultHtmlDocumentBuilderFactory(
    private val templatePath: String = HtmlTemplateLoader.DEFAULT_TEMPLATE,
    private val templateLoader: HtmlTemplateLoader = HtmlTemplateLoader(templatePath),
    private val headerFormatter: SchedaHeaderFormatter = SchedaHeaderFormatter(),
    private val tableBuilder: AttivitaTableHtmlBuilder = AttivitaTableHtmlBuilder(),
    private val signatureRenderer: SignatureImageRenderer = SignatureImageRenderer(),
    private val sheetRenderer: TechnicalSheetHtmlRenderer = TechnicalSheetHtmlRenderer(),
    private val riLibrettoBuilder: RiLibrettoHtmlBuilder = RiLibrettoHtmlBuilder(signatureRenderer, sheetRenderer),
    customProviders: List<HtmlDocumentBuilderProvider>? = null
) : HtmlDocumentBuilderFactory {

    private val defaultStandardProvider = StandardSchedaDocumentProvider(
        templatePath = templatePath,
        templateLoader = templateLoader,
        headerFormatter = headerFormatter,
        tableBuilder = tableBuilder,
        signatureRenderer = signatureRenderer,
        sheetRenderer = sheetRenderer
    )

    private val providers = CopyOnWriteArrayList<HtmlDocumentBuilderProvider>(
        customProviders ?: createDefaultProviders()
    )

    fun registerProvider(provider: HtmlDocumentBuilderProvider) {
        providers.add(provider)
    }

    fun getRegisteredProviders(): List<HtmlDocumentBuilderProvider> =
        providers.sortedByDescending { it.priority }

    fun resetToDefaults() {
        providers.clear()
        providers.addAll(createDefaultProviders())
    }

    override fun resolve(context: HtmlRenderContext): HtmlDocumentBuilderProvider {
        return providers
            .sortedByDescending { it.priority }
            .firstOrNull { it.supports(context) }
            ?: defaultStandardProvider
    }

    private fun createDefaultProviders(): List<HtmlDocumentBuilderProvider> = listOf(
        RiLibrettoDocumentProvider(riLibrettoBuilder),
        defaultStandardProvider
    )

    companion object {
        val shared: DefaultHtmlDocumentBuilderFactory by lazy {
            DefaultHtmlDocumentBuilderFactory()
        }
    }
}

private class RiLibrettoDocumentProvider(
    private val riLibrettoBuilder: RiLibrettoHtmlBuilder
) : HtmlDocumentBuilderProvider {
    override val priority: Int = 10

    override fun supports(context: HtmlRenderContext): Boolean =
        context.impianto is RilevazioneAntincendio && context.templateHtml == null

    override fun buildHtml(
        context: HtmlRenderContext,
        attachmentRegistry: TechnicalAttachmentRegistry
    ): String = riLibrettoBuilder.buildLibrettoHtml(context, attachmentRegistry)
}

private class StandardSchedaDocumentProvider(
    private val templatePath: String,
    private val templateLoader: HtmlTemplateLoader,
    private val headerFormatter: SchedaHeaderFormatter,
    private val tableBuilder: AttivitaTableHtmlBuilder,
    private val signatureRenderer: SignatureImageRenderer,
    private val sheetRenderer: TechnicalSheetHtmlRenderer
) : HtmlDocumentBuilderProvider {
    override val priority: Int = Int.MIN_VALUE

    override fun supports(context: HtmlRenderContext): Boolean = true

    override fun buildHtml(
        context: HtmlRenderContext,
        attachmentRegistry: TechnicalAttachmentRegistry
    ): String {
        val rawTemplate = context.templateHtml ?: templateLoader.loadTemplate(templatePath)
        val templateWithFooter = rawTemplate
            .replace("<!-- PDF_FOOTER_CSS -->", PdfFooterHtmlBuilder.sharedPageAndFooterCss())
            .replace(
                "<!-- PDF_RUNNING_FOOTER -->",
                PdfFooterHtmlBuilder.runningFooterHtml(
                    documentTitle = "${context.impianto.codIntervento} - ${context.impianto.nomeCompleto}"
                )
            )
        val attachmentSummary = attachmentRegistry.getProviderFor(context.impianto)?.buildPremessaSummary(context.impianto)

        var html = headerFormatter.formatHeaderAndMetadata(
            templateHtml = templateWithFooter,
            context = context,
            attachmentSummary = attachmentSummary
        )

        val firmaTecnicoHtml = signatureRenderer.renderSignatureHtml(context.firmaTecnicoBase64)
        html = html.replace("<!-- FIRMA -->", firmaTecnicoHtml)
        if (context.firmaClienteBase64 != null) {
            val firmaClienteHtml = signatureRenderer.renderSignatureHtml(
                signatureRaw = context.firmaClienteBase64,
                altText = SignatureImageRenderer.DEFAULT_ALT_CLIENTE
            )
            html = html.replace("<!-- FIRMA_CLIENTE -->", firmaClienteHtml)
        }

        val rows = tableBuilder.buildAttivitaRows(context.attivita, context.impianto)
        html = html.replace("<!-- ATTIVITA_ROWS -->", rows)

        val extraSheets = attachmentRegistry.getProvidersFor(context.impianto)
            .flatMap { it.buildSheetsData(context.impianto, context.frequenza, context.clienteNome) }
            .joinToString("\n") { sheetData ->
                sheetRenderer.render(
                    data = sheetData,
                    frequenza = context.frequenza,
                    clienteNome = context.clienteNome,
                    cantiereNome = context.cantiereNome,
                    dataIntervento = context.dataIntervento,
                    nomeManutentore = context.nomeManutentore,
                    dataInizioContratto = context.dataInizioContratto
                )
            }

        html = if (html.contains("<!-- COMPONENTI_QUADRO_SHEET -->")) {
            html.replace("<!-- COMPONENTI_QUADRO_SHEET -->", extraSheets)
        } else if (extraSheets.isNotBlank()) {
            html.replace("</form>", "$extraSheets\n    </form>")
        } else {
            html
        }

        return html
    }
}
