/*
 * Copyright (c) 2026 Auxio Project
 * M3UAlbumMarkerTest.kt is part of Auxio.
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

import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.oxycblt.musikr.Album
import org.oxycblt.musikr.Music
import org.oxycblt.musikr.Playlist
import org.oxycblt.musikr.PlaylistEntry
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.fs.Components
import org.oxycblt.musikr.fs.Path
import org.oxycblt.musikr.fs.Volume
import org.oxycblt.musikr.fs.path.VolumeManager
import org.oxycblt.musikr.playlist.ExportConfig
import org.oxycblt.musikr.tag.Name

class M3UAlbumMarkerTest {
    private val volume = mockk<Volume.Internal>(relaxed = true)
    private val volumeManager = mockk<VolumeManager> { every { getVolumes() } returns emptyList() }
    private val m3u = M3UImpl(volumeManager)
    private val playlistDir = Path(volume, Components.parseUnix("Music/Playlists/auxio"))

    private fun read(text: String) = m3u.read(text.byteInputStream(), playlistDir)

    @Test
    fun read_markerAppliesToNextPathOnly() {
        val mbid = UUID.fromString("0f8c6bd0-6d2e-4b4c-9c8e-2d5b1c3f4a11")
        val imported =
            read(
                """
                #EXTM3U
                #PLAYLIST:New
                #EXT-X-AUXIO-ALBUM:org.musicbrainz:a-$mbid
                ../../MP3/A/01.mp3
                ../../MP3/A/02.mp3
                #EXT-X-AUXIO-ALBUM
                ../../MP3/B/05.mp3
                """
                    .trimIndent(),
            )!!

        assertEquals("New", imported.name)
        assertEquals(3, imported.paths.size)
        assertEquals(
            mapOf(0 to Music.UID.musicBrainz(Music.UID.Item.ALBUM, mbid), 2 to null),
            imported.albumMarkers,
        )
        assertEquals(
            Path(volume, Components.parseUnix("Music/MP3/A/01.mp3")),
            imported.paths[0].first(),
        )
    }

    @Test
    fun read_plainFileHasNoMarkers() {
        val imported = read("#EXTM3U\n../../MP3/A/01.mp3\n../../MP3/A/02.mp3\n")!!
        assertEquals(2, imported.paths.size)
        assertTrue(imported.albumMarkers.isEmpty())
    }

    @Test
    fun parse_acceptsUidForms() {
        val mbid = UUID.fromString("0f8c6bd0-6d2e-4b4c-9c8e-2d5b1c3f4a11")
        val expected = Music.UID.musicBrainz(Music.UID.Item.ALBUM, mbid)
        assertEquals(expected, AlbumMarker.parse(expected.toString()).uid)
        assertEquals(expected, AlbumMarker.parse("org.musicbrainz:a10a-$mbid").uid)
        assertEquals(expected, AlbumMarker.parse("org.musicbrainz:a-$mbid").uid)
        assertEquals(expected, AlbumMarker.parse(" $mbid ").uid)
        assertNull(AlbumMarker.parse(null).uid)
        assertNull(AlbumMarker.parse("").uid)
        assertNull(AlbumMarker.parse("not a uid").uid)
    }

    @Test
    fun write_markerPrecedesEachAlbumsFirstTrack() {
        val albumA = album("A", 2)
        val albumB = album("B", 1)
        val solo = song("solo", "A/solo")
        val entries =
            listOf(
                PlaylistEntry.Album(albumA),
                PlaylistEntry.Song(solo),
                PlaylistEntry.Album(albumB),
            )
        val playlist =
            mockk<Playlist> {
                every { name } returns known("Mix")
                every { this@mockk.entries } returns entries
                every { songs } returns albumA.songs.toList() + solo + albumB.songs.toList()
            }

        val out = ByteArrayOutputStream()
        m3u.write(playlist, out, playlistDir, ExportConfig(absolute = false, windowsPaths = false))
        val lines = out.toString().lines()

        val markers = lines.withIndex().filter { it.value.startsWith(AlbumMarker.TAG) }
        assertEquals(
            listOf(AlbumMarker.format(albumA.uid), AlbumMarker.format(albumB.uid)),
            markers.map { it.value },
        )
        // Each marker is followed by its album's first track (after the EXTINF/EXTALB lines).
        val pathLines = lines.filter { it.isNotEmpty() && !it.startsWith("#") }
        assertEquals(4, pathLines.size)

        // Read it back: markers land on the first track of each album.
        val imported = read(out.toString())!!
        assertEquals(setOf(0, 3), imported.albumMarkers.keys)
        assertEquals(albumA.uid, imported.albumMarkers[0])
        assertEquals(albumB.uid, imported.albumMarkers[3])
    }

    private fun known(text: String) = mockk<Name.Known> { every { raw } returns text }

    private fun song(title: String, path: String) =
        mockk<Song>(relaxed = true) {
            every { name } returns known(title)
            every { this@mockk.path } returns
                Path(volume, Components.parseUnix("Music/MP3/$path.mp3"))
            every { artists } returns emptyList()
            every { genres } returns emptyList()
        }

    private fun album(title: String, trackCount: Int): Album {
        val uid = Music.UID.musicBrainz(Music.UID.Item.ALBUM, UUID.randomUUID())
        val tracks = List(trackCount) { song("$title$it", "$title/$it") }
        return mockk<Album>(relaxed = true) {
            every { this@mockk.uid } returns uid
            every { songs } returns tracks
        }
    }
}
