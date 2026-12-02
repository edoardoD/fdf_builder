package manutenzioni.app.service

import com.itextpdf.forms.PdfAcroForm
import com.itextpdf.forms.fields.PdfButtonFormField
import com.itextpdf.forms.fields.properties.CheckBoxType
import com.itextpdf.html2pdf.ConverterProperties
import com.itextpdf.html2pdf.HtmlConverter
import com.itextpdf.kernel.colors.ColorConstants
import com.itextpdf.kernel.colors.DeviceRgb
import com.itextpdf.styledxmlparser.resolver.font.BasicFontProvider
import com.itextpdf.kernel.pdf.PdfArray
import com.itextpdf.kernel.pdf.PdfDictionary
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfName
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.PdfVersion
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.kernel.pdf.WriterProperties
import com.itextpdf.kernel.pdf.annot.PdfAnnotation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import manutenzioni.domain.service.IPdf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Eccezione specifica di dominio lanciata in caso di errore durante la conversione PDF.
 */
class PdfGenerationException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/**
 * Motore iText7 html2pdf con supporto AcroForm interattivi stampabili.
 * Tutte le operazioni di I/O su file e generazione PDF sono confinate rigorosamente a [ioDispatcher].
 */
open class Pdf(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : IPdf {

    override fun buildPdf(htmlFilePath: String, pdfFilePath: String) {
        runBlocking(ioDispatcher) {
            buildPdfAsync(htmlFilePath, pdfFilePath)
        }
    }

    override suspend fun buildPdfAsync(htmlFilePath: String, pdfFilePath: String): Unit = withContext(ioDispatcher) {
        val htmlFile = File(htmlFilePath)
        if (!htmlFile.exists() || !htmlFile.isFile) {
            throw IllegalArgumentException("File HTML sorgente non trovato: $htmlFilePath")
        }

        val pdfFile = File(pdfFilePath)
        pdfFile.parentFile?.mkdirs()

        try {
            val rawPdfBytes = ByteArrayOutputStream()
            FileInputStream(htmlFile).use { htmlInput ->
                val converterProperties = ConverterProperties().apply {
                    setCreateAcroForm(true)
                    setFontProvider(BasicFontProvider(true, true, true))
                }
                PdfWriter(rawPdfBytes, WriterProperties().setPdfVersion(PdfVersion.PDF_1_7)).use { rawWriter ->
                    val rawPdfDoc = PdfDocument(rawWriter)
                    val document = HtmlConverter.convertToDocument(htmlInput, rawPdfDoc, converterProperties)
                    document.close()
                }
            }

            // Secondo passaggio in memoria post-layout: a layout concluso tutti i widget AcroForm sono materializzati
            // e nessuna operazione differita di html2pdf può sovrascrivere i flag di stampa o NeedAppearances.
            PdfReader(ByteArrayInputStream(rawPdfBytes.toByteArray())).use { reader ->
                val writerProperties = WriterProperties().setPdfVersion(PdfVersion.PDF_1_7)
                PdfWriter(FileOutputStream(pdfFile), writerProperties).use { writer ->
                    PdfDocument(reader, writer).use { pdfDoc ->
                        val acroForm = PdfAcroForm.getAcroForm(pdfDoc, false)
                        if (acroForm != null) {
                            for ((_, field) in acroForm.allFormFields) {
                                val isCheckbox = field is PdfButtonFormField && !field.isRadio
                                if (isCheckbox) {
                                    field.setCheckType(CheckBoxType.CROSS)
                                    val borderColor = DeviceRgb(0x33, 0x41, 0x55)
                                    field.childFormAnnotations.forEach { formAnnot ->
                                        formAnnot.setBorderColor(borderColor)
                                        formAnnot.setBackgroundColor(ColorConstants.WHITE)
                                        if (formAnnot.borderWidth <= 0f) {
                                            formAnnot.setBorderWidth(0.8f)
                                        }
                                    }
                                    field.firstFormAnnotation?.let { firstAnnot ->
                                        firstAnnot.setBorderColor(borderColor)
                                        firstAnnot.setBackgroundColor(ColorConstants.WHITE)
                                        if (firstAnnot.borderWidth <= 0f) {
                                            firstAnnot.setBorderWidth(0.8f)
                                        }
                                    }
                                    field.regenerateField()
                                }

                                for (widget in field.widgets) {
                                    // Flag PRINT obbligatorio (ISO 32000-1 bit 3) per stampare i valori compilati su carta e PDF virtuali
                                    widget.setFlag(PdfAnnotation.PRINT)
                                    widget.resetFlag(PdfAnnotation.HIDDEN)
                                    widget.resetFlag(PdfAnnotation.NO_VIEW)

                                    if (isCheckbox) {
                                        val mk = widget.appearanceCharacteristics ?: PdfDictionary().also {
                                            widget.setAppearanceCharacteristics(it)
                                        }
                                        mk.put(PdfName.BC, PdfArray(floatArrayOf(0.2f, 0.255f, 0.333f)))
                                        mk.put(PdfName.BG, PdfArray(floatArrayOf(1f, 1f, 1f)))
                                    }

                                    // Rimuove i bordi interni predefiniti dalle caselle di testo per integrarle con i bordi della tabella HTML,
                                    // preservando invece bordi e indicatori grafici di radio button e checkbox.
                                    if (field !is PdfButtonFormField) {
                                        widget.pdfObject.remove(PdfName.BS)
                                        widget.pdfObject.remove(PdfName.Border)
                                        widget.pdfObject.remove(PdfName.C)
                                    }
                                }
                            }

                            // Forza la rigenerazione visiva dei campi alla compilazione/stampa anche nei viewer e driver virtuali (PDFCreator, Preview, Chrome)
                            acroForm.setNeedAppearances(true)
                            acroForm.setModified()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            if (e is IllegalArgumentException) throw e
            throw PdfGenerationException("Errore durante la conversione PDF ($htmlFilePath -> $pdfFilePath): ${e.message}", e)
        }
    }
}
