package com.juanca.wheremycar.ui

import android.os.Build
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * v0.4.0 (Android 17): con targetSdk 35+ el sistema pinta borde a borde SIN
 * opt-out (en Android 16/17 el retiro `windowOptOutEdgeToEdgeEnforcement` ya no
 * vale): el contenido quedaría bajo la barra de estado y de navegación.
 *
 * Solución (aburrida y suficiente para nuestras 4 pantallas): el root de cada
 * activity (LinearLayout vertical sin padding propio) recibe como PADDING los
 * insets de barras de sistema + recorte (safe area en horizontal). El fondo del
 * root rellena las bandas, así que las barras quedan con el color de la ventana.
 * Los diálogos Material ya gestionan sus propios insets solos.
 *
 * SOLO en API 35+: en API 30-34 (nuestro BL8800) la ventana NO es edge-to-edge
 * (el content ya arranca bajo la barra de estado) y añadir estos insets como
 * padding duplicaría la banda superior — el diseño de la 0.3.6 debe verse
 * idéntico en el teléfono. La aplicación es idempotente (el listener se
 * reinstala y el padding base se captura una sola vez).
 */
fun View.padForSystemBars() {
    if (Build.VERSION.SDK_INT < 35) return
    val baseLeft = paddingLeft
    val baseTop = paddingTop
    val baseRight = paddingRight
    val baseBottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        v.updatePadding(
            left = baseLeft + bars.left,
            top = baseTop + bars.top,
            right = baseRight + bars.right,
            bottom = baseBottom + bars.bottom,
        )
        insets
    }
    // Reaplicar ya (si la ventana está preparada); si no, el sistema dispara
    // el listener al layout. requestApplyInsets fuerza el reenvío.
    ViewCompat.requestApplyInsets(this)
}
