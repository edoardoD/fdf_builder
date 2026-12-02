package manutenzioni.domain.service

import manutenzioni.domain.model.*
import manutenzioni.domain.service.rules.Uni11224RiCatalog
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Provider registrabile secondo l'Open-Closed Principle per la creazione e normalizzazione
 * di una specifica sottoclasse polimorfica di [Impianto] a partire da un [codIntervento]
 * o da un'istanza generica deserializzata (es. JSON / MongoDB / editor di nuovo impianto).
 */
interface ImpiantoTypeProvider {
    val priority: Int get() = 0

    fun matches(codIntervento: String, source: Impianto?): Boolean

    fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto
}

/**
 * Contratto Factory di dominio per la materializzazione polimorfica degli impianti.
 */
interface ImpiantoFactory {
    fun normalize(source: Impianto): Impianto

    fun createFromBasicParams(
        base: Impianto,
        codIntervento: String = base.codIntervento,
        nomeCompleto: String = base.nomeCompleto,
        premessa: String? = base.premessa,
        listaAttivita: List<Attivita> = base.listaAttivita,
        listaNormative: List<Normativa> = base.listaNormative,
        cantiereId: String? = base.cantiereId,
        quantita: Int = base.quantita,
        noteSpecifiche: String? = base.noteSpecifiche
    ): Impianto

    fun instantiateForCantiere(template: Impianto, cantiereId: String?): Impianto =
        normalize(template).instantiateForCantiere(cantiereId)
}

/**
 * Factory thread-safe a registro (OCP) per la creazione e normalizzazione dei sottotipi di [Impianto].
 *
 * Centralizza nel Domain Layer la logica precedentemente sparsa tra `Impianto.normalizeType()`
 * e i `when` manuali di salvataggio nell'editor UI.
 */
class DefaultImpiantoFactory(
    customProviders: List<ImpiantoTypeProvider>? = null
) : ImpiantoFactory {

    private val providers = CopyOnWriteArrayList<ImpiantoTypeProvider>(
        customProviders ?: createDefaultProviders()
    )

    fun registerProvider(provider: ImpiantoTypeProvider) {
        providers.add(provider)
    }

    fun getRegisteredProviders(): List<ImpiantoTypeProvider> =
        providers.sortedByDescending { it.priority }

    fun resetToDefaults() {
        providers.clear()
        providers.addAll(createDefaultProviders())
    }

    override fun normalize(source: Impianto): Impianto {
        val numberedAttivita = source.listaAttivita.mapIndexed { idx, att ->
            if (att.nAttivita == idx + 1) att else att.copy(nAttivita = idx + 1)
        }
        val matched = providers
            .sortedByDescending { it.priority }
            .firstOrNull { it.matches(source.codIntervento, source) }

        return matched?.materialize(source, numberedAttivita)
            ?: if (numberedAttivita != source.listaAttivita) {
                source.copyWithBasicParams(listaAttivita = numberedAttivita)
            } else {
                source
            }
    }

    override fun createFromBasicParams(
        base: Impianto,
        codIntervento: String,
        nomeCompleto: String,
        premessa: String?,
        listaAttivita: List<Attivita>,
        listaNormative: List<Normativa>,
        cantiereId: String?,
        quantita: Int,
        noteSpecifiche: String?
    ): Impianto {
        val updated = base.copyWithBasicParams(
            codIntervento = codIntervento,
            nomeCompleto = nomeCompleto,
            premessa = premessa,
            listaAttivita = listaAttivita,
            listaNormative = listaNormative,
            cantiereId = cantiereId,
            quantita = quantita,
            noteSpecifiche = noteSpecifiche
        )
        return normalize(updated)
    }

    companion object {
        fun createDefaultProviders(): List<ImpiantoTypeProvider> = listOf(
            QuadroMqtImpiantoProvider(),
            EmergenzaImpiantoProvider(),
            QuadroBtImpiantoProvider(),
            AntincendioImpiantoProvider(),
            GasImpiantoProvider()
        )

        val shared: DefaultImpiantoFactory by lazy {
            DefaultImpiantoFactory()
        }
    }
}

private class QuadroMqtImpiantoProvider : ImpiantoTypeProvider {
    override val priority: Int = 20

    override fun matches(codIntervento: String, source: Impianto?): Boolean =
        ImpiantoCodici.isQuadroMQT(codIntervento)

    override fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto {
        return if (source is QuadroMQT) {
            val withUpdatedAttivita =
                if (numberedAttivita != source.listaAttivita) source.copy(listaAttivita = numberedAttivita) else source
            val effectiveSwitch = withUpdatedAttivita.tipoInterruttore
            if (effectiveSwitch != null) {
                withUpdatedAttivita.withTipoInterruttore(effectiveSwitch)
            } else {
                withUpdatedAttivita
            }
        } else {
            QuadroMQT(
                id = source.id,
                codIntervento = source.codIntervento,
                nomeCompleto = source.nomeCompleto,
                premessa = source.premessa,
                listaAttivita = numberedAttivita,
                listaNormative = source.listaNormative,
                cantiereId = source.cantiereId,
                quantita = source.quantita,
                noteSpecifiche = source.noteSpecifiche
            )
        }
    }
}

