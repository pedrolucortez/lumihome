package com.personalcontrol.center.feature.deck

import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.R

internal val DeckBrandIcons = linkedMapOf(
    "redmine" to R.drawable.deck_redmine,
    "figma" to R.drawable.deck_figma,
    "gather" to R.drawable.deck_gather,
    "chrome" to R.drawable.deck_chrome,
    "spotify" to R.drawable.deck_spotify,
    "slack" to R.drawable.deck_slack,
    "notion" to R.drawable.deck_notion,
    "jira" to R.drawable.deck_jira,
    "github" to R.drawable.deck_github,
)

@Composable
internal fun DeckIcon(key: String, modifier: Modifier = Modifier, tint: Color = Color.White) {
    val brand = DeckBrandIcons[key]
    if (brand != null) {
        Image(painterResource(brand), null, modifier)
        return
    }
    Icon(DeckIcons[key] ?: Icons.Rounded.Apps, null, modifier, tint = tint)
}
