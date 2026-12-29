package com.juanca.wheremycar

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Selector de idioma IN-APP (v0.3.5). Los 8 idiomas viajan embebidos en el APK
 * (values-<código>/strings.xml); la selección fuerza el locale de la app con
 * [AppCompatDelegate.setApplicationLocales] — backport oficial: en API 33+ es
 * el mecanismo nativo del sistema (persistido y propagado por el propio Android;
 * de ahí `android:localeConfig` y `autoStoreLocales="true"` en el manifest) y
 * en API 30-32 lo gestiona appcompat: recrea las activities con el nuevo idioma
 * al instante, sin reiniciar la app y SIN tocar el idioma del teléfono.
 *
 * El idioma del sistema = locales vacíos (vuelve a seguir al sistema).
 * Los nombres se muestran en su propio idioma (endónimos, strings
 * translatable=false): «Español/English/…» valen para cualquier usuario.
 */
object LanguageDialog {

    /** tag "" = seguir al sistema; el resto son códigos ISO-639-1 de las carpetas values-*. */
    private val CHOICES = listOf(
        "" to R.string.language_system,
        "es" to R.string.language_es,
        "en" to R.string.language_en,
        "fr" to R.string.language_fr,
        "de" to R.string.language_de,
        "pt" to R.string.language_pt,
        "zh" to R.string.language_zh,
        "ar" to R.string.language_ar,
        "ru" to R.string.language_ru,
    )

    // toLanguageTags devuelve "" con locales vacíos (sistema) y p. ej. "en" tras
    // elegir inglés. En API 33+ el sistema puede ampliar "zh" a "zh-Hans": se
    // recorta la región para casar con la clave del CHOICE.
    private fun currentTag(): String =
        AppCompatDelegate.getApplicationLocales().toLanguageTags()
            .split(",").first().trim().split("-").first()

    fun show(context: Context) {
        val names = CHOICES.map { context.getString(it.second) }.toTypedArray()
        val checked = CHOICES.indexOfFirst { it.first == currentTag() }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.language)
            // setSingleChoiceItems (radio, NO check de múltiple): es una elección única.
            .setSingleChoiceItems(names, checked) { dialog, which ->
                val tag = CHOICES[which].first
                // dismiss ANTES de cambiar el idioma: setApplicationLocales recrea
                // las activities y el diálogo huérfano dejaría un window leak.
                dialog.dismiss()
                AppCompatDelegate.setApplicationLocales(
                    if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                    else LocaleListCompat.forLanguageTags(tag),
                )
                // La activity se recrea sola con el nuevo idioma (backport de
                // appcompat en API 30-32; nativo y persistido en 33+).
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
