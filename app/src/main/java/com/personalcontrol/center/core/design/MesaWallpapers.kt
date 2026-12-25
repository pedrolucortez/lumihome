package com.personalcontrol.center.core.design

import androidx.annotation.DrawableRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.personalcontrol.center.R
import com.personalcontrol.center.core.datastore.MesaWallpaper

val LocalMesaWallpaper = staticCompositionLocalOf { MesaWallpaper.ORIGINAL }

@get:DrawableRes
val MesaWallpaper.imageResource: Int get() = when (this) {
    MesaWallpaper.ORIGINAL -> R.drawable.mesa_home_background
    MesaWallpaper.LIQUID_GLASS -> R.drawable.mesa_wall_liquid_glass
    MesaWallpaper.SILK_FOLD -> R.drawable.mesa_wall_silk_fold
    MesaWallpaper.TESLA_HORIZON -> R.drawable.mesa_wall_tesla_horizon
    MesaWallpaper.TITANIUM -> R.drawable.mesa_wall_titanium
    MesaWallpaper.SAMSUNG_PRISM -> R.drawable.mesa_wall_samsung_prism
    MesaWallpaper.TOPO_CARBON -> R.drawable.mesa_wall_topo_carbon
    MesaWallpaper.ALPINE_MIST -> R.drawable.mesa_wall_alpine_mist
    MesaWallpaper.SMOKED_GLASS -> R.drawable.mesa_wall_smoked_glass
    MesaWallpaper.PLASMA_WAVE -> R.drawable.mesa_wall_plasma_wave
    MesaWallpaper.ECLIPSE_RING -> R.drawable.mesa_wall_eclipse_ring
    MesaWallpaper.AURORA -> R.drawable.mesa_wall_aurora
    MesaWallpaper.TOPO_WAVES -> R.drawable.mesa_wall_topo_waves
    MesaWallpaper.FJORD -> R.drawable.mesa_wall_fjord
    MesaWallpaper.UKIYO -> R.drawable.mesa_wall_ukiyo
    MesaWallpaper.COLOR -> R.drawable.mesa_wall_color
    MesaWallpaper.SUMI -> R.drawable.mesa_wall_sumi
}

@get:DrawableRes
val MesaWallpaper.thumbnailResource: Int get() = when (this) {
    MesaWallpaper.ORIGINAL -> R.drawable.mesa_thumb_original
    MesaWallpaper.LIQUID_GLASS -> R.drawable.mesa_thumb_liquid_glass
    MesaWallpaper.SILK_FOLD -> R.drawable.mesa_thumb_silk_fold
    MesaWallpaper.TESLA_HORIZON -> R.drawable.mesa_thumb_tesla_horizon
    MesaWallpaper.TITANIUM -> R.drawable.mesa_thumb_titanium
    MesaWallpaper.SAMSUNG_PRISM -> R.drawable.mesa_thumb_samsung_prism
    MesaWallpaper.TOPO_CARBON -> R.drawable.mesa_thumb_topo_carbon
    MesaWallpaper.ALPINE_MIST -> R.drawable.mesa_thumb_alpine_mist
    MesaWallpaper.SMOKED_GLASS -> R.drawable.mesa_thumb_smoked_glass
    MesaWallpaper.PLASMA_WAVE -> R.drawable.mesa_thumb_plasma_wave
    MesaWallpaper.ECLIPSE_RING -> R.drawable.mesa_thumb_eclipse_ring
    MesaWallpaper.AURORA -> R.drawable.mesa_thumb_aurora
    MesaWallpaper.TOPO_WAVES -> R.drawable.mesa_thumb_topo_waves
    MesaWallpaper.FJORD -> R.drawable.mesa_thumb_fjord
    MesaWallpaper.UKIYO -> R.drawable.mesa_thumb_ukiyo
    MesaWallpaper.COLOR -> R.drawable.mesa_thumb_color
    MesaWallpaper.SUMI -> R.drawable.mesa_thumb_sumi
}

@get:DrawableRes
val MesaWallpaper.glassResource: Int get() = when (this) {
    MesaWallpaper.ORIGINAL -> R.drawable.mesa_glass_original
    MesaWallpaper.LIQUID_GLASS -> R.drawable.mesa_glass_liquid_glass
    MesaWallpaper.SILK_FOLD -> R.drawable.mesa_glass_silk_fold
    MesaWallpaper.TESLA_HORIZON -> R.drawable.mesa_glass_tesla_horizon
    MesaWallpaper.TITANIUM -> R.drawable.mesa_glass_titanium
    MesaWallpaper.SAMSUNG_PRISM -> R.drawable.mesa_glass_samsung_prism
    MesaWallpaper.TOPO_CARBON -> R.drawable.mesa_glass_topo_carbon
    MesaWallpaper.ALPINE_MIST -> R.drawable.mesa_glass_alpine_mist
    MesaWallpaper.SMOKED_GLASS -> R.drawable.mesa_glass_smoked_glass
    MesaWallpaper.PLASMA_WAVE -> R.drawable.mesa_glass_plasma_wave
    MesaWallpaper.ECLIPSE_RING -> R.drawable.mesa_glass_eclipse_ring
    MesaWallpaper.AURORA -> R.drawable.mesa_glass_aurora
    MesaWallpaper.TOPO_WAVES -> R.drawable.mesa_glass_topo_waves
    MesaWallpaper.FJORD -> R.drawable.mesa_glass_fjord
    MesaWallpaper.UKIYO -> R.drawable.mesa_glass_ukiyo
    MesaWallpaper.COLOR -> R.drawable.mesa_glass_color
    MesaWallpaper.SUMI -> R.drawable.mesa_glass_sumi
}
