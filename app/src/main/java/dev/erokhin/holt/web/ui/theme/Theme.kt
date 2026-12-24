package dev.erokhin.holt.web.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.erokhin.holt.web.R

/** One color theme: the Holt palette or a Catppuccin flavor (https://github.com/catppuccin/palette). */
class Flavor(
    val id: String,
    val name: String,
    val isLight: Boolean,
    val base: Color,
    val mantle: Color,
    val crust: Color,
    val surface0: Color,
    val surface1: Color,
    val surface2: Color,
    val overlay0: Color,
    val subtext0: Color,
    val subtext1: Color,
    val text: Color,
    val accents: Map<String, Color>,
)

private fun c(hex: String) = Color(android.graphics.Color.parseColor(hex))

private fun accents(vararg pairs: Pair<String, String>) = pairs.associate { it.first to c(it.second) }

const val HOLT_ACCENT = "holt"

object Catppuccin {
    val accentNames = listOf(
        HOLT_ACCENT, "rosewater", "flamingo", "pink", "mauve", "red", "maroon", "peach",
        "yellow", "green", "teal", "sky", "sapphire", "blue", "lavender",
    )

    val latte = Flavor(
        "latte", "Latte", true,
        c("#eff1f5"), c("#e6e9ef"), c("#dce0e8"), c("#ccd0da"), c("#bcc0cc"), c("#acb0be"),
        c("#9ca0b0"), c("#6c6f85"), c("#5c5f77"), c("#4c4f69"),
        accents(
            "rosewater" to "#dc8a78", "flamingo" to "#dd7878", "pink" to "#ea76cb", "mauve" to "#8839ef",
            "red" to "#d20f39", "maroon" to "#e64553", "peach" to "#fe640b", "yellow" to "#df8e1d",
            "green" to "#40a02b", "teal" to "#179299", "sky" to "#04a5e5", "sapphire" to "#209fb5",
            "blue" to "#1e66f5", "lavender" to "#7287fd",
        ),
    )

    val frappe = Flavor(
        "frappe", "Frappé", false,
        c("#303446"), c("#292c3c"), c("#232634"), c("#414559"), c("#51576d"), c("#626880"),
        c("#737994"), c("#a5adce"), c("#b5bfe2"), c("#c6d0f5"),
        accents(
            "rosewater" to "#f2d5cf", "flamingo" to "#eebebe", "pink" to "#f4b8e4", "mauve" to "#ca9ee6",
            "red" to "#e78284", "maroon" to "#ea999c", "peach" to "#ef9f76", "yellow" to "#e5c890",
            "green" to "#a6d189", "teal" to "#81c8be", "sky" to "#99d1db", "sapphire" to "#85c1dc",
            "blue" to "#8caaee", "lavender" to "#babbf1",
        ),
    )

    val macchiato = Flavor(
        "macchiato", "Macchiato", false,
        c("#24273a"), c("#1e2030"), c("#181926"), c("#363a4f"), c("#494d64"), c("#5b6078"),
        c("#6e738d"), c("#a5adcb"), c("#b8c0e0"), c("#cad3f5"),
        accents(
            "rosewater" to "#f4dbd6", "flamingo" to "#f0c6c6", "pink" to "#f5bde6", "mauve" to "#c6a0f6",
            "red" to "#ed8796", "maroon" to "#ee99a0", "peach" to "#f5a97f", "yellow" to "#eed49f",
            "green" to "#a6da95", "teal" to "#8bd5ca", "sky" to "#91d7e3", "sapphire" to "#7dc4e4",
            "blue" to "#8aadf4", "lavender" to "#b7bdf8",
        ),
    )

    val mocha = Flavor(
        "mocha", "Mocha", false,
        c("#1e1e2e"), c("#181825"), c("#11111b"), c("#313244"), c("#45475a"), c("#585b70"),
        c("#6c7086"), c("#a6adc8"), c("#bac2de"), c("#cdd6f4"),
        accents(
            "rosewater" to "#f5e0dc", "flamingo" to "#f2cdcd", "pink" to "#f5c2e7", "mauve" to "#cba6f7",
            "red" to "#f38ba8", "maroon" to "#eba0ac", "peach" to "#fab387", "yellow" to "#f9e2af",
            "green" to "#a6e3a1", "teal" to "#94e2d5", "sky" to "#89dceb", "sapphire" to "#74c7ec",
            "blue" to "#89b4fa", "lavender" to "#b4befe",
        ),
    )

