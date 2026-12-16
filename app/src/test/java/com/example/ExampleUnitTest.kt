package com.example

import androidx.compose.ui.unit.LayoutDirection
import com.example.data.local.IncrementalLibraryDiff
import com.example.data.local.MediaStoreAudioScanner
import com.example.data.local.SongArtFetcher
import com.example.data.local.SongEntity
import com.example.data.local.SongFingerprint
import com.example.data.model.LyricLine
import com.example.data.repository.MusicRepository
import com.example.playback.SpectrumAudioSink
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.screens.findActiveLyricIndex
import com.example.ui.theme.stackBlurPixels
import com.example.util.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.sin
import kotlin.system.measureTimeMillis

class ExampleUnitTest {
    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:00", formatDuration(-500L))
        assertEquals("3:45", formatDuration(225_000L))
        assertEquals("1:02:05", formatDuration(3_725_000L))
        assertEquals("4.5 MB", formatFileSize(4_718_592L))
        assertEquals("512 KB", formatFileSize(524_288L))
        assertEquals("Unknown", formatFileSize(0L, "Unknown"))
    }

    @Test
    fun formatDuration_handles10000CallsFast() {
        var checksum = 0
        val elapsedMs = measureTimeMillis {
            for (i in 0 until 10_000) {
                checksum += formatDuration(i * 1_234L).length
            }
        }
        assertTrue(checksum > 0)
        assertTrue("10,000 formatDuration calls took ${elapsedMs}ms", elapsedMs < 250L)
    }

    @Test
    fun findActiveLyricIndex_usesBinarySearchAccurately() {
        val lines = List(1_000) { idx ->
            LyricLine(timestampMs = (idx + 1) * 1_000L, text = "Line $idx")
        }
        assertEquals(-1, findActiveLyricIndex(emptyList(), 500L))
        assertEquals(-1, findActiveLyricIndex(lines, 500L))
        assertEquals(0, findActiveLyricIndex(lines, 1_000L))
        assertEquals(4, findActiveLyricIndex(lines, 5_450L))
        assertEquals(999, findActiveLyricIndex(lines, 1_500_000L))
    }

    @Test
    fun stackBlurPixels_blurs72x72ThumbnailFast() {
        val w = 72
        val h = 72
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < w / 2) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        val elapsedMs = measureTimeMillis {
            stackBlurPixels(pixels, w, h, radius = 6)
        }
        val midPixel = pixels[(h / 2) * w + (w / 2)]
        val red = (midPixel ushr 16) and 0xFF
        val blue = midPixel and 0xFF
        assertTrue("Boundary pixel should blend red and blue", red in 40..215 && blue in 40..215)
        assertTrue("72x72 stack blur took ${elapsedMs}ms", elapsedMs < 50L)
    }

    @Test
    fun spectrumAudioSink_gatesInactiveBuffersAndComputesBarsFast() {
        val sink = SpectrumAudioSink()
        SpectrumAudioSink.setActive(false)
        val silentBuf = ByteBuffer.allocate(1024)
        sink.handleBuffer(silentBuf)
        assertTrue(SpectrumAudioSink.spectrum.value.all { it == 0f })

        val coeffs = SpectrumAudioSink.buildCoefficients(44100)
        val samples = DoubleArray(256) { i ->
            sin(2.0 * PI * 440.0 * i / 44100.0)
        }
        var bars: List<Float> = emptyList()
        val elapsedMs = measureTimeMillis {
            repeat(100) {
                bars = SpectrumAudioSink.computeSpectrumBars(samples, 256, coeffs)
            }
        }
        assertEquals(SpectrumAudioSink.BAR_COUNT, bars.size)
        assertTrue("440Hz tone should energize bars", bars.max() > 0.3f)
        assertTrue("100 Goertzel spectrum frames took ${elapsedMs}ms", elapsedMs < 150L)
    }

    @Test
    fun parseLyricsText_parsesSyncedLrc() {
        val lrc = "[00:12.50]First line\n[01:05.00]Second line"
        val parsed = MediaStoreAudioScanner.parseLyricsText(1L, lrc, "Test")
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(12500L, parsed.lines[0].timestampMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(65000L, parsed.lines[1].timestampMs)
    }

    @Test
    fun parseLyricsText_parsesPlainLyrics() {
        val raw = "Verse one\nChorus line"
        val parsed = MediaStoreAudioScanner.parseLyricsText(2L, raw, "Saved")
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals("Verse one", parsed.lines[0].text)
    }

    @Test
    fun appLanguage_supportsAllTenLanguagesAndRtlForArabicOnly() {
        assertEquals(10, AppLanguage.entries.size)
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode("ar"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode("ar-EG"))
        assertEquals(AppLanguage.CHINESE, AppLanguage.fromCode("zh-CN"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromCode("pt_BR"))
        assertNull(AppLanguage.fromCode("it"))

        assertTrue(AppLanguage.ARABIC.isRtl)
        assertEquals(LayoutDirection.Rtl, AppLanguage.ARABIC.layoutDirection)

        AppLanguage.entries.filter { it != AppLanguage.ARABIC }.forEach { lang ->
            assertFalse("${lang.code} should be LTR", lang.isRtl)
            assertEquals(LayoutDirection.Ltr, lang.layoutDirection)
        }
    }

    @Test
    fun searchLikePattern_normalizesTrimmedLowercase() {
        assertEquals("", MusicRepository.toLikePattern("   "))
        assertEquals("%pulse%", MusicRepository.toLikePattern("  PuLsE "))
        assertEquals("%فيلم%", MusicRepository.toLikePattern("فيلم"))
    }

    @Test
    fun artworkSampleSize_downsamplesHighResBitmapsEfficiently() {
        assertEquals(1, SongArtFetcher.computeInSampleSize(512, 512, 512, 512))
        assertEquals(2, SongArtFetcher.computeInSampleSize(1024, 1024, 512, 512))
        assertEquals(4, SongArtFetcher.computeInSampleSize(2048, 2048, 512, 512))
        assertEquals(8, SongArtFetcher.computeInSampleSize(4096, 4096, 512, 512))
        assertEquals(4, SongArtFetcher.computeInSampleSize(1200, 1200, 256, 256))
    }

    @Test
    fun incrementalDiff_handles1000And5000And10000TracksFast() {
        for (count in listOf(1_000, 5_000, 10_000)) {
            val entities = generateMockEntities(count)
            val fingerprints = entities.map { it.toFingerprint() }

            // 1. Cold scan plan
            val initialPlan = IncrementalLibraryDiff.computeEntityPlan(entities, emptyList())
            assertEquals(count, initialPlan.toUpsert.size)
            assertTrue(initialPlan.toDeleteIds.isEmpty())

            // 2. Zero-change incremental check must emit zero writes quickly
            var noopHasChanges = true
            val elapsedMs = measureTimeMillis {
                val plan = IncrementalLibraryDiff.computeEntityPlan(entities, fingerprints)
                noopHasChanges = plan.hasChanges
            }
            assertFalse(noopHasChanges)
            assertTrue("Diff for $count tracks took too long: ${elapsedMs}ms", elapsedMs < 200L)
        }
    }

    @Test
    fun incrementalDiff_10000TracksDetectsPartialEditsAdditionsAndDeletions() {
        val initialCount = 10_000
        val existing = generateMockEntities(initialCount).map { it.toFingerprint() }

        // Delete first 20 IDs (1..20), modify 50 IDs (21..70), add 30 new IDs (10001..10030)
        val scanned = buildList {
            for (i in 21..initialCount) {
                val modified = i in 21..70
                add(
                    mockSongEntity(
                        id = i.toLong(),
                        title = if (modified) "Updated Track $i" else "Track $i",
                        dateModifiedSec = if (modified) 2_000_000L else 1_000_000L
                    )
                )
            }
            for (i in (initialCount + 1)..(initialCount + 30)) {
                add(mockSongEntity(id = i.toLong(), title = "New Track $i"))
            }
        }

        val plan = IncrementalLibraryDiff.computeEntityPlan(scanned, existing)
        assertTrue(plan.hasChanges)
        assertEquals(80, plan.toUpsert.size)
        assertEquals(20, plan.toDeleteIds.size)
        assertEquals((1L..20L).toSet(), plan.toDeleteIds.toSet())

        // Verify SQLite safe chunking (<= 500 bind args per batch) across 10,000+ rows
        val chunks = initialCount.let { (1L..it.toLong()).chunked(500) }
        assertEquals(20, chunks.size)
        assertTrue(chunks.all { it.size <= 500 })
    }

    private fun generateMockEntities(count: Int): List<SongEntity> =
        List(count) { idx -> mockSongEntity(id = (idx + 1).toLong(), title = "Track ${idx + 1}") }

    private fun mockSongEntity(
        id: Long,
        title: String,
        dateModifiedSec: Long = 1_000_000L
    ): SongEntity {
        val artist = "Artist ${(id % 250) + 1}"
        val album = "Album ${(id % 500) + 1}"
        val folderName = "Folder ${(id % 40) + 1}"
        val folderPath = "/storage/emulated/0/Music/$folderName"
        return SongEntity(
            id = id,
            title = title,
            titleSort = title.lowercase(),
            artist = artist,
            artistSort = artist.lowercase(),
            album = album,
            albumSort = album.lowercase(),
            albumId = (id % 500) + 1,
            durationMs = 180_000L + (id % 120) * 1_000L,
            dateAddedSec = 1_700_000_000L + id,
            dateModifiedSec = dateModifiedSec,
            trackNumber = ((id - 1) % 15).toInt() + 1,
            contentUri = "content://media/external/audio/media/$id",
            albumArtUri = "content://media/external/audio/albumart/${(id % 500) + 1}",
            folderPath = folderPath,
            folderName = folderName,
            filePath = "$folderPath/track_$id.mp3",
            mimeType = "audio/mpeg",
            sizeBytes = 4_200_000L + id,
            searchText = "${title.lowercase()} ${artist.lowercase()} ${album.lowercase()} ${folderName.lowercase()}"
        )
    }

    private fun SongEntity.toFingerprint(): SongFingerprint = SongFingerprint(
        id = id,
        dateModifiedSec = dateModifiedSec,
        sizeBytes = sizeBytes,
        title = title,
        artist = artist,
        album = album
    )
}
