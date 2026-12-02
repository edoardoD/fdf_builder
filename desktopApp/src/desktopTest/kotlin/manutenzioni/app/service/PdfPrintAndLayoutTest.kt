package manutenzioni.app.service

import com.itextpdf.forms.PdfAcroForm
import com.itextpdf.forms.fields.PdfButtonFormField
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.annot.PdfAnnotation
import com.itextpdf.kernel.pdf.canvas.parser.EventType
import com.itextpdf.kernel.pdf.canvas.parser.PdfCanvasProcessor
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor
import com.itextpdf.kernel.pdf.canvas.parser.data.IEventData
import com.itextpdf.kernel.pdf.canvas.parser.data.TextRenderInfo
import com.itextpdf.kernel.pdf.canvas.parser.listener.IEventListener
import com.itextpdf.kernel.pdf.canvas.parser.listener.LocationTextExtractionStrategy
import manutenzioni.app.service.attachments.DefaultTechnicalAttachmentRegistry
import manutenzioni.app.service.attachments.TechnicalSheetHtmlRenderer
import manutenzioni.domain.model.*
import manutenzioni.domain.service.HtmlRenderContext
import manutenzioni.domain.service.attachments.CellTextAlign
import manutenzioni.domain.service.attachments.TableColumn
import manutenzioni.domain.service.attachments.TechnicalCell
import manutenzioni.domain.service.attachments.TechnicalSheetData
import manutenzioni.domain.service.rules.Uni11224RiCatalog
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PdfPrintAndLayoutTest {

    private val htmlService = HtmlService()
    private val pdfEngine = Pdf()

    private fun renderToTempPdf(html: String): File {
        val tempHtml = File.createTempFile("pdf_layout_test_", ".html")
        val tempPdf = File.createTempFile("pdf_layout_test_", ".pdf")
        tempHtml.writeText(html, Charsets.UTF_8)
        try {
            pdfEngine.buildPdf(tempHtml.absolutePath, tempPdf.absolutePath)
            return tempPdf
        } finally {
            tempHtml.delete()
        }
    }

    private fun assertAllWidgetsPrintableAndVisible(pdfDoc: PdfDocument) {
        val form = PdfAcroForm.getAcroForm(pdfDoc, false)
        assertNotNull(form, "AcroForm deve essere presente")
        assertEquals(true, form.needAppearances?.value, "NeedAppearances deve essere true per compatibilità stampa")
        for ((name, field) in form.allFormFields) {
            assertTrue(field.widgets.isNotEmpty(), "Il campo '$name' deve avere almeno un widget")
            for (widget in field.widgets) {
                val flags = widget.flags
                assertTrue(
                    (flags and PdfAnnotation.PRINT) != 0,
                    "Il widget del campo '$name' deve avere il flag PRINT impostato (flags=$flags)"
                )
                assertEquals(
                    0,
                    flags and PdfAnnotation.HIDDEN,
                    "Il widget del campo '$name' non deve essere HIDDEN"
                )
                assertEquals(
                    0,
                    flags and PdfAnnotation.NO_VIEW,
                    "Il widget del campo '$name' non deve avere NO_VIEW"
                )
            }
        }
    }

    private fun findFooterBrandYPoints(page: com.itextpdf.kernel.pdf.PdfPage): List<Float> {
        val ys = mutableListOf<Float>()
        val listener = object : IEventListener {
            override fun eventOccurred(data: IEventData?, type: EventType?) {
                if (type == EventType.RENDER_TEXT && data is TextRenderInfo) {
                    val txt = data.text ?: ""
                    if (txt.contains("Golfarelli", ignoreCase = true)) {
                        ys.add(data.baseline.startPoint.get(com.itextpdf.kernel.geom.Vector.I2))
                    }
                }
            }

            override fun getSupportedEvents(): Set<EventType> = setOf(EventType.RENDER_TEXT)
        }
        PdfCanvasProcessor(listener).processPageContent(page)
        return ys
    }

    private fun assertFooterAndPageNumbersOnAllPages(pdfDoc: PdfDocument) {
        val total = pdfDoc.numberOfPages
        assertTrue(total >= 1)
        for (pageNum in 1..total) {
            val page = pdfDoc.getPage(pageNum)
            val text = PdfTextExtractor.getTextFromPage(page)
            assertTrue(
                text.contains("DESIDERIO IMPIANTI S.R.L."),
                "Pagina $pageNum di $total deve contenere il piè di pagina HTML/CSS 'DESIDERIO IMPIANTI S.R.L.'\nTesto estratto:\n$text"
            )
            assertTrue(
                text.contains("Pagina $pageNum di $total"),
                "Pagina $pageNum di $total deve contenere 'Pagina $pageNum di $total'\nTesto estratto:\n$text"
            )
            val footerYs = findFooterBrandYPoints(page)
            assertTrue(footerYs.isNotEmpty())
            val maxFooterY = footerYs.maxOrNull()!!
            val minFooterY = footerYs.minOrNull()!!
            // Fascia piè di pagina ancorata stabilmente tra ~0.7 cm e ~2.2 cm dal fondo (20pt..65pt)
            assertTrue(
                minFooterY >= 15f && maxFooterY <= 68f,
                "Il piè di pagina su pagina $pageNum deve stare a ~2 cm dal fondo pagina (trovato y=[$minFooterY..$maxFooterY] pt)"
            )
        }
    }

    @Test
    fun `scheda standard con poche righe resta su 1 pagina con campi stampabili e footer HTML a circa 2cm dal fondo`() {
        val quadro = QuadroBT(
            id = "q-short",
            cantiereId = "c-1",
            codIntervento = "Q",
            nomeCompleto = "Quadro Generale",
            sigla = "QG",
            listaAttivita = listOf(
                Attivita(1, "Controllo visivo", "Esame quadro", Periodo(TipoPeriodo.M, 6)),
                Attivita(2, "Prova differenziali", "Test", Periodo(TipoPeriodo.M, 6))
            )
        )
        val html = htmlService.buildHtml(
            HtmlRenderContext(
                impianto = quadro,
                frequenza = Periodo(TipoPeriodo.M, 6),
                attivita = quadro.listaAttivita,
                clienteNome = "Cliente Prova",
                cantiereNome = "Cantiere Prova"
            )
        )
        val pdfFile = renderToTempPdf(html)
        assertTrue(html.contains("data:image/jpeg;base64,"), "Anche le schede standard devono includere il logo aziendale in testa")
        try {
            PdfDocument(PdfReader(pdfFile)).use { pdfDoc ->
                assertEquals(1, pdfDoc.numberOfPages, "La scheda standard 30 righe deve stare su 1 pagina A4")
                assertAllWidgetsPrintableAndVisible(pdfDoc)
                assertFooterAndPageNumbersOnAllPages(pdfDoc)

                val text = PdfTextExtractor.getTextFromPage(pdfDoc.getPage(1), LocationTextExtractionStrategy())
                assertTrue(text.contains("Via I. Golfarelli, 80"))
                assertTrue(hasVectorShadingInPage(pdfDoc.getPage(1)), "Il footer deve contenere uno Shading/Pattern vettoriale PDF per la sfumatura")
            }
        } finally {
            pdfFile.delete()
        }
    }

    private fun hasVectorShadingInPage(page: com.itextpdf.kernel.pdf.PdfPage): Boolean {
        val resources = page.resources ?: return false
        val topShading = resources.getResource(com.itextpdf.kernel.pdf.PdfName.Shading)
        if (topShading != null && topShading.size() > 0) return true
        val topPatterns = resources.getResource(com.itextpdf.kernel.pdf.PdfName.Pattern)
        if (topPatterns != null && topPatterns.size() > 0) return true
        val xObjects = resources.getResource(com.itextpdf.kernel.pdf.PdfName.XObject)
        if (xObjects != null) {
            for (key in xObjects.keySet()) {
                val xObj = xObjects.getAsStream(key) ?: continue
                val subRes = xObj.getAsDictionary(com.itextpdf.kernel.pdf.PdfName.Resources) ?: continue
                val subShading = subRes.getAsDictionary(com.itextpdf.kernel.pdf.PdfName.Shading)
                val subPattern = subRes.getAsDictionary(com.itextpdf.kernel.pdf.PdfName.Pattern)
                if ((subShading != null && subShading.size() > 0) || (subPattern != null && subPattern.size() > 0)) {
                    return true
                }
            }
        }
        return false
    }

    @Test
    fun `foglio tecnico standalone ha footer HTML fisso e numero pagina anche su contenuto corto`() {
        val sheet = TechnicalSheetData(
            codScheda = "Q - QG",
            oggetto = "Quadro Generale BT",
            titoloBanner = "ELENCO INTERRUTTORI DIFFERENZIALI",
            sottotitoloBanner = "VERIFICA DIFFERENZIALI",
            impiantoLabel = "Quadro Generale",
            normative = "CEI 64-8",
            campoAcroFormPrefix = "diff",
            footerDocTitle = "ELENCO INTERRUTTORI DIFFERENZIALI",
            columns = listOf(
                TableColumn("Sigla", 3.0),
                TableColumn("Esito OK", 2.0),
                TableColumn("Note", 14.8)
            ),
            rows = listOf(
                manutenzioni.domain.service.attachments.TechnicalRow(
                    cells = listOf(
                        TechnicalCell.Text("QF1", bold = true),
                        TechnicalCell.Radio("diff_esito_1", "OK", "OK"),
                        TechnicalCell.TextInput("diff_note_1", "Note", label = "Note")
                    )
                )
            )
        )
        val html = TechnicalSheetHtmlRenderer().renderStandaloneHtml(
            data = sheet,
            frequenza = Periodo(TipoPeriodo.M, 6),
            clienteNome = "Cliente Test",
            cantiereNome = "Sede Test"
        )
        val pdfFile = renderToTempPdf(html)
        assertTrue(html.contains("data:image/jpeg;base64,"), "Anche le schede standard devono includere il logo aziendale in testa")
        try {
            PdfDocument(PdfReader(pdfFile)).use { pdfDoc ->
                assertEquals(1, pdfDoc.numberOfPages)
                assertAllWidgetsPrintableAndVisible(pdfDoc)
                assertFooterAndPageNumbersOnAllPages(pdfDoc)
            }
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun `libretto RI presa in carico ha titolo corretto, checkbox spuntabili, niente immagine footer e paginazione su tutte le pagine`() {
        val tantiDispositivi = (1..42).map { idx ->
            DispositivoRilevazione.RivelatoreLoop(
                id = "riv-$idx",
                loop = 1,
                numeroIndirizzo = idx,
                tipo = TipoRivelatore.FUMO,
                descrizione = "ZONA OPERATIVA SENSORE NUMERO $idx",
                installazione = "SOFFITTO",
                zona = "PIANO $idx"
            )
        }
        val ri = RilevazioneAntincendio(
            id = "ri-presa",
            cantiereId = "c-1",
            codIntervento = "RI",
            nomeCompleto = "Impianto Rilevazione Incendi",
            tipoVerbale = TipoVerbaleRi.VERIFICA_INIZIALE_A,
            architettura = ArchitetturaImpiantoRi.INDIRIZZATO,
            hasAsd = true,
            listaDispositivi = tantiDispositivi
        )

        val html = htmlService.buildHtml(
            HtmlRenderContext(
                impianto = ri,
                frequenza = Periodo(TipoPeriodo.M, 6),
                attivita = Uni11224RiCatalog.LISTA_A3_CONTROLLI_SISTEMA,
                clienteNome = "Industrie Rossi S.p.A.",
                cantiereNome = "Stabilimento Forlì"
            )
        )

        // Nessuna immagine bitmap nel footer: piè di pagina costruito in puro HTML/CSS
        assertFalse(html.contains("Desiderio Impianti Footer"), "Non deve più usare la foto bitmap nel piè di pagina")
        assertTrue(html.contains("VERBALE PRESA IN CARICO - VERIFICA INIZIALE E CHECKLIST DOCUMENTALE"))
        assertFalse(html.contains("[  ] OPZIONE"), "Non devono restare [  ] testuali ridondanti accanto ai radio esito")

        val pdfFile = renderToTempPdf(html)
        assertTrue(html.contains("data:image/jpeg;base64,"), "Anche le schede standard devono includere il logo aziendale in testa")
        try {
            PdfDocument(PdfReader(pdfFile)).use { pdfDoc ->
                // Con 42 rivelatori su Loop 1, ELENCO RIL sforerà su più pagine fisiche: il numero di pagina deve apparire su TUTTE!
                assertTrue(pdfDoc.numberOfPages >= 8, "Attese almeno 8 pagine fisiche con 42 rivelatori, trovate ${pdfDoc.numberOfPages}")
                assertAllWidgetsPrintableAndVisible(pdfDoc)
                assertFooterAndPageNumbersOnAllPages(pdfDoc)

                val page1Text = PdfTextExtractor.getTextFromPage(pdfDoc.getPage(1))
                assertTrue(page1Text.contains("VERBALE PRESA IN CARICO - VERIFICA INIZIALE E CHECKLIST DOCUMENTALE"))

                val form = PdfAcroForm.getAcroForm(pdfDoc, false)!!
                val expectedCheckboxes = listOf(
                    "ri_RI_dm3708_si", "ri_RI_dm3708_no",
                    "ri_RI_tipo_verifica_iniziale", "ri_RI_tipo_verifica_presa_carico",
                    "ri_RI_tipo_verifica_modificato", "ri_RI_tipo_verifica_12ennale",
                    "ri_RI_doc_si_1", "ri_RI_doc_no_1",
                    "ri_RI_doc_si_2", "ri_RI_doc_no_2",
                    "ri_RI_doc_si_3", "ri_RI_doc_no_3",
                    "ri_RI_doc_si_4", "ri_RI_doc_no_4",
                    "ri_RI_doc_si_5", "ri_RI_doc_no_5",
                    "ri_RI_doc_si_6", "ri_RI_doc_no_6",
                    "ri_RI_quesito_si_1", "ri_RI_quesito_no_1",
                    "ri_RI_quesito_si_2", "ri_RI_quesito_no_2",
                    "ri_RI_quesito_si_3", "ri_RI_quesito_no_3",
                    "ri_RI_asd_classe_a", "ri_RI_asd_t60"
                )
                for (fieldName in expectedCheckboxes) {
                    val chk = form.getField(fieldName) as? PdfButtonFormField
                    assertNotNull(chk, "Checkbox AcroForm '$fieldName' mancante nel verbale A")
                    assertFalse(chk.isRadio, "'$fieldName' deve essere un checkbox spuntabile")
                }

                // Verifica che 'Presa in Carico Manutenzione' e 'Lista componenti Si' siano pre-spuntate
                assertTrue((form.getField("ri_RI_tipo_verifica_presa_carico").valueAsString ?: "").isNotBlank())
                assertFalse(form.getField("ri_RI_tipo_verifica_presa_carico").valueAsString.equals("Off", ignoreCase = true))

                // Verifica contorno visibile su checkbox (anche non spuntate) e input testuali
                assertTrue(html.contains(".ri-text-input") && html.contains("border: 0.65pt solid #64748B"))
                assertTrue(html.contains(".ri-textarea") && html.contains("border: 0.65pt solid #64748B"))
                val uncheckedWidget = form.getField("ri_RI_tipo_verifica_iniziale").widgets.first()
                val mkDict = uncheckedWidget.appearanceCharacteristics
                assertNotNull(mkDict?.get(com.itextpdf.kernel.pdf.PdfName.BC), "I checkbox non spuntati devono avere un colore bordo visibile (MK/BC)")
                assertTrue((uncheckedWidget.borderStyle?.getAsNumber(com.itextpdf.kernel.pdf.PdfName.W)?.floatValue() ?: 0f) > 0f, "I checkbox devono avere spessore bordo > 0")
                val offStream = uncheckedWidget.getAppearanceObject(com.itextpdf.kernel.pdf.PdfName.N)
                    ?.getAsStream(com.itextpdf.kernel.pdf.PdfName("Off"))
                assertNotNull(offStream, "Il checkbox non spuntato deve avere lo stream AP/N/Off generato")
                val offContent = String(offStream.bytes, Charsets.US_ASCII)
                assertTrue(offContent.contains("rg") && offContent.contains("re"), "Lo stream Off deve disegnare il rettangolo visibile del checkbox")
            }
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun `libretto RI verifica periodica B ha checkbox ricambi, quesiti e numero pagina su tutte le pagine`() {
        val ri = RilevazioneAntincendio(
            id = "ri-b",
            cantiereId = "c-1",
            codIntervento = "RI",
            nomeCompleto = "Rilevazione Incendi",
            tipoVerbale = TipoVerbaleRi.VERIFICA_PERIODICA_B
        )
        val html = htmlService.buildHtml(
            HtmlRenderContext(
                impianto = ri,
                frequenza = Periodo(TipoPeriodo.M, 6),
                attivita = Uni11224RiCatalog.LISTA_B2_VERIFICA_PERIODICA_SISTEMA,
                clienteNome = "Cliente B",
                cantiereNome = "Cantiere B"
            )
        )
        assertTrue(html.contains("#3366FF") && html.contains("#B4C6E7") && html.contains("#D9E1F2"))
        assertFalse(html.contains("#1B365D"))
        assertFalse(html.contains("#1F4E78"))
        assertFalse(html.contains("#2980B9"))
        assertTrue(html.contains("Verificatore / Manutentore:"))
        assertTrue(html.contains(">4.1<") && html.contains(">4.4<"))
        val pdfFile = renderToTempPdf(html)
        assertTrue(html.contains("data:image/jpeg;base64,"), "Anche le schede standard devono includere il logo aziendale in testa")
        try {
            PdfDocument(PdfReader(pdfFile)).use { pdfDoc ->
                assertAllWidgetsPrintableAndVisible(pdfDoc)
                assertFooterAndPageNumbersOnAllPages(pdfDoc)

                val form = PdfAcroForm.getAcroForm(pdfDoc, false)!!
                val bCheckboxes = listOf(
                    "ri_RI_tipo_verifica_periodica",
                    "ri_RI_tipo_verifica_ordinaria",
                    "ri_RI_tipo_verifica_straordinaria",
                    "ri_RI_ricambi_pos",
                    "ri_RI_ricambi_neg"
                )
                for (name in bCheckboxes) {
                    val f = form.getField(name) as? PdfButtonFormField
                    assertNotNull(f, "Checkbox '$name' mancante nel verbale B")
                    assertFalse(f.isRadio)
                }
            }
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun `riepilogo generale intervento ha footer HTML fisso, numero pagina e widget stampabili`() {
        val cantiere = Cantiere(id = "c-1", clienteId = "cli-1", nome = "Sede Unica", indirizzo = "Via Roma 1")
        val cliente = Cliente(id = "cli-1", nome = "Cliente Riepilogo")
        val quadro = QuadroBT(id = "q-1", cantiereId = "c-1", codIntervento = "Q", nomeCompleto = "Quadro", sigla = "Q1")
        val html = RiepilogoInterventoHtmlRenderer().buildRiepilogoHtml(
            cliente = cliente,
            cantiere = cantiere,
            impianti = listOf(quadro),
            frequenzeSelezionatePerImpianto = mapOf(quadro.id to setOf(Periodo(TipoPeriodo.M, 6)))
        )
        assertTrue(html.contains("data:image/jpeg;base64,"), "Il riepilogo intervento deve includere il logo aziendale")
        assertTrue(html.contains("#3366FF") && html.contains("#B4C6E7") && html.contains("#D9E1F2"))
        assertFalse(html.contains("#1E3A8A"))
        val pdfFile = renderToTempPdf(html)
        assertTrue(html.contains("data:image/jpeg;base64,"), "Anche le schede standard devono includere il logo aziendale in testa")
        try {
            PdfDocument(PdfReader(pdfFile)).use { pdfDoc ->
                assertAllWidgetsPrintableAndVisible(pdfDoc)
                assertFooterAndPageNumbersOnAllPages(pdfDoc)
            }
        } finally {
            pdfFile.delete()
        }
    }
}
