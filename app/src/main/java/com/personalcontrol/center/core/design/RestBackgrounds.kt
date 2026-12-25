package com.personalcontrol.center.core.design

import com.personalcontrol.center.R
import com.personalcontrol.center.core.datastore.RestBackground

val RestBackground.drawableRes: Int
    get() = when (this) {
        RestBackground.DESK -> R.drawable.rest_mesa
        RestBackground.NIGHT_SKY -> R.drawable.rest_ceu_noturno
        RestBackground.DARK_WAVES -> R.drawable.rest_ondas
        RestBackground.MISTY_FOREST -> R.drawable.rest_floresta
        RestBackground.RAIN -> R.drawable.rest_chuva
        RestBackground.EMERALD -> R.drawable.rest_aurora
        RestBackground.ECLIPSE -> R.drawable.rest_eclipse
        RestBackground.TARSILA -> R.drawable.rest_tarsila
        RestBackground.VAN_GOGH -> R.drawable.rest_van_gogh
        RestBackground.MONET -> R.drawable.rest_monet
    }
