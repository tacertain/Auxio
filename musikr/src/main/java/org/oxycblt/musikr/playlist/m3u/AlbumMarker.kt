/*
 * Copyright (c) 2026 Auxio Project
 * AlbumMarker.kt is part of Auxio.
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
 
package org.oxycblt.musikr.playlist.m3u

import java.util.UUID
import org.oxycblt.musikr.Music
import org.oxycblt.musikr.Playlist
import org.oxycblt.musikr.PlaylistEntry

/**
 * The album marker, a fork extension to M3U. A marker line makes the path that follows it stand for
 * that path's whole album:
 * ```
 * #EXT-X-AUXIO-ALBUM:<optional album uid>
 * ../../MP3/Artist/Album/01 Track.mp3
 * ```
 *
 * The path is what import relies on; the UID is only a hint, tried first when present. Other
 * players ignore the marker and see a plain track list.
 *
 * @property uid The album UID given after the marker, or null if none was given or it was invalid.
 */
internal data class AlbumMarker(val uid: Music.UID?) {
    companion object {
        /** The tag that starts a marker line. */
        const val TAG = "#EXT-X-AUXIO-ALBUM"

        private val LOOSE_MUSICBRAINZ_RE =
            Regex(
                "^(?:org\\.musicbrainz:)?(?:a-)?([0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12})$",
            )

        /**
         * Parse the text after [TAG]. Accepts anything [Music.UID.fromString] understands, plus the
         * looser forms `org.musicbrainz:a-<release id>` and a bare MusicBrainz release ID.
         */
        fun parse(value: String?): AlbumMarker {
            val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return AlbumMarker(null)
            Music.UID.fromString(text)?.let {
                return AlbumMarker(it)
            }
            val mbid =
                LOOSE_MUSICBRAINZ_RE.matchEntire(text)?.groupValues?.get(1)?.let {
                    try {
                        UUID.fromString(it)
                    } catch (e: IllegalArgumentException) {
                        null
                    }
                }
            return AlbumMarker(mbid?.let { Music.UID.musicBrainz(Music.UID.Item.ALBUM, it) })
        }

        /** The marker line written before the first track of [uid]'s album. */
        fun format(uid: Music.UID) = "$TAG:$uid"

        /** Maps the index in [Playlist.songs] where each album entry begins to that album's UID. */
        fun albumStarts(playlist: Playlist): Map<Int, Music.UID> {
            val starts = mutableMapOf<Int, Music.UID>()
            var index = 0
            for (entry in playlist.entries) {
                when (entry) {
                    is PlaylistEntry.Song -> index++
                    is PlaylistEntry.Album -> {
                        if (entry.album.songs.isNotEmpty()) {
                            starts[index] = entry.album.uid
                        }
                        index += entry.album.songs.size
                    }
                }
            }
            return starts
        }
    }
}
