package edu.zzu.campushelper.data

import android.content.Context
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.ZzuCampus
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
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
    // Auto-calculate current week when semester start date is configured (aligned to Monday)
    if (next.semesterStartDateIso.isNotBlank()) {
      val start = runCatching { LocalDate.parse(next.semesterStartDateIso) }.getOrNull()
      if (start != null) {
        val mondayStart = start.with(DayOfWeek.MONDAY)
        val days = ChronoUnit.DAYS.between(mondayStart, LocalDate.now())
        val computedWeek = ((days / 7L) + 1L).toInt().coerceIn(1, 25)
        next = next.copy(
          semesterStartDateIso = mondayStart.toString(),
          currentWeek = computedWeek,
        )
      }
    }
    return next
  }

  fun save(state: CampusDataState) {
    runCatching {
      val encoded = json.encodeToString(CampusDataState.serializer(), state)
      val tmpFile = File(dataFile.parentFile, "${dataFile.name}.tmp")
      tmpFile.writeText(encoded, Charsets.UTF_8)
      if (!tmpFile.renameTo(dataFile)) {
        dataFile.writeText(encoded, Charsets.UTF_8)
        tmpFile.delete()
      }
    }
  }
}
