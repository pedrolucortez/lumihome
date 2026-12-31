package com.personalcontrol.center.core.datastore

import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.common.TonePreset

enum class AppThemeStyle(val label: String) {
    INDUSTRIAL_OLED("Industrial OLED"),
    STANDBY_CLASSIC("StandBy Clássico"),
    MESA("Mesa"),
}

enum class MesaWallpaper(val label: String) {
    ORIGINAL("Original"),
    LIQUID_GLASS("Apple Liquid Glass"),
    SILK_FOLD("Samsung Silk Fold"),
    TESLA_HORIZON("Tesla Horizon"),
    TITANIUM("Apple Titanium"),
    SAMSUNG_PRISM("Samsung Prism"),
    TOPO_CARBON("Tesla Topo Carbon"),
    ALPINE_MIST("Apple Alpine Mist"),
    SMOKED_GLASS("Smoked Glass Spheres"),
    PLASMA_WAVE("OLED Plasma Wave"),
    ECLIPSE_RING("Eclipse Ring"),
    AURORA("Aurora noturna"),
    TOPO_WAVES("Ondas topográficas"),
    FJORD("Fiorde noturno"),
    UKIYO("Neo Ukiyo-e noturno"),
    COLOR("Bomba de cores"),
    SUMI("Tinta sumi-e azul");
}

enum class MesaAccent(val label: String, val rgb: Long) {
    GREEN("Verde", 0xFF4BE277),
    BLUE("Azul", 0xFF7CD0FF),
    ORANGE("Laranja", 0xFFFF994D),
    PURPLE("Roxo", 0xFFBB86FC),
    YELLOW("Amarelo", 0xFFFFD54F),
    PINK("Rosa", 0xFFFF80AB),
}

enum class IdleTimeout(val label: String, val durationMs: Long) {
    ONE_MINUTE("1 min", 60_000L),
    FIVE_MINUTES("5 min", 300_000L),
    TEN_MINUTES("10 min", 600_000L),
    THIRTY_MINUTES("30 min", 1_800_000L),
    ONE_HOUR("1 h", 3_600_000L),
    TWO_HOURS("2 h", 7_200_000L),
}

enum class RestDisplayMode(val label: String) {
    BACKGROUND("Padrão"),
    MUSIC("Música"),
    CLOCK("Relógio"),
    MUSE("Muse"),
}

enum class RestClockStyle(val label: String) {
    DIGITAL("Digital"),
    ANALOG("Analógico"),
}

