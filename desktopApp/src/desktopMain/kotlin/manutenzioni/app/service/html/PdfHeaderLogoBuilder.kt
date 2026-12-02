package manutenzioni.app.service.html

import java.io.File
import java.util.Base64
import java.util.Locale

/**
 * Helper centralizzato per il caricamento in cache e il rendering vettoriale/HTML
 * del logo aziendale `Desiderio Impianti S.r.l.` nell'intestazione di tutti i libretti e schede PDF.
 */
object PdfHeaderLogoBuilder {

    private val cachedLogoDataUri: String? by lazy {
        loadResourceAsDataUri(
            classpathPath = "templateLibretto_RI.fld/image001.jpg",
            fallbackFilePath = "desktopApp/src/desktopMain/resources/templateLibretto_RI.fld/image001.jpg"
        )
    }

    private fun loadResourceAsDataUri(classpathPath: String, fallbackFilePath: String): String? {
        return try {
            val bytes = PdfHeaderLogoBuilder::class.java.classLoader
                ?.getResourceAsStream(classpathPath)
                ?.use { it.readBytes() }
                ?: File(fallbackFilePath).takeIf { it.exists() }?.readBytes()
            if (bytes != null && bytes.isNotEmpty()) {
                "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun headerLogoHtml(
        heightCm: Double = 1.45,
        marginBottomCm: Double = 0.12
    ): String {
        val h = "%.2f".format(Locale.US, heightCm)
        val mb = "%.2f".format(Locale.US, marginBottomCm)
        val logoUri = cachedLogoDataUri
        return if (logoUri != null) {
            """
            <div style="margin: 0 auto ${mb}cm auto; width: 19.80cm;">
                <img src="$logoUri" alt="Desiderio Impianti S.r.l." style="height: ${h}cm; object-fit: contain;" />
            </div>
            """.trimIndent()
        } else {
            """
            <div style="margin: 0 auto ${mb}cm auto; width: 19.80cm; font-size: 10pt; font-weight: bold; color: #1B365D;">DESIDERIO IMPIANTI S.R.L. — IMPIANTI ELETTRICI CIVILI ED INDUSTRIALI</div>
            """.trimIndent()
        }
    }

    fun appendPageHeaderLogo(
        sb: StringBuilder,
        heightCm: Double = 1.45,
        marginBottomCm: Double = 0.12
    ) {
        sb.appendLine(headerLogoHtml(heightCm = heightCm, marginBottomCm = marginBottomCm))
    }
}
