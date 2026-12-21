package dev.erokhin.holt.web.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import dev.erokhin.holt.web.data.RemoteAction
import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Every text of the app, read from assets/i18n/<code>.json (see [Languages]). The classes follow
 * the JSON: `s.settings.cursor.size` is `{"settings": {"cursor": {"size": …}}}`. A new text is a
 * field here plus the same key in en.json (and, ideally, the other files: missing ones fall back
 * to English). Placeholders are `{name}` (filled with [with]); counts are [Plural]s.
 */
@Serializable
data class Texts(
    @SerialName("_meta") val meta: Meta,
    val common: Common,
    val time: Time,
    val search: Search,
    val home: Home,
    val bar: Bar,
    val address: Address,
    val menu: Menu,
    val contextMenu: ContextMenu,
    val cursor: Cursor,
    val tabs: Tabs,
    val quick: Quick,
    val site: Site,
    val page: Page,
    val player: Player,
    val video: Video,
    val browser: Browser,
    val stall: Stall,
    val openLink: OpenLink,
    val qr: Qr,
    val history: History,
    val picker: Picker,
    val addons: Addons,
    val updates: Updates,
    val holtDrop: HoltDrop,
    val controllers: Controllers,
    val keys: Keys,
    val remote: Remote,
    val remoteActions: RemoteActions,
    val settings: Settings,
    val intro: Intro,
) {
    val locale: Locale get() = Locale.forLanguageTag(meta.code)

    @Serializable
    data class Meta(val code: String, val name: String)

    @Serializable
    data class Common(
        val back: String,
        val on: String,
        val off: String,
        val clear: String,
        val close: String,
        val cancel: String,
        val backCloses: String,
    )

    @Serializable
    data class Time(val yesterday: String)

    @Serializable
    data class Search(
        val customName: String,
        val notePrivate: String,
        val noteLite: String,
        val noteStartpage: String,
        val noteKagi: String,
    )

    @Serializable
    data class Home(
        val likes: String,
        val likesEmpty: String,
        val history: String,
        val watchingHistory: String,
        val allHistory: String,
        val allHistoryNote: String,
        val keyOk: String,
        val keyOkNote: String,
        val keyArrows: String,
        val keyArrowsNote: String,
        val keyMenu: String,
        val keyMenuNote: String,
        val keyBack: String,
        val keyBackNote: String,
        val updateTo: String,
        val tabs: Plural,
        val settings: String,
        val minutesLeft: String,
        val searchHint: String,
        val incognitoSearch: String,
    )

    /** The top bar over a page. */
    @Serializable
    data class Bar(
        val back: String,
        val forward: String,
        val reload: String,
        val home: String,
        val siteSettings: String,
        val incognitoTab: String,
        val history: String,
        val like: String,
        val unlike: String,
        val menu: String,
        val tabs: String,
    )

    @Serializable
    data class Address(
        val pasteClipboard: String,
        val searchFor: String,
        val goToSite: String,
        val hint: String,
    )

    /** The browser menu (and its toasts). */
    @Serializable
    data class Menu(
        val liked: String,
        val zoomOut: String,
        val zoomIn: String,
        val videoControls: String,
        val videoControlsOff: String,
        val requestDesktop: String,
        val requestMobile: String,
        val desktopSite: String,
        val mobileSite: String,
        val tabs: String,
        val newTab: String,
        val newIncognitoTab: String,
        val editAddress: String,
        val siteInfo: String,
        val likes: String,
        val addons: String,
        val getAddons: String,
        val settings: String,
        val closes: String,
    )

    /** Hold OK on a page. */
    @Serializable
    data class ContextMenu(
        val image: String,
        val video: String,
        val textField: String,
        val videoControls: String,
        val playElsewhere: String,
        val paste: String,
        val copyText: String,
        val searchFor: String,
        val openLink: String,
        val openInNewTab: String,
        val copyLink: String,
        val linkCopied: String,
        val copyLinkText: String,
        val likeLink: String,
        val openOnPhone: String,
        val openImage: String,
        val copyImageAddress: String,
        val imageAddressCopied: String,
        val useAsBackground: String,
        val copyVideoAddress: String,
        val videoAddressCopied: String,
        val copyPageAddress: String,
        val addressCopied: String,
    )

    /** Notes on the page around the cursor. */
    @Serializable
    data class Cursor(
        val selecting: String,
        val scrollMode: String,
        val videoPage: String,
        val videoFull: String,
        val videoCursor: String,
        val edgeLeft: String,
        val edgeRight: String,
        val continueFrom: String,
        val edge: Edge,
    ) {
        /** "Press ◀ again {what}". */
        @Serializable
        data class Edge(
            val menu: String,
            val quickHistory: String,
            val back: String,
            val forward: String,
            val tabs: String,
            val topBar: String,
            val home: String,
            val other: String,
        )
    }

    @Serializable
    data class Tabs(
        val title: String,
        val open: String,
        val hint: String,
        val close: String,
        val newTab: String,
        val newIncognito: String,
        val incognito: String,
        val current: String,
        val incognitoToast: String,
        val openedIncognito: String,
        val openedNew: String,
    )

    /** The history & likes panel on the right of a page. */
    @Serializable
    data class Quick(
        val history: String,
        val likes: String,
        val noLikes: String,
        val empty: String,
        val openNow: String,
        val allLikes: String,
        val allHistory: String,
        val closes: String,
    )

    /** Site settings from the top bar. */
    @Serializable
    data class Site(
        val noPage: String,
        val secure: String,
        val notSecure: String,
        val clearCookies: String,
        val confirmClear: String,
        val copyAddress: String,
    )

    @Serializable
    data class Page(
        val nothingSelected: String,
        val copied: String,
        val clipboardEmpty: String,
        val clipboardEmptyShort: String,
        val pickField: String,
        val zoom: String,
        val noZoom: String,
    )

    /** Handing a video or page to another app. */
    @Serializable
    data class Player(
        val playElsewhere: String,
        val openInApp: String,
        val openIn: String,
        val noVideo: String,
        val noApp: String,
        val noPlayer: String,
        val openWith: String,
    )

    @Serializable
    data class Video(val noVideo: String, val cantControl: String)

    @Serializable
    data class Browser(val crashed: String, val thePage: String, val backCloses: String)

    /** A page that stopped responding. */
    @Serializable
    data class Stall(
        val title: String,
        val thisPage: String,
        val text: String,
        val wait: String,
        val refresh: String,
        val goHome: String,
    )

    /** A link from another app (Holt Drop). */
    @Serializable
    data class OpenLink(
        val title: String,
        val normal: String,
        val incognito: String,
        val dontAsk: String,
        val dontAskNote: String,
        val hint: String,
    )

    @Serializable
    data class Qr(val title: String)

    @Serializable
    data class History(
        val title: String,
        val likesTitle: String,
        val search: String,
        val allTime: String,
        val likesOnly: String,
        val spanToday: String,
        val spanWeek: String,
        val spanMonth: String,
        val spanAll: String,
        val yesterday: String,
        /** SimpleDateFormat pattern for the day headers, e.g. "EEEE, d MMMM". */
        val dayFormat: String,
        val nothingFound: String,
        val nothingYet: String,
        val clearCookies: String,
        val confirmCookies: String,
        val clearSiteCookies: String,
        val removeVisit: String,
        val cookiesCleared: String,
        val allCookiesCleared: String,
        val likeAdded: String,
        val likeRemoved: String,
        val clearButton: String,
        val clearTitle: String,
        val clearSubtitle: String,
        val pages: Plural,
        val nothing: String,
        val nothingToDelete: String,
        val delete: String,
        val cleared: String,
        val deletedSpan: String,
        val autoClear: String,
        val autoNever: String,
        val autoOnClose: String,
        val autoDay: String,
        val autoWeek: String,
        val autoMonth: String,
        val keepIt: String,
        val autoKept: String,
        val autoOnCloseToast: String,
        val autoDeleted: String,
        val autoLater: String,
    )

    /** Picking a home background from this TV. */
    @Serializable
    data class Picker(
        val title: String,
        val needsAccess: String,
        val allow: String,
        val none: String,
    )

    /** Add-on toasts and install errors. */
    @Serializable
    data class Addons(
        val adBlockInstalled: String,
        val adBlockFailed: String,
        val unknownError: String,
        val installingToast: String,
        val installedName: String,
        val installFailed: String,
        val anAddon: String,
        val thisAddon: String,
        val removed: String,
        val checkedUpdates: String,
        val noPanel: String,
        val errorNetwork: String,
        val errorHash: String,
        val errorCorrupt: String,
        val errorUnsigned: String,
        val errorCancelled: String,
        val errorIncompatible: String,
        val errorBlocked: String,
        val errorCode: String,
    )

    @Serializable
    data class Updates(
        val check: String,
        val checking: String,
        val isOut: String,
        val upToDate: String,
        val latest: String,
        val auto: String,
        val autoNote: String,
        val youHave: String,
        val dataStays: String,
        val downloading: String,
        val installing: String,
        val later: String,
        val update: String,
        val tryAgain: String,
        val noConnection: String,
        val downloadFailed: String,
        val damaged: String,
        val installNotStarted: String,
        val cancelled: String,
        val installFailed: String,
        val installFailedWhy: String,
    )

    /** Holt Drop, the companion app: what it does and installing it (Settings and the intro). */
    @Serializable
    data class HoltDrop(
        val subtitle: String,
        val quickShare: String,
        val quickShareNote: String,
        val localSend: String,
        val localSendNote: String,
        val withWeb: String,
        val install: String,
        val update: String,
        val open: String,
        val checking: String,
        val downloading: String,
        val installing: String,
        val confirm: String,
        val done: String,
        val noRelease: String,
        val github: String,
    )

    /** Remotes and phone apps that move the cursor. */
    @Serializable
    data class Controllers(
        val remote: String,
        val remoteNote: String,
        val phone: String,
        val phoneNote: String,
        val newTitle: String,
        val newText: String,
        val looksLike: String,
        val newHint: String,
        val listTitle: String,
        val listSubtitle: String,
        val none: String,
        val forget: String,
    )

    /** Names of the remote's buttons. */
    @Serializable
    data class Keys(
        val hold: String,
        val back: String,
        val menu: String,
        val info: String,
        val guide: String,
        val playPause: String,
        val play: String,
        val pause: String,
        val fastForward: String,
        val rewind: String,
        val next: String,
        val previous: String,
        val stop: String,
        val channelUp: String,
        val channelDown: String,
        val pageUp: String,
        val pageDown: String,
        val red: String,
        val green: String,
        val yellow: String,
        val blue: String,
        val settings: String,
        val input: String,
        val search: String,
        val bookmark: String,
        val subtitles: String,
        val audio: String,
    )

    /** Toasts about assigning buttons. */
    @Serializable
    data class Remote(val reserved: String, val resetDone: String)

    /** What a remote button can do: a name and, for some, a short note. */
    @Serializable
    data class RemoteActions(
        val menu: Action,
        val topBar: Action,
        val address: Action,
        val reload: Action,
        val like: Action,
        val quickHistory: Action,
        val history: Action,
        val tabs: Action,
        val newTab: Action,
        val home: Action,
        val back: Action,
        val forward: Action,
        val scrollMode: Action,
        val videoControls: Action,
        val pageDown: Action,
        val pageUp: Action,
    ) {
        @Serializable
        data class Action(val label: String, val note: String = "")

        fun of(a: RemoteAction): Action = when (a) {
            RemoteAction.MENU -> menu
            RemoteAction.TOP_BAR -> topBar
            RemoteAction.ADDRESS -> address
            RemoteAction.RELOAD -> reload
            RemoteAction.LIKE -> like
            RemoteAction.QUICK_HISTORY -> quickHistory
            RemoteAction.HISTORY -> history
            RemoteAction.TABS -> tabs
            RemoteAction.NEW_TAB -> newTab
            RemoteAction.HOME -> home
            RemoteAction.BACK -> back
            RemoteAction.FORWARD -> forward
            RemoteAction.SCROLL_MODE -> scrollMode
            RemoteAction.VIDEO_CONTROLS -> videoControls
            RemoteAction.PAGE_DOWN -> pageDown
            RemoteAction.PAGE_UP -> pageUp
        }

        fun label(a: RemoteAction): String = of(a).label
    }

    @Serializable
    data class Settings(
        val title: String,
        val sections: Sections,
        val language: Language,
        val search: SearchEngine,
        val appearance: Appearance,
        val cursor: Cursor,
        val slider: Slider,
        val remote: Remote,
        val addons: Addons,
        val sites: Sites,
        val watching: Watching,
        val about: About,
    ) {
        @Serializable
        data class Sections(
            val search: String,
            val appearance: String,
            val language: String,
            val cursor: String,
            val remote: String,
            val addons: String,
            val sites: String,
            val holtDrop: String,
            val about: String,
        )

        @Serializable
        data class Language(val title: String, val subtitle: String, val system: String)

        @Serializable
        data class SearchEngine(
            val title: String,
            val subtitle: String,
            val custom: String,
            val customNote: String,
            val inUse: String,
            val use: String,
        )

        @Serializable
        data class Appearance(
            val title: String,
            val subtitle: String,
            val theme: String,
            val light: String,
            val dark: String,
            val font: String,
            val fontSystem: String,
            val background: String,
            val wallpaper: Wallpaper,
            val christmas: String,
            val christmasNote: String,
            val accent: String,
            val backgroundSet: String,
            val backgroundUpdated: String,
            val pictureFailed: String,
            val pictureUnreadable: String,
        ) {
            @Serializable
            data class Wallpaper(
                val none: String,
                val aurora: String,
                val sunset: String,
                val ocean: String,
                val bing: String,
                val url: String,
                val gallery: String,
            )
        }

        @Serializable
        data class Cursor(
            val title: String,
            val subtitle: String,
            val speed: String,
            val slow: String,
            val fast: String,
            val size: String,
            val small: String,
            val large: String,
            val keysTitle: String,
            val keys1: String,
            val keys2: String,
            val keys3: String,
            val nothing: String,
            val edges: String,
        )

        @Serializable
        data class Slider(val focused: String, val idle: String)

        @Serializable
        data class Remote(
            val title: String,
            val subtitle: String,
            val note: String,
            val notAssigned: String,
            val assign: String,
            val reset: String,
            val edgesTitle: String,
            val edgesSubtitle: String,
            val leftEdge: String,
            val rightEdge: String,
            val nothing: String,
            val pressFor: String,
            val pressNote: String,
        )

        @Serializable
        data class Addons(
            val title: String,
            val subtitle: String,
            val openStore: String,
            val openStoreNote: String,
            val refresh: String,
            val byName: String,
            val byNameHint: String,
            val byNameNote: String,
            val install: String,
            val installed: String,
            val none: String,
            val inBar: String,
            val showInBar: String,
            val settings: String,
            val turnOn: String,
            val turnOff: String,
            val update: String,
            val remove: String,
            val confirmRemove: String,
        )

        @Serializable
        data class Sites(
            val title: String,
            val subtitle: String,
            val desktop: String,
            val recommended: String,
            val mobile: String,
            val onStart: String,
            val startHome: String,
            val startLast: String,
            val startLastNote: String,
            val outsideLinks: String,
            val linkNormal: String,
            val linkIncognito: String,
            val linkAsk: String,
            val history: String,
            val saveHistory: String,
            val saveHistoryNote: String,
            val noHistory: String,
            val deletesSaved: String,
            val historyOffToast: String,
        )

        @Serializable
        data class Watching(
            val title: String,
            val on: String,
            val onNote: String,
            val off: String,
            val offNote: String,
            val offToast: String,
            val forget: String,
            val forgot: Plural,
            val nothing: String,
        )

        @Serializable
        data class About(
            val source: String,
            val intro: String,
            val engine: String,
            val local: String,
            val licenses: String,
            val licensesNote: String,
            val sourceCode: String,
            val engineComponents: String,
            val licenseHint: String,
        )
    }

    /** The intro cards. */
    @Serializable
    data class Intro(
        val skip: String,
        val next: String,
        val start: String,
        val language: Language,
        val engine: Engine,
        val addons: Addons,
        val drop: Drop,
        val history: History,
        val controls: Controls,
        val buttons: Buttons,
    ) {
        @Serializable
        data class Language(val title: String, val body: String, val note: String)

        @Serializable
        data class Engine(val title: String, val body1: String, val body2: String, val note: String, val again: String)

        @Serializable
        data class Addons(
            val title: String,
            val body: String,
            val note: String,
            val ublock: String,
            val passwords: String,
            val install: String,
            val installing: String,
            val installed: String,
            val installedOff: String,
        )

        @Serializable
        data class Drop(val title: String, val body: String, val note1: String, val note2: String)

        @Serializable
        data class History(val title: String, val body: String, val note1: String, val note2: String)

        @Serializable
        data class Controls(
            val title: String,
            val arrows: String,
            val arrowsNote: String,
            val ok: String,
            val okNote: String,
            val channel: String,
            val channelNote: String,
            val top: String,
            val topNote: String,
            val left: String,
            val leftNote: String,
            val right: String,
            val rightNote: String,
            val menu: String,
            val menuNote: String,
            val back: String,
            val backNote: String,
        )

        @Serializable
        data class Buttons(val title: String, val body: String, val note1: String, val note2: String)
    }
}

/**
 * The texts on screen, provided at the root of the UI (HoltUi) from [Languages.texts]. Static: a
 * new language redraws the whole UI, which is what switching it should do.
 */
val LocalTexts = staticCompositionLocalOf<Texts> { error("No texts: HoltUi provides them") }

/** The texts in the current language, for a composable. */
@Composable
fun texts(): Texts = LocalTexts.current
