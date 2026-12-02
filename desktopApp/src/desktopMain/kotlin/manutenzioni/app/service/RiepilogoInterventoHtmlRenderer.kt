package manutenzioni.app.service

import manutenzioni.app.service.html.PdfFooterHtmlBuilder
import manutenzioni.app.service.html.PdfHeaderLogoBuilder
import manutenzioni.domain.model.Cantiere
import manutenzioni.domain.model.Cliente
import manutenzioni.domain.model.Impianto
import manutenzioni.domain.model.MeseScadenzaGroup
import manutenzioni.domain.model.Periodo
import manutenzioni.domain.model.TipoPeriodo
import manutenzioni.domain.service.CalendarioScadenzeCalculator
import manutenzioni.domain.service.CrossPlantAttivitaResolver

/**
 * Renderer HTML per il **Foglio di Riepilogo Generale Intervento (Master Checklist — R28)**.
 *
 * Produce un documento HTML A4 con campi AcroForm compilabili allineato allo stile di `scheletro.html` che sintetizza:
 * 1. Anagrafica Cliente, Cantiere/Sito, Date di contratto/intervento, Verificatore/Manutentore e Firma.
 * 2. Quadro sinottico di tutti gli impianti del cantiere con frequenze applicate, numero attività,
 *    presenza allegati tecnici e campi AcroForm per esito sintetico (OK / OSS / NC) e note.
 * 3. Prospetto delle scadenze pianificate in conformità al Calendario Scadenze (R27).
 */
class RiepilogoInterventoHtmlRenderer {

