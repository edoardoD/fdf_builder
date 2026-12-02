package manutenzioni.app.service.html

import manutenzioni.app.service.attachments.TechnicalSheetHtmlRenderer
import manutenzioni.domain.model.RilevazioneAntincendio
import manutenzioni.domain.model.TipoVerbaleRi
import manutenzioni.domain.service.DefaultImpiantoFactory
import manutenzioni.domain.service.HtmlRenderContext
import manutenzioni.domain.service.attachments.TechnicalAttachmentRegistry
import manutenzioni.domain.service.rules.Uni11224RiCatalog

/**
 * Costruttore HTML/AcroForm per il **Libretto di Manutenzione Impianti di Rivelazione e Segnalazione Incendi (IRAI)**
 * conforme alle norme **UNI 11224:2026** e **UNI 9795:2021** e al modello [templateLibretto_RI.html].
 *
 * Delega stili/risorse a [RiLibrettoTemplates] e il rendering delle singole sezioni a [RiLibrettoSections].
 */
class RiLibrettoHtmlBuilder(
    private val signatureRenderer: SignatureImageRenderer = SignatureImageRenderer(),
    private val sheetRenderer: TechnicalSheetHtmlRenderer = TechnicalSheetHtmlRenderer()
) {
    companion object {
        const val CHECKLIST_TOTAL_ROWS = RiLibrettoTemplates.CHECKLIST_TOTAL_ROWS
    }

    fun buildLibrettoHtml(
        context: HtmlRenderContext,
        attachmentRegistry: TechnicalAttachmentRegistry
    ): String {
        val ri = (context.impianto as? RilevazioneAntincendio)
            ?: (DefaultImpiantoFactory.shared.normalize(context.impianto) as? RilevazioneAntincendio)
            ?: RilevazioneAntincendio(
                id = context.impianto.id,
                codIntervento = context.impianto.codIntervento,
                nomeCompleto = context.impianto.nomeCompleto,
                premessa = context.impianto.premessa,
                listaAttivita = context.attivita.ifEmpty { Uni11224RiCatalog.LISTA_B2_VERIFICA_PERIODICA_SISTEMA }
            )

        val isInizialeA = ri.tipoVerbale == TipoVerbaleRi.VERIFICA_INIZIALE_A
        val titoloVerbale = if (isInizialeA) {
            "VERBALE PRESA IN CARICO - VERIFICA INIZIALE E CHECKLIST DOCUMENTALE"
        } else {
            "VERBALE VERIFICA PERIODICA E CHECKLIST DOCUMENTALE"
        }
        val componentSheets = attachmentRegistry.getProvidersFor(ri)
            .flatMap { it.buildSheetsData(ri, Uni11224RiCatalog.FREQUENZA_SEMESTRALE, context.clienteNome) }

        val firmaTecnicoHtml = signatureRenderer.renderSignatureHtml(context.firmaTecnicoBase64)
        val firmaClienteHtml = if (context.firmaClienteBase64 != null) {
            signatureRenderer.renderSignatureHtml(
                signatureRaw = context.firmaClienteBase64,
                altText = SignatureImageRenderer.DEFAULT_ALT_CLIENTE
            )
        } else ""

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd">""")
        sb.appendLine("""<html xmlns="http://www.w3.org/1999/xhtml" lang="it">""")
        sb.appendLine("""<head>""")
        sb.appendLine("""    <meta charset="UTF-8" />""")
        sb.appendLine("""    <title>Libretto Verifica e Manutenzione Rilevazione Incendi (UNI 11224:2026)</title>""")
        RiLibrettoTemplates.appendStyles(sb)
        sb.appendLine("""</head>""")
        sb.appendLine("""<body>""")
        sb.appendLine("""    <form>""")
        sb.appendLine(
            PdfFooterHtmlBuilder.runningFooterHtml(
                documentTitle = "${ri.codIntervento} — $titoloVerbale"
            )
        )

        // 1. PAGINA 1: A1 / B1 - ANAGRAFICA E IDENTIFICAZIONE DEL SISTEMA & CHECKLIST DOCUMENTALE
        RiLibrettoSections.appendPage1AnagraficaEDocumenti(
            sb = sb,
            ri = ri,
            context = context,
            titoloVerbale = titoloVerbale,
            isInizialeA = isInizialeA,
            hasComponentChecklist = componentSheets.isNotEmpty()
        )

        // 2. PAGINE LISTE DI RISCONTRO (A2 + A3 oppure B2)
        if (isInizialeA) {
            RiLibrettoSections.appendChecklistSheetPage(
                sb = sb,
                ri = ri,
                context = context,
                sectionTitle = "A2-Lista di Riscontro per Verifiche Preliminari sul Sistema",
                attivitaList = Uni11224RiCatalog.LISTA_A2_VERIFICHE_PRELIMINARI,
                fieldPrefix = "a2",
                firmaTecnicoHtml = firmaTecnicoHtml,
                asdHeaderConfig = null
            )
            val a3Attivita = context.attivita.takeIf { it.size == Uni11224RiCatalog.LISTA_A3_CONTROLLI_SISTEMA.size }
                ?: Uni11224RiCatalog.LISTA_A3_CONTROLLI_SISTEMA
            RiLibrettoSections.appendChecklistSheetPage(
                sb = sb,
                ri = ri,
                context = context,
                sectionTitle = "A3-Lista di Riscontro per Controlli sul Sistema e Dispositivi",
                attivitaList = a3Attivita,
                fieldPrefix = "",
                firmaTecnicoHtml = firmaTecnicoHtml,
                asdHeaderConfig = null
            )
        } else {
            val b2Attivita = context.attivita.takeIf {
                it.isNotEmpty() && !Uni11224RiCatalog.isLegacyOrInvalidRiAttivita(it)
            } ?: Uni11224RiCatalog.LISTA_B2_VERIFICA_PERIODICA_SISTEMA

            RiLibrettoSections.appendChecklistSheetPage(
                sb = sb,
                ri = ri,
                context = context,
                sectionTitle = "B2-Lista di Riscontro per Verifica sul Sistema",
                attivitaList = b2Attivita,
                fieldPrefix = "",
                firmaTecnicoHtml = firmaTecnicoHtml,
                asdHeaderConfig = null
            )
        }

        // 3. PROSPETTO OPZIONALE A.4 / B.3 — SISTEMI ASD (ASPIRAZIONE)
        if (ri.hasAsd) {
            val prospettoCode = if (isInizialeA) "Prospetto A.4" else "Prospetto B.3"
            RiLibrettoSections.appendChecklistSheetPage(
                sb = sb,
                ri = ri,
                context = context,
                sectionTitle = "$prospettoCode — Lista di Riscontro per Controlli Addizionali su Sistemi ASD (Aspirazione)",
                attivitaList = Uni11224RiCatalog.LISTA_ASD_CONTROLLI_ADDIZIONALI,
                fieldPrefix = "asd",
                firmaTecnicoHtml = firmaTecnicoHtml,
                asdHeaderConfig = AsdHeaderConfig(
                    classeSensibilita = ri.classeSensibilitaAsd,
                    tempoMaxTrasporto = ri.tempoMaxTrasportoAsd
                )
            )
        }

        // 4. FOGLI ALLEGATI COMPONENTI E LOOP (ELENCO RIL — Prospetto B.1)
        for (sheetData in componentSheets) {
            sb.appendLine(
                sheetRenderer.render(
                    data = sheetData,
                    frequenza = Uni11224RiCatalog.FREQUENZA_SEMESTRALE,
                    clienteNome = context.clienteNome,
                    cantiereNome = context.cantiereNome,
                    dataIntervento = context.dataIntervento,
                    nomeManutentore = context.nomeManutentore,
                    dataInizioContratto = context.dataInizioContratto
                )
            )
        }

        // 5. PAGINA ESITO DELLE VERIFICHE (SEZIONE 2 — OPZIONI A / B / C)
        RiLibrettoSections.appendPageEsitoVerifiche(
            sb = sb,
            codImpianto = ri.codIntervento
        )

        // 6. PAGINA REGISTRO NON CONFORMITÀ (NC-1..NC-7) & SEZIONE 3 PROSPETTO SCADENZE
        RiLibrettoSections.appendPageRegistroNcEScadenze(
            sb = sb,
            codImpianto = ri.codIntervento
        )

        // 7. PAGINA SEZIONE 4 CLAUSOLE GENERALI & SEZIONE 5 SOTTOSCRIZIONE FORMALE
        RiLibrettoSections.appendPageClausoleEFirme(
            sb = sb,
            ri = ri,
            context = context,
            firmaTecnicoHtml = firmaTecnicoHtml,
            firmaClienteHtml = firmaClienteHtml
        )

        sb.appendLine("""    </form>""")
        sb.appendLine("""</body>""")
        sb.appendLine("""</html>""")
        return sb.toString()
    }
}
