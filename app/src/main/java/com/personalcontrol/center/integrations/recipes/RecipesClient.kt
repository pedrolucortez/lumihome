package com.personalcontrol.center.integrations.recipes

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

data class RecipeIngredient(
    val name: String,
    val measure: String,
)

data class RecipeItem(
    val id: String,
    val title: String,
    val category: String,
    val area: String,
    val imageUrl: String?,
    val ingredients: List<RecipeIngredient>,
    val steps: List<String>,
    val sourceUrl: String?,
)

data class RecipesUiState(
    val featured: RecipeItem? = null,
    val results: List<RecipeItem> = emptyList(),
    val loading: Boolean = false,
    val searching: Boolean = false,
    val error: String? = null,
)

object RecipesParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val leadingStepRegex = Regex("""^(?:step\s*\d+[:.)\-]?\s*|\d+[.)\-]\s*)""", RegexOption.IGNORE_CASE)
    private val sentenceSplitRegex = Regex("""(?<=[.!?])\s+(?=[A-ZÀ-Ú])""")

    fun parseMeals(rawJson: String): List<RecipeItem> = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val meals = root["meals"] ?: return@runCatching emptyList()
        if (meals is JsonNull || meals !is JsonArray) return@runCatching emptyList()

        meals.mapNotNull { element ->
            val obj = element.jsonObject
            val id = obj["idMeal"]?.jsonPrimitive?.content?.trim().orEmpty()
            val title = obj["strMeal"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (id.isEmpty() || title.isEmpty()) return@mapNotNull null

            val ingredients = (1..20).mapNotNull { i ->
                val name = obj["strIngredient$i"]
                    ?.takeIf { it !is JsonNull }
                    ?.jsonPrimitive?.content?.trim().orEmpty()
                if (name.isEmpty()) return@mapNotNull null
                val measure = obj["strMeasure$i"]
                    ?.takeIf { it !is JsonNull }
                    ?.jsonPrimitive?.content?.trim().orEmpty()
                RecipeIngredient(name = name, measure = measure)
            }
            val instructions = obj["strInstructions"]
                ?.takeIf { it !is JsonNull }
                ?.jsonPrimitive?.content.orEmpty()
            val source = obj["strSource"]
                ?.takeIf { it !is JsonNull }
                ?.jsonPrimitive?.content?.trim()?.takeIf { it.startsWith("http") }

            RecipeItem(
                id = id,
                title = title,
                category = obj["strCategory"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content?.trim().orEmpty(),
                area = obj["strArea"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content?.trim().orEmpty(),
                imageUrl = obj["strMealThumb"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() },
                ingredients = ingredients,
                steps = splitSteps(instructions),
                sourceUrl = source,
            )
        }
    }.getOrDefault(emptyList())

    fun splitSteps(instructions: String): List<String> {
        val trimmed = instructions.trim()
        if (trimmed.isEmpty()) return emptyList()
        val byLines = trimmed
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim().replace(leadingStepRegex, "").trim() }
            .filter { it.length > 2 }
        if (byLines.size >= 2) return byLines
        return trimmed
            .split(sentenceSplitRegex)
            .map { it.trim().replace(leadingStepRegex, "").trim() }
            .filter { it.length > 2 }
    }

    fun tudoGostosoSearchUrl(query: String): String {
        val clean = query.trim()
        if (clean.isEmpty()) return "https://www.tudogostoso.com.br/"
        val encoded = URLEncoder.encode(clean, "UTF-8")
        return "https://www.tudogostoso.com.br/busca?q=$encoded"
    }
}

/**
 * Fetches recipe inspiration & details from the free public TheMealDB API (no API key required)
 * and pairs it with direct TudoGostoso search links for Brazilian recipes.
 */
@Singleton
class RecipesClient @Inject constructor(
    private val httpClient: HttpClient,
) {
    private val _state = MutableStateFlow(RecipesUiState())
    val state: StateFlow<RecipesUiState> = _state.asStateFlow()

    suspend fun loadFeatured(force: Boolean = false) {
        val current = _state.value
        if (current.loading) return
        if (!force && current.featured != null) return

        _state.value = current.copy(loading = true, error = null)
        runCatching {
            val response = httpClient.get("$BASE_URL/random.php")
            if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
            RecipesParser.parseMeals(response.bodyAsText()).firstOrNull()
                ?: error("Nenhuma receita retornada")
        }.onSuccess { recipe ->
            _state.value = current.copy(
                featured = recipe,
                loading = false,
                error = null,
            )
        }.onFailure { err ->
            _state.value = current.copy(
                loading = false,
                error = err.message ?: "Sem conexão",
            )
        }
    }

    suspend fun search(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            loadFeatured(force = true)
            return
        }
        val current = _state.value
        if (current.searching) return
        _state.value = current.copy(searching = true, error = null)
        runCatching {
            val response = httpClient.get("$BASE_URL/search.php") {
                parameter("s", clean)
            }
            if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
            RecipesParser.parseMeals(response.bodyAsText())
        }.onSuccess { matches ->
            _state.value = current.copy(
                results = matches,
                featured = matches.firstOrNull() ?: current.featured,
                searching = false,
                error = if (matches.isEmpty()) "Nenhuma receita encontrada aqui. Tente no TudoGostoso!" else null,
            )
        }.onFailure { err ->
            _state.value = current.copy(
                searching = false,
                error = err.message ?: "Falha na busca",
            )
        }
    }

    fun selectRecipe(recipe: RecipeItem) {
        _state.value = _state.value.copy(featured = recipe, error = null)
    }

    companion object {
        private const val BASE_URL = "https://www.themealdb.com/api/json/v1/1"
    }
}
