package dev.vimivo.platform.android.library

import dev.vimivo.core.model.LibraryQuery
import dev.vimivo.core.model.LibrarySort
import dev.vimivo.core.model.MediaKind

/** The system media browser has no vault session, so private folders always stay excluded. */
internal fun externalAudioQuery(text: String, hiddenFolders: Set<String>): LibraryQuery = LibraryQuery(
    text = text.trim(),
    kind = MediaKind.AUDIO,
    excludedFolderPaths = hiddenFolders,
    sort = if (text.isBlank()) LibrarySort.LAST_PLAYED else LibrarySort.TITLE,
    descending = text.isBlank(),
)
