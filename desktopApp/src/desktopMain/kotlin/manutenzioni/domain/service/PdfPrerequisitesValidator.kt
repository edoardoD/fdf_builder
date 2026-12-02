package manutenzioni.domain.service

import manutenzioni.domain.model.EstensioneProtezioneRi
import manutenzioni.domain.model.Impianto
import manutenzioni.domain.model.RilevazioneAntincendio

/**
 * Violazione di prerequisito di configurazione a carico dell'Ufficio Tecnico
 * rilevata prima dell'esportazione PDF di un impianto.
 */
data class PdfPrerequisiteIssue(
    val impiantoId: String,
    val impiantoLabel: String,
    val missingFields: List<String>
)

/**
 * Validatore puro di dominio che verifica la completezza dei parametri tecnici
 * obbligatori prima di consentire la generazione del fascicolo PDF.
 */
object PdfPrerequisitesValidator {

    fun validateImpianto(impianto: Impianto): List<String> = when (impianto) {
        is RilevazioneAntincendio -> validateRilevazioneAntincendio(impianto)
        else -> emptyList()
    }

    private fun validateRilevazioneAntincendio(ri: RilevazioneAntincendio): List<String> {
        val missing = mutableListOf<String>()
        if (ri.responsabileSistema.isNullOrBlank()) {
            missing.add("Responsabile del Sistema / Datore di Lavoro")
        }
        if (ri.estensioneProtezione == EstensioneProtezioneRi.PARZIALE && ri.localiProtetti.isNullOrBlank()) {
            missing.add("Locali protetti (obbligatorio per Estensione Parziale)")
        }
        if (ri.hasAsd) {
            if (ri.classeSensibilitaAsd == null) {
                missing.add("Classe di Sensibilità ASD")
            }
            if (ri.tempoMaxTrasportoAsd == null) {
                missing.add("Tempo Max Trasporto ASD")
            }
        }
        return missing
    }

    fun validateSelectedImpianti(impianti: List<Impianto>): List<PdfPrerequisiteIssue> {
        return impianti.mapNotNull { impianto ->
            val missing = validateImpianto(impianto)
            if (missing.isEmpty()) {
                null
            } else {
                PdfPrerequisiteIssue(
                    impiantoId = impianto.id,
                    impiantoLabel = impianto.siglaCartiglio,
                    missingFields = missing
                )
            }
        }
    }

    fun formatBlockingMessage(issues: List<PdfPrerequisiteIssue>): String? {
        if (issues.isEmpty()) return null
        val details = issues.joinToString("; ") { issue ->
            "${issue.impiantoLabel}: ${issue.missingFields.joinToString(", ")}"
        }
        return "Impossibile generare il PDF: compila tutti i campi obbligatori dell'Ufficio Tecnico ($details)"
    }
}