enum class RestAnalogClockColor(
    val label: String,
    val bgArgb: Long,
    val numeralArgb: Long = 0xFF0B1324,
    val handArgb: Long = 0xFFFFFFFF,
    val digitalInkArgb: Long = 0xFFFFFFFF,
) {
    AZUL("Azul", 0xFF4E7BF5, 0xFF0B1324, 0xFFFFFFFF, 0xFFFFFFFF),
    AMARELO("Amarelo", 0xFFF5CC1B, 0xFF0B1324, 0xFFFFFFFF, 0xFF0B1324),
    BRANCO("Branco", 0xFFF7F8FA, 0xFF111827, 0xFF111827, 0xFF111827),
    BEGE("Bege", 0xFFEADBC8, 0xFF2B2118, 0xFF2B2118, 0xFF2B2118),
    CREME("Creme", 0xFFF7EFE1, 0xFF33261A, 0xFF33261A, 0xFF33261A),
    LARANJA("Laranja", 0xFFF97316, 0xFF1A0D05, 0xFFFFFFFF, 0xFFFFFFFF),
    TERRACOTA("Terracota", 0xFFC85A32, 0xFF1F0C05, 0xFFFFFFFF, 0xFFFFFFFF),
    CORAL("Coral", 0xFFFB7185, 0xFF2A0A12, 0xFFFFFFFF, 0xFFFFFFFF),
    VERMELHO("Vermelho", 0xFFEF4444, 0xFF1F0909, 0xFFFFFFFF, 0xFFFFFFFF),
    VINHO("Vinho", 0xFF6B142C, 0xFFF6D5DF, 0xFFFFFFFF, 0xFFFFF1F5),
    LAVANDA("Lavanda", 0xFFC4B5FD, 0xFF1E1338, 0xFF1E1338, 0xFF1E1338),
    ROXO_NOITE("Roxo Noite", 0xFF3B1D60, 0xFFE9D8FD, 0xFFFFFFFF, 0xFFF5F3FF),
    AZUL_ROYAL("Azul Royal", 0xFF2563EB, 0xFF07112B, 0xFFFFFFFF, 0xFFFFFFFF),
    AZUL_OCEANO("Azul Oceano", 0xFF0369A1, 0xFF061626, 0xFFFFFFFF, 0xFFFFFFFF),
    AZUL_TURQUESA("Azul Turquesa", 0xFF06B6D4, 0xFF061D24, 0xFFFFFFFF, 0xFFFFFFFF),
    MENTA("Menta", 0xFFA7F3D0, 0xFF063222, 0xFF063222, 0xFF063222),
    VERDE_AMAZONIA("Verde Amazônia", 0xFF15803D, 0xFF051C0E, 0xFFFFFFFF, 0xFFFFFFFF),
    GRAFITE("Grafite", 0xFF262B33, 0xFF94A3B8, 0xFFFFFFFF, 0xFFF8FAFC),
    PRETO("Preto", 0xFF000000, 0xFF253042, 0xFFFFFFFF, 0xFFF4F6F7),
}

enum class RestClockFont(val label: String, val styleTag: String) {
    FREDOKA("Fredoka", "Divertida"),
    URBANIST("Urbanist", "Moderna"),
    PLAYFAIR("Playfair", "Elegante"),
    CORMORANT("Cormorant", "Clássica"),
    CINZEL("Cinzel", "Sofisticada"),
    BALOO("Baloo 2", "Divertida"),
    DYNAPUFF("DynaPuff", "Divertida"),
    COMFORTAA("Comfortaa", "Arredondada"),
    SPACE_GROTESK("Space Grotesk", "Geométrica"),
    GEIST("Geist", "Minimalista"),
    SPACE_MONO("Space Mono", "Retrô"),
}

enum class RestClockScale(val label: String, val factor: Float) {
    SMALL("Pequena", 0.78f),
    MEDIUM("Média", 0.90f),
    NORMAL("Padrão", 1.0f),
    LARGE("Grande", 1.12f),
    GIANT("Gigante", 1.24f),
}

enum class RestClockWeight(val label: String, val weightValue: Int) {
    LIGHT("Fina", 300),
    REGULAR("Normal", 400),
    MEDIUM("Média", 500),
    SEMI_BOLD("Seminegrito", 600),
    BOLD("Negrito", 700),
    EXTRA_BOLD("Extra", 800),
}

enum class RestTimeSize(val label: String, val fontSizeSp: Int) {
    SMALL("Pequena", 24),
    MEDIUM("Média", 34),
    LARGE("Grande", 52),
    EXTRA_LARGE("Muito grande", 72),
    GIANT("Gigante", 96),
}

