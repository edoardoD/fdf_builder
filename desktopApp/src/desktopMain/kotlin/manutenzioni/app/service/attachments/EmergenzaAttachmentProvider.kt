package manutenzioni.app.service.attachments

import manutenzioni.domain.model.Impianto
import manutenzioni.domain.model.ImpiantoEmergenza
import manutenzioni.domain.model.Periodo
import manutenzioni.domain.service.attachments.*

/**
 * Provider per la generazione dell'allegato "LAMPADE DI EMERGENZA"
 * associato all'impianto di illuminazione di emergenza.
 */
class EmergenzaAttachmentProvider : TechnicalAttachmentProvider {

    override fun canHandle(impianto: Impianto): Boolean {
        return impianto is ImpiantoEmergenza && impianto.listaLampade.isNotEmpty()
    }

    override fun buildPremessaSummary(impianto: Impianto): String? = null

    override fun buildSheetData(
        impianto: Impianto,
        frequenza: Periodo,
        clienteNome: String?
    ): TechnicalSheetData? {
        val emerg = impianto as? ImpiantoEmergenza ?: return null
        if (emerg.listaLampade.isEmpty()) return null

        val columns = listOf(
            TableColumn("Nr.", 0.6),
            TableColumn("Sigla", 1.2),
            TableColumn("Produttore", 1.8),
            TableColumn("Modello", 2.4),
            TableColumn("Codice", 1.8),
            TableColumn("Batteria", 1.2),
            TableColumn("Zona", 2.4),
            TableColumn(
                title = "Test funzionamento",
                subColumns = listOf(
                    SubColumn("OK", 0.9),
                    SubColumn("NON OK", 1.1)
                )
            ),
            TableColumn(
                title = "Test autonomia",
                subColumns = listOf(
                    SubColumn("OK", 0.9),
                    SubColumn("NON OK", 1.1)
                )
            ),
            TableColumn("Note", 3.0)
        )

        val rows = emerg.listaLampade.mapIndexed { idx, lampada ->
            val rowNum = idx + 1
            val funzRadioName = "emerg_funz_${emerg.codIntervento}_$rowNum"
            val autRadioName = "emerg_aut_${emerg.codIntervento}_$rowNum"
            val noteFieldName = "emerg_note_${emerg.codIntervento}_$rowNum"

            val cells = listOf(
                TechnicalCell.Text(rowNum.toString(), fontSizePt = 7.5),
                TechnicalCell.Text(lampada.sigla, bold = true, fontSizePt = 7.5),
                TechnicalCell.Text(lampada.produttore ?: "", align = CellTextAlign.CENTER, fontSizePt = 7.2),
                TechnicalCell.Text(lampada.modello, align = CellTextAlign.LEFT, fontSizePt = 7.2),
                TechnicalCell.Text(lampada.codice ?: "", align = CellTextAlign.CENTER, fontSizePt = 7.2),
                TechnicalCell.Text(lampada.autonomia, fontSizePt = 7.5),
                TechnicalCell.Text(lampada.posizione ?: "", align = CellTextAlign.LEFT, fontSizePt = 7.2),
                TechnicalCell.Radio(funzRadioName, "OK", "Funzionamento OK"),
                TechnicalCell.Radio(funzRadioName, "NON_OK", "Funzionamento NON OK"),
                TechnicalCell.Radio(autRadioName, "OK", "Autonomia OK"),
                TechnicalCell.Radio(autRadioName, "NON_OK", "Autonomia NON OK"),
                TechnicalCell.TextInput(
                    fieldName = noteFieldName,
                    label = "Note",
                    fontSizePt = 8.0,
                    initialValue = lampada.note ?: ""
                )
            )

            TechnicalRow(heightCm = 0.58, cells = cells)
        }

        val isSicurezza = emerg.codIntervento.equals("IS", ignoreCase = true)
        val banner = if (isSicurezza) "ILLUMINAZIONE DI SICUREZZA" else "LAMPADE DI EMERGENZA"
        val subtitolo = if (isSicurezza) {
            "Registro verifiche periodiche illuminazione di sicurezza (UNI 11222)"
        } else {
            "Elenco e verifiche periodiche illuminazione di emergenza (UNI 11222)"
        }

        return TechnicalSheetData(
            codScheda = emerg.codIntervento,
            oggetto = if (isSicurezza) "IS" else "EM",
            titoloBanner = banner,
            sottotitoloBanner = subtitolo,
            impiantoLabel = emerg.nomeCompleto,
            sitoLabel = null,
            normative = "NORME CEI 64-8:2012, CEI EN 60598-2-22:2015, CEI EN 1838:2014, UNI 11222:2013",
            campoAcroFormPrefix = "emerg",
            columns = columns,
            rows = rows,
            footerDocTitle = banner
        )
    }
}
