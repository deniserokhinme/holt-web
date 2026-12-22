package dev.erokhin.holt.web.ui.home

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class LocalImage(val id: Long, val uri: android.net.Uri)

@Composable
fun ImagePicker(app: HoltApp) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(permission) }

    val images by produceState(emptyList<LocalImage>(), granted) {
        if (!granted) return@produceState
        value = withContext(Dispatchers.IO) {
            val list = mutableListOf<LocalImage>()
            runCatching {
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID),
                    null, null,
                    MediaStore.Images.Media.DATE_ADDED + " DESC",
                )?.use { c ->
                    while (c.moveToNext() && list.size < 120) {
                        val id = c.getLong(0)
                        list.add(LocalImage(id, ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)))
                    }
                }
            }
            list
        }
    }

    val back = remember { FocusRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().background(C.Bg).padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), onClick = { app.nav.showImagePicker = false }, modifier = Modifier.focusRequester(back))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.picker_title), color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        when {
            !granted -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.picker_needs_access), color = C.Text2, fontSize = 13.sp)
                PillButton(stringResource(R.string.picker_allow), onClick = { launcher.launch(permission) }, primary = true)
            }
            images.isEmpty() -> Text(
                stringResource(R.string.picker_none),
                color = C.Muted, fontSize = 13.sp,
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(4.dp),
            ) {
                items(images, key = { it.id }) { img ->
                    val thumb by produceState<ImageBitmap?>(null, img.id) {
                        value = withContext(Dispatchers.IO) {
                            runCatching {
                                if (Build.VERSION.SDK_INT >= 29) context.contentResolver.loadThumbnail(img.uri, Size(320, 180), null).asImageBitmap()
                                else null
                            }.getOrNull()
                        }
                    }
                    FocusBox(
                        onClick = {
                            // A photo can be many megabytes: copied off the main thread.
                            scope.launch {
                                val file = File(context.filesDir, "wallpaper_tv.img")
                                val copied = withContext(Dispatchers.IO) {
                                    runCatching {
                                        context.contentResolver.openInputStream(img.uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
                                    }.isSuccess
                                }
                                if (copied) {
                                    app.settings.useWallpaperFile(file.absolutePath)
                                    app.nav.showImagePicker = false
                                } else {
                                    app.toasts.show(R.string.settings_appearance_picture_unreadable)
                                }
                            }
                        },
                        modifier = Modifier.height(96.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        val t = thumb
                        if (t != null) Image(t, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
    FocusSoon(back)
}
