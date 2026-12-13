/*
 * Copyright (c) 2026 Auxio Project
 * ImportedEntries.kt is part of Auxio.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package org.oxycblt.auxio.music

import org.oxycblt.musikr.Library
import org.oxycblt.musikr.PlaylistEntry
import org.oxycblt.musikr.playlist.ImportedPlaylist
import timber.log.Timber as L

/**
 * Resolve an [ImportedPlaylist] against this library into playlist entries.
 *
 * A file without album markers becomes song entries, one per path that matches a song. A file with
 * album markers becomes album entries only, since a playlist holds only songs or only albums: each
 * marker becomes the album named by its UID hint, or else the album of the song at the marked path.
 * Unmarked paths in such a file are skipped; they are the remaining tracks of an exported album or
 * stray tracks that cannot be mixed in.
 *
 * @return The entries, all songs or all albums. Empty if nothing matched.
 */
fun Library.resolveImported(imported: ImportedPlaylist): List<PlaylistEntry> {
    if (imported.albumMarkers.isEmpty()) {
        return imported.paths.mapNotNull { possible ->
            possible.firstNotNullOfOrNull(::findSongByPath)?.let { PlaylistEntry.Song(it) }
        }
    }

    val entries = mutableListOf<PlaylistEntry>()
    for ((index, possible) in imported.paths.withIndex()) {
        if (index !in imported.albumMarkers) {
            continue
        }
        val album =
            imported.albumMarkers[index]?.let(::findAlbum)
                ?: possible.firstNotNullOfOrNull(::findSongByPath)?.album
        if (album == null) {
            L.w("Could not resolve album marker at path index $index")
            continue
        }
        entries.add(PlaylistEntry.Album(album))
    }
    return entries
}
