package com.juanca.wheremycar

import android.content.Context

/**
 * Color del placeholder «sin foto» (v0.3.6): un coche distinto por radio. Se
 * asigna por id (autoincremental, siempre estable para la misma radio), así que
 * dos radios nunca coinciden en color hasta completar la paleta y radios
 * vecinas nunca comparten tinte. La silueta (`ic_car_flat`, generada por
 * `art/gen_banners.py`) viaja negra y la app la tiñe con SRC_IN.
 */
object CarColors {

    private val CAR_COLORS = intArrayOf(
        R.color.car_color_0, R.color.car_color_1, R.color.car_color_2,
        R.color.car_color_3, R.color.car_color_4, R.color.car_color_5,
        R.color.car_color_6, R.color.car_color_7, R.color.car_color_8,
        R.color.car_color_9,
    )

    fun colorFor(context: Context, radioId: Long): Int {
        val n = CAR_COLORS.size
        val idx = ((((radioId - 1) % n) + n) % n).toInt()
        // minSdk 30: getColor del Context, sin AppCompatResources.
        return context.getColor(CAR_COLORS[idx])
    }
}
