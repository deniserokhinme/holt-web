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
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.home.*
import dev.erokhin.holt.web.ui.theme.*

@Composable
internal fun AppearanceSection(app: HoltApp) {
    Heading("Appearance", "The Holt theme or one of the Catppuccin flavors, accent color and the interface font.")
    Label("Theme")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Catppuccin.flavors.forEach { f ->
            val selected = C.flavor.id == f.id
            FocusBox(
                onClick = { app.settings.changeTheme(f.id) },
                modifier = Modifier.weight(1f).height(64.dp),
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
                        Text(f.name, color = f.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(if (f.isLight) "light" else "dark", color = f.subtext0, fontSize = 9.sp)
                    }
                }
            }
        }
    }

    Label("Font")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Fonts.options.forEach { f ->
            val selected = C.fontId == f.id
            FocusBox(
                onClick = { app.settings.changeFont(f.id) },
                modifier = Modifier.weight(1f).height(64.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) C.Surface2 else C.Surface,
                focusedColor = C.Surface3,
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .border(if (selected) 2.dp else 1.dp, if (selected) C.Accent else C.Border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Aa Holt Web", color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = f.family, maxLines = 1)
                    Text("${f.name} \u00B7 ${f.note}", color = C.Muted, fontSize = 9.sp, fontFamily = f.family, maxLines = 1)
                }
            }
        }
    }

    Label("Home background")
    Wallpapers.options.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (id, label) ->
                val selected = app.settings.wallpaper == id || (app.settings.wallpaper == "file" && id == "gallery" && app.settings.wallpaperFile.endsWith("wallpaper_tv.img"))
                OptionRow(label, null, selected, Modifier.weight(1f)) {
                    when (id) {
                        "gallery" -> app.nav.showImagePicker = true
                        else -> app.settings.changeWallpaper(id)
                    }
                }
            }
        }
    }
    if (app.settings.wallpaper == "url") {
        var link by remember { mutableStateOf(app.settings.wallpaperUrl) }
        TextInput(link, "https://example.com/picture.jpg", { link = it.trim() }) { app.settings.changeWallpaper("url", link) }
    }

    Label("Christmas vibe")
    Text("Snow on the home screen that settles on the cards (they shake it off when you pick them), and a hat on the logo.", color = C.Muted, fontSize = 10.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionRow("On", null, app.settings.christmas, Modifier.weight(1f)) { app.settings.changeChristmas(true) }
        OptionRow("Off", null, !app.settings.christmas, Modifier.weight(1f)) { app.settings.changeChristmas(false) }
    }

    Label("Accent color")
    Catppuccin.accentNames.chunked(8).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { name ->
                val color = C.accentColor(name)
                val selected = C.accentName == name
                FocusBox(
                    onClick = { app.settings.changeAccent(name) },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = C.Surface,
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(18.dp).clip(RoundedCornerShape(50)).background(color),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, null, tint = C.onColor(color), modifier = Modifier.size(12.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(name.replaceFirstChar { it.uppercase() }, color = C.Text2, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
    }
}
