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
        val attachmentSummary = attachmentRegistry.getProviderFor(context.impianto)?.buildPremessaSummary(context.impianto)
        val premessaCompleta = headerFormatter.buildPremessa(context.impianto, attachmentSummary)
        val greedyLayoutCss = buildGreedyA4OverrideCss(context = context, premessaText = premessaCompleta)
        val templateWithFooter = rawTemplate
            .replace("<!-- PDF_FOOTER_CSS -->", PdfFooterHtmlBuilder.sharedPageAndFooterCss())
            .replace("</style>", "$greedyLayoutCss\n    </style>")
            .replace(
                "<!-- PDF_RUNNING_FOOTER -->",
                PdfFooterHtmlBuilder.runningFooterHtml(
                    documentTitle = "${context.impianto.codIntervento} - ${context.impianto.nomeCompleto}"
                )
            )
            .replace(
                "<!-- PDF_HEADER_LOGO -->",
                PdfHeaderLogoBuilder.headerLogoHtml(heightCm = 1.15, marginBottomCm = 0.06)
            )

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

    /**
     * Calcola altezze proporzionali greedy per occupare tutto lo spazio utile A4
     * in funzione della densità effettiva di premessa e attività, evitando sia ampi vuoti
     * nelle schede brevi sia lo sforamento oltre 1 pagina nei moduli densi a 30 attività.
     */
    private fun buildGreedyA4OverrideCss(
        context: HtmlRenderContext,
        premessaText: String
    ): String {
        // Altezza utile netta su A4 con @page marginTop=0.45cm, marginBottom=2.05cm e bordi/padding tabelle
        val totalPrintableCm = 24.85
        val logoHeightCm = 1.25
        val premessaWrappedLines = premessaText
            .split('\n')
            .sumOf { line -> ((line.length.coerceAtLeast(1) + 124) / 125) }
            .coerceAtLeast(2)
        val estimatedPremessaCm = maxOf(1.10, 0.35 + premessaWrappedLines * 0.28)
        // 1.15cm tiene conto del wrap su 3 righe dell'intestazione "N. Attività" in col--w1
        val headerBaseCm = 0.62 + 0.54 + 0.54 + estimatedPremessaCm + 1.45 + 1.15

        val totalRows = maxOf(AttivitaTableHtmlBuilder.DEFAULT_TARGET_ROWS, context.attivita.size)
        val extraWrappedLines = context.attivita.sumOf { att ->
            val descLines = ((att.descrizione?.length ?: 0) + 51) / 52
            val zonaLines = ((context.impianto.formatZonaAttivita(att).length) + 8) / 9
            val tipoLines = (((att.tipoAttivita?.length ?: 0)) + 7) / 8
            maxOf(descLines, zonaLines, tipoLines, 1) - 1
        }
        val extraWrappedCm = extraWrappedLines * 0.36

        val budgetForRowsAndFooterCm = (totalPrintableCm - logoHeightCm - headerBaseCm - extraWrappedCm).coerceAtLeast(11.80)
        val footerCm = (budgetForRowsAndFooterCm * 0.08).coerceIn(0.90, 1.15)
        val rowCm = ((budgetForRowsAndFooterCm - footerCm) / totalRows.toDouble()).coerceIn(0.36, 0.48)
        val inputCm = (rowCm - 0.04).coerceAtLeast(0.32)

        val rowFmt = "%.2f".format(java.util.Locale.US, rowCm)
        val inputFmt = "%.2f".format(java.util.Locale.US, inputCm)
        val footerFmt = "%.2f".format(java.util.Locale.US, footerCm)

        // Sui moduli ultra-densi (> 15 righe extra wrappate nelle descrizioni, es. GE con 30 righe multiparagrafe)
        // compatta proporzionalmente logo, font tabella e riquadro firma per garantire comunque 1 sola pagina A4
        val ultraDenseCss = if (extraWrappedLines > 15) {
            """
                .pdf-header-logo { margin: 0 0 0.04cm 0; }
                .pdf-header-logo img { height: 0.90cm; }
                .row--signature, .cell--signature-box { height: 1.15cm; min-height: 1.15cm; }
                .row--data td { font-size: 6.8pt; line-height: 1.00; padding: 0.005cm 0.04cm; }
                .row--data .text--normal, .row--data .text--bold { font-size: 6.8pt; line-height: 1.00; }
                .row--footer, .row--footer td { height: 0.85cm; }
            """.trimIndent()
        } else {
            ""
        }

        return """
            .row--data, .row--data td { height: ${rowFmt}cm; }
            .row--data input[type="text"] { height: ${inputFmt}cm; min-height: ${inputFmt}cm; line-height: ${inputFmt}cm; }
            .row--footer, .row--footer td { height: ${footerFmt}cm; }
            $ultraDenseCss
        """.trimIndent()
    }
}
