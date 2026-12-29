package com.personalcontrol.center.integrations.recipes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipesParserTest {

    @Test
    fun parseMeals_extractsIngredientsMeasuresAndSteps() {
        val raw = """
            {
              "meals": [
                {
                  "idMeal": "52772",
                  "strMeal": "Teriyaki Chicken",
                  "strCategory": "Chicken",
                  "strArea": "Japanese",
                  "strMealThumb": "https://example.com/img.jpg",
                  "strInstructions": "1. Mix sauce.\nSTEP 2: Cook chicken.\n",
                  "strIngredient1": "Chicken",
                  "strMeasure1": "500g",
                  "strIngredient2": "Soy sauce",
                  "strMeasure2": "3 tbsp",
                  "strIngredient3": "",
                  "strMeasure3": " ",
                  "strSource": "https://example.com/recipe"
                }
              ]
            }
        """.trimIndent()

        val meals = RecipesParser.parseMeals(raw)
        assertEquals(1, meals.size)
        val meal = meals.first()
        assertEquals("Teriyaki Chicken", meal.title)
        assertEquals(2, meal.ingredients.size)
        assertEquals("Chicken", meal.ingredients[0].name)
        assertEquals("500g", meal.ingredients[0].measure)
        assertEquals(listOf("Mix sauce.", "Cook chicken."), meal.steps)
        assertEquals("https://example.com/recipe", meal.sourceUrl)
    }

    @Test
    fun parseMeals_handlesNullOrBadJson() {
        assertTrue(RecipesParser.parseMeals("""{"meals":null}""").isEmpty())
        assertTrue(RecipesParser.parseMeals("invalid").isEmpty())
    }

    @Test
    fun tudoGostosoSearchUrl_encodesQueryAndHandlesBlank() {
        assertEquals("https://www.tudogostoso.com.br/", RecipesParser.tudoGostosoSearchUrl("   "))
        assertEquals(
            "https://www.tudogostoso.com.br/busca?q=bolo+de+cenoura",
            RecipesParser.tudoGostosoSearchUrl("bolo de cenoura"),
        )
    }
}
