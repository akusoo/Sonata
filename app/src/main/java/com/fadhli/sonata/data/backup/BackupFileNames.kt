package com.fadhli.sonata.data.backup

import java.time.LocalDate

/** The suggested file name for the system "save as" picker: `sonata-backup-YYYY-MM-DD.json`. */
internal fun backupFileName(date: LocalDate): String = "sonata-backup-$date.json"