    /** Holt's own dark palette (the default). Accents are borrowed from Mocha for monograms and status colors. */
    val holt = Flavor(
        "holt", "Holt", false,
        c("#121318"), c("#1b1c21"), c("#0d0e12"), c("#303036"), c("#46464f"), c("#5a5a64"),
        c("#77777f"), c("#8f8f9f"), c("#c6c5d0"), c("#e4e1e9"),
        mocha.accents,
    )

    val flavors = listOf(holt, mocha, macchiato, frappe, latte)

    fun flavor(id: String) = flavors.firstOrNull { it.id == id } ?: holt
}

/** Interface fonts bundled with the app (all SIL Open Font License). */
object Fonts {
    class Option(val id: String, val name: String, val family: FontFamily, val note: String)

    private fun family(regular: Int, medium: Int, semibold: Int, bold: Int) = FontFamily(
        Font(regular, FontWeight.Normal),
        Font(medium, FontWeight.Medium),
        Font(semibold, FontWeight.SemiBold),
        Font(bold, FontWeight.Bold),
    )

    val options = listOf(
        Option("instrument", "Instrument Sans", family(R.font.instrument_sans_regular, R.font.instrument_sans_medium, R.font.instrument_sans_semibold, R.font.instrument_sans_bold), "Instrument"),
        Option("geist", "Geist", family(R.font.geist_regular, R.font.geist_medium, R.font.geist_semibold, R.font.geist_bold), "Vercel"),
        Option("geist_mono", "Geist Mono", family(R.font.geist_mono_regular, R.font.geist_mono_medium, R.font.geist_mono_semibold, R.font.geist_mono_bold), "Vercel"),
        Option("system", "System", FontFamily.Default, "Roboto"),
    )

    fun byId(id: String) = options.firstOrNull { it.id == id } ?: options.first()
}

/**
 * Current colors. They follow the theme, accent and font chosen in the settings ([use]: the
 * settings keep the ids, which are Compose state), so a change recolors the whole UI immediately.
 */
object C {
    private var themeId: () -> String = { Catppuccin.holt.id }
    private var fontOf: () -> String = { "instrument" }
    private var accentOf: () -> String = { HOLT_ACCENT }

    /** Where the chosen ids come from (the settings); set once, when the UI starts. */
    fun use(theme: () -> String, accent: () -> String, font: () -> String) {
        themeId = theme
        accentOf = accent
        fontOf = font
    }

    val flavor: Flavor get() = Catppuccin.flavor(themeId())
    val fontId: String get() = fontOf()
    val Font: FontFamily get() = Fonts.byId(fontId).family
    val accentName: String get() = accentOf()

    /** The Holt logo color; doesn't follow the theme. */
    val Brand = c("#7287fd")

    val Bg get() = flavor.base
    val Panel get() = flavor.mantle
    val Surface get() = if (flavor.isLight) flavor.mantle else flavor.surface0
    val Surface2 get() = if (flavor.isLight) flavor.crust else flavor.surface1
    val Surface3 get() = if (flavor.isLight) flavor.surface0 else flavor.surface2
    val Border get() = flavor.surface1
    val Text get() = flavor.text
    val Text2 get() = flavor.subtext1
    val Muted get() = flavor.subtext0
    val Disabled get() = flavor.overlay0
    /** Cards on the home screen and other content tiles. */
    val Card get() = Surface2
    /** Round and pill buttons (slightly see-through, so they sit softly on a wallpaper). */
    val Control get() = Surface2.copy(alpha = 0.8f)
    /** Address field in the top bar. */
    val Field get() = Surface

    val Accent get() = accentColor(accentName)
    val OnAccent get() = if (accentName == HOLT_ACCENT) holtOnAccent() else onColor(Accent)

    /** Color of a named accent in the current theme. "holt" is the periwinkle from the Holt design. */
    fun accentColor(name: String): Color = when (name) {
        HOLT_ACCENT -> if (flavor.isLight) HoltAccentLight else HoltAccentDark
        else -> flavor.accents[name] ?: flavor.accents.getValue("blue")
    }

