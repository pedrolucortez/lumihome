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
        RestBackground.NORDESTE -> R.drawable.rest_nordeste
        RestBackground.ARARAS -> R.drawable.rest_araras
        RestBackground.BRAZIL_DOG -> R.drawable.rest_brazil_dog
        RestBackground.CLAY_FILTER -> R.drawable.rest_clay_filter
        RestBackground.BRAZIL_SHAPES -> R.drawable.rest_brazil_shapes
        RestBackground.JUNE_FESTIVAL -> R.drawable.rest_june_festival
        RestBackground.CERRADO -> R.drawable.rest_cerrado
        RestBackground.COASTAL_TOWN -> R.drawable.rest_coastal_town
        RestBackground.KLIMT -> R.drawable.rest_klimt
        RestBackground.PICASSO -> R.drawable.rest_picasso
        RestBackground.VENUS -> R.drawable.rest_venus
        RestBackground.VERMEER -> R.drawable.rest_vermeer
        RestBackground.LEMONS -> R.drawable.rest_lemons
        RestBackground.MEDITERRANEAN -> R.drawable.rest_mediterranean
        RestBackground.STONE_ARCHES -> R.drawable.rest_stone_arches
        RestBackground.YOSEMITE -> R.drawable.rest_yosemite
        RestBackground.MUSEUM_BATTLE -> R.drawable.rest_museum_battle
        RestBackground.MUSEUM_SHEEP -> R.drawable.rest_museum_sheep
        RestBackground.MUSEUM_RIVER -> R.drawable.rest_museum_river
        RestBackground.MUSEUM_MOUNTAINS -> R.drawable.rest_museum_mountains
        RestBackground.EUROPEANA_FLOWERS -> R.drawable.rest_europeana_flowers
        RestBackground.GARGANTUA -> R.drawable.rest_gargantua
        RestBackground.JAMES_LEAVES -> R.drawable.rest_james_leaves
        RestBackground.GOLDEN_BRIDGE -> R.drawable.rest_golden_bridge
        RestBackground.FUJI -> R.drawable.rest_fuji
        RestBackground.NASA_NEBULA -> R.drawable.rest_nasa_nebula
        RestBackground.OCEAN_LIGHT -> R.drawable.rest_ocean_light
    }

val RestBackground.thumbnailRes: Int
    get() = when (this) {
        RestBackground.DESK -> R.drawable.thumb_rest_mesa
        RestBackground.NIGHT_SKY -> R.drawable.thumb_rest_ceu_noturno
        RestBackground.DARK_WAVES -> R.drawable.thumb_rest_ondas
        RestBackground.MISTY_FOREST -> R.drawable.thumb_rest_floresta
        RestBackground.RAIN -> R.drawable.thumb_rest_chuva
        RestBackground.EMERALD -> R.drawable.thumb_rest_aurora
        RestBackground.ECLIPSE -> R.drawable.thumb_rest_eclipse
        RestBackground.TARSILA -> R.drawable.thumb_rest_tarsila
        RestBackground.VAN_GOGH -> R.drawable.thumb_rest_van_gogh
        RestBackground.MONET -> R.drawable.thumb_rest_monet
        RestBackground.NORDESTE -> R.drawable.thumb_rest_nordeste
        RestBackground.ARARAS -> R.drawable.thumb_rest_araras
        RestBackground.BRAZIL_DOG -> R.drawable.thumb_rest_brazil_dog
        RestBackground.CLAY_FILTER -> R.drawable.thumb_rest_clay_filter
        RestBackground.BRAZIL_SHAPES -> R.drawable.thumb_rest_brazil_shapes
        RestBackground.JUNE_FESTIVAL -> R.drawable.thumb_rest_june_festival
        RestBackground.CERRADO -> R.drawable.thumb_rest_cerrado
        RestBackground.COASTAL_TOWN -> R.drawable.thumb_rest_coastal_town
        RestBackground.KLIMT -> R.drawable.thumb_rest_klimt
        RestBackground.PICASSO -> R.drawable.thumb_rest_picasso
        RestBackground.VENUS -> R.drawable.thumb_rest_venus
        RestBackground.VERMEER -> R.drawable.thumb_rest_vermeer
        RestBackground.LEMONS -> R.drawable.thumb_rest_lemons
        RestBackground.MEDITERRANEAN -> R.drawable.thumb_rest_mediterranean
        RestBackground.STONE_ARCHES -> R.drawable.thumb_rest_stone_arches
        RestBackground.YOSEMITE -> R.drawable.thumb_rest_yosemite
        RestBackground.MUSEUM_BATTLE -> R.drawable.thumb_rest_museum_battle
        RestBackground.MUSEUM_SHEEP -> R.drawable.thumb_rest_museum_sheep
        RestBackground.MUSEUM_RIVER -> R.drawable.thumb_rest_museum_river
        RestBackground.MUSEUM_MOUNTAINS -> R.drawable.thumb_rest_museum_mountains
        RestBackground.EUROPEANA_FLOWERS -> R.drawable.thumb_rest_europeana_flowers
        RestBackground.GARGANTUA -> R.drawable.thumb_rest_gargantua
        RestBackground.JAMES_LEAVES -> R.drawable.thumb_rest_james_leaves
        RestBackground.GOLDEN_BRIDGE -> R.drawable.thumb_rest_golden_bridge
        RestBackground.FUJI -> R.drawable.thumb_rest_fuji
        RestBackground.NASA_NEBULA -> R.drawable.thumb_rest_nasa_nebula
        RestBackground.OCEAN_LIGHT -> R.drawable.thumb_rest_ocean_light
    }
