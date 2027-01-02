package com.personalcontrol.center.feature.deck

import android.content.Context
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.core.design.MesaText
import com.personalcontrol.center.integrations.deck.DeckConnection
import com.personalcontrol.center.integrations.deck.DeckStatus
import kotlinx.coroutines.delay
import java.util.Date

@Composable
internal fun DeckInfoContent(button: DeckButton, connection: DeckConnection) {
    val tablet = button.value == "tablet"
    val context = LocalContext.current
    val tabletInfo by produceState<Pair<String, Int?>?>(null, tablet, context) {
        if (!tablet) return@produceState
        val clock = DateFormat.getTimeFormat(context)
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        while (true) {
            val capacity = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
            value = clock.format(Date()) to capacity
            delay(15_000)
        }
    }
    val connected = connection.status == DeckStatus.CONNECTED
    val time = if (tablet) tabletInfo?.first else connection.mac.time.takeIf { connected }
    val battery = if (tablet) tabletInfo?.second else connection.mac.battery.takeIf { connected }
    val status = when (connection.status) {
        DeckStatus.CONNECTED -> "Mac conectado"
        DeckStatus.CONNECTING, DeckStatus.LOADING -> "Conectando"
        else -> "Mac desconectado"
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
        val compact = maxHeight < 85.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 5.dp, Alignment.CenterVertically)) {
            if (!compact) MesaText(button.label, 12, Color.White, lines = 1)
            MesaText(time ?: "—:—", if (compact) 16 else 26, Color.White, bold = true, lines = 1)
            MesaText(battery?.let { "Bateria $it%" } ?: "Bateria indisponível", if (compact) 10 else 14, Color.White, lines = 1)
            MesaText(status, if (compact) 10 else 13, Color.White, lines = 1)
        }
    }
}