enum class RestBackground(val label: String) {
    DESK("Mesa e luminária"),
    NIGHT_SKY("Céu noturno"),
    DARK_WAVES("Ondas escuras"),
    MISTY_FOREST("Floresta com neblina"),
    RAIN("Chuva na janela"),
    EMERALD("Aurora esmeralda"),
    ECLIPSE("Eclipse âmbar"),
    TARSILA("Estilo Tarsila"),
    VAN_GOGH("Estilo Van Gogh"),
    MONET("Estilo Monet"),
    YOSEMITE("Yosemite ao amanhecer"),
    MUSEUM_BATTLE("Batalha · Birmingham"),
    MUSEUM_SHEEP("Campo inglês · Birmingham"),
    MUSEUM_RIVER("Rio e carvalhos · Birmingham"),
    MUSEUM_MOUNTAINS("Montanhas · Birmingham"),
    EUROPEANA_FLOWERS("Flores · Europeana"),
    GARGANTUA("Gargântua"),
    JAMES_LEAVES("Folhas verdes"),
    GOLDEN_BRIDGE("Golden Gate ao pôr do sol"),
    FUJI("Monte Fuji"),
    NASA_NEBULA("Nebulosa · NASA"),
    OCEAN_LIGHT("Luz no oceano"),
    NORDESTE("Nordeste em guache"),
    ARARAS("Araras do Brasil"),
    BRAZIL_DOG("Cão brasileiro"),
    CLAY_FILTER("Filtro de barro"),
    BRAZIL_SHAPES("Formas brasileiras"),
    JUNE_FESTIVAL("Festa junina"),
    CERRADO("Cerrado ao sol"),
    COASTAL_TOWN("Cidade litorânea"),
    KLIMT("O beijo · Klimt"),
    PICASSO("Cubismo · Picasso"),
    VENUS("Nascimento de Vênus"),
    VERMEER("Moça com brinco de pérola"),
    LEMONS("Limões ao sol"),
    MEDITERRANEAN("Terraço mediterrâneo"),
    STONE_ARCHES("Arcos à beira-mar"),
    OCEAN_DUSK("Oceano ao entardecer"),
    GLACIAL_DELTA("Delta glacial"),
    MISTY_FJORD("Fiorde com neblina"),
    ARCHIPELAGO_DAWN("Arquipélago ao amanhecer"),
    DESERT_TWILIGHT("Dunas ao crepúsculo"),
    FOREST_WATERFALL("Cachoeira na floresta"),
    ARCTIC_ICEBERGS("Icebergs no ártico"),
    MISTY_RAINFOREST("Mata tropical ao amanhecer"),
    BAMBOO_MIST("Floresta de bambu"),
    ALPINE_LAKE("Lago alpino"),
    DARK_CLIFFS("Falésias no oceano"),
    TROPICAL_COVE("Enseada tropical"),
}

enum class RestChangeInterval(val label: String, val millis: Long) {
    ONE_MINUTE("1 min", 60_000L),
    FIVE_MINUTES("5 min", 300_000L),
    TEN_MINUTES("10 min", 600_000L),
    THIRTY_MINUTES("30 min", 1_800_000L),
    ONE_HOUR("1 h", 3_600_000L),
    TWO_HOURS("2 h", 7_200_000L),
}

enum class BrightnessMode(val label: String) {
    AUTO("Automático"),
    MANUAL("Manual"),
    NIGHT_DIM("Noturno"),
}

/**
 * Fator aplicado ao tamanho de TODAS as fontes do app.
 *
 * Os nomes ORIGINAL e LARGE são novos de propósito: o seletor antigo (COMPACT/COMFORTABLE) não tinha
 * efeito algum, e um valor antigo salvo volta para o padrão em vez de travar as fontes pequenas.
 */
enum class UiScale(val label: String, val factor: Float) {
    ORIGINAL("Original", 1.0f),
    STANDARD("Padrão", 1.2f),
    LARGE("Grande", 1.4f),
}

