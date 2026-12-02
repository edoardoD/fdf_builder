package manutenzioni.domain.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import manutenzioni.app.ui.ManutenzioniUiState
import manutenzioni.app.ui.coordinators.PdfBatchCoordinator
import manutenzioni.app.ui.platform.DirectoryPicker
import manutenzioni.app.ui.platform.SystemFileLauncher
import manutenzioni.domain.ManutenzioneRepository
import manutenzioni.domain.model.*
import manutenzioni.domain.strategy.PdfBatchGenerator
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PdfPrerequisitesValidatorTest {

    @Test
    fun `validateImpianto segnala responsabileSistema, localiProtetti su PARZIALE e parametri ASD mancanti`() {
        val riIncompleto = RilevazioneAntincendio(
            id = "ri-1",
            codIntervento = "RI",
            nomeCompleto = "Rilevazione Incendi",
            estensioneProtezione = EstensioneProtezioneRi.PARZIALE,
            localiProtetti = "   ",
            hasAsd = true,
            classeSensibilitaAsd = null,
            tempoMaxTrasportoAsd = null,
            responsabileSistema = ""
        )

        val missing = PdfPrerequisitesValidator.validateImpianto(riIncompleto)
        assertEquals(4, missing.size)
        assertTrue(missing.any { it.contains("Responsabile del Sistema") })
        assertTrue(missing.any { it.contains("Locali protetti") })
        assertTrue(missing.any { it.contains("Classe di Sensibilità ASD") })
        assertTrue(missing.any { it.contains("Tempo Max Trasporto ASD") })
    }

    @Test
    fun `validateImpianto passa quando tutti i campi Ufficio Tecnico sono compilati`() {
        val riCompleto = RilevazioneAntincendio(
            id = "ri-ok",
            codIntervento = "RI",
            nomeCompleto = "Rilevazione Incendi",
            estensioneProtezione = EstensioneProtezioneRi.PARZIALE,
            localiProtetti = "Reparto Produzione A",
            hasAsd = true,
            classeSensibilitaAsd = ClasseSensibilitaAsd.CLASSE_B,
            tempoMaxTrasportoAsd = TempoTrasportoAsd.MAX_90S,
            responsabileSistema = "Ing. Laura Verdi"
        )

        val missing = PdfPrerequisitesValidator.validateImpianto(riCompleto)
        assertTrue(missing.isEmpty(), "Nessun errore atteso, trovati: $missing")
        assertNull(PdfPrerequisitesValidator.formatBlockingMessage(PdfPrerequisitesValidator.validateSelectedImpianti(listOf(riCompleto))))
    }

    @Test
    fun `PdfBatchCoordinator blocca generazione PDF quando mancano campi Ufficio Tecnico RI`() {
        val riSenzaResponsabile = RilevazioneAntincendio(
            id = "ri-block",
            cantiereId = "c-1",
            codIntervento = "RI",
            nomeCompleto = "Rilevazione Incendi",
            responsabileSistema = null,
            estensioneProtezione = EstensioneProtezioneRi.PARZIALE,
            localiProtetti = null
        )

        var strategyInvoked = false
        val stubStrategy = object : PdfBatchGenerator {
            override fun generateBatch(
                impianto: Impianto,
                frequenza: Periodo,
                outputDir: File,
                copies: Int,
                clienteNome: String?,
                contextImpianti: List<Impianto>,
                cantiereNome: String?,
                nomeManutentore: String?,
                firmaManutentore: String?,
                onProgress: (Int, Int) -> Unit,
                dataInizioContratto: String?,
                dataIntervento: String?,
                dataInterventoPrecedente: String?
            ): BatchResult {
                strategyInvoked = true
                return BatchResult(generatedFiles = emptyList(), totalRequested = copies)
            }
        }

        val uiState = MutableStateFlow(
            ManutenzioniUiState(
                selectedCliente = Cliente(id = "cli-1", nome = "Cliente Test"),
                selectedCantiere = Cantiere(id = "c-1", nome = "Cantiere Test", clienteId = "cli-1"),
                impiantiDelCantiere = listOf(riSenzaResponsabile),
                impiantiSelezionati = mapOf(riSenzaResponsabile.id to true)
            )
        )
        val coordinator = PdfBatchCoordinator(
            repository = FakeRepoStub(),
            pdfStrategy = stubStrategy,
            uiState = uiState,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined,
            directoryPicker = object : DirectoryPicker {
                override fun pickDirectory(title: String): File? = null
            },
            fileLauncher = object : SystemFileLauncher {
                override fun open(file: File) {}
            }
        )

        val tempOut = Files.createTempDirectory("pdf_guard_test_").toFile()
        try {
            coordinator.generatePdfToDirectory(tempOut)
            val err = uiState.value.errorMessage
            assertNotNull(err, "Deve essere impostato un errore bloccante quando mancano campi Ufficio Tecnico")
            assertTrue(err.contains("Responsabile del Sistema"))
            assertTrue(err.contains("Locali protetti"))
            assertTrue(!strategyInvoked, "La generazione PDF non deve essere avviata se la validazione fallisce")
            assertTrue(tempOut.listFiles().isNullOrEmpty(), "Nessun file deve essere creato in outputDir")
        } finally {
            tempOut.deleteRecursively()
        }
    }

    private class FakeRepoStub : ManutenzioneRepository {
        override suspend fun salvaImpianto(impianto: Impianto) {}
        override suspend fun caricaImpianti(): List<Impianto> = emptyList()
        override suspend fun eliminaImpianto(id: String) {}
        override suspend fun getImpianto(codIntervento: String): Impianto? = null
        override suspend fun aggiornaImpiantiGlobalmente(impiantoTemplate: Impianto) {}
        override suspend fun caricaClienti(): List<Cliente> = emptyList()
        override suspend fun salvaCliente(cliente: Cliente) {}
        override suspend fun updateCliente(id: String, newName: String) {}
        override suspend fun eliminaCliente(id: String) {}
        override suspend fun getCantieriForCliente(clienteId: String): List<Cantiere> = emptyList()
        override suspend fun getImpiantiForCantiere(cantiereId: String): List<Impianto> = emptyList()
        override suspend fun salvaCantiere(cantiere: Cantiere) {}
        override suspend fun updateCantiere(id: String, newName: String) {}
        override suspend fun eliminaCantiere(id: String) {}
        override suspend fun caricaComponentiStandard(): List<ComponenteStandard> = emptyList()
        override suspend fun salvaComponenteStandard(componente: ComponenteStandard) {}
        override suspend fun caricaCatalogoApprovato(): List<ComponenteApprovato> = emptyList()
        override suspend fun salvaOAggiornaComponenteApprovato(approvato: ComponenteApprovato) {}
        override suspend fun trovaEquivalentiApprovati(etimClassId: String): List<ComponenteApprovato> = emptyList()
    }
}
