package edu.zzu.campushelper.data

import android.content.Context
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.model.ZzuScheduleMeta
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

class CampusLocalStore(context: Context) {
  val appContext: Context = context.applicationContext
  private val dataFile = File(appContext.filesDir, "zzu_campus_data_v1.json")
  private val preUpgradeBackup = File(appContext.noBackupFilesDir, "before_v250.json")

  @Volatile
  private var canSave = true

  @Volatile
  var lastLoadWarning: String? = null
    private set

  private val saveLock = Any()

  fun load(): CampusDataState {
    if (!dataFile.exists()) {
      val initial = CampusDefaults.createInitialState()
      save(initial)
      return initial
    }
    val loaded = runCatching {
      if (!preUpgradeBackup.exists()) {
        runCatching {
          val tmp = File(preUpgradeBackup.parentFile, "before_v250.tmp")
          dataFile.copyTo(tmp, overwrite = true)
          if (!tmp.renameTo(preUpgradeBackup)) {
            tmp.copyTo(preUpgradeBackup, overwrite = true)
            tmp.delete()
          }
        }
      }
      val text = dataFile.readText(Charsets.UTF_8)
      compactJson.decodeFromString(CampusDataState.serializer(), text)
    }.getOrElse { err ->
      AppLog.e("CampusLocalStore", "Failed to decode local data file; pausing auto-save", err)
      canSave = false
      lastLoadWarning = "检测到原本地数据文件异常，已暂停自动覆盖写入；可在设置中导入备份恢复。"
      CampusDataState(priorCredits = 0.0, priorGpa = 0.0)
    }
    val migrated = migrateIfNeeded(loaded)
    if (canSave && migrated != loaded) {
      save(migrated)
    }
    return migrated
  }

  fun forceSaveFromBackup(state: CampusDataState): Boolean {
    val normalized = migrateIfNeeded(state)
    synchronized(saveLock) {
      canSave = true
      lastLoadWarning = null
      return writeAtomically(normalized)
    }
  }

  fun save(state: CampusDataState): Boolean {
    if (!canSave) return false
    synchronized(saveLock) {
      if (!canSave) return false
      return writeAtomically(state)
    }
  }

  private fun writeAtomically(state: CampusDataState): Boolean {
    return runCatching {
      val encoded = compactJson.encodeToString(CampusDataState.serializer(), state)
      val tmpFile = File(dataFile.parentFile, "${dataFile.name}.tmp")
      tmpFile.writeText(encoded, Charsets.UTF_8)
      if (!tmpFile.renameTo(dataFile)) {
        dataFile.writeText(encoded, Charsets.UTF_8)
        tmpFile.delete()
      }
      true
    }.getOrDefault(false)
  }

  companion object {
    private val compactJson = Json {
      ignoreUnknownKeys = true
      prettyPrint = false
      encodeDefaults = true
      coerceInputValues = true
    }

    private val prettyBackupJson = Json {
      ignoreUnknownKeys = true
      prettyPrint = true
      encodeDefaults = true
      coerceInputValues = true
    }

    fun encodeBackupJson(state: CampusDataState): String =
      prettyBackupJson.encodeToString(CampusDataState.serializer(), state)

    fun decodeBackupJson(rawJson: String): Result<CampusDataState> = runCatching {
      val trimmed = rawJson.trim().removePrefix("\uFEFF")
      require(trimmed.startsWith("{")) { "备份文件格式不正确，请选择郑大助手导出的 JSON 备份文件" }
      val decoded = prettyBackupJson.decodeFromString(CampusDataState.serializer(), trimmed)
      migrateIfNeeded(decoded)
    }

    fun migrateIfNeeded(state: CampusDataState): CampusDataState {
      var next = state
      // v1/v2 -> v3: upgrade default main-campus ZZU canteen spots to real floor/window catalog while preserving custom spots
      if (next.schemaVersion < 3) {
        val userCustom = next.canteenSpots.filter { it.isCustom }
        val nonMainSpots = next.canteenSpots.filter { !it.isCustom && it.resolvedCampus() != ZzuCampus.MAIN }
        val newMainDefaults = CampusDefaults.defaultCanteenSpotsFor(ZzuCampus.MAIN)
        val existingKeys = (userCustom + nonMainSpots).map { "${it.resolvedCampus().name}|${it.name.trim()}" }.toSet()
        val merged = userCustom + nonMainSpots + newMainDefaults.filter {
          "${it.resolvedCampus().name}|${it.name.trim()}" !in existingKeys
        }
        next = next.copy(schemaVersion = 3, canteenSpots = merged)
      }
      // v3 -> v4: seed real canteen catalogs for 南校区 / 北校区 / 东校区 while keeping existing spots intact
      if (next.schemaVersion < 4) {
        val existingCampuses = next.canteenSpots.map { it.resolvedCampus() }.toSet()
        val existingKeys = next.canteenSpots.map { "${it.resolvedCampus().name}|${it.name.trim()}" }.toSet()
        val additions = ZzuCampus.entries
          .filter { it !in existingCampuses }
          .flatMap { CampusDefaults.defaultCanteenSpotsFor(it) }
          .filter { "${it.resolvedCampus().name}|${it.name.trim()}" !in existingKeys }
        next = next.copy(
          schemaVersion = 4,
          canteenSpots = next.canteenSpots + additions,
        )
      }
      // v4 -> v5: lift legacy "截止时间 HH:mm" lines out of DdlItem.note into structured dueTimeIso
      if (next.schemaVersion < 5) {
        val migratedDdls = next.ddls.map { ddl ->
          if (ddl.dueTimeIso.isBlank()) {
            val extracted = ddl.effectiveDueTime()
            if (extracted.isNotBlank()) {
              ddl.copy(dueTimeIso = extracted, note = ddl.displayNote())
            } else {
              ddl
            }
          } else {
            ddl
          }
        }
        next = next.copy(schemaVersion = 5, ddls = migratedDdls)
      }
      // Auto-calculate current week when semester start date is configured (aligned to Monday)
      if (next.semesterStartDateIso.isNotBlank()) {
        val start = runCatching { LocalDate.parse(next.semesterStartDateIso) }.getOrNull()
        if (start != null) {
          val mondayStart = start.with(DayOfWeek.MONDAY)
          val computedWeek = ZzuScheduleMeta.computeRealCurrentWeek(mondayStart.toString()) ?: next.currentWeek
          next = next.copy(
            semesterStartDateIso = mondayStart.toString(),
            currentWeek = computedWeek,
          )
        }
      }
      return next
    }
  }
}
