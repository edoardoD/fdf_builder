package manutenzioni.app.service.html

import java.io.File
import java.util.Base64

internal object RiLibrettoTemplates {
    const val CHECKLIST_TOTAL_ROWS = 20
    val ESITI_COLUMNS = listOf("P", "PI", "NA", "NP", "VN", "B")

    private val cachedLogoDataUri: String? by lazy {
        loadResourceAsDataUri(
            classpathPath = "templateLibretto_RI.fld/image001.jpg",
            fallbackFilePath = "desktopApp/src/desktopMain/resources/templateLibretto_RI.fld/image001.jpg"
        )
    }

    private fun loadResourceAsDataUri(classpathPath: String, fallbackFilePath: String): String? {
        return try {
            val bytes = RiLibrettoHtmlBuilder::class.java.classLoader
                ?.getResourceAsStream(classpathPath)
                ?.use { it.readBytes() }
                ?: File(fallbackFilePath).takeIf { it.exists() }?.readBytes()
            if (bytes != null && bytes.isNotEmpty()) {
                "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun appendStyles(sb: StringBuilder) {
        sb.appendLine(
            """
            <style>
                ${PdfFooterHtmlBuilder.sharedPageAndFooterCss()}
                * {
                    margin: 0;
                    padding: 0;
                    box-sizing: border-box;
                }
                html, body {
                    font-family: Calibri, Arial, sans-serif;
                    color: #000000;
                    width: 100%;
                }
                .ri-page {
                    width: 19.80cm;
                    margin: 0 auto;
                }
                .ri-page-break {
                    page-break-before: always;
                    break-before: page;
                }
                table {
                    border-collapse: collapse;
                    border-spacing: 0;
                    empty-cells: show;
                    width: 19.80cm;
                    table-layout: fixed;
                }
                tr {
                    page-break-inside: avoid;
                }
                td, th {
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8pt;
                    vertical-align: middle;
                    overflow-wrap: break-word;
                }
                p {
                    margin: 0;
                }
                .visually-hidden {
                    position: absolute !important;
                    height: 1px;
                    width: 1px;
                    overflow: hidden;
                    clip: rect(1px, 1px, 1px, 1px);
                    white-space: nowrap;
                }
                .ri-section-heading {
                    font-size: 11.5pt;
                    font-weight: bold;
                    color: #2980B9;
                    margin-top: 0.25cm;
                    margin-bottom: 0.14cm;
                }
                .ri-anagrafica-table td {
                    border-top: 0.5pt solid #D3D3D3;
                    border-bottom: 0.5pt solid #D3D3D3;
                    border-left: none;
                    border-right: none;
                    padding: 4px 6px;
                    font-size: 8.5pt;
                }
                .ri-anagrafica-label {
                    background-color: #F0F4F8;
                    font-weight: bold;
                    width: 6.60cm;
                }
                .ri-anagrafica-value {
                    width: 13.20cm;
                }
                .ri-navy-th {
                    background-color: #1B365D;
                    color: #FFFFFF;
                    font-weight: bold;
                    font-size: 8.5pt;
                    text-align: center;
                    border: 0.5pt solid #000000;
                    padding: 5px 6px;
                }
                .ri-grid-td {
                    border: 0.5pt solid #000000;
                    padding: 4px 6px;
                    font-size: 8.2pt;
                }
                .ri-text-input {
                    width: 100%;
                    height: 0.44cm;
                    line-height: 0.44cm;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8.2pt;
                    padding: 0 4px;
                }
                .row--data .ri-text-input {
                    height: 0.36cm;
                    line-height: 0.36cm;
                    font-size: 6.8pt;
                    padding: 0 2px;
                }
                .ri-textarea {
                    width: 100%;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 7.8pt;
                    padding: 3px 5px;
                }
                /* Stili Tabella Scheda Tecnica (A2 / A3 / B2 / A.4 / B.3) */
                .cell--title {
                    background-color: #3366ff;
                    color: #ffffff;
                    font-size: 10pt;
                    text-align: center;
                    font-weight: bold;
                    height: 0.58cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--header-section {
                    background-color: #b4c6e7;
                    color: #000000;
                    font-size: 6.5pt;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.03cm 0.06cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--header-form {
                    background-color: #b4c6e7;
                    color: #000000;
                    font-size: 7pt;
                    font-weight: bold;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.04cm 0.06cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--form-input {
                    background-color: transparent;
                    color: #000000;
                    font-size: 6.5pt;
                    font-weight: bold;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.03cm 0.06cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--label {
                    background-color: transparent;
                    color: #000000;
                    font-size: 6.6pt;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.04cm 0.08cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--header-column {
                    background-color: #d9e1f2;
                    color: #000000;
                    font-size: 7pt;
                    font-weight: bold;
                    vertical-align: middle;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                }
                .cell--data-empty {
                    font-size: 6.8pt;
                    vertical-align: middle;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                    padding: 1px 2px;
                }
                .cell--data-left {
                    font-size: 7.1pt;
                    vertical-align: middle;
                    text-align: left;
                    border: 0.0133cm solid #000000;
                    padding: 2px 4px;
                }
                .row--data {
                    height: 0.48cm;
                }
                .row--data input[type="radio"] {
                    width: 0.28cm;
                    height: 0.28cm;
                    margin: 0;
                }
                .ri-chk {
                    width: 0.30cm;
                    height: 0.30cm;
                    border: 0.8pt solid #1E293B;
                    background-color: #FFFFFF;
                    vertical-align: middle;
                    margin: 0 3px 0 0;
                }
                .ri-chk-label {
                    display: inline-block;
                    vertical-align: middle;
                    margin-right: 6px;
                }
            </style>
            """.trimIndent()
        )
    }

    fun appendPageHeaderLogo(sb: StringBuilder) {
        val logoUri = cachedLogoDataUri
        if (logoUri != null) {
            sb.appendLine("""            <div style="margin-bottom: 0.15cm;">""")
            sb.appendLine("""                <img src="$logoUri" alt="Desiderio Impianti S.r.l." style="height: 1.55cm; object-fit: contain;" />""")
            sb.appendLine("""            </div>""")
        } else {
            sb.appendLine("""            <div style="margin-bottom: 0.15cm; font-size: 10pt; font-weight: bold; color: #1B365D;">DESIDERIO IMPIANTI S.R.L. — IMPIANTI ELETTRICI CIVILI ED INDUSTRIALI</div>""")
        }
    }

    fun riCheckbox(name: String, label: String, checked: Boolean = false): String {
        val checkedAttr = if (checked) """ checked="checked"""" else ""
        return """<label class="ri-chk-label"><input type="checkbox" class="ri-chk" name="$name" id="$name" value="X"$checkedAttr /> ${escapeHtml(label)}</label>"""
    }
}
