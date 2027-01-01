package com.personalcontrol.center.feature.lumihome

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.R
import com.personalcontrol.center.core.design.LocalRestWallpaper
import com.personalcontrol.center.core.design.drawableRes
import com.personalcontrol.center.core.design.thumbnailRes

internal data class PanelWallpaper(
    val id: String,
    val name: String,
    @DrawableRes val image: Int,
    @DrawableRes val thumbnail: Int = image,
)

private val panelWallpapers = listOf(
    PanelWallpaper("original", "Verde original", R.drawable.lumi_home_background, R.drawable.lumi_wall_thumb_original),
    PanelWallpaper("aurora", "Aurora noturna", R.drawable.lumi_wall_painel_aurora_noturna,
        R.drawable.lumi_wall_thumb_painel_aurora_noturna),
    PanelWallpaper("ondas", "Ondas Apple", R.drawable.lumi_wall_painel_ondas_apple,
        R.drawable.lumi_wall_thumb_painel_ondas_apple),
    PanelWallpaper("dunas", "Dunas douradas", R.drawable.lumi_wall_painel_dunas_douradas,
        R.drawable.lumi_wall_thumb_painel_dunas_douradas),
    PanelWallpaper("travertino", "Travertino e luz", R.drawable.lumi_wall_painel_travertino_e_luz,
        R.drawable.lumi_wall_thumb_painel_travertino_e_luz),
    PanelWallpaper("folhas", "Folhas · luz suave", R.drawable.lumi_wall_natureza_folhas_luz_suave,
        R.drawable.lumi_wall_thumb_natureza_folhas_luz_suave),
    PanelWallpaper("lago", "Lago de musgo", R.drawable.lumi_wall_natureza_lago_musgo,
        R.drawable.lumi_wall_thumb_natureza_lago_musgo),
    PanelWallpaper("botanico", "Verde botânico · luz dourada", R.drawable.lumi_wall_verde_bot_nico_luz_dourada,
        R.drawable.lumi_wall_thumb_verde_bot_nico_luz_dourada),
)

internal fun panelWallpaperFor(id: String): PanelWallpaper =
    panelWallpapers.firstOrNull { it.id == id } ?: panelWallpapers.first()

/** Fundo compartilhado pelas telas do Lumi Home. */
@Composable
internal fun LumiWallpaper(vm: LumiHomeViewModel) {
    val wallpaperId by remember(vm) {
        vm.config.map { it.panelWallpaper }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = vm.config.value.panelWallpaper)
    val image = if (wallpaperId == "rest") LocalRestWallpaper.current.drawableRes
        else panelWallpaperFor(wallpaperId).image
    Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

@Composable
internal fun PanelWallpaperSettings(vm: LumiHomeViewModel) {
    val config by vm.config.collectAsStateWithLifecycle()
    val selected = if (config.panelWallpaper == "rest") "rest" else panelWallpaperFor(config.panelWallpaper).id
    val restWallpaper = LocalRestWallpaper.current
    LumiPanel {
        val syncShape = RoundedCornerShape(12.dp)
        Row(Modifier.fillMaxWidth().clip(syncShape).background(LumiCard)
            .border(if (selected == "rest") 2.dp else 1.dp,
                if (selected == "rest") LumiPrimary else LumiBorder, syncShape)
            .clickable { vm.updateConfig { it.copy(panelWallpaper = "rest") } }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(restWallpaper.thumbnailRes), null,
                Modifier.width(84.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f)) {
                LumiLabel("Sincronizar com modo descanso", 14, LumiText, selected == "rest")
                LumiLabel(restWallpaper.label, 12, LumiMuted)
            }
            if (selected == "rest") Icon(Icons.Rounded.CheckCircle, "Selecionado", tint = LumiPrimary)
        }
        panelWallpapers.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { wallpaper ->
                    val active = selected == wallpaper.id
                    val shape = RoundedCornerShape(12.dp)
                    Column(Modifier.weight(1f).clip(shape)
                        .background(LumiCard)
                        .border(if (active) 2.dp else 1.dp, if (active) LumiPrimary else LumiBorder, shape)
                        .clickable { vm.updateConfig { it.copy(panelWallpaper = wallpaper.id) } }
                        .padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))) {
                            Image(painterResource(wallpaper.thumbnail), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            if (active) Icon(Icons.Rounded.CheckCircle, "Selecionado",
                                Modifier.align(Alignment.TopEnd).padding(5.dp).size(21.dp), tint = Color.White)
                        }
                        LumiLabel(wallpaper.name, 12, LumiText, active, Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}
