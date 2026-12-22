package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.SiteZooms
import dev.erokhin.holt.web.i18n.appLocale
import dev.erokhin.holt.web.state.SettingsController
import dev.erokhin.holt.web.ui.home.*
import dev.erokhin.holt.web.ui.theme.*

/**
 * Settings → Appearance: themes, fonts, home background and accent color as rows of choices
 * that scroll sideways, then the default site zoom and text size, then the Christmas vibe.
 */
@Composable
internal fun AppearanceSection(app: HoltApp) {
    val locale = appLocale()
    Heading(stringResource(R.string.settings_appearance_title))

    Label(stringResource(R.string.settings_appearance_theme))
    ChoiceRow {
        Catppuccin.flavors.forEach { f ->
            Choice(
                f.name,
                C.flavor.id == f.id,
                subtitle = stringResource(if (f.isLight) R.string.settings_appearance_light else R.string.settings_appearance_dark)
                    .replaceFirstChar { it.titlecase(locale) },
                minWidth = TILE_WIDTH,
            ) { app.settings.changeTheme(f.id) }
        }
    }

    Label(stringResource(R.string.settings_appearance_font))
    ChoiceRow {
        Fonts.options.forEach { f ->
            // Each in its own font.
            Choice(
                if (f.id == "system") stringResource(R.string.settings_appearance_font_system) else f.name,
                C.fontId == f.id,
                subtitle = "Aa Holt Web",
                font = f.family,
                minWidth = TILE_WIDTH,
            ) { app.settings.changeFont(f.id) }
        }
    }

    Label(stringResource(R.string.settings_appearance_background))
    ChoiceRow {
        Wallpapers.options().forEach { (id, label) ->
            val selected = app.settings.wallpaper == id || (app.settings.wallpaper == "file" && id == "gallery" && app.settings.wallpaperFile.endsWith("wallpaper_tv.img"))
            Choice(stringResource(label), selected) {
                when (id) {
                    "gallery" -> app.nav.showImagePicker = true
                    else -> app.settings.changeWallpaper(id)
                }
            }
        }
    }
    if (app.settings.wallpaper == "url") {
        var link by remember { mutableStateOf(app.settings.wallpaperUrl) }
        TextInput(link, "https://example.com/picture.jpg", { link = it.trim() }) { app.settings.changeWallpaper("url", link) }
    }

    Label(stringResource(R.string.settings_appearance_accent))
    ChoiceRow {
        Catppuccin.accentNames.forEach { name ->
            val color = C.accentColor(name)
            val selected = C.accentName == name
            // The mark is the color itself, with a check on the chosen one.
            Choice(name.replaceFirstChar { it.uppercase() }, selected, mark = {
                Box(Modifier.size(20.dp).clip(RoundedCornerShape(50)).background(color), contentAlignment = Alignment.Center) {
                    if (selected) Icon(Icons.Filled.Check, null, tint = C.onColor(color), modifier = Modifier.size(14.dp))
                }
            }) { app.settings.changeAccent(name) }
        }
    }

    // How sites look: the whole page, and their text.
    val percent = { v: Float -> "${Math.round(v * 100)}%" }
    Label(stringResource(R.string.settings_appearance_page_zoom))
    ValueSlider(
        app.settings.defaultZoom, SiteZooms.MIN, SiteZooms.MAX,
        stringResource(R.string.settings_appearance_smaller), stringResource(R.string.settings_appearance_bigger),
        valueText = percent,
    ) { app.settings.changeDefaultZoom(it) }
    Label(stringResource(R.string.settings_appearance_text_size))
    ValueSlider(
        app.settings.textSize, SettingsController.TEXT_SIZE_MIN, SettingsController.TEXT_SIZE_MAX,
        stringResource(R.string.settings_appearance_smaller), stringResource(R.string.settings_appearance_bigger),
        valueText = percent,
    ) { app.settings.changeTextSize(it) }

    Label(stringResource(R.string.settings_appearance_christmas))
    ChoiceRow {
        Choice(stringResource(R.string.common_on), app.settings.christmas) { app.settings.changeChristmas(true) }
        Choice(stringResource(R.string.common_off), !app.settings.christmas) { app.settings.changeChristmas(false) }
    }
}

/** Themes and fonts line up at this width at least (wider when the name needs it). */
private val TILE_WIDTH = 240.dp
