package manutenzioni.app.service.html

/**
 * Generatore centralizzato del piè di pagina in puro HTML/CSS (vettoriale, senza immagini raster)
 * ancorato tramite CSS Paged Media (`@page` + `position: running(pdfFooter)`) sempre nella stessa
 * posizione (~2 cm dal bordo inferiore del foglio A4) su tutte le pagine di tutti i PDF generati.
 */
object PdfFooterHtmlBuilder {

    const val FOOTER_ID = "pdf-running-footer"

    /**
     * Regole CSS condivise per la geometria A4 con margine inferiore riservato al piè di pagina fisso (~2.2 cm)
     * e per la resa vettoriale della fascia aziendale `DESIDERIO IMPIANTI S.R.L.`.
     */
    fun sharedPageAndFooterCss(
        pageWidthCm: Double = 19.80,
        marginTopCm: Double = 0.40,
        marginSideCm: Double = 0.50,
        marginBottomCm: Double = 2.05
    ): String {
        val w = "%.2f".format(java.util.Locale.US, pageWidthCm)
        val mt = "%.2f".format(java.util.Locale.US, marginTopCm)
        val ms = "%.2f".format(java.util.Locale.US, marginSideCm)
        val mb = "%.2f".format(java.util.Locale.US, marginBottomCm)
        return """
            @page {
                size: A4 portrait;
                margin: ${mt}cm ${ms}cm ${mb}cm ${ms}cm;
                @bottom-center {
                    content: element(pdfFooter);
                    width: ${w}cm;
                    vertical-align: top;
                    padding-top: 0.05cm;
                }
            }
            .pdf-running-footer {
                position: running(pdfFooter);
                width: ${w}cm;
                font-family: Calibri, Arial, sans-serif;
                color: #334155;
                margin: 0;
                padding: 0;
            }
            .pdf-footer-meta-row {
                width: 100%;
                border-collapse: collapse;
                table-layout: fixed;
                margin-bottom: 3px;
            }
            .pdf-footer-meta-row td {
                border: none !important;
                padding: 0 2px !important;
                margin: 0 !important;
                font-size: 7pt;
                color: #334155;
                background: transparent !important;
                vertical-align: middle;
            }
            .pdf-footer-doc {
                text-align: left;
                width: 68%;
            }
            .pdf-footer-page {
                text-align: right;
                width: 32%;
                font-weight: bold;
            }
            .pdf-footer-page-text::after {
                content: "Pagina " counter(page) " di " counter(pages);
            }
            .pdf-footer-band {
                width: 100%;
                border-collapse: collapse;
                table-layout: fixed;
                margin: 0 auto 2px auto;
            }
            .pdf-footer-band-edge-left {
                width: 18%;
                height: 0.38cm;
                border: none !important;
                padding: 0 !important;
                background-color: #E3F0EA;
            }
            .pdf-footer-band-center {
                width: 64%;
                height: 0.38cm;
                border: none !important;
                padding: 1px 4px !important;
                background-color: #9BC7B3;
                color: #FFFFFF;
                font-size: 8.5pt;
                font-weight: bold;
                text-align: center;
                vertical-align: middle;
                letter-spacing: 0.4px;
            }
            .pdf-footer-band-edge-right {
                width: 18%;
                height: 0.38cm;
                border: none !important;
                padding: 0 !important;
                background-color: #E3F0EA;
            }
            .pdf-footer-contacts {
                text-align: center;
                font-size: 6.3pt;
                line-height: 1.28;
                color: #475569;
                margin: 0;
            }
        """.trimIndent()
    }

    /**
     * Blocco HTML del piè di pagina corrente (`position: running(pdfFooter)`).
     * @param documentTitle Etichetta opzionale mostrata a sinistra sopra la fascia aziendale (es. codice scheda).
     * @param showPageCounter Se true, include il contatore CSS automatico `Pagina X di Y`.
     */
    fun runningFooterHtml(
        documentTitle: String? = null,
        showPageCounter: Boolean = true
    ): String {
        val leftLabel = documentTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { escapeHtml(it) }.orEmpty()
        val pageSpan = if (showPageCounter) """<span class="pdf-footer-page-text"></span>""" else ""
        return """
        <div id="$FOOTER_ID" class="pdf-running-footer">
            <table class="pdf-footer-meta-row">
                <tr>
                    <td class="pdf-footer-doc">$leftLabel</td>
                    <td class="pdf-footer-page">$pageSpan</td>
                </tr>
            </table>
            <table class="pdf-footer-band">
                <tr>
                    <td class="pdf-footer-band-edge-left"></td>
                    <td class="pdf-footer-band-center">DESIDERIO IMPIANTI S.R.L.</td>
                    <td class="pdf-footer-band-edge-right"></td>
                </tr>
            </table>
            <p class="pdf-footer-contacts">Via I. Golfarelli, 80 - 47122 Forlì - Tel. 0543 724891 - Fax 0543 724895 - E-mail: info@desiderioimpianti.it<br/>Iscr. Reg. Impr. Forlì-Cesena - Codice Fiscale e Partita IVA 03511730404 - R.E.A. n. 303732 - Cap. Soc. € 100.000,00 i.v.</p>
        </div>
        """.trimIndent()
    }
}
