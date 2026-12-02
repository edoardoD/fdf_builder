package manutenzioni.app.service.html

internal object RiLibrettoTemplates {
    const val CHECKLIST_TOTAL_ROWS = 20
    val ESITI_COLUMNS = listOf("P", "PI", "NA", "NP", "VN", "B")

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
                    color: #000000;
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
                .ri-band-title {
                    background-color: #3366FF;
                    color: #FFFFFF;
                    font-size: 10.5pt;
                    font-weight: bold;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                    padding: 6px 8px;
                }
                .ri-band-subtitle {
                    background-color: #B4C6E7;
                    color: #000000;
                    font-size: 9.5pt;
                    font-weight: bold;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                    padding: 5px 8px;
                }
                .ri-band-norma {
                    background-color: #D9E1F2;
                    color: #000000;
                    font-size: 8pt;
                    font-style: italic;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                    padding: 4px 8px;
                }
                .ri-band-section {
                    background-color: #B4C6E7;
                    color: #000000;
                    font-size: 8.5pt;
                    font-weight: bold;
                    text-align: left;
                    border: 0.0133cm solid #000000;
                    padding: 5px 7px;
                }
                .ri-col-th {
                    background-color: #D9E1F2;
                    color: #000000;
                    font-weight: bold;
                    font-size: 8pt;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                    padding: 5px 6px;
                }
                .ri-anagrafica-label {
                    background-color: #D9E1F2;
                    color: #000000;
                    font-weight: bold;
                    font-size: 8.2pt;
                    width: 6.60cm;
                    border: 0.0133cm solid #000000;
                    padding: 5px 7px;
                }
                .ri-anagrafica-value {
                    background-color: #FFFFFF;
                    color: #000000;
                    width: 13.20cm;
                    border: 0.0133cm solid #000000;
                    padding: 5px 7px;
                    font-size: 8.2pt;
                }
                .ri-grid-td {
                    border: 0.0133cm solid #000000;
                    padding: 5px 6px;
                    font-size: 8pt;
                    color: #000000;
                }
                .ri-text-input {
                    width: 100%;
                    height: 0.48cm;
                    line-height: 0.48cm;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8.2pt;
                    padding: 0 4px;
                }
                .row--data .ri-text-input {
                    height: 0.46cm;
                    line-height: 0.46cm;
                    font-size: 7.5pt;
                    padding: 0 3px;
                }
                .ri-textarea {
                    width: 100%;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8.5pt;
                    padding: 4px 6px;
                }
                /* Stili Tabella Scheda Tecnica (A2 / A3 / B2 / A.4 / B.3) */
                .cell--title {
                    background-color: #3366FF;
                    color: #FFFFFF;
                    font-size: 10.5pt;
                    text-align: center;
                    font-weight: bold;
                    height: 0.64cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--header-section {
                    background-color: #B4C6E7;
                    color: #000000;
                    font-size: 6.8pt;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.05cm 0.07cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--header-form {
                    background-color: #B4C6E7;
                    color: #000000;
                    font-size: 7.2pt;
                    font-weight: bold;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.05cm 0.07cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--form-input {
                    background-color: transparent;
                    color: #000000;
                    font-size: 6.8pt;
                    font-weight: bold;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.04cm 0.07cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--label {
                    background-color: transparent;
                    color: #000000;
                    font-size: 6.8pt;
                    vertical-align: top;
                    text-align: left;
                    padding: 0.05cm 0.08cm;
                    border: 0.0133cm solid #000000;
                }
                .cell--header-column {
                    background-color: #D9E1F2;
                    color: #000000;
                    font-size: 7pt;
                    font-weight: bold;
                    vertical-align: middle;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                }
                .cell--data-empty {
                    font-size: 7pt;
                    vertical-align: middle;
                    text-align: center;
                    border: 0.0133cm solid #000000;
                    padding: 1px 2px;
                }
                .cell--data-left {
                    font-size: 7.2pt;
                    vertical-align: middle;
                    text-align: left;
                    border: 0.0133cm solid #000000;
                    padding: 2px 5px;
                }
                .row--data {
                    height: 0.60cm;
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

    fun appendPageHeaderLogo(sb: StringBuilder, heightCm: Double = 1.45, marginBottomCm: Double = 0.14) {
        PdfHeaderLogoBuilder.appendPageHeaderLogo(sb, heightCm = heightCm, marginBottomCm = marginBottomCm)
    }

    fun riCheckbox(name: String, label: String, checked: Boolean = false): String {
        val checkedAttr = if (checked) """ checked="checked"""" else ""
        return """<label class="ri-chk-label"><input type="checkbox" class="ri-chk" name="$name" id="$name" value="X"$checkedAttr /> ${escapeHtml(label)}</label>"""
    }
}
