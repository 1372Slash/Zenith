package com.etrisad.zenith.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.etrisad.zenith.data.local.database.ZenithDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupUtils {
    private const val DATABASE_NAME = "zenith_database"
    private const val PREFS_FILE_NAME = "settings.preferences_pb"
    private const val RUNTIME_PREFS_FILE_NAME = "runtime_state.preferences_pb"
    private const val PROFILE_DIR_NAME = "profile"

    data class BackupMetadata(
        val hasDatabase: Boolean,
        val hasPreferences: Boolean,
        val fileSize: Long,
        val latestUsageDate: String? = null,
        val latestUsageMillis: Long? = null,
        val hasHourly: Boolean = false,
        val hasPiechart: Boolean = false,
        val historySnapshot: List<Pair<String, Long>> = emptyList(),
        val topAppsHistory: List<Triple<String, String, Long>> = emptyList(),
        val latestHourlyData: Map<Int, Long> = emptyMap(),
        val latestPiechartData: Map<String, Long> = emptyMap(),
        val latestShieldUsage: Long = 0L,
        val latestGoalUsage: Long = 0L,
        val latestOtherUsage: Long = 0L
    )

    fun restartApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val componentName = intent?.component
        val mainIntent = Intent.makeRestartActivityTask(componentName)
        context.startActivity(mainIntent)
        Runtime.getRuntime().exit(0)
    }

    suspend fun backupDatabase(context: Context, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val dbFile = context.getDatabasePath(DATABASE_NAME)
            val dbWal = File("${dbFile.path}-wal")
            val dbShm = File("${dbFile.path}-shm")
            val prefsFile = File(context.filesDir, "datastore/$PREFS_FILE_NAME")
            val runtimePrefsFile = File(context.filesDir, "datastore/$RUNTIME_PREFS_FILE_NAME")
            val profileDir = File(context.filesDir, PROFILE_DIR_NAME)
            try {
                ZenithDatabase.getDatabase(context).openHelper.writableDatabase
                    .execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
            } catch (e: Exception) {
                com.etrisad.zenith.data.local.database.DbLogBuffer.w(
                    "ZenithDB", "BACKUP_CHECKPOINT_FAILED: ${e.message} (continuing anyway)"
                )
            }

            context.contentResolver.openOutputStream(targetUri)?.use { outputStream ->
                ZipOutputStream(outputStream).use { zipOut ->
                    if (dbFile.exists()) {
                        addToZip(zipOut, dbFile, DATABASE_NAME)
                    }
                    if (dbWal.exists()) {
                        addToZip(zipOut, dbWal, "$DATABASE_NAME-wal")
                    }
                    if (dbShm.exists()) {
                        addToZip(zipOut, dbShm, "$DATABASE_NAME-shm")
                    }
                    if (prefsFile.exists()) {
                        addToZip(zipOut, prefsFile, PREFS_FILE_NAME)
                    }
                    if (runtimePrefsFile.exists()) {
                        addToZip(zipOut, runtimePrefsFile, RUNTIME_PREFS_FILE_NAME)
                    }
                    if (profileDir.exists() && profileDir.isDirectory) {
                        profileDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                            addToZip(zipOut, file, "$PROFILE_DIR_NAME/${file.name}")
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private const val MAX_RESTORE_BYTES = 100L * 1024L * 1024L // 100 MB uncompressed cap (anti zip-bomb)

    internal fun copyBounded(input: java.io.InputStream, output: java.io.OutputStream, maxBytes: Long = MAX_RESTORE_BYTES): Long {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw java.io.IOException("Backup archive exceeds maximum allowed uncompressed size ($maxBytes bytes)")
            }
            output.write(buffer, 0, read)
        }
        return total
    }

    suspend fun restoreDatabase(context: Context, sourceUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        val stagingDir = File(context.noBackupFilesDir, "restore_staging")
        try {
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            val stagedDb = File(stagingDir, DATABASE_NAME)
            val stagedWal = File(stagingDir, "$DATABASE_NAME-wal")
            val stagedShm = File(stagingDir, "$DATABASE_NAME-shm")
            val stagedPrefs = File(stagingDir, PREFS_FILE_NAME)
            val stagedRuntimePrefs = File(stagingDir, RUNTIME_PREFS_FILE_NAME)
            val stagedProfileDir = File(stagingDir, PROFILE_DIR_NAME)

            var totalExtracted = 0L
            var hasStagedDb = false
            var hasStagedWal = false
            var hasStagedShm = false
            var hasStagedPrefs = false
            var hasStagedRuntimePrefs = false
            var hasStagedProfile = false

            context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zipIn ->
                    var entry: ZipEntry? = zipIn.nextEntry
                    while (entry != null) {
                        val remaining = (MAX_RESTORE_BYTES - totalExtracted).coerceAtLeast(0L)
                        when (entry.name) {
                            DATABASE_NAME -> {
                                FileOutputStream(stagedDb).use { totalExtracted += copyBounded(zipIn, it, remaining) }
                                hasStagedDb = true
                            }
                            "$DATABASE_NAME-wal" -> {
                                FileOutputStream(stagedWal).use { totalExtracted += copyBounded(zipIn, it, remaining) }
                                hasStagedWal = true
                            }
                            "$DATABASE_NAME-shm" -> {
                                FileOutputStream(stagedShm).use { totalExtracted += copyBounded(zipIn, it, remaining) }
                                hasStagedShm = true
                            }
                            PREFS_FILE_NAME -> {
                                FileOutputStream(stagedPrefs).use { totalExtracted += copyBounded(zipIn, it, remaining) }
                                hasStagedPrefs = true
                            }
                            RUNTIME_PREFS_FILE_NAME -> {
                                FileOutputStream(stagedRuntimePrefs).use { totalExtracted += copyBounded(zipIn, it, remaining) }
                                hasStagedRuntimePrefs = true
                            }
                            else -> {
                                if (entry.name.startsWith("$PROFILE_DIR_NAME/")) {
                                    val fileName = entry.name.removePrefix("$PROFILE_DIR_NAME/")
                                        .substringAfterLast('/')
                                    if (fileName.isNotBlank() && fileName != "." && fileName != "..") {
                                        stagedProfileDir.mkdirs()
                                        FileOutputStream(File(stagedProfileDir, fileName)).use {
                                            totalExtracted += copyBounded(zipIn, it, remaining)
                                        }
                                        hasStagedProfile = true
                                    }
                                }
                            }
                        }
                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }
                }
            } ?: return@withContext Result.failure(java.io.IOException("Unable to open backup stream"))

            if (!hasStagedDb && !hasStagedPrefs && !hasStagedRuntimePrefs) {
                return@withContext Result.failure(IllegalArgumentException("Backup archive contains neither database nor preferences"))
            }

            // Validate SQLite integrity before touching the live database
            if (hasStagedDb) {
                val testDb = android.database.sqlite.SQLiteDatabase.openDatabase(
                    stagedDb.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
                )
                try {
                    val checkResult = testDb.rawQuery("PRAGMA quick_check", null).use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                    if (!checkResult.equals("ok", ignoreCase = true)) {
                        return@withContext Result.failure(IllegalStateException("Backup database failed integrity check: $checkResult"))
                    }
                } finally {
                    testDb.close()
                }
            }

            ZenithDatabase.closeDatabase()

            if (hasStagedDb) {
                val dbFile = context.getDatabasePath(DATABASE_NAME)
                dbFile.parentFile?.mkdirs()
                stagedDb.copyTo(dbFile, overwrite = true)

                val walFile = File("${dbFile.path}-wal")
                val shmFile = File("${dbFile.path}-shm")
                if (hasStagedWal && stagedWal.exists()) {
                    stagedWal.copyTo(walFile, overwrite = true)
                } else {
                    walFile.delete()
                }
                if (hasStagedShm && stagedShm.exists()) {
                    stagedShm.copyTo(shmFile, overwrite = true)
                } else {
                    shmFile.delete()
                }
            }

            if (hasStagedPrefs) {
                val prefsFile = File(context.filesDir, "datastore/$PREFS_FILE_NAME")
                prefsFile.parentFile?.mkdirs()
                stagedPrefs.copyTo(prefsFile, overwrite = true)
            }

            if (hasStagedRuntimePrefs) {
                val runtimePrefsFile = File(context.filesDir, "datastore/$RUNTIME_PREFS_FILE_NAME")
                runtimePrefsFile.parentFile?.mkdirs()
                stagedRuntimePrefs.copyTo(runtimePrefsFile, overwrite = true)
            }

            if (hasStagedProfile) {
                val profileDir = File(context.filesDir, PROFILE_DIR_NAME)
                profileDir.mkdirs()
                profileDir.listFiles()?.forEach { it.delete() }
                stagedProfileDir.listFiles()?.forEach { file ->
                    file.copyTo(File(profileDir, file.name), overwrite = true)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { stagingDir.deleteRecursively() } catch (_: Exception) {}
        }
    }

    suspend fun getBackupMetadata(context: Context, uri: Uri): BackupMetadata? = withContext(Dispatchers.IO) {
        try {
            var hasDb = false
            var hasPrefs = false
            val fileSize = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zipIn ->
                    try {
                        var entry = zipIn.nextEntry
                        while (entry != null) {
                            val entryName = entry.name.lowercase()
                            if (entryName.contains(DATABASE_NAME.lowercase())) hasDb = true
                            if (entryName.contains(PREFS_FILE_NAME.lowercase())) hasPrefs = true

                            zipIn.closeEntry()
                            entry = zipIn.nextEntry
                        }
                    } catch (e: Exception) {
                    }
                }
            }

            if (!hasDb && !hasPrefs) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val header = ByteArray(16)
                    if (input.read(header) >= 16) {
                        val headerString = String(header)
                        if (headerString.contains("SQLite format 3")) {
                            hasDb = true
                        }
                    }
                }
            }

            if (hasDb || hasPrefs) {
                var latestDate: String? = null
                var latestMillis: Long? = null
                var hasHourly = false
                var hasPiechart = false
                var historySnapshot = listOf<Pair<String, Long>>()
                var topAppsHistory = listOf<Triple<String, String, Long>>()
                var latestHourlyData = mapOf<Int, Long>()
                var latestPiechartData = mapOf<String, Long>()
                var shieldU = 0L
                var goalU = 0L
                var otherU = 0L

                if (hasDb) {
                    val previewDir = File(context.noBackupFilesDir, "restore_preview")
                    if (previewDir.exists()) previewDir.deleteRecursively()
                    previewDir.mkdirs()
                    val tempDbFile = File(previewDir, "temp_restore.db")
                    val tempWalFile = File(previewDir, "temp_restore.db-wal")
                    val tempShmFile = File(previewDir, "temp_restore.db-shm")
                    var db: android.database.sqlite.SQLiteDatabase? = null
                    try {
                        var totalRead = 0L
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            ZipInputStream(input).use { zipIn ->
                                var entry = zipIn.nextEntry
                                while (entry != null) {
                                    val remaining = (MAX_RESTORE_BYTES - totalRead).coerceAtLeast(0L)
                                    when (entry.name) {
                                        DATABASE_NAME -> FileOutputStream(tempDbFile).use { totalRead += copyBounded(zipIn, it, remaining) }
                                        "$DATABASE_NAME-wal" -> FileOutputStream(tempWalFile).use { totalRead += copyBounded(zipIn, it, remaining) }
                                        "$DATABASE_NAME-shm" -> FileOutputStream(tempShmFile).use { totalRead += copyBounded(zipIn, it, remaining) }
                                    }
                                    zipIn.closeEntry()
                                    entry = zipIn.nextEntry
                                }
                            }

                            if (!tempDbFile.exists() || tempDbFile.length() == 0L) {
                                context.contentResolver.openInputStream(uri)?.use { rawInput ->
                                    FileOutputStream(tempDbFile).use { copyBounded(rawInput, it, MAX_RESTORE_BYTES) }
                                }
                            }
                        }

                        if (tempDbFile.exists() && tempDbFile.length() > 0) {
                            db = android.database.sqlite.SQLiteDatabase.openDatabase(
                                tempDbFile.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
                            )

                            val maxDate: String? = db.rawQuery("SELECT MAX(date) FROM daily_usage", null).use {
                                if (it.moveToFirst()) it.getString(0) else null
                            }
                            latestDate = maxDate

                            db.rawQuery(
                                "SELECT usageTimeMillis FROM daily_usage WHERE packageName = 'TOTAL' AND date = ?",
                                arrayOf(maxDate ?: "")
                            ).use { cursor ->
                                if (cursor.moveToFirst()) {
                                    latestMillis = cursor.getLong(0)
                                }
                            }

                            try {
                                db.rawQuery("SELECT 1 FROM hourly_usage LIMIT 1", null).use {
                                    hasHourly = it.moveToFirst()
                                }
                            } catch (_: Exception) {}

                            try {
                                db.rawQuery(
                                    "SELECT date, usageTimeMillis FROM daily_usage WHERE packageName = 'TOTAL' ORDER BY date DESC LIMIT 21",
                                    null
                                ).use { cursor ->
                                    val snapshot = mutableListOf<Pair<String, Long>>()
                                    while (cursor.moveToNext()) {
                                        snapshot.add(cursor.getString(0) to cursor.getLong(1))
                                    }
                                    historySnapshot = snapshot
                                }
                            } catch (_: Exception) {}

                            try {
                                db.rawQuery(
                                    "SELECT date, packageName, usageTimeMillis FROM daily_usage WHERE packageName != 'TOTAL' AND packageName NOT LIKE '%_TOTAL' ORDER BY date DESC, usageTimeMillis DESC",
                                    null
                                ).use { cursor ->
                                    val topAppsMap = mutableMapOf<String, Pair<String, Long>>()
                                    while (cursor.moveToNext()) {
                                        val date = cursor.getString(0)
                                        if (!topAppsMap.containsKey(date)) {
                                            topAppsMap[date] = cursor.getString(1) to cursor.getLong(2)
                                        }
                                    }
                                    topAppsHistory = topAppsMap.map { Triple(it.key, it.value.first, it.value.second) }
                                        .sortedByDescending { it.first }
                                        .take(21)
                                }
                            } catch (_: Exception) {}

                            if (hasHourly) {
                                try {
                                    val latestHourlyDate = db.rawQuery("SELECT MAX(date) FROM hourly_usage", null).use {
                                        if (it.moveToFirst()) it.getString(0) else maxDate
                                    }

                                    db.rawQuery(
                                        "SELECT hour, usageTimeMillis FROM hourly_usage WHERE date = ? AND packageName = 'TOTAL' GROUP BY hour",
                                        arrayOf(latestHourlyDate ?: "")
                                    ).use { cursor ->
                                        val hourly = mutableMapOf<Int, Long>()
                                        while (cursor.moveToNext()) {
                                            hourly[cursor.getInt(0)] = cursor.getLong(1)
                                        }
                                        latestHourlyData = hourly
                                    }
                                } catch (_: Exception) {}
                            }

                            try {
                                db.rawQuery(
                                    "SELECT packageName, usageTimeMillis FROM daily_usage WHERE date = ? AND packageName != 'TOTAL' AND packageName NOT LIKE '%_TOTAL' ORDER BY usageTimeMillis DESC LIMIT 5",
                                    arrayOf(maxDate ?: "")
                                ).use { cursor ->
                                    val pie = mutableMapOf<String, Long>()
                                    while (cursor.moveToNext()) {
                                        pie[cursor.getString(0)] = cursor.getLong(1)
                                    }
                                    latestPiechartData = pie
                                    hasPiechart = pie.isNotEmpty()
                                }
                            } catch (_: Exception) {}

                            try {
                                db.rawQuery(
                                    "SELECT packageName, usageTimeMillis FROM daily_usage WHERE date = ? AND packageName LIKE '%_TOTAL'",
                                    arrayOf(maxDate ?: "")
                                ).use { cursor ->
                                    while (cursor.moveToNext()) {
                                        val pkg = cursor.getString(0)
                                        val valU = cursor.getLong(1)
                                        when (pkg) {
                                            "SHIELD_TOTAL" -> shieldU = valU
                                            "GOAL_TOTAL" -> goalU = valU
                                            "OTHER_TOTAL" -> otherU = valU
                                        }
                                    }
                                }
                            } catch (_: Exception) {}

                        }
                    } catch (_: Exception) {
                    } finally {
                        try { db?.close() } catch (_: Exception) {}
                        try { previewDir.deleteRecursively() } catch (_: Exception) {}
                    }
                }

                BackupMetadata(
                    hasDatabase = hasDb,
                    hasPreferences = hasPrefs,
                    fileSize = fileSize,
                    latestUsageDate = latestDate,
                    latestUsageMillis = latestMillis,
                    hasHourly = hasHourly,
                    hasPiechart = hasPiechart,
                    historySnapshot = historySnapshot,
                    topAppsHistory = topAppsHistory,
                    latestHourlyData = latestHourlyData,
                    latestPiechartData = latestPiechartData,
                    latestShieldUsage = shieldU,
                    latestGoalUsage = goalU,
                    latestOtherUsage = otherU
                )
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun addToZip(zipOut: ZipOutputStream, file: File, entryName: String) {
        FileInputStream(file).use { input ->
            zipOut.putNextEntry(ZipEntry(entryName))
            input.copyTo(zipOut)
            zipOut.closeEntry()
        }
    }
}