package edu.zzu.campushelper.data

import android.content.Context
import edu.zzu.campushelper.model.CampusDataState
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class CampusLocalStore(context: Context) {
  private val dataFile = File(context.applicationContext.filesDir, "zzu_campus_data_v1.json")
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    encodeDefaults = true
  }

  fun load(): CampusDataState {
    if (!dataFile.exists()) {
      val initial = CampusDefaults.createInitialState()
      save(initial)
      return initial
    }
    val loaded = runCatching {
      val text = dataFile.readText(Charsets.UTF_8)
      json.decodeFromString(CampusDataState.serializer(), text)
    }.getOrElse {
      CampusDefaults.createInitialState()
    }
    val migrated = migrateIfNeeded(loaded)
    if (migrated != loaded) {
      save(migrated)
    }
    return migrated
  }

  private fun migrateIfNeeded(state: CampusDataState): CampusDataState {
    var next = state
    // v1/v2 -> v3: upgrade default ZZU canteen spots to real floor/window catalog while preserving custom spots
    if (next.schemaVersion < 3 || next.canteenSpots.none { it.area.name == "COMMERCIAL_STREET" }) {
      val userCustom = next.canteenSpots.filter { it.isCustom }
      val newDefaults = CampusDefaults.defaultCanteenSpots()
      val customNames = userCustom.map { it.name.trim() }.toSet()
      val merged = userCustom + newDefaults.filter { it.name.trim() !in customNames }
      next = next.copy(schemaVersion = 3, canteenSpots = merged)
    }
    // Auto-calculate current week when semester start date is configured
    if (next.semesterStartDateIso.isNotBlank()) {
      val start = runCatching { LocalDate.parse(next.semesterStartDateIso) }.getOrNull()
      if (start != null) {
        val days = ChronoUnit.DAYS.between(start, LocalDate.now())
        val computedWeek = ((days / 7L) + 1L).toInt().coerceIn(1, 20)
        next = next.copy(currentWeek = computedWeek)
      }
    }
    return next
  }

  fun save(state: CampusDataState) {
    runCatching {
      val encoded = json.encodeToString(CampusDataState.serializer(), state)
      dataFile.writeText(encoded, Charsets.UTF_8)
    }
  }
}
