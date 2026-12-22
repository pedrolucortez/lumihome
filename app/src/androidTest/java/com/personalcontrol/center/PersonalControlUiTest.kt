package com.personalcontrol.center

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersonalControlUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dashboardDisplaysAllSevenWidgets() {
        val titles = listOf("Codex", "Spotify", "Muse", "Dot", "Agenda", "Redmine", "Lembretes")
        titles.forEach { title ->
            composeRule.onAllNodesWithText(title).onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun navigationVisitsAllSixMainScreensAndSettings() {
        composeRule.onNodeWithContentDescription("Widgets").performClick()
        composeRule.onNodeWithText("Visão Geral de Widgets").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Voltar").performClick()

        composeRule.onAllNodesWithText("Codex").onFirst().performClick()
        composeRule.onNodeWithText("Detalhes do Codex").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Voltar").performClick()

        composeRule.onAllNodesWithText("Muse").onFirst().performClick()
        composeRule.onNodeWithText("Alertas do Muse").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Voltar").performClick()

        composeRule.onAllNodesWithText("Dot").onFirst().performClick()
        composeRule.onNodeWithText("Dot — ChatGPT").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Voltar").performClick()

        composeRule.onAllNodesWithText("Redmine").onFirst().performClick()
        composeRule.onNodeWithText("Detalhes do Redmine").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Voltar").performClick()

        composeRule.onNodeWithContentDescription("Configurações").performClick()
        composeRule.onNodeWithText("Ajustes & Central de Sincronização").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Voltar").performClick()

        composeRule.onAllNodesWithText("Lembretes").onFirst().assertIsDisplayed()
    }
}
