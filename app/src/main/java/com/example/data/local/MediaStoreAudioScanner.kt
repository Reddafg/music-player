package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.MediaStore
import com.example.R
import com.example.data.model.LyricLine
import com.example.data.model.LyricsData
import com.example.data.model.Song
import com.example.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

class MediaStoreAudioScanner(private val context: Context) {

    fun observeAudioChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        try {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        } catch (_: SecurityException) {
            // Permission may not be granted yet
        }
        awaitClose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }

    suspend fun scanSongs(): List<Song> = withContext(Dispatchers.IO) {
        val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrNull()
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
        try {
            val songs = ArrayList<Song>(256)
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.DATE_MODIFIED)
                add(MediaStore.Audio.Media.TRACK)
                add(MediaStore.Audio.Media.DATA)
                add(MediaStore.Audio.Media.SIZE)
                add(MediaStore.Audio.Media.MIME_TYPE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

                val localized = LocaleHelper.applyLocaleToContext(
                    context,
                    LocaleHelper.getSavedLanguageSync(context)
                )
                val unknownTitle = localized.getString(R.string.unknown_title)
                val unknownArtist = localized.getString(R.string.unknown_artist)
                val unknownAlbum = localized.getString(R.string.unknown_album)
                val internalStorage = localized.getString(R.string.internal_storage)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: unknownTitle
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") unknownArtist else rawArtist
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") unknownAlbum else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol)
                    val dateAddedSec = cursor.getLong(dateAddedCol)
                    val dateModifiedSec = if (dateModifiedCol >= 0) cursor.getLong(dateModifiedCol) else dateAddedSec
                    val trackNum = cursor.getInt(trackCol) % 1000
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val sizeBytes = cursor.getLong(sizeCol)
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "audio/*" else "audio/*"
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) else null

                    val folderPath = when {
                        !relPath.isNullOrBlank() -> relPath.trimEnd('/')
                        filePath.isNotBlank() -> File(filePath).parent ?: "Music"
                        else -> "Music"
                    }
                    val folderName = folderPath.substringAfterLast('/').ifBlank { internalStorage }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                    songs.add(
                        Song(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = durationMs,
                            dateAddedSec = dateAddedSec,
                            trackNumber = trackNum,
                            contentUri = contentUri,
                            albumArtUri = albumArtUri,
                            folderPath = folderPath,
                            folderName = folderName,
                            filePath = filePath,
                            mimeType = mimeType,
                            sizeBytes = sizeBytes,
                            dateModifiedSec = dateModifiedSec
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        songs
        } finally {
            if (prevPriority != null) {
                runCatching { Process.setThreadPriority(prevPriority) }
            }
        }
    }

    suspend fun loadLyricsFromFile(song: Song): LyricsData? = withContext(Dispatchers.IO) {
        val localized = LocaleHelper.applyLocaleToContext(
            context,
            LocaleHelper.getSavedLanguageSync(context)
        )
        // 1. Check sidecar .lrc file
        if (song.filePath.isNotBlank()) {
            val audioFile = File(song.filePath)
            val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (lrcFile.exists() && lrcFile.canRead()) {
                val raw = runCatching { lrcFile.readText() }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    return@withContext parseLyricsText(
                        song.id,
                        raw,
                        localized.getString(R.string.lyrics_source_lrc)
                    )
                }
            }
        }

        // 2. Try reading embedded ID3v2 USLT lyrics tag via ContentResolver
        val embedded = readEmbeddedUsltLyrics(song.contentUri)
        if (!embedded.isNullOrBlank()) {
            return@withContext parseLyricsText(
                song.id,
                embedded,
                localized.getString(R.string.lyrics_source_embedded)
            )
        }

        null
    }

    private fun readEmbeddedUsltLyrics(uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(10)
                if (stream.read(header) < 10) return@use null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return@use null
                }
                val version = header[3].toInt() and 0xFF
                if (version < 3 || version > 4) return@use null
                val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)
                val maxRead = tagSize.coerceAtMost(512 * 1024)
                val data = ByteArray(maxRead)
                var totalRead = 0
                while (totalRead < maxRead) {
                    val read = stream.read(data, totalRead, maxRead - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                var pos = 0
                while (pos + 10 <= totalRead) {
                    val frameId = String(data, pos, 4, Charsets.US_ASCII)
                    if (frameId.all { it == '\u0000' }) break
                    val frameSize = if (version == 4) {
                        ((data[pos + 4].toInt() and 0x7F) shl 21) or
                            ((data[pos + 5].toInt() and 0x7F) shl 14) or
                            ((data[pos + 6].toInt() and 0x7F) shl 7) or
                            (data[pos + 7].toInt() and 0x7F)
                    } else {
                        ((data[pos + 4].toInt() and 0xFF) shl 24) or
                            ((data[pos + 5].toInt() and 0xFF) shl 16) or
                            ((data[pos + 6].toInt() and 0xFF) shl 8) or
                            (data[pos + 7].toInt() and 0xFF)
                    }
                    if (frameSize <= 0 || pos + 10 + frameSize > totalRead) break
                    if (frameId == "USLT") {
                        val frameBytes = data.copyOfRange(pos + 10, pos + 10 + frameSize)
                        return@use decodeUsltFrame(frameBytes)
                    }
                    pos += 10 + frameSize
                }
                null
            }
        }.getOrNull()
    }

    private fun decodeUsltFrame(bytes: ByteArray): String? {
        if (bytes.size < 5) return null
        val encoding = bytes[0].toInt() and 0xFF
        val charset: Charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.UTF_8
        }
        // Skip encoding (1 byte) + language (3 bytes) + content descriptor up to null terminator
        var idx = 4
        if (encoding == 1 || encoding == 2) {
            while (idx + 1 < bytes.size) {
                if (bytes[idx] == 0.toByte() && bytes[idx + 1] == 0.toByte()) {
                    idx += 2
                    break
                }
                idx += 2
            }
        } else {
            while (idx < bytes.size) {
                if (bytes[idx] == 0.toByte()) {
                    idx += 1
                    break
                }
                idx++
            }
        }
        if (idx >= bytes.size) return null
        return String(bytes, idx, bytes.size - idx, charset).trim().takeIf { it.isNotBlank() }
    }

    companion object {
        private val LRC_LINE_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{2,3}))?](.*)""")

        fun parseLyricsText(songId: Long, raw: String, sourceLabel: String): LyricsData {
            val lines = mutableListOf<LyricLine>()
            var hasTimestamps = false
            raw.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) return@forEach
                val match = LRC_LINE_REGEX.matchEntire(trimmed)
                if (match != null) {
                    hasTimestamps = true
                    val min = match.groupValues[1].toLongOrNull() ?: 0L
                    val sec = match.groupValues[2].toLongOrNull() ?: 0L
                    val msPart = match.groupValues[3]
                    val ms = when (msPart.length) {
                        2 -> (msPart.toLongOrNull() ?: 0L) * 10L
                        3 -> msPart.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    val text = match.groupValues[4].trim()
                    if (text.isNotEmpty()) {
                        lines.add(LyricLine(timestampMs = (min * 60 + sec) * 1000 + ms, text = text))
                    }
                } else if (!trimmed.startsWith("[")) {
                    lines.add(LyricLine(timestampMs = null, text = trimmed))
                }
            }
            return LyricsData(
                songId = songId,
                lines = lines.sortedBy { it.timestampMs ?: 0L },
                isSynced = hasTimestamps,
                rawText = raw,
                sourceLabel = sourceLabel
            )
        }
    }
}
