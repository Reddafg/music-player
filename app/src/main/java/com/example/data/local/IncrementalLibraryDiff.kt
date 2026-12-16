package com.example.data.local

import com.example.data.model.Song

data class IncrementalSyncPlan(
    val toUpsert: List<SongEntity>,
    val toDeleteIds: List<Long>
) {
    val hasChanges: Boolean
        get() = toUpsert.isNotEmpty() || toDeleteIds.isNotEmpty()
}

object IncrementalLibraryDiff {
    /**
     * Computes an O(N) incremental diff between the current MediaStore scan and
     * Room's existing [SongFingerprint]s so unchanged libraries incur zero DB writes.
     */
    fun computePlan(
        scanned: List<Song>,
        existing: List<SongFingerprint>
    ): IncrementalSyncPlan {
        if (existing.isEmpty()) {
            return IncrementalSyncPlan(
                toUpsert = scanned.map { SongEntity.fromSong(it) },
                toDeleteIds = emptyList()
            )
        }

        val existingMap = HashMap<Long, SongFingerprint>(existing.size * 2)
        for (fp in existing) {
            existingMap[fp.id] = fp
        }

        val toUpsert = ArrayList<SongEntity>()
        for (song in scanned) {
            val prev = existingMap.remove(song.id)
            val changed = prev == null ||
                prev.dateModifiedSec != song.dateModifiedSec ||
                prev.sizeBytes != song.sizeBytes ||
                prev.title != song.title ||
                prev.artist != song.artist ||
                prev.album != song.album
            if (changed) {
                toUpsert.add(SongEntity.fromSong(song))
            }
        }

        val toDeleteIds = if (existingMap.isEmpty()) emptyList() else existingMap.keys.toList()
        return IncrementalSyncPlan(toUpsert = toUpsert, toDeleteIds = toDeleteIds)
    }

    /**
     * Pure-Kotlin entity overload enabling deterministic JVM diff benchmarks across 10k+ tracks.
     */
    fun computeEntityPlan(
        scanned: List<SongEntity>,
        existing: List<SongFingerprint>
    ): IncrementalSyncPlan {
        if (existing.isEmpty()) {
            return IncrementalSyncPlan(
                toUpsert = scanned,
                toDeleteIds = emptyList()
            )
        }

        val existingMap = HashMap<Long, SongFingerprint>(existing.size * 2)
        for (fp in existing) {
            existingMap[fp.id] = fp
        }

        val toUpsert = ArrayList<SongEntity>()
        for (song in scanned) {
            val prev = existingMap.remove(song.id)
            val changed = prev == null ||
                prev.dateModifiedSec != song.dateModifiedSec ||
                prev.sizeBytes != song.sizeBytes ||
                prev.title != song.title ||
                prev.artist != song.artist ||
                prev.album != song.album
            if (changed) {
                toUpsert.add(song)
            }
        }

        val toDeleteIds = if (existingMap.isEmpty()) emptyList() else existingMap.keys.toList()
        return IncrementalSyncPlan(toUpsert = toUpsert, toDeleteIds = toDeleteIds)
    }
}
