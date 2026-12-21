package dev.erokhin.holt.web.i18n

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.RemoteAction
import java.util.Locale

/**
 * The resources in the app's language, for a composable that passes them on to plain code
 * (`timeLabel(time, resources())`); texts themselves are `stringResource(R.string.…)`.
 */
@Composable
@ReadOnlyComposable
fun resources(): Resources {
    LocalConfiguration.current // Redraw when the language changes.
    return LocalContext.current.resources
}

/** The app's language in a composable (dates, lowercase). */
@Composable
@ReadOnlyComposable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

/** The app's language behind [Resources] (dates, lowercase outside Compose). */
val Resources.locale: Locale get() = configuration.locales[0]

/** A remote-button action's name (Settings → Remote buttons). */
@get:StringRes
val RemoteAction.label: Int
    get() = when (this) {
        RemoteAction.MENU -> R.string.remote_actions_menu_label
        RemoteAction.TOP_BAR -> R.string.remote_actions_top_bar_label
        RemoteAction.ADDRESS -> R.string.remote_actions_address_label
        RemoteAction.RELOAD -> R.string.remote_actions_reload_label
        RemoteAction.LIKE -> R.string.remote_actions_like_label
        RemoteAction.QUICK_HISTORY -> R.string.remote_actions_quick_history_label
        RemoteAction.HISTORY -> R.string.remote_actions_history_label
        RemoteAction.TABS -> R.string.remote_actions_tabs_label
        RemoteAction.NEW_TAB -> R.string.remote_actions_new_tab_label
        RemoteAction.HOME -> R.string.remote_actions_home_label
        RemoteAction.BACK -> R.string.remote_actions_back_label
        RemoteAction.FORWARD -> R.string.remote_actions_forward_label
        RemoteAction.SCROLL_MODE -> R.string.remote_actions_scroll_mode_label
        RemoteAction.VIDEO_CONTROLS -> R.string.remote_actions_video_controls_label
        RemoteAction.PAGE_DOWN -> R.string.remote_actions_page_down_label
        RemoteAction.PAGE_UP -> R.string.remote_actions_page_up_label
        RemoteAction.ZOOM_MODE -> R.string.remote_actions_zoom_mode_label
        RemoteAction.ZOOM_IN -> R.string.remote_actions_zoom_in_label
        RemoteAction.ZOOM_OUT -> R.string.remote_actions_zoom_out_label
    }

/** What the action does, for the ones whose name doesn't say it all; null for the rest. */
@get:StringRes
val RemoteAction.note: Int?
    get() = when (this) {
        RemoteAction.MENU -> R.string.remote_actions_menu_note
        RemoteAction.TOP_BAR -> R.string.remote_actions_top_bar_note
        RemoteAction.ADDRESS -> R.string.remote_actions_address_note
        RemoteAction.QUICK_HISTORY -> R.string.remote_actions_quick_history_note
        RemoteAction.TABS -> R.string.remote_actions_tabs_note
        RemoteAction.SCROLL_MODE -> R.string.remote_actions_scroll_mode_note
        RemoteAction.VIDEO_CONTROLS -> R.string.remote_actions_video_controls_note
        RemoteAction.ZOOM_MODE -> R.string.remote_actions_zoom_mode_note
        else -> null
    }