    fun buildRiepilogoHtml(
        cliente: Cliente?,
        cantiere: Cantiere,
        impianti: List<Impianto>,
        frequenzeSelezionatePerImpianto: Map<String, Set<Periodo>> = emptyMap(),
        frequenzePerImpianto: Map<String, Periodo> = emptyMap(),
        scadenze: List<MeseScadenzaGroup> = CalendarioScadenzeCalculator.calcolaScadenze(cantiere, impianti, 12)
    ): String {
        val clienteNome = escapeHtml(cliente?.nome ?: "Non specificato")
        val cantiereNome = escapeHtml(cantiere.nome)
        val cantiereIndirizzo = escapeHtml(cantiere.indirizzo ?: "-")
        val dataContratto = escapeHtml(cantiere.dataInizioContratto ?: "")
        val dataPrecedente = escapeHtml(cantiere.dataInterventoPrecedente ?: "")
        val dataIntervento = escapeHtml(cantiere.dataIntervento ?: "")
        val manutentore = escapeHtml(cantiere.nomeManutentore ?: "")
        val firmaHtml = if (!cantiere.firmaManutentore.isNullOrBlank()) {
            """<img src="${cantiere.firmaManutentore.trim()}" alt="Firma" style="max-height: 1.00cm; max-width: 3.80cm; object-fit: contain;" />"""
        } else {
            ""
        }

        val impiantiRows = StringBuilder()
        impianti.forEachIndexed { idx, imp ->
            val rowNum = idx + 1
            val codLabel = imp.siglaCartiglio
            val descLabel = imp.calendarioDescrizione
            val freqs = frequenzeSelezionatePerImpianto[imp.id]?.takeIf { it.isNotEmpty() }?.sortedBy { it.inMesi() }
                ?: frequenzePerImpianto[imp.id]?.let { listOf(it) }
                ?: CrossPlantAttivitaResolver.resolveFrequenze(imp, impianti).ifEmpty { listOf(Periodo(TipoPeriodo.A, 1)) }

            val freqText = freqs.joinToString(", ") { "${it.label()} [${it.codiceCartiglio()}]" }
            val maxFreq = freqs.maxByOrNull { it.inMesi() } ?: Periodo(TipoPeriodo.A, 1)
            val numAttivita = CrossPlantAttivitaResolver.resolveAttivita(imp, impianti, maxFreq).size
            val allegatoDettaglio = imp.dettaglioAllegato
            val rowBg = if (idx % 2 == 1) """ style="background-color:#F8FAFC; height: 0.62cm;"""" else """ style="height: 0.62cm;""""

            val radioGroup = "riepilogo_esito_${rowNum}"
            impiantiRows.appendLine(
                """
                <tr$rowBg>
                    <td style="text-align:center;">$rowNum</td>
                    <td style="text-align:center; font-weight:bold;">${escapeHtml(codLabel)}</td>
                    <td>${escapeHtml(descLabel)}</td>
                    <td style="text-align:center;">${escapeHtml(freqText)}</td>
                    <td style="text-align:center;">$numAttivita</td>
                    <td style="text-align:center;">${escapeHtml(allegatoDettaglio)}</td>
                    <td style="text-align:center;"><input type="radio" name="$radioGroup" value="OK" /></td>
                    <td style="text-align:center;"><input type="radio" name="$radioGroup" value="OSS" /></td>
                    <td style="text-align:center;"><input type="radio" name="$radioGroup" value="NC" /></td>
                    <td style="padding: 2px 3px;"><input type="text" class="riepilogo-input-compact" name="riepilogo_note_${rowNum}" value="" /></td>
                </tr>
                """.trimIndent()
            )
        }

        val scadenzeRows = StringBuilder()
        scadenze.forEachIndexed { idx, group ->
            val riepilogoMese = group.scadenze.joinToString(" • ") { item ->
                val codiciFreq = item.frequenzeIncluse.joinToString("/") { it.codiceCartiglio() }
                "${item.codIntervento} ($codiciFreq: ${item.numeroAttivita} att.)"
            }
            val rowBg = if (idx % 2 == 1) """ style="background-color:#F8FAFC; height: 0.60cm;"""" else """ style="height: 0.60cm;""""
            scadenzeRows.appendLine(
                """
                <tr$rowBg>
                    <td style="text-align:center; font-weight:bold;">${escapeHtml(group.etichettaMese)}</td>
                    <td style="text-align:center;">${escapeHtml(group.dataPrevista)}</td>
                    <td style="text-align:center;">${group.scadenze.size}</td>
                    <td>${escapeHtml(riepilogoMese)}</td>
                </tr>
                """.trimIndent()
            )
        }

        return """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd">
        <html xmlns="http://www.w3.org/1999/xhtml" lang="it">
        <head>
            <meta charset="UTF-8" />
            <title>Foglio di Riepilogo Generale Intervento - $cantiereNome</title>
            <style>
                ${PdfFooterHtmlBuilder.sharedPageAndFooterCss()}
                * {
                    margin: 0;
                    padding: 0;
                    box-sizing: border-box;
                }
                html, body {
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8pt;
                    color: #000000;
                    width: 100%;
                }
                .riepilogo-page {
                    width: 19.80cm;
                    margin: 0 auto;
                }
                table {
                    width: 19.80cm;
                    border-collapse: collapse;
                    table-layout: fixed;
                    margin-bottom: 0.28cm;
                }
                tr {
                    page-break-inside: avoid;
                }
                th, td {
                    border: 0.0133cm solid #000000;
                    padding: 4px 6px;
                    vertical-align: middle;
                    overflow-wrap: break-word;
                }
                .title-banner {
                    background-color: #3366FF;
                    color: #FFFFFF;
                    text-align: center;
                    font-weight: bold;
                    font-size: 10.5pt;
                    padding: 6px 8px;
                }
                .meta-header {
                    background-color: #B4C6E7;
                    color: #000000;
                    font-size: 7.5pt;
                    vertical-align: top;
                }
                .section-header {
                    background-color: #B4C6E7;
                    color: #000000;
                    font-weight: bold;
                    font-size: 8.5pt;
                    text-transform: uppercase;
                    padding: 5px 7px;
                }
                .th-col {
                    background-color: #D9E1F2;
                    color: #000000;
                    font-weight: bold;
                    font-size: 7.5pt;
                    text-align: center;
                }
                .riepilogo-input {
                    width: 100%;
                    height: 0.48cm;
                    line-height: 0.48cm;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    margin-top: 2px;
                    padding: 0 4px;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8pt;
                    font-weight: bold;
                }
                .riepilogo-input-compact {
                    width: 100%;
                    height: 0.44cm;
                    line-height: 0.44cm;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    padding: 0 3px;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 7.6pt;
                }
                .riepilogo-textarea {
                    width: 100%;
                    height: 3.10cm;
                    border: 0.65pt solid #64748B;
                    background-color: #F8FAFC;
                    padding: 4px 6px;
                    font-family: Calibri, Arial, sans-serif;
                    font-size: 8.5pt;
                }
                input[type="radio"] {
                    width: 0.28cm;
                    height: 0.28cm;
                    margin: 0;
                }
            </style>
        </head>
        <body>
            <form>
                ${PdfFooterHtmlBuilder.runningFooterHtml(documentTitle = "RIEPILOGO GENERALE INTERVENTO - $cantiereNome")}
                <div class="riepilogo-page">
                ${PdfHeaderLogoBuilder.headerLogoHtml(heightCm = 1.45, marginBottomCm = 0.14)}
                <table>
                    <tr>
                        <td colspan="4" class="title-banner">
                            FOGLIO DI RIEPILOGO GENERALE INTERVENTO (MASTER CHECKLIST)<br/>
                            <span style="font-size:8pt; font-weight:normal;">VERIFICA E MANUTENZIONE PERIODICA PROGRAMMATA IMPIANTI ELETTRICI/ELETTRONICI</span>
                        </td>
                    </tr>
                    <tr style="height: 0.85cm;">
                        <td class="meta-header" style="width:25%;"><strong>Cliente:</strong><br/>$clienteNome</td>
                        <td class="meta-header" style="width:30%;"><strong>Cantiere / Sito:</strong><br/>$cantiereNome</td>
                        <td class="meta-header" style="width:25%;"><strong>Indirizzo:</strong><br/>$cantiereIndirizzo</td>
                        <td style="width:20%; vertical-align: top;">
                            <strong>Data Inizio Contratto:</strong><br/>
                            <input type="text" class="riepilogo-input" name="riepilogo_starting_date" value="$dataContratto" placeholder="gg/mm/aaaa" />
                        </td>
                    </tr>
                    <tr style="height: 1.05cm;">
                        <td style="vertical-align: top;">
                            <strong>Data Intervento Precedente:</strong><br/>
                            <input type="text" class="riepilogo-input" name="riepilogo_previous_date" value="$dataPrecedente" placeholder="gg/mm/aaaa" />
                        </td>
                        <td style="vertical-align: top;">
                            <strong>Data Intervento Attuale:</strong><br/>
                            <input type="text" class="riepilogo-input" name="riepilogo_actual_date" value="$dataIntervento" placeholder="gg/mm/aaaa" />
                        </td>
                        <td style="vertical-align: top;">
                            <strong>Verificatore / Manutentore:</strong><br/>
                            <input type="text" class="riepilogo-input" name="riepilogo_manutentore" value="$manutentore" />
                        </td>
                        <td style="vertical-align: top;">
                            <strong>Firma Tecnico:</strong><br/>
                            $firmaHtml
                        </td>
                    </tr>
                </table>

                <table>
                    <tr>
                        <td colspan="10" class="section-header">1. Quadro Sinottico Impianti e Schede di Verifica del Cantiere (${impianti.size} moduli)</td>
                    </tr>
                    <tr style="height: 0.50cm;">
                        <th class="th-col" style="width:5%;">N.</th>
                        <th class="th-col" style="width:9%;">Cod. / Sigla</th>
                        <th class="th-col" style="width:22%;">Descrizione Impianto</th>
                        <th class="th-col" style="width:14%;">Periodicità</th>
                        <th class="th-col" style="width:7%;">N. Att.</th>
                        <th class="th-col" style="width:10%;">Foglio 2</th>
                        <th class="th-col" style="width:4%;">OK</th>
                        <th class="th-col" style="width:4%;">OSS</th>
                        <th class="th-col" style="width:4%;">NC</th>
                        <th class="th-col" style="width:21%;">Note Sintetiche</th>
                    </tr>
                    $impiantiRows
                </table>

                <table>
                    <tr>
                        <td colspan="4" class="section-header">2. Calendario Scadenze Programmate (${scadenze.size} scadenze rilevate)</td>
                    </tr>
                    <tr style="height: 0.50cm;">
                        <th class="th-col" style="width:18%;">Mese / Anno</th>
                        <th class="th-col" style="width:14%;">Data Prevista</th>
                        <th class="th-col" style="width:10%;">N. Impianti</th>
                        <th class="th-col" style="width:58%;">Impianti e Periodicità in Scadenza</th>
                    </tr>
                    $scadenzeRows
                </table>

                <table>
                    <tr>
                        <td class="section-header">3. Osservazioni Generali sull'Intervento</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px;">
                            <textarea class="riepilogo-textarea" name="riepilogo_osservazioni_generali" id="riepilogo_osservazioni_generali"></textarea>
                        </td>
                    </tr>
                </table>
                </div>
            </form>
        </body>
        </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
