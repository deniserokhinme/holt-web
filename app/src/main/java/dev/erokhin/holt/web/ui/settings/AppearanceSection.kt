package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.SiteZooms
import dev.erokhin.holt.web.state.SettingsController
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.home.*
import dev.erokhin.holt.web.ui.theme.*

@Composable
internal fun AppearanceSection(app: HoltApp) {
    Heading(stringResource(R.string.settings_appearance_title), stringResource(R.string.settings_appearance_subtitle))
    Label(stringResource(R.string.settings_appearance_theme))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Catppuccin.flavors.forEach { f ->
            val selected = C.flavor.id == f.id
            FocusBox(
                onClick = { app.settings.changeTheme(f.id) },
                modifier = Modifier.weight(1f).height(70.dp),
                shape = RoundedCornerShape(12.dp),
                color = f.base,
                focusedColor = f.base,
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .border(if (selected) 2.dp else 1.dp, if (selected) C.Accent else f.surface1, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("red", "peach", "green", "blue", "mauve").forEach { n ->
                            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(f.accents.getValue(n)))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // One line each: a long name gives way to "light" / "dark" (longer in some languages).
                        Text(f.name, color = f.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(if (f.isLight) R.string.settings_appearance_light else R.string.settings_appearance_dark), color = f.subtext0, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    Label(stringResource(R.string.settings_appearance_font))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Fonts.options.forEach { f ->
            val selected = C.fontId == f.id
            FocusBox(
                onClick = { app.settings.changeFont(f.id) },
                modifier = Modifier.weight(1f).height(70.dp),
                shape = RoundedCornerShape(12.dp),
                color = TileColor,
                focusedColor = TileFocusedColor,
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .then(if (selected) Modifier.border(2.dp, C.Accent, RoundedCornerShape(12.dp)) else Modifier)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Aa Holt Web", color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.Medium, fontFamily = f.family, maxLines = 1)
                    val fontName = if (f.id == "system") stringResource(R.string.settings_appearance_font_system) else f.name
                    Text("$fontName \u00B7 ${f.note}", color = C.Text2, fontSize = 11.sp, fontFamily = f.family, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    // How sites look: their text, and the whole page.
    val percent = { v: Float -> "${Math.round(v * 100)}%" }
    Label(stringResource(R.string.settings_appearance_text_size))
    ValueSlider(
        app.settings.textSize, SettingsController.TEXT_SIZE_MIN, SettingsController.TEXT_SIZE_MAX,
        stringResource(R.string.settings_appearance_smaller), stringResource(R.string.settings_appearance_bigger),
        valueText = percent,
    ) { app.settings.changeTextSize(it) }
    Label(stringResource(R.string.settings_appearance_page_zoom))
    ValueSlider(
        app.settings.defaultZoom, SiteZooms.MIN, SiteZooms.MAX,
        stringResource(R.string.settings_appearance_smaller), stringResource(R.string.settings_appearance_bigger),
        valueText = percent,
    ) { app.settings.changeDefaultZoom(it) }

    Label(stringResource(R.string.settings_appearance_background))
    // Two per row, like the other choices: four did not fit their names.
    Wallpapers.options().chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row.forEach { (id, label) ->
                val selected = app.settings.wallpaper == id || (app.settings.wallpaper == "file" && id == "gallery" && app.settings.wallpaperFile.endsWith("wallpaper_tv.img"))
                OptionRow(stringResource(label), null, selected, Modifier.weight(1f)) {
                    when (id) {
                        "gallery" -> app.nav.showImagePicker = true
                        else -> app.settings.changeWallpaper(id)
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (app.settings.wallpaper == "url") {
        var link by remember { mutableStateOf(app.settings.wallpaperUrl) }
        TextInput(link, "https://example.com/picture.jpg", { link = it.trim() }) { app.settings.changeWallpaper("url", link) }
    }

    Label(stringResource(R.string.settings_appearance_christmas))
    Note(stringResource(R.string.settings_appearance_christmas_note))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        OptionRow(stringResource(R.string.common_on), null, app.settings.christmas, Modifier.weight(1f)) { app.settings.changeChristmas(true) }
        OptionRow(stringResource(R.string.common_off), null, !app.settings.christmas, Modifier.weight(1f)) { app.settings.changeChristmas(false) }
    }

    Label(stringResource(R.string.settings_appearance_accent))
    Catppuccin.accentNames.chunked(8).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { name ->
                val color = C.accentColor(name)
                val selected = C.accentName == name
                FocusBox(
                    onClick = { app.settings.changeAccent(name) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = TileColor,
                    focusedColor = TileFocusedColor,
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(18.dp).clip(RoundedCornerShape(50)).background(color),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, null, tint = C.onColor(color), modifier = Modifier.size(12.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(name.replaceFirstChar { it.uppercase() }, color = C.Text, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
    }
}
