package manutenzioni.domain.model

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import manutenzioni.app.data.JsonManutenzioneRepository
import manutenzioni.app.data.storage.JsonDatabaseStorage
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TipoDispositivoRiCrudTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    @Test
    fun `rivelatore e modulo loop preservano compatibilita enum e supportano tipi custom`() {
        val rivEnum = DispositivoRilevazione.RivelatoreLoop(
            loop = 1,
            numeroIndirizzo = 1,
            tipo = TipoRivelatore.OTTICO,
            descrizione = "UFFICIO"
        )
        assertEquals("OTTICO", rivEnum.labelTipo)
        assertNull(rivEnum.tipoCustom)

        val rivCustom = rivEnum.withTipoLabel("  multisensore ")
        assertEquals("MULTISENSORE", rivCustom.labelTipo)
        assertEquals("MULTISENSORE", rivCustom.tipoCustom)

        // Ritorno su una label enum standard ripulisce tipoCustom
        val rivBack = rivCustom.withTipoLabel("barr.")
        assertEquals(TipoRivelatore.BARRIERA, rivBack.tipo)
        assertEquals("BARR.", rivBack.labelTipo)
        assertNull(rivBack.tipoCustom)

        val modCustom = DispositivoRilevazione.ModuloLoop(
            loop = 2,
            numeroIndirizzo = 10,
            descrizione = "QUADRO"
        ).withTipoLabel("MODULO RADIO")
        assertEquals(TipoModuloAntincendio.ALTRO, modCustom.tipo)
        assertEquals("MODULO RADIO", modCustom.tipoCustom)
        assertEquals("MODULO RADIO", modCustom.labelTipo)
    }

    @Test
    fun `deserializzazione JSON legacy senza tipoCustom o tipiCatalogo mantiene i default`() {
        val legacyJson = """
            {
              "type": "RilevazioneAntincendio",
              "id": "ri-legacy",
              "codIntervento": "RI",
              "nomeCompleto": "Impianto Rilevazione Incendi",
              "listaDispositivi": [
                {
                  "type": "RivelatoreLoop",
                  "id": "r1",
                  "loop": 1,
                  "numeroIndirizzo": 1,
                  "tipo": "BARRIERA",
                  "descrizione": "ATRIO"
                },
                {
                  "type": "ModuloLoop",
                  "id": "m1",
                  "loop": 1,
                  "numeroIndirizzo": 2,
                  "tipo": "M701",
                  "descrizione": "PORTA REI"
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString(Impianto.serializer(), legacyJson) as RilevazioneAntincendio
        assertEquals(TipoRivelatore.DEFAULT_LABELS, decoded.tipiRivelatoreEffettivi)
        assertEquals(TipoModuloAntincendio.DEFAULT_LABELS, decoded.tipiModuloEffettivi)
        assertEquals("BARR.", decoded.listaDispositivi[0].labelTipo)
        assertEquals("M701", decoded.listaDispositivi[1].labelTipo)
    }

    @Test
    fun `crud su tipi rivelatore e modulo valida duplicati, rinomina in cascata e riassegna all eliminazione`() {
        val base = RilevazioneAntincendio(
            id = "ri-master",
            codIntervento = "RI",
            nomeCompleto = "RI Master",
            listaDispositivi = listOf(
                DispositivoRilevazione.RivelatoreLoop(
                    id = "r1",
                    loop = 1,
                    numeroIndirizzo = 1,
                    tipo = TipoRivelatore.BARRIERA,
                    descrizione = "MAGAZZINO"
                ),
                DispositivoRilevazione.ModuloLoop(
                    id = "m1",
                    loop = 1,
                    numeroIndirizzo = 2,
                    tipo = TipoModuloAntincendio.M701,
                    descrizione = "SERRANDA"
                )
            )
        )

        // Create + duplicate guard
        val afterAdd = base
            .aggiungiTipoRivelatore("multisensore")
            .aggiungiTipoModulo("modulo radio")
        assertTrue("MULTISENSORE" in afterAdd.tipiRivelatoreEffettivi)
        assertTrue("MODULO RADIO" in afterAdd.tipiModuloEffettivi)
        assertFailsWith<IllegalArgumentException> { afterAdd.aggiungiTipoRivelatore("MULTISENSORE") }
        assertFailsWith<IllegalArgumentException> { afterAdd.aggiungiTipoRivelatore("  ") }
        assertFailsWith<IllegalArgumentException> { afterAdd.aggiungiTipoModulo("pulsante") }

        // Rename cascade + copyWithBasicParams preservation
        val afterRename = afterAdd
            .rinominaTipoRivelatore("BARR.", "BARRIERA LINEARE")
            .rinominaTipoModulo("M701", "M701-REV")
            .copyWithBasicParams(nomeCompleto = "RI Master Aggiornato") as RilevazioneAntincendio

        assertTrue("BARRIERA LINEARE" in afterRename.tipiRivelatoreEffettivi)
        assertTrue("BARR." !in afterRename.tipiRivelatoreEffettivi)
        assertEquals("BARRIERA LINEARE", afterRename.listaDispositivi.first { it.id == "r1" }.labelTipo)
        assertEquals("M701-REV", afterRename.listaDispositivi.first { it.id == "m1" }.labelTipo)

        // Delete with replacement + last-type guard
        val afterDelete = afterRename
            .eliminaTipoRivelatore("BARRIERA LINEARE", "MULTISENSORE")
            .eliminaTipoModulo("M701-REV", "MODULO RADIO")

        assertTrue("BARRIERA LINEARE" !in afterDelete.tipiRivelatoreEffettivi)
        assertEquals("MULTISENSORE", afterDelete.listaDispositivi.first { it.id == "r1" }.labelTipo)
        assertEquals("MODULO RADIO", afterDelete.listaDispositivi.first { it.id == "m1" }.labelTipo)

        // Ridurre fino a 1 tipo e verificare blocco ultimo tipo
        var singletonRiv = afterDelete
        while (singletonRiv.tipiRivelatoreEffettivi.size > 1) {
            val rim = singletonRiv.tipiRivelatoreEffettivi.last()
            val keep = singletonRiv.tipiRivelatoreEffettivi.first()
            singletonRiv = singletonRiv.eliminaTipoRivelatore(rim, keep)
        }
        assertFailsWith<IllegalArgumentException> {
            singletonRiv.eliminaTipoRivelatore(
                singletonRiv.tipiRivelatoreEffettivi.first(),
                singletonRiv.tipiRivelatoreEffettivi.first()
            )
        }
    }

    @Test
    fun `aggiornaImpiantiGlobalmente da Database Master aggiorna tutti i cantieri RI esistenti su repository JSON`() = runBlocking {
        val tempFile = Files.createTempFile("ri_crud_global_", ".json").toFile()
        tempFile.deleteOnExit()

        val master = RilevazioneAntincendio(
            id = "ri-global",
            codIntervento = "RI",
            nomeCompleto = "Impianto Rilevazione Incendi",
            cantiereId = null
        )
        val cantiereImp = RilevazioneAntincendio(
            id = "ri-cant-1",
            codIntervento = "RI",
            nomeCompleto = "Impianto Rilevazione Incendi",
            cantiereId = "cant-1",
            listaDispositivi = listOf(
                DispositivoRilevazione.RivelatoreLoop(
                    id = "dev-r1",
                    loop = 1,
                    numeroIndirizzo = 5,
                    tipo = TipoRivelatore.BARRIERA,
                    descrizione = "CAPANNONE A"
                ),
                DispositivoRilevazione.ModuloLoop(
                    id = "dev-m1",
                    loop = 1,
                    numeroIndirizzo = 6,
                    tipo = TipoModuloAntincendio.M710,
                    descrizione = "EVACUATORE"
                )
            )
        )

        val repo = JsonManutenzioneRepository(JsonDatabaseStorage(tempFile))
        repo.salvaImpianto(master)
        repo.salvaImpianto(cantiereImp)

        val editedMaster = master
            .aggiungiTipoRivelatore("FIAMMA IR")
            .rinominaTipoRivelatore("BARR.", "BARRIERA OTTICA")
            .eliminaTipoModulo("M710", "MODULO DI COMANDO")
            .aggiungiTipoModulo("MODULO RADIO")

        repo.aggiornaImpiantiGlobalmente(editedMaster)

        val reloaded = repo.caricaImpianti().filterIsInstance<RilevazioneAntincendio>()
        val reloadedGlobal = reloaded.first { it.cantiereId == null }
        val reloadedCantiere = reloaded.first { it.cantiereId == "cant-1" }

        assertTrue("FIAMMA IR" in reloadedGlobal.tipiRivelatoreEffettivi)
        assertTrue("FIAMMA IR" in reloadedCantiere.tipiRivelatoreEffettivi)
        assertTrue("BARRIERA OTTICA" in reloadedCantiere.tipiRivelatoreEffettivi)
        assertTrue("MODULO RADIO" in reloadedCantiere.tipiModuloEffettivi)
        assertTrue("M710" !in reloadedCantiere.tipiModuloEffettivi)

        assertEquals("BARRIERA OTTICA", reloadedCantiere.listaDispositivi.first { it.id == "dev-r1" }.labelTipo)
        assertEquals("MODULO DI COMANDO", reloadedCantiere.listaDispositivi.first { it.id == "dev-m1" }.labelTipo)

        // Verifica anche propagazione nell'allegato tecnico ELENCO RIL PDF
        val sheets = manutenzioni.app.service.attachments.AntincendioAttachmentProvider()
            .buildSheetsData(reloadedCantiere, Periodo(TipoPeriodo.M, 6), "Cliente Test")
        assertTrue(sheets.isNotEmpty())
        val renderedHtml = manutenzioni.app.service.attachments.TechnicalSheetHtmlRenderer()
            .render(sheets.first(), Periodo(TipoPeriodo.M, 6), "Cliente Test")
        assertTrue(renderedHtml.contains("BARRIERA OTTICA"))
    }
}
