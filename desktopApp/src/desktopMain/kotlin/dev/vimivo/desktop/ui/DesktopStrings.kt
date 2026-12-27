package dev.vimivo.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

/**
 * Live EN / বাংলা localization strings for the Desktop shell so changing Language in Settings
 * updates navigation, player controls, queue, and settings immediately without restarting.
 */
internal data class DesktopStrings(
    val navGroupLibrary: String,
    val navGroupCollections: String,
    val navGroupTools: String,
    val navGroupSystem: String,
    val destHome: String,
    val destMusic: String,
    val destAlbums: String,
    val destArtists: String,
    val destVideos: String,
    val destPlaylists: String,
    val destSmartPlaylists: String,
    val destFavorites: String,
    val destHistory: String,
    val destDuplicates: String,
    val destMetadata: String,
    val destBatchRename: String,
    val destMissingMedia: String,
    val destAutomation: String,
    val destInsights: String,
    val destNetwork: String,
    val destSettings: String,
    val queueTitle: String,
    val cinemaPosterWall: String,
    val saveSnapshot: String,
    val languageSubtitle: String,
) {
    @Suppress("CyclomaticComplexMethod")
    fun destinationTitle(destination: DesktopDestination): String = when (destination) {
        DesktopDestination.Home -> destHome
        DesktopDestination.Music -> destMusic
        DesktopDestination.Albums -> destAlbums
        DesktopDestination.Artists -> destArtists
        DesktopDestination.Videos -> destVideos
        DesktopDestination.Playlists -> destPlaylists
        DesktopDestination.SmartPlaylists -> destSmartPlaylists
        DesktopDestination.Favorites -> destFavorites
        DesktopDestination.History -> destHistory
        DesktopDestination.Duplicates -> destDuplicates
        DesktopDestination.MetadataEditor -> destMetadata
        DesktopDestination.BatchRename -> destBatchRename
        DesktopDestination.MissingMedia -> destMissingMedia
        DesktopDestination.Automation -> destAutomation
        DesktopDestination.Insights -> destInsights
        DesktopDestination.Network -> destNetwork
        DesktopDestination.Settings -> destSettings
    }

    fun groupTitle(raw: String): String = when (raw) {
        "LIBRARY" -> navGroupLibrary
        "COLLECTIONS" -> navGroupCollections
        "TOOLS" -> navGroupTools
        "SYSTEM" -> navGroupSystem
        else -> raw
    }

    companion object {
        val English = DesktopStrings(
            navGroupLibrary = "LIBRARY",
            navGroupCollections = "COLLECTIONS",
            navGroupTools = "TOOLS",
            navGroupSystem = "SYSTEM",
            destHome = "Home",
            destMusic = "Music",
            destAlbums = "Albums",
            destArtists = "Artists",
            destVideos = "Videos",
            destPlaylists = "Playlists",
            destSmartPlaylists = "Smart Playlists",
            destFavorites = "Favorites",
            destHistory = "History",
            destDuplicates = "Duplicates",
            destMetadata = "Metadata",
            destBatchRename = "Rename",
            destMissingMedia = "Relink",
            destAutomation = "Automation",
            destInsights = "Insights",
            destNetwork = "Network",
            destSettings = "Settings",
            queueTitle = "Playback Queue",
            cinemaPosterWall = "Cinema Poster Wall",
            saveSnapshot = "Save",
            languageSubtitle = "Switch instantly between System, English, and বাংলা.",
        )

        val Bengali = DesktopStrings(
            navGroupLibrary = "লাইব্রেরি",
            navGroupCollections = "কালেকশন",
            navGroupTools = "টুলস",
            navGroupSystem = "সিস্টেম",
            destHome = "হোম",
            destMusic = "মিউজিক",
            destAlbums = "অ্যালবাম",
            destArtists = "শিল্পী",
            destVideos = "ভিডিও",
            destPlaylists = "প্লেলিস্ট",
            destSmartPlaylists = "স্মার্ট প্লেলিস্ট",
            destFavorites = "পছন্দ",
            destHistory = "ইতিহাস",
            destDuplicates = "ডুপ্লিকেট",
            destMetadata = "মেটাডেটা",
            destBatchRename = "রিনেম",
            destMissingMedia = "রিলিংক",
            destAutomation = "অটোমেশন",
            destInsights = "পরিসংখ্যান",
            destNetwork = "নেটওয়ার্ক",
            destSettings = "সেটিংস",
            queueTitle = "প্লেব্যাক কিউ",
            cinemaPosterWall = "সিনেমা পোস্টার ওয়াল",
            saveSnapshot = "সংরক্ষণ",
            languageSubtitle = "সিস্টেম, English এবং বাংলা ভাষার মধ্যে তাৎক্ষণিকভাবে পরিবর্তন করুন।",
        )

        fun forLanguage(code: String): DesktopStrings {
            val resolved = if (code == "system") Locale.getDefault().language else code
            return if (resolved.startsWith("bn", ignoreCase = true)) Bengali else English
        }
    }
}

internal val LocalDesktopStrings = compositionLocalOf { DesktopStrings.English }

@Composable
internal fun desktopStrings(): DesktopStrings = LocalDesktopStrings.current
