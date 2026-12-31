package com.xiaoxin.cike.data.local

import android.content.Context
import com.xiaoxin.cike.domain.study.ActiveStudySnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Persists in-progress study session snapshots to app-private internal storage so
 * killing the app process mid-round never loses queue order, mastery progress, or history.
 */
class SessionSnapshotStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "cike_active_snapshots.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadAll(): Map<String, ActiveStudySnapshot> {
        return runCatching {
            if (!file.exists()) return emptyMap()
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyMap() else json.decodeFromString<Map<String, ActiveStudySnapshot>>(raw)
        }.getOrDefault(emptyMap())
    }

    fun saveAll(snapshots: Map<String, ActiveStudySnapshot>) {
        runCatching {
            if (snapshots.isEmpty()) {
                if (file.exists()) file.delete()
            } else {
                file.writeText(json.encodeToString(snapshots), Charsets.UTF_8)
            }
        }
    }
}