private class EmergenzaImpiantoProvider : ImpiantoTypeProvider {
    override val priority: Int = 10

    override fun matches(codIntervento: String, source: Impianto?): Boolean =
        ImpiantoCodici.isEmergenza(codIntervento)

    override fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto {
        return if (source is ImpiantoEmergenza) {
            if (numberedAttivita != source.listaAttivita) source.copy(listaAttivita = numberedAttivita) else source
        } else {
            ImpiantoEmergenza(
                id = source.id,
                codIntervento = source.codIntervento,
                nomeCompleto = source.nomeCompleto,
                premessa = source.premessa,
                listaAttivita = numberedAttivita,
                listaNormative = source.listaNormative,
                cantiereId = source.cantiereId,
                quantita = source.quantita,
                noteSpecifiche = source.noteSpecifiche,
                listaLampade = emptyList()
            )
        }
    }
}

private class QuadroBtImpiantoProvider : ImpiantoTypeProvider {
    override val priority: Int = 10

    override fun matches(codIntervento: String, source: Impianto?): Boolean =
        ImpiantoCodici.isQuadroBT(codIntervento)

    override fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto {
        return if (source is QuadroBT) {
            if (numberedAttivita != source.listaAttivita) source.copy(listaAttivita = numberedAttivita) else source
        } else {
            QuadroBT(
                id = source.id,
                codIntervento = source.codIntervento,
                nomeCompleto = source.nomeCompleto,
                premessa = source.premessa,
                listaAttivita = numberedAttivita,
                listaNormative = source.listaNormative,
                cantiereId = source.cantiereId,
                quantita = source.quantita,
                noteSpecifiche = source.noteSpecifiche,
                sigla = "",
                descrizioneQuadro = "",
                listaInterruttori = emptyList()
            )
        }
    }
}

private class AntincendioImpiantoProvider : ImpiantoTypeProvider {
    override val priority: Int = 10

    override fun matches(codIntervento: String, source: Impianto?): Boolean =
        ImpiantoCodici.isAntincendio(codIntervento)

    override fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto {
        val normalizedAttivita = Uni11224RiCatalog.normalizeRiAttivita(numberedAttivita)
        return if (source is RilevazioneAntincendio) {
            val resolvedPremessa = source.premessa ?: Uni11224RiCatalog.PREMESSA_SICUREZZA_RI
            val resolvedNormative = source.listaNormative.ifEmpty { Uni11224RiCatalog.LISTA_NORMATIVE_RI }
            if (normalizedAttivita != source.listaAttivita ||
                resolvedPremessa != source.premessa ||
                resolvedNormative != source.listaNormative
            ) {
                source.copy(
                    premessa = resolvedPremessa,
                    listaAttivita = normalizedAttivita,
                    listaNormative = resolvedNormative
                )
            } else {
                source
            }
        } else {
            RilevazioneAntincendio(
                id = source.id,
                codIntervento = source.codIntervento,
                nomeCompleto = source.nomeCompleto,
                premessa = source.premessa ?: Uni11224RiCatalog.PREMESSA_SICUREZZA_RI,
                listaAttivita = normalizedAttivita,
                listaNormative = source.listaNormative.ifEmpty { Uni11224RiCatalog.LISTA_NORMATIVE_RI },
                cantiereId = source.cantiereId,
                quantita = source.quantita,
                noteSpecifiche = source.noteSpecifiche,
                quantitaComponenti = (source as? ImpiantoRilevazione)?.quantitaComponenti ?: emptyMap(),
                listaDispositivi = emptyList()
            )
        }
    }
}

private class GasImpiantoProvider : ImpiantoTypeProvider {
    override val priority: Int = 10

    override fun matches(codIntervento: String, source: Impianto?): Boolean =
        ImpiantoCodici.isGas(codIntervento)

    override fun materialize(source: Impianto, numberedAttivita: List<Attivita>): Impianto {
        return if (source is RilevazioneGas) {
            if (numberedAttivita != source.listaAttivita) source.copy(listaAttivita = numberedAttivita) else source
        } else {
            RilevazioneGas(
                id = source.id,
                codIntervento = source.codIntervento,
                nomeCompleto = source.nomeCompleto,
                premessa = source.premessa,
                listaAttivita = numberedAttivita,
                listaNormative = source.listaNormative,
                cantiereId = source.cantiereId,
                quantita = source.quantita,
                noteSpecifiche = source.noteSpecifiche,
                quantitaComponenti = (source as? ImpiantoRilevazione)?.quantitaComponenti ?: emptyMap()
            )
        }
    }
}
