package manutenzioni.app.service

import manutenzioni.app.service.attachments.DefaultTechnicalAttachmentRegistry
import manutenzioni.app.service.attachments.TechnicalSheetHtmlRenderer
import manutenzioni.app.service.html.AttivitaTableHtmlBuilder
import manutenzioni.app.service.html.DefaultHtmlDocumentBuilderFactory
import manutenzioni.app.service.html.HtmlDocumentBuilderFactory
import manutenzioni.app.service.html.HtmlTemplateLoader
import manutenzioni.app.service.html.RiLibrettoHtmlBuilder
import manutenzioni.app.service.html.SchedaHeaderFormatter
import manutenzioni.app.service.html.SignatureImageRenderer
import manutenzioni.domain.service.Html
import manutenzioni.domain.service.HtmlRenderContext
import manutenzioni.domain.service.attachments.TechnicalAttachmentRegistry

/**
 * Facade modulare e leggera per il template engine HTML che implementa il contratto di dominio [Html].
 *
 * Delega la scelta del generatore documentale a [HtmlDocumentBuilderFactory] (OCP),
 * supportando schede standard, libretti multipagina normativi (es. UNI 11224:2026)
 * e fogli tecnici allegati tramite [TechnicalAttachmentRegistry].
 */
class HtmlService(
    private val templatePath: String = HtmlTemplateLoader.DEFAULT_TEMPLATE,
    private val templateLoader: HtmlTemplateLoader = HtmlTemplateLoader(templatePath),
    private val headerFormatter: SchedaHeaderFormatter = SchedaHeaderFormatter(),
    private val tableBuilder: AttivitaTableHtmlBuilder = AttivitaTableHtmlBuilder(),
    private val signatureRenderer: SignatureImageRenderer = SignatureImageRenderer(),
    private val attachmentRegistry: TechnicalAttachmentRegistry = DefaultTechnicalAttachmentRegistry.shared,
    private val sheetRenderer: TechnicalSheetHtmlRenderer = TechnicalSheetHtmlRenderer(),
    private val riLibrettoBuilder: RiLibrettoHtmlBuilder = RiLibrettoHtmlBuilder(signatureRenderer, sheetRenderer),
    private val documentBuilderFactory: HtmlDocumentBuilderFactory = DefaultHtmlDocumentBuilderFactory(
        templatePath = templatePath,
        templateLoader = templateLoader,
        headerFormatter = headerFormatter,
        tableBuilder = tableBuilder,
        signatureRenderer = signatureRenderer,
        sheetRenderer = sheetRenderer,
        riLibrettoBuilder = riLibrettoBuilder
    )
) : Html {

    /**
     * Genera l'HTML completo tramite la Factory documentale [documentBuilderFactory].
     */
    override fun buildHtml(context: HtmlRenderContext): String =
        documentBuilderFactory.resolve(context).buildHtml(context, attachmentRegistry)
}
