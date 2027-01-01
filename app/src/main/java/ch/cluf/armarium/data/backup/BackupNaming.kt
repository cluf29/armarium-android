package ch.cluf.armarium.data.backup

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Backup file naming: `armarium-backup-YYYYMMDD-HHmm.zip`. */
object BackupNaming {
    private val FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

    fun fileName(at: LocalDateTime = LocalDateTime.now()): String =
        "armarium-backup-${FORMATTER.format(at)}.zip"
}