data class UserPreferences(
    val themeStyle: AppThemeStyle = AppThemeStyle.INDUSTRIAL_OLED,
    val mesaAccent: MesaAccent = MesaAccent.GREEN,
    val mesaWallpaper: MesaWallpaper = MesaWallpaper.ORIGINAL,
    val standByModeEnabled: Boolean = true,
    val restBackground: RestBackground = RestBackground.DESK,
    val restRandomEnabled: Boolean = false,
    val restChangeInterval: RestChangeInterval = RestChangeInterval.FIVE_MINUTES,
    val restRandomBackgrounds: Set<RestBackground> = RestBackground.entries.toSet(),
    val restDisplayMode: RestDisplayMode = RestDisplayMode.BACKGROUND,
    val restClockStyle: RestClockStyle = RestClockStyle.DIGITAL,
    val restAnalogClockColor: RestAnalogClockColor = RestAnalogClockColor.AZUL,
    val restClockFont: RestClockFont = RestClockFont.FREDOKA,
    val restClockScale: RestClockScale = RestClockScale.NORMAL,
    val restClockWeight: RestClockWeight = RestClockWeight.BOLD,
    val restMusicLyricsEnabled: Boolean = true,
    val restTimeSize: RestTimeSize = RestTimeSize.LARGE,
    val idleTimeout: IdleTimeout = IdleTimeout.ONE_HOUR,
    val ecoModeEnabled: Boolean = false,
    val darkModeEnabled: Boolean = true,
    val brightnessMode: BrightnessMode = BrightnessMode.AUTO,
    val manualBrightness: Float = 0.72f,
    val nightBrightness: Float = 0.18f,
    val autoNightDimEnabled: Boolean = false,
    val nightStartHour: Int = 22,
    val nightEndHour: Int = 7,
    val oledBurnInProtection: Boolean = true,
    val animationsEnabled: Boolean = true,
    val lockLandscapeInStandBy: Boolean = true,
    val uiScale: UiScale = UiScale.STANDARD,
    val allowMobileDataSync: Boolean = true,
    val codexDailyLimitMinutes: Int = 300, // Configurable 5h visual reference
    val codexWeeklyLimitMinutes: Int = 2100, // Configurable 35h visual reference
    val codexDailyTokenGoal: Long = 500_000L,
    val codexWeeklyTokenGoal: Long = 3_000_000L,
    val visibleWidgets: Set<ServiceType> = ServiceType.entries.toSet(),
    val selectedCalendarIds: Set<String> = emptySet(),
    val selectedTodoListId: String? = null,
    val redmineSelectedVersionId: Int? = null,
    val redmineOnlyMyIssues: Boolean = true,
    val redmineActiveSprintName: String? = null,
    val redmineActiveSprintDueDate: String? = null,
    val redmineSprintClosedCount: Int = 0,
    val redmineLoggedTodayHours: Double = 0.0,
    val redmineLoggedWeekHours: Double = 0.0,
    val redmineDailyHoursGoal: Double = 8.4,
    val museModel: String = "muse-spark-1.3",
    val dotModel: String = "gpt-4o-mini",
    val syncIntervalsSeconds: Map<ServiceType, Int> = DEFAULT_SYNC_INTERVALS,
    val scratchpadText: String = "",
    val autoWorkNightModeEnabled: Boolean = true,
    val workStartHour: Int = 8,
    val workEndHour: Int = 18,
    val endOfDayHour: Int = 17,
    val endOfDayMinute: Int = 45,
    val endOfDayDismissedDate: String? = null,
    /** Tom escolhido por evento; o que não estiver aqui usa [SoundEvent.defaultTone]. */
    val soundTones: Map<SoundEvent, TonePreset> = emptyMap(),
    /** Cronômetro de tarefa do Redmine em andamento (persistido para sobreviver ao app fechar). */
    val redmineTimerIssueId: Int? = null,
    val redmineTimerSubject: String? = null,
    val redmineTimerStartedMs: Long? = null,
) {
    fun toneFor(event: SoundEvent): TonePreset = soundTones[event] ?: event.defaultTone

    companion object {
        val DEFAULT_SYNC_INTERVALS: Map<ServiceType, Int> = mapOf(
            ServiceType.SPOTIFY to 8,
            ServiceType.CODEX to 180,
            ServiceType.MUSE to 120,
            ServiceType.DOT to 45,
            ServiceType.CALENDAR to 300,
            ServiceType.REDMINE to 15,
            ServiceType.REMINDERS to 60,
        )
    }
}
