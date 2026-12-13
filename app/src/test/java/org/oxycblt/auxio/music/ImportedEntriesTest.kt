/*
 * Copyright (c) 2026 Auxio Project
 * ImportedEntriesTest.kt is part of Auxio.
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

import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.oxycblt.musikr.Album
import org.oxycblt.musikr.Library
import org.oxycblt.musikr.Music
import org.oxycblt.musikr.PlaylistEntry
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.fs.Components
import org.oxycblt.musikr.fs.Path
import org.oxycblt.musikr.fs.Volume
import org.oxycblt.musikr.playlist.ImportedPlaylist

class ImportedEntriesTest {
    private val volume = mockk<Volume.Internal>(relaxed = true)

    private fun path(name: String) = Path(volume, Components.parseUnix("Music/MP3/$name"))

    private val albumA = mockk<Album>(relaxed = true)
    private val albumB = mockk<Album>(relaxed = true)
    private val hintedAlbum = mockk<Album>(relaxed = true)
    private val hint = mockk<Music.UID>()
    private val a1 = song(albumA)
    private val a2 = song(albumA)
    private val b1 = song(albumB)

    private val library =
        mockk<Library> {
            every { findSongByPath(any()) } returns null
            every { findSongByPath(path("a1")) } returns a1
            every { findSongByPath(path("a2")) } returns a2
            every { findSongByPath(path("b1")) } returns b1
            every { findAlbum(any()) } returns null
            every { findAlbum(hint) } returns hintedAlbum
        }

    private fun song(album: Album) = mockk<Song> { every { this@mockk.album } returns album }

    private fun imported(names: List<String>, markers: Map<Int, Music.UID?> = emptyMap()) =
        ImportedPlaylist("p", names.map { listOf(path("missing/$it"), path(it)) }, markers)

    @Test
    fun noMarkers_givesSongEntriesForMatchedPaths() {
        val entries = library.resolveImported(imported(listOf("a1", "nope", "b1")))
        assertEquals(listOf(PlaylistEntry.Song(a1), PlaylistEntry.Song(b1)), entries)
    }

    @Test
    fun markers_giveAlbumEntriesAndSkipUnmarkedPaths() {
        val entries =
            library.resolveImported(
                imported(listOf("a1", "a2", "b1"), mapOf(0 to null, 2 to null)),
            )
        assertEquals(listOf(PlaylistEntry.Album(albumA), PlaylistEntry.Album(albumB)), entries)
    }

    @Test
    fun markers_preferHintAndFallBackToPath() {
        val unknownHint = mockk<Music.UID>()
        val entries =
            library.resolveImported(
                imported(listOf("a1", "b1", "nope"), mapOf(0 to hint, 1 to unknownHint, 2 to null)),
            )
        assertEquals(
            listOf(PlaylistEntry.Album(hintedAlbum), PlaylistEntry.Album(albumB)),
            entries,
        )
    }

    @Test
    fun markers_nothingMatches_isEmpty() {
        assertTrue(library.resolveImported(imported(listOf("nope"), mapOf(0 to null))).isEmpty())
    }
}