    // Parsed once: the accent is read by every focusable item.
    private val HoltAccentLight = c("#4355b9")
    private val HoltAccentDark = c("#bac3ff")
    private val HoltOnAccentDark = c("#001a7e")

    private fun holtOnAccent() = if (flavor.isLight) Color.White else HoltOnAccentDark

    /** Content color for something that fills with the accent when focused. */
    fun content(focused: Boolean, enabled: Boolean = true) = when {
        !enabled -> Disabled
        focused -> OnAccent
        else -> Text
    }

    /** Text or icon color on an item: dark on the accent when [lit] (focused), [rest] otherwise. */
    fun ink(lit: Boolean, rest: Color = Text): Color = if (lit) OnAccent else rest
    val Green get() = flavor.accents.getValue("green")
    val Red get() = flavor.accents.getValue("red")

    /** Readable text color on top of [color]. */
    fun onColor(color: Color): Color = if (color.luminance() > 0.4f) Color(0xFF11111B) else Color.White

    private val monogramNames = listOf("red", "peach", "mauve", "blue", "teal", "pink", "sapphire", "green")

    fun monogram(host: String): Color =
        flavor.accents.getValue(monogramNames[Math.floorMod(host.hashCode(), monogramNames.size)])
}

/** Icons that material-icons-core doesn't have. */
object HoltIcons {
    private fun stroke(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    val Cookie: ImageVector = stroke("cookie") {
        moveTo(12f, 3f)
        arcTo(9f, 9f, 0f, true, false, 21f, 12f)
        arcTo(3f, 3f, 0f, false, true, 17f, 8f)
        arcTo(3f, 3f, 0f, false, true, 12f, 3f)
        close()
        moveTo(8.5f, 9.5f); lineTo(8.51f, 9.5f)
        moveTo(15.5f, 15.5f); lineTo(15.51f, 15.5f)
        moveTo(11f, 15f); lineTo(11.01f, 15f)
        moveTo(8f, 14f); lineTo(8.01f, 14f)
    }

    /** An arrow down into a tray: a new version to download. */
    val Download: ImageVector = stroke("download") {
        moveTo(12f, 4f); lineTo(12f, 15f)
        moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f)
        moveTo(4f, 17f); lineTo(4f, 20f); lineTo(20f, 20f); lineTo(20f, 17f)
    }

    /** A line with a chevron at each end: scrolling up and down (the menu's Mode row). */
    val Scroll: ImageVector = stroke("scroll") {
        moveTo(12f, 4f); lineTo(12f, 20f)
        moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
        moveTo(8f, 16f); lineTo(12f, 20f); lineTo(16f, 16f)
    }

    /** A text cursor (I-beam): selecting text (the menu's Mode row). */
    val TextCursor: ImageVector = stroke("text_cursor") {
        moveTo(9f, 4f); lineTo(10.5f, 4f); lineTo(12f, 5.5f); lineTo(13.5f, 4f); lineTo(15f, 4f)
        moveTo(12f, 5.5f); lineTo(12f, 18.5f)
        moveTo(9f, 20f); lineTo(10.5f, 20f); lineTo(12f, 18.5f); lineTo(13.5f, 20f); lineTo(15f, 20f)
        moveTo(10f, 12f); lineTo(14f, 12f)
    }

    /** A magnifier with − (zoom mode). */
    val ZoomOut: ImageVector = stroke("zoom_out") {
        magnifier()
        moveTo(7.5f, 10.5f); lineTo(13.5f, 10.5f)
    }

    /** A magnifier with + (zoom mode). */
    val ZoomIn: ImageVector = stroke("zoom_in") {
        magnifier()
        moveTo(7.5f, 10.5f); lineTo(13.5f, 10.5f)
        moveTo(10.5f, 7.5f); lineTo(10.5f, 13.5f)
    }

    private fun androidx.compose.ui.graphics.vector.PathBuilder.magnifier() {
        moveTo(17.5f, 10.5f)
        arcTo(7f, 7f, 0f, true, true, 3.5f, 10.5f)
        arcTo(7f, 7f, 0f, true, true, 17.5f, 10.5f)
        close()
        moveTo(15.5f, 15.5f); lineTo(20.5f, 20.5f)
    }

    val Tabs: ImageVector = stroke("tabs") {
        moveTo(7f, 7f); lineTo(20f, 7f); lineTo(20f, 20f); lineTo(7f, 20f); close()
        moveTo(4f, 16f); lineTo(4f, 4f); lineTo(16f, 4f)
    }

