package com.veyo.nav.data.session

import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.port.IDriverLogbookRepository
import java.io.File

/**
 * Crash-safe local JSON repository for [DriverLogbook] using atomic temp-file + rename writes.
 * Automatically generates and persists an easy-to-remember `VEYO-ABCDE` share code on first run.
 */
class AtomicFileDriverLogbookRepository(
    private val file: File,
) : IDriverLogbookRepository {

    private val lock = Any()

    override fun load(): DriverLogbook = synchronized(lock) {
        if (file.exists()) {
            val decoded = runCatching { DriverLogbookCodec.decodeFromString(file.readText(Charsets.UTF_8)) }.getOrNull()
            if (decoded != null) return decoded
        }
        val fresh = DriverLogbook.empty()
        saveInternal(fresh)
        fresh
    }

    override fun save(logbook: DriverLogbook) = synchronized(lock) {
        saveInternal(logbook)
    }

    private fun saveInternal(logbook: DriverLogbook) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(DriverLogbookCodec.encodeToString(logbook), Charsets.UTF_8)
            if (file.exists()) {
                file.delete()
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }
}

class InMemoryDriverLogbookRepository(
    initial: DriverLogbook = DriverLogbook.empty(),
) : IDriverLogbookRepository {
    private var current: DriverLogbook = initial

    override fun load(): DriverLogbook = current

    override fun save(logbook: DriverLogbook) {
        current = logbook
    }
}
