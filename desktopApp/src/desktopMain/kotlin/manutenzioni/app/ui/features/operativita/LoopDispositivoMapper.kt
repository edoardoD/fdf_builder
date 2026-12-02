package manutenzioni.app.ui.features.operativita

import manutenzioni.domain.model.DispositivoRilevazione
import manutenzioni.domain.model.TipoComponenteComuneAntincendio
import manutenzioni.domain.model.TipoModuloAntincendio
import manutenzioni.domain.model.TipoRivelatore
import java.util.UUID

sealed interface SezioneInserimentoAntincendio {
    object Comuni : SezioneInserimentoAntincendio
    data class Loop(val numero: Int) : SezioneInserimentoAntincendio
}

enum class FamigliaDispositivoLoop(val label: String) {
    RIVELATORE("Rivelatori"),
    MODULO("Moduli")
}

data class DispositivoComuneDraft(
    val id: String = UUID.randomUUID().toString(),
    val tipo: TipoComponenteComuneAntincendio = TipoComponenteComuneAntincendio.CENTRALE_INCENDIO,
    val indirizzo: String = "",
    val descrizione: String = "",
    val installazione: String = "",
    val zona: String = "",
    val dataInstallazione: String = "",
    val note: String = ""
)

data class DispositivoLoopDraft(
    val id: String = UUID.randomUUID().toString(),
    val loop: Int,
    val famiglia: FamigliaDispositivoLoop,
    val numeroIndirizzo: Int? = null,
    val tipoRivelatore: TipoRivelatore = TipoRivelatore.FUMO,
    val tipoModulo: TipoModuloAntincendio = TipoModuloAntincendio.PULSANTE,
    val tipoCustom: String = "",
    val descrizione: String = "",
    val installazione: String = "",
    val zona: String = "",
    val dataInstallazione: String = "",
    val note: String = ""
)

internal val INSTALLAZIONI_SUGGERITE = listOf(
    "A VISTA", "CONTROSOFFITTO", "PAVIMENTO", "CANALE"
)

fun DispositivoRilevazione.ComponenteComune.toComuneDraft(): DispositivoComuneDraft =
    DispositivoComuneDraft(
        id = id,
        tipo = tipo,
        indirizzo = indirizzo,
        descrizione = descrizione,
        installazione = installazione.orEmpty(),
        zona = zona.orEmpty(),
        dataInstallazione = dataInstallazione.orEmpty(),
        note = note.orEmpty()
    )

fun DispositivoRilevazione.toLoopDraftOrNull(): DispositivoLoopDraft? = when (this) {
    is DispositivoRilevazione.RivelatoreLoop -> DispositivoLoopDraft(
        id = id,
        loop = loop,
        famiglia = FamigliaDispositivoLoop.RIVELATORE,
        numeroIndirizzo = numeroIndirizzo,
        tipoRivelatore = tipo,
        descrizione = descrizione,
        installazione = installazione.orEmpty(),
        zona = zona.orEmpty(),
        dataInstallazione = dataInstallazione.orEmpty(),
        note = note.orEmpty()
    )
    is DispositivoRilevazione.ModuloLoop -> DispositivoLoopDraft(
        id = id,
        loop = loop,
        famiglia = FamigliaDispositivoLoop.MODULO,
        numeroIndirizzo = numeroIndirizzo,
        tipoModulo = tipo,
        tipoCustom = tipoCustom.orEmpty(),
        descrizione = descrizione,
        installazione = installazione.orEmpty(),
        zona = zona.orEmpty(),
        dataInstallazione = dataInstallazione.orEmpty(),
        note = note.orEmpty()
    )
    is DispositivoRilevazione.ComponenteComune -> null
}

/**
 * Calcola il prossimo indirizzo progressivo da proporre quando si aggiunge una nuova riga al Loop.
 *
 * A differenza della ricerca del primo "buco" libero da 1, propone sempre `maxIndirizzoUsato + 1`
 * (es. se sono presenti 1..4 e 7..30, propone 31 anziché riproporre forzosamente i buchi 5 e 6).
 * Solo se è già stato raggiunto l'indirizzo 150 ripiega sul primo indirizzo libero disponibile in 1..150.
 */
fun computeNextSequentialLoopAddress(usati: Set<Int>): Int {
    val validi = usati.filter { it in 1..150 }.toSet()
    val maxUsato = validi.maxOrNull() ?: 0
    return if (maxUsato < 150) {
        maxUsato + 1
    } else {
        (1..150).firstOrNull { it !in validi } ?: 150
    }
}

/**
 * Restituisce gli indirizzi lasciati vuoti ("buchi") compresi tra 1 e l'indirizzo massimo utilizzato
 * nel Loop (es. se sono presenti 1..4 e 7..30, restituisce `[5, 6]`).
 */
fun computeMissingLoopAddresses(usati: Set<Int>): List<Int> {
    val validi = usati.filter { it in 1..150 }.toSet()
    val maxUsato = validi.maxOrNull() ?: return emptyList()
    return (1..maxUsato).filter { it !in validi }
}

/**
 * Costruisce la lista ordinata di [DispositivoLoopDraft] per l'editor a griglia,
 * includendo sia i dispositivi esistenti sia righe vuote pre-indirizzate per eventuali indirizzi
 * lasciati vuoti tra `1` e `maxIndirizzo` (es. 5 e 6 mancanti tra 1..4 e 7..30).
 *
 * In questo modo l'utente vede nella griglia l'intera sequenza 1..maxIndirizzo:
 * - può compilare con 1 click gli indirizzi lasciati vuoti (es. 5 o 6)
 * - può lasciare in bianco gli indirizzi non installati (che vengono ignorati al salvataggio)
 * - può cliccare '+ Aggiungi Riga' / '+5 Righe' per aggiungere nuovi indirizzi in coda (`max + 1`, es. 31, 32...).
 */
fun buildLoopDraftsWithEmptyGaps(
    dispositiviEsistenti: List<DispositivoRilevazione>
): List<DispositivoLoopDraft> {
    val rawDrafts = dispositiviEsistenti.mapNotNull { it.toLoopDraftOrNull() }
    if (rawDrafts.isEmpty()) return emptyList()

    val result = mutableListOf<DispositivoLoopDraft>()
    for (loopNum in 1..8) {
        for (famiglia in FamigliaDispositivoLoop.values()) {
            val group = rawDrafts.filter { it.loop == loopNum && it.famiglia == famiglia }
            if (group.isEmpty()) continue
            val byAddress = group.groupBy { it.numeroIndirizzo }
            val maxAddr = group.mapNotNull { it.numeroIndirizzo }.filter { it in 1..150 }.maxOrNull() ?: 0
            for (addr in 1..maxAddr) {
                val matches = byAddress[addr]
                if (!matches.isNullOrEmpty()) {
                    result.addAll(matches)
                } else {
                    result.add(
                        DispositivoLoopDraft(
                            loop = loopNum,
                            famiglia = famiglia,
                            numeroIndirizzo = addr,
                            descrizione = ""
                        )
                    )
                }
            }
            group.filter { it.numeroIndirizzo == null || it.numeroIndirizzo !in 1..maxAddr }
                .forEach { result.add(it) }
        }
    }
    return result
}
