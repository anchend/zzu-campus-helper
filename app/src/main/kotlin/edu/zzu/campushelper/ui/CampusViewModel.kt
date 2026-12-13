package edu.zzu.campushelper.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.model.AppThemePalette
import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import edu.zzu.campushelper.model.ThemeModeOption
import edu.zzu.campushelper.model.ZzuCampus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

class CampusViewModel(
  private val store: CampusLocalStore?,
  initialState: CampusDataState? = null,
) : ViewModel() {

  private val _state = MutableStateFlow(initialState ?: store?.load() ?: CampusDefaults.createInitialState())
  val state: StateFlow<CampusDataState> = _state.asStateFlow()

  private fun mutate(transform: (CampusDataState) -> CampusDataState) {
    _state.update { current ->
      val next = transform(current)
      store?.save(next)
      next
    }
  }

  // --- Theme ---
  fun setThemePalette(palette: AppThemePalette) {
    mutate { it.copy(themePalette = palette, useDynamicColor = false) }
  }

  fun setThemeMode(mode: ThemeModeOption) {
    mutate { it.copy(themeMode = mode) }
  }

  fun setUseDynamicColor(enabled: Boolean) {
    mutate { it.copy(useDynamicColor = enabled) }
  }

  // --- Schedule ---
  fun setCurrentWeek(week: Int) {
    mutate { it.copy(currentWeek = week.coerceIn(1, 25)) }
  }

  fun setSemesterStartDate(isoDate: String) {
    val parsed = runCatching { LocalDate.parse(isoDate.trim()) }.getOrNull() ?: return
    val mondayStart = parsed.with(DayOfWeek.MONDAY)
    val computedWeek = ((ChronoUnit.DAYS.between(mondayStart, LocalDate.now()) / 7L) + 1L).toInt().coerceIn(1, 25)
    mutate { it.copy(semesterStartDateIso = mondayStart.toString(), currentWeek = computedWeek) }
  }

  fun addOrUpdateCourse(course: CourseItem) {
    mutate { s ->
      val exists = s.courses.any { it.id == course.id }
      val updated = if (exists) {
        s.courses.map { if (it.id == course.id) course else it }
      } else {
        s.courses + course
      }
      s.copy(courses = updated)
    }
  }

  fun deleteCourse(id: String) {
    mutate { s -> s.copy(courses = s.courses.filterNot { it.id == id }) }
  }

  fun clearCourses() {
    mutate { it.copy(courses = emptyList()) }
  }

  fun restoreSampleCourses() {
    mutate { it.copy(courses = CampusDefaults.defaultCourses()) }
  }

  fun importCourses(imported: List<CourseItem>, replaceExisting: Boolean) {
    if (imported.isEmpty()) return
    mutate { s ->
      val next = if (replaceExisting) {
        imported
      } else {
        fun courseKey(c: CourseItem): String =
          "${c.name.trim()}|${c.dayOfWeek}|${c.startPeriod}-${c.endPeriod}|${c.weekSignature()}|${c.location.trim()}"
        val existingKeys = s.courses.map(::courseKey).toSet()
        s.courses + imported.distinctBy(::courseKey).filter { courseKey(it) !in existingKeys }
      }
      s.copy(courses = next)
    }
  }

  // --- DDL ---
  fun saveDdl(item: DdlItem) {
    mutate { s ->
      val exists = s.ddls.any { it.id == item.id }
      val updated = if (exists) {
        s.ddls.map { if (it.id == item.id) item else it }
      } else {
        s.ddls + item
      }
      s.copy(ddls = updated)
    }
  }

  fun addDdl(
    title: String,
    courseName: String,
    category: DdlCategory,
    dueDateIso: String,
    note: String,
  ) {
    saveDdl(
      DdlItem(
        id = UUID.randomUUID().toString(),
        title = title.trim(),
        courseName = courseName.trim(),
        category = category,
        dueDateIso = dueDateIso,
        note = note.trim(),
        isDone = false,
      ),
    )
  }

  fun toggleDdlDone(id: String) {
    mutate { s ->
      s.copy(ddls = s.ddls.map { if (it.id == id) it.copy(isDone = !it.isDone) else it })
    }
  }

  fun deleteDdl(id: String) {
    mutate { s -> s.copy(ddls = s.ddls.filterNot { it.id == id }) }
  }

  // --- GPA ---
  fun setGpaMode(mode: GpaMode) {
    mutate { s ->
      val clampedPrior = s.priorGpa.coerceIn(0.0, mode.maxScale)
      s.copy(gpaMode = mode, priorGpa = clampedPrior)
    }
  }

  fun updatePriorBaseline(credits: Double, gpa: Double) {
    mutate { s ->
      s.copy(
        priorCredits = credits.coerceAtLeast(0.0),
        priorGpa = gpa.coerceIn(0.0, s.gpaMode.maxScale),
      )
    }
  }

  fun updateGpaCourseScore(id: String, newScore: Int) {
    mutate { s ->
      s.copy(
        gpaCourses = s.gpaCourses.map {
          if (it.id == id && !it.isLocked) {
            it.copy(score = newScore.coerceIn(0, 100), officialGradePoint = null)
          } else {
            it
          }
        },
      )
    }
  }

  fun toggleGpaCourseLocked(id: String) {
    mutate { s ->
      s.copy(
        gpaCourses = s.gpaCourses.map {
          if (it.id == id) it.copy(isLocked = !it.isLocked) else it
        },
      )
    }
  }

  fun toggleGpaCourseCountInGpa(id: String) {
    mutate { s ->
      s.copy(
        gpaCourses = s.gpaCourses.map {
          if (it.id == id) it.copy(countInGpa = !it.countInGpa) else it
        },
      )
    }
  }

  fun saveGpaCourse(course: GpaCourse) {
    val sanitized = course.copy(
      name = course.name.trim(),
      credit = course.credit.coerceIn(0.25, 20.0),
      score = course.score.coerceIn(0, 100),
    )
    if (sanitized.name.isBlank()) return
    mutate { s ->
      val prev = s.gpaCourses.firstOrNull { it.id == sanitized.id }
      val finalCourse = if (prev != null && prev.score != sanitized.score) {
        sanitized.copy(officialGradePoint = null)
      } else {
        sanitized
      }
      val updated = if (prev != null) {
        s.gpaCourses.map { if (it.id == finalCourse.id) finalCourse else it }
      } else {
        s.gpaCourses + finalCourse
      }
      s.copy(gpaCourses = updated)
    }
  }

  fun addGpaCourse(name: String, credit: Double, score: Int) {
    saveGpaCourse(
      GpaCourse(
        id = UUID.randomUUID().toString(),
        name = name.trim(),
        credit = credit.coerceIn(0.25, 20.0),
        score = score.coerceIn(0, 100),
      ),
    )
  }

  fun restoreGpaCourse(course: GpaCourse) {
    mutate { s ->
      if (s.gpaCourses.any { it.id == course.id }) s else s.copy(gpaCourses = s.gpaCourses + course)
    }
  }

  fun deleteGpaCourse(id: String) {
    mutate { s -> s.copy(gpaCourses = s.gpaCourses.filterNot { it.id == id }) }
  }

  fun importGpaCoursesFromSchedule() {
    mutate { s ->
      val existingNames = s.gpaCourses.map { it.name.trim() }.toSet()
      val imported = s.courses
        .distinctBy { it.name.trim() }
        .filter { it.name.trim() !in existingNames }
        .map { course ->
          GpaCourse(
            id = UUID.randomUUID().toString(),
            name = course.name.trim(),
            credit = course.credit.coerceIn(0.25, 20.0),
            score = 85,
          )
        }
      s.copy(gpaCourses = s.gpaCourses + imported)
    }
  }

  fun importGpaCourses(imported: List<GpaCourse>, replaceExisting: Boolean) {
    if (imported.isEmpty()) return
    mutate { s ->
      val cleaned = imported.map {
        it.copy(
          name = it.name.trim(),
          credit = it.credit.coerceIn(0.25, 20.0),
          score = it.score.coerceIn(0, 100),
        )
      }
      val next = if (replaceExisting) {
        cleaned
      } else {
        val existingNames = s.gpaCourses.map { it.name.trim() }.toSet()
        s.gpaCourses + cleaned.distinctBy { it.name }.filter { it.name !in existingNames }
      }
      s.copy(gpaCourses = next)
    }
  }

  // --- Canteen ---
  fun setSelectedCampus(campus: ZzuCampus) {
    mutate { it.copy(selectedCampus = campus) }
  }

  fun addCustomCanteenSpot(
    name: String,
    area: CampusArea,
    signatureDishes: String,
    avgPrice: Int,
    locationHint: String,
  ) {
    val spot = CanteenSpot(
      id = UUID.randomUUID().toString(),
      name = name.trim(),
      area = area,
      signatureDishes = signatureDishes.trim().ifEmpty { "自选招牌菜" },
      avgPrice = avgPrice.coerceIn(5, 200),
      locationHint = locationHint.trim().ifEmpty { "${area.campus.label} · ${area.label}私藏推荐" },
      isCustom = true,
      campus = area.campus,
    )
    mutate { s -> s.copy(canteenSpots = listOf(spot) + s.canteenSpots) }
  }

  fun restoreCanteenSpot(spot: CanteenSpot) {
    mutate { s ->
      if (s.canteenSpots.any { it.id == spot.id }) s else s.copy(canteenSpots = listOf(spot) + s.canteenSpots)
    }
  }

  fun deleteCanteenSpot(id: String) {
    mutate { s -> s.copy(canteenSpots = s.canteenSpots.filterNot { it.id == id }) }
  }

  fun restoreDefaultCanteenSpots(campus: ZzuCampus? = null) {
    mutate { s ->
      val targetDefaults = if (campus != null) {
        CampusDefaults.defaultCanteenSpotsFor(campus)
      } else {
        CampusDefaults.defaultCanteenSpots()
      }
      val existingKeys = s.canteenSpots.map { "${it.resolvedCampus().name}|${it.name.trim()}" }.toSet()
      val missing = targetDefaults.filter { "${it.resolvedCampus().name}|${it.name.trim()}" !in existingKeys }
      s.copy(canteenSpots = s.canteenSpots + missing)
    }
  }

  fun importCanteenSpots(imported: List<CanteenSpot>) {
    if (imported.isEmpty()) return
    mutate { s ->
      val existingKeys = s.canteenSpots.map { "${it.resolvedCampus().name}|${it.name.trim()}" }.toSet()
      val fresh = imported
        .map { it.copy(campus = it.area.campus) }
        .distinctBy { "${it.resolvedCampus().name}|${it.name.trim()}" }
        .filter { "${it.resolvedCampus().name}|${it.name.trim()}" !in existingKeys }
      s.copy(canteenSpots = fresh + s.canteenSpots)
    }
  }

  fun recordCanteenDraw(spotName: String) {
    mutate { s ->
      val updated = (listOf(spotName) + s.recentDraws).take(8)
      s.copy(recentDraws = updated)
    }
  }
}

class CampusViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return CampusViewModel(CampusLocalStore(context.applicationContext)) as T
  }
}