    val Copy: ImageVector = stroke("copy") {
        moveTo(9f, 9f); lineTo(20f, 9f); lineTo(20f, 20f); lineTo(9f, 20f); close()
        moveTo(5f, 15f); lineTo(4f, 15f); lineTo(4f, 4f); lineTo(15f, 4f); lineTo(15f, 5f)
    }

    val Paste: ImageVector = stroke("paste") {
        moveTo(9f, 4f); lineTo(6f, 4f); lineTo(5f, 5f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 5f); lineTo(18f, 4f); lineTo(15f, 4f)
        moveTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 6f); lineTo(9f, 6f); close()
        moveTo(9f, 11f); lineTo(15f, 11f)
        moveTo(9f, 15f); lineTo(13f, 15f)
    }

    val Link: ImageVector = stroke("link") {
        moveTo(10f, 14f); lineTo(14f, 10f)
        moveTo(8f, 11f); lineTo(5.5f, 13.5f); arcTo(3.5f, 3.5f, 0f, false, false, 10.5f, 18.5f); lineTo(13f, 16f)
        moveTo(11f, 8f); lineTo(13.5f, 5.5f); arcTo(3.5f, 3.5f, 0f, false, true, 18.5f, 10.5f); lineTo(16f, 13f)
    }

    val Image: ImageVector = stroke("image") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
        moveTo(4f, 16f); lineTo(9f, 11f); lineTo(14f, 16f)
        moveTo(13f, 15f); lineTo(16f, 12f); lineTo(20f, 16f)
    }

    val Clock: ImageVector = stroke("clock") {
        moveTo(21f, 12f)
        arcTo(9f, 9f, 0f, true, true, 3f, 12f)
        arcTo(9f, 9f, 0f, true, true, 21f, 12f)
        close()
        moveTo(12f, 7f)
        lineTo(12f, 12f)
        lineTo(15f, 14f)
    }

    /** Clock with a counter-clockwise arrow. */
    val History: ImageVector = stroke("history") {
        moveTo(3f, 12f)
        arcTo(9f, 9f, 0f, true, false, 12f, 3f)
        arcTo(9.75f, 9.75f, 0f, false, false, 5.26f, 5.74f)
        lineTo(3f, 8f)
        moveTo(3f, 3f)
        lineTo(3f, 8f)
        lineTo(8f, 8f)
        moveTo(12f, 7f)
        lineTo(12f, 12f)
        lineTo(16f, 14f)
    }

    /** Sliders: site settings (info, cookies, desktop/mobile). */
    val Tune: ImageVector = stroke("tune") {
        moveTo(4f, 7f); lineTo(11f, 7f)
        moveTo(15f, 7f); lineTo(20f, 7f)
        moveTo(13f, 5f); lineTo(13f, 9f)
        moveTo(4f, 17f); lineTo(7f, 17f)
        moveTo(11f, 17f); lineTo(20f, 17f)
        moveTo(9f, 15f); lineTo(9f, 19f)
    }

    val Shield: ImageVector = stroke("shield") {
        moveTo(12f, 3f)
        lineTo(20f, 6f)
        lineTo(20f, 12f)
        curveTo(20f, 16.5f, 16.6f, 20.3f, 12f, 21f)
        curveTo(7.4f, 20.3f, 4f, 16.5f, 4f, 12f)
        lineTo(4f, 6f)
        close()
        moveTo(8.5f, 12f)
        lineTo(11f, 14.5f)
        lineTo(15.5f, 9.5f)
    }

    /** A hat and glasses: incognito tabs. */
    val Incognito: ImageVector = stroke("incognito") {
        moveTo(3f, 11f)
        lineTo(21f, 11f)
        moveTo(6f, 11f)
        lineTo(7.5f, 5.5f)
        curveTo(8f, 4f, 16f, 4f, 16.5f, 5.5f)
        lineTo(18f, 11f)
        moveTo(10f, 16.5f)
        arcTo(2.5f, 2.5f, 0f, true, true, 5f, 16.5f)
        arcTo(2.5f, 2.5f, 0f, true, true, 10f, 16.5f)
        close()
        moveTo(19f, 16.5f)
        arcTo(2.5f, 2.5f, 0f, true, true, 14f, 16.5f)
        arcTo(2.5f, 2.5f, 0f, true, true, 19f, 16.5f)
        close()
        moveTo(10f, 16f)
        curveTo(11f, 15.3f, 13f, 15.3f, 14f, 16f)
    }

    /** A globe: the app's language. */
    val Globe: ImageVector = stroke("globe") {
        moveTo(21f, 12f)
        arcTo(9f, 9f, 0f, true, true, 3f, 12f)
        arcTo(9f, 9f, 0f, true, true, 21f, 12f)
        close()
        moveTo(3f, 12f); lineTo(21f, 12f)
        moveTo(12f, 3f)
        curveTo(14.5f, 5.5f, 15.5f, 8.5f, 15.5f, 12f)
        curveTo(15.5f, 15.5f, 14.5f, 18.5f, 12f, 21f)
        curveTo(9.5f, 18.5f, 8.5f, 15.5f, 8.5f, 12f)
        curveTo(8.5f, 8.5f, 9.5f, 5.5f, 12f, 3f)
        close()
    }

    /** A key: passwords. */
    val Key: ImageVector = stroke("key") {
        moveTo(12f, 8f)
        arcTo(4f, 4f, 0f, true, true, 4f, 8f)
        arcTo(4f, 4f, 0f, true, true, 12f, 8f)
        close()
        moveTo(10.8f, 10.8f)
        lineTo(20f, 20f)
        moveTo(16f, 16f)
        lineTo(18f, 14f)
        moveTo(18.5f, 18.5f)
        lineTo(20.5f, 16.5f)
    }

    val Lines: ImageVector = stroke("lines") {
        moveTo(4f, 6f)
        lineTo(20f, 6f)
        moveTo(4f, 12f)
        lineTo(20f, 12f)
        moveTo(4f, 18f)
        lineTo(20f, 18f)
    }

    val Puzzle: ImageVector = stroke("puzzle") {
        moveTo(4f, 8f)
        lineTo(8f, 8f)
        curveTo(8f, 5f, 12f, 5f, 12f, 8f)
        lineTo(16f, 8f)
        lineTo(16f, 12f)
        curveTo(19f, 12f, 19f, 16f, 16f, 16f)
        lineTo(16f, 20f)
        lineTo(4f, 20f)
        close()
    }

    val Palette: ImageVector = stroke("palette") {
        moveTo(12f, 3f)
        curveTo(7f, 3f, 3f, 7f, 3f, 12f)
        curveTo(3f, 17f, 7f, 21f, 12f, 21f)
        curveTo(13.5f, 21f, 14f, 20f, 13.5f, 19f)
        curveTo(13f, 17.5f, 14f, 16f, 15.5f, 16f)
        lineTo(17f, 16f)
        curveTo(19f, 16f, 21f, 14f, 21f, 12f)
        curveTo(21f, 7f, 17f, 3f, 12f, 3f)
        close()
        moveTo(8f, 11f)
        lineTo(8.01f, 11f)
        moveTo(12f, 7.5f)
        lineTo(12.01f, 7.5f)
        moveTo(16f, 11f)
        lineTo(16.01f, 11f)
    }

    val Phone: ImageVector = stroke("phone") {
        moveTo(8f, 2.5f)
        lineTo(16f, 2.5f)
        curveTo(17.1f, 2.5f, 18f, 3.4f, 18f, 4.5f)
        lineTo(18f, 19.5f)
        curveTo(18f, 20.6f, 17.1f, 21.5f, 16f, 21.5f)
        lineTo(8f, 21.5f)
        curveTo(6.9f, 21.5f, 6f, 20.6f, 6f, 19.5f)
        lineTo(6f, 4.5f)
        curveTo(6f, 3.4f, 6.9f, 2.5f, 8f, 2.5f)
        close()
        moveTo(11f, 18f)
        lineTo(13f, 18f)
    }

    val Cursor: ImageVector = stroke("cursor") {
        moveTo(20f, 12f)
        arcTo(8f, 8f, 0f, true, true, 4f, 12f)
        arcTo(8f, 8f, 0f, true, true, 20f, 12f)
        close()
        moveTo(13f, 12f)
        arcTo(1f, 1f, 0f, true, true, 11f, 12f)
        arcTo(1f, 1f, 0f, true, true, 13f, 12f)
    }
}
