package edu.zzu.campushelper.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.model.AppThemePalette
import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import edu.zzu.campushelper.model.ThemeModeOption
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.model.ZzuScheduleMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

class CampusViewModel(
  private val store: CampusLocalStore?,
  initialState: CampusDataState? = null,
  private val onStatePersisted: ((CampusDataState) -> Unit)? = null,
) : ViewModel() {

  private val _state = MutableStateFlow(initialState ?: store?.load() ?: CampusDefaults.createInitialState())
  val state: StateFlow<CampusDataState> = _state.asStateFlow()

  private val _loadWarning = MutableStateFlow(store?.lastLoadWarning)
  val loadWarning: StateFlow<String?> = _loadWarning.asStateFlow()

  @Volatile
  private var hasPendingSave = false
  private var saveJob: Job? = null

  fun dismissLoadWarning() {
    _loadWarning.value = null
  }

  private fun mutate(immediateFlush: Boolean = false, transform: (CampusDataState) -> CampusDataState) {
    var updatedSnapshot: CampusDataState? = null
    _state.update { current ->
      val next = transform(current)
      updatedSnapshot = next
      next
    }
    val snapshot = updatedSnapshot ?: return
    if (store == null) return
    hasPendingSave = true
    saveJob?.cancel()
    if (immediateFlush) {
      saveJob = viewModelScope.launch(Dispatchers.IO) {
        persistSnapshot(snapshot)
      }
    } else {
      saveJob = viewModelScope.launch(Dispatchers.IO) {
        delay(280L)
        persistSnapshot(_state.value)
      }
    }
  }

  private fun persistSnapshot(snapshot: CampusDataState) {
    if (store == null) return
    if (store.save(snapshot)) {
      hasPendingSave = false
      onStatePersisted?.invoke(snapshot)
    }
  }

  /**
   * Called on Activity onStop / onCleared so rapid edits (e.g. GPA slider drags) never lose the latest value.
   */
  fun flushSaveNow() {
    if (!hasPendingSave || store == null) return
    saveJob?.cancel()
    val snapshot = _state.value
    if (store.save(snapshot)) {
      hasPendingSave = false
      onStatePersisted?.invoke(snapshot)
    }
  }

  override fun onCleared() {
    flushSaveNow()
    super.onCleared()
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

  fun resetToRealCurrentWeek() {
    val real = ZzuScheduleMeta.computeRealCurrentWeek(_state.value.semesterStartDateIso) ?: return
    mutate { it.copy(currentWeek = real) }
  }

  fun refreshTodayScheduleWeekIfNeeded(syncViewingWeekIfNeverMoved: Boolean = false) {
    val iso = _state.value.semesterStartDateIso
    if (iso.isBlank()) return
    val real = ZzuScheduleMeta.computeRealCurrentWeek(iso) ?: return
    if (syncViewingWeekIfNeverMoved && _state.value.currentWeek != real) {
      mutate { it.copy(currentWeek = real) }
    }
  }

  fun setSemesterStartDate(isoDate: String) {
    val parsed = runCatching { LocalDate.parse(isoDate.trim()) }.getOrNull() ?: return
    val mondayStart = parsed.with(DayOfWeek.MONDAY)
    val computedWeek = ZzuScheduleMeta.computeRealCurrentWeek(mondayStart.toString()) ?: 1
    mutate(immediateFlush = true) {
      it.copy(semesterStartDateIso = mondayStart.toString(), currentWeek = computedWeek)
    }
  }

  fun setShowWeekend(show: Boolean) {
    mutate { it.copy(showWeekend = show) }
  }

  fun setShowNonCurrentWeekCourses(show: Boolean) {
    mutate { it.copy(showNonCurrentWeekCourses = show) }
  }

  fun addOrUpdateCourse(course: CourseItem) {
    mutate(immediateFlush = true) { s ->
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
    mutate(immediateFlush = true) { s -> s.copy(courses = s.courses.filterNot { it.id == id }) }
  }

  fun clearCourses() {
    mutate(immediateFlush = true) { it.copy(courses = emptyList()) }
  }

  fun restoreSampleCourses() {
    mutate(immediateFlush = true) { it.copy(courses = CampusDefaults.defaultCourses()) }
  }

  fun importCourses(imported: List<CourseItem>, replaceExisting: Boolean) {
    if (imported.isEmpty()) return
    mutate(immediateFlush = true) { s ->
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
  fun addAssistantTask(item: DdlItem): Boolean {
    val s = _state.value
    val targetTime = item.effectiveDueTime()
    if (s.ddls.any {
        it.title == item.title &&
          it.dueDateIso == item.dueDateIso &&
          it.courseName == item.courseName &&
          it.effectiveDueTime() == targetTime
      }
    ) {
      return false
    }
    val next = s.copy(ddls = s.ddls + item)
    if (store != null && !store.save(next)) return false
    _state.value = next
    onStatePersisted?.invoke(next)
    return true
  }

  fun saveDdl(item: DdlItem) {
    mutate(immediateFlush = true) { s ->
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
    dueTimeIso: String = "",
    location: String = "",
  ) {
    saveDdl(
      DdlItem(
        id = UUID.randomUUID().toString(),
        title = title.trim(),
        courseName = courseName.trim(),
        category = category,
        dueDateIso = dueDateIso,
        dueTimeIso = dueTimeIso.trim(),
        location = location.trim(),
        note = note.trim(),
        isDone = false,
      ),
    )
  }

  fun toggleDdlDone(id: String) {
    mutate(immediateFlush = true) { s ->
      s.copy(ddls = s.ddls.map { if (it.id == id) it.copy(isDone = !it.isDone) else it })
    }
  }

  fun deleteDdl(id: String) {
    mutate(immediateFlush = true) { s -> s.copy(ddls = s.ddls.filterNot { it.id == id }) }
  }

  fun clearCompletedDdls(): List<DdlItem> {
    val completed = _state.value.ddls.filter { it.isDone }
    if (completed.isEmpty()) return emptyList()
    mutate(immediateFlush = true) { s -> s.copy(ddls = s.ddls.filterNot { it.isDone }) }
    return completed
  }

  fun restoreDdls(items: List<DdlItem>) {
    if (items.isEmpty()) return
    mutate(immediateFlush = true) { s ->
      val existingIds = s.ddls.map { it.id }.toSet()
      s.copy(ddls = s.ddls + items.filter { it.id !in existingIds })
    }
  }

  // --- GPA ---
  fun setGpaMode(mode: GpaMode) {
    mutate { s ->
      val clampedPrior = s.priorGpa.coerceIn(0.0, mode.maxScale)
      s.copy(gpaMode = mode, priorGpa = clampedPrior)
    }
  }

  fun updatePriorBaseline(credits: Double, gpa: Double) {
    mutate(immediateFlush = true) { s ->
      s.copy(
        priorCredits = credits.coerceAtLeast(0.0),
        priorGpa = gpa.coerceIn(0.0, s.gpaMode.maxScale),
      )
    }
  }

  fun updateGpaCourseScore(id: String, newScore: Int) {
    // High-frequency slider drag -> pure in-memory update + 280ms IO debounce!
    mutate(immediateFlush = false) { s ->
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

  fun setAllGpaCoursesLocked(locked: Boolean) {
    mutate(immediateFlush = true) { s ->
      s.copy(gpaCourses = s.gpaCourses.map { it.copy(isLocked = locked) })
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
      semester = course.semester.trim(),
    )
    if (sanitized.name.isBlank()) return
    mutate(immediateFlush = true) { s ->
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

  fun addGpaCourse(name: String, credit: Double, score: Int, semester: String = "") {
    saveGpaCourse(
      GpaCourse(
        id = UUID.randomUUID().toString(),
        name = name.trim(),
        credit = credit.coerceIn(0.25, 20.0),
        score = score.coerceIn(0, 100),
        semester = semester.trim(),
      ),
    )
  }

  fun restoreGpaCourse(course: GpaCourse) {
    mutate(immediateFlush = true) { s ->
      if (s.gpaCourses.any { it.id == course.id }) s else s.copy(gpaCourses = s.gpaCourses + course)
    }
  }

  fun restoreGpaCourses(courses: List<GpaCourse>) {
    if (courses.isEmpty()) return
    mutate(immediateFlush = true) { s ->
      val existingIds = s.gpaCourses.map { it.id }.toSet()
      s.copy(gpaCourses = s.gpaCourses + courses.filter { it.id !in existingIds })
    }
  }

  fun deleteGpaCourse(id: String) {
    mutate(immediateFlush = true) { s -> s.copy(gpaCourses = s.gpaCourses.filterNot { it.id == id }) }
  }

  fun clearGpaCourses(): List<GpaCourse> {
    val old = _state.value.gpaCourses
    if (old.isEmpty()) return emptyList()
    mutate(immediateFlush = true) { it.copy(gpaCourses = emptyList()) }
    return old
  }

  fun importGpaCoursesFromSchedule() {
    mutate(immediateFlush = true) { s ->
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

  fun importGpaCourses(
    imported: List<GpaCourse>,
    replaceExisting: Boolean,
    clearPriorBaseline: Boolean = false,
  ) {
    if (imported.isEmpty()) return
    mutate(immediateFlush = true) { s ->
      val cleaned = imported.map {
        it.copy(
          name = it.name.trim(),
          credit = it.credit.coerceIn(0.25, 20.0),
          score = it.score.coerceIn(0, 100),
          semester = it.semester.trim(),
        )
      }
      val next = if (replaceExisting) {
        cleaned
      } else {
        fun key(g: GpaCourse) = "${g.semester}|${g.name}"
        val existingKeys = s.gpaCourses.map(::key).toSet()
        s.gpaCourses + cleaned.distinctBy(::key).filter { key(it) !in existingKeys }
      }
      s.copy(
        gpaCourses = next,
        priorCredits = if (clearPriorBaseline) 0.0 else s.priorCredits,
        priorGpa = if (clearPriorBaseline) 0.0 else s.priorGpa,
      )
    }
  }

  // --- Canteen ---
  fun setSelectedCampus(campus: ZzuCampus) {
    mutate { it.copy(selectedCampus = campus) }
  }

  fun setExcludeRecentCanteenDraws(exclude: Boolean) {
    mutate { it.copy(excludeRecentCanteenDraws = exclude) }
  }

  fun addCustomCanteenSpot(
    name: String,
    area: CampusArea,
    signatureDishes: String,
    avgPrice: Int,
    locationHint: String,
  ) {
    saveCanteenSpot(
      CanteenSpot(
        id = UUID.randomUUID().toString(),
        name = name.trim(),
        area = area,
        signatureDishes = signatureDishes.trim().ifEmpty { "自选招牌菜" },
        avgPrice = avgPrice.coerceIn(5, 200),
        locationHint = locationHint.trim().ifEmpty { "${area.campus.label} · ${area.label}私藏推荐" },
        isCustom = true,
        campus = area.campus,
      ),
    )
  }

  fun saveCanteenSpot(spot: CanteenSpot) {
    val sanitized = spot.copy(
      name = spot.name.trim(),
      signatureDishes = spot.signatureDishes.trim().ifEmpty { "自选招牌菜" },
      avgPrice = spot.avgPrice.coerceIn(5, 300),
      locationHint = spot.locationHint.trim().ifEmpty { "${spot.area.campus.label} · ${spot.area.label}" },
      windowInfo = spot.windowInfo.trim(),
      campus = spot.area.campus,
    )
    if (sanitized.name.isBlank()) return
    mutate(immediateFlush = true) { s ->
      val exists = s.canteenSpots.any { it.id == sanitized.id }
      val nextSpots = if (exists) {
        s.canteenSpots.map { if (it.id == sanitized.id) sanitized else it }
      } else {
        listOf(sanitized) + s.canteenSpots
      }
      s.copy(canteenSpots = nextSpots)
    }
  }

  fun restoreCanteenSpot(spot: CanteenSpot) {
    mutate(immediateFlush = true) { s ->
      if (s.canteenSpots.any { it.id == spot.id }) s else s.copy(canteenSpots = listOf(spot) + s.canteenSpots)
    }
  }

  fun deleteCanteenSpot(id: String) {
    mutate(immediateFlush = true) { s -> s.copy(canteenSpots = s.canteenSpots.filterNot { it.id == id }) }
  }

  fun restoreDefaultCanteenSpots(campus: ZzuCampus? = null) {
    mutate(immediateFlush = true) { s ->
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
    mutate(immediateFlush = true) { s ->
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

  // --- Notifications & Local Backup ---
  fun upsertExam(exam: ExamItem) {
    val cleanName = exam.courseName.trim()
    if (cleanName.isBlank()) return
    val sanitized = exam.copy(
      id = exam.id.ifBlank { "exam_${UUID.randomUUID().toString().take(8)}" },
      courseName = cleanName,
      dateIso = exam.dateIso.trim(),
      startTime = exam.startTime.trim(),
      endTime = exam.endTime.trim(),
      location = exam.location.trim(),
      seatNumber = exam.seatNumber.trim(),
      note = exam.note.trim(),
    )
    mutate(immediateFlush = true) { s ->
      val exists = s.exams.any { it.id == sanitized.id }
      val next = if (exists) {
        s.exams.map { if (it.id == sanitized.id) sanitized else it }
      } else {
        s.exams + sanitized
      }.sortedWith(compareBy({ it.dateIso }, { it.startTime }))
      val anchoredStart = s.semesterStartDateIso.ifBlank {
        ZzuScheduleMeta.resolveMondayOfWeekOne("", s.currentWeek).toString()
      }
      s.copy(exams = next, semesterStartDateIso = anchoredStart)
    }
  }

  fun deleteExam(id: String) {
    mutate(immediateFlush = true) { s ->
      s.copy(exams = s.exams.filterNot { it.id == id })
    }
  }

  fun importExams(imported: List<ExamItem>, replaceExisting: Boolean) {
    if (imported.isEmpty()) return
    mutate(immediateFlush = true) { s ->
      val combined = if (replaceExisting) {
        imported
      } else {
        val existingKeys = s.exams.map { "${it.courseName.trim()}|${it.dateIso}|${it.startTime}" }.toSet()
        val fresh = imported.filter { "${it.courseName.trim()}|${it.dateIso}|${it.startTime}" !in existingKeys }
        s.exams + fresh
      }.sortedWith(compareBy({ it.dateIso }, { it.startTime }))
      val anchoredStart = s.semesterStartDateIso.ifBlank {
        ZzuScheduleMeta.resolveMondayOfWeekOne("", s.currentWeek).toString()
      }
      s.copy(exams = combined, semesterStartDateIso = anchoredStart)
    }
  }

  fun restoreExam(exam: ExamItem) {
    mutate(immediateFlush = true) { s ->
      if (s.exams.any { it.id == exam.id }) s else {
        s.copy(exams = (s.exams + exam).sortedWith(compareBy({ it.dateIso }, { it.startTime })))
      }
    }
  }

  fun replaceAllState(newState: CampusDataState) {
    saveJob?.cancel()
    hasPendingSave = false
    if (store != null) {
      store.forceSaveFromBackup(newState)
    }
    _loadWarning.value = null
    _state.value = newState
    onStatePersisted?.invoke(newState)
  }

  fun setDdlReminderEnabled(enabled: Boolean) {
    mutate(immediateFlush = true) { it.copy(ddlReminderEnabled = enabled) }
  }

  fun setClassReminderEnabled(enabled: Boolean) {
    mutate(immediateFlush = true) { it.copy(classReminderEnabled = enabled) }
  }

  fun exportBackupJson(): String = CampusLocalStore.encodeBackupJson(_state.value)

  fun restoreFromBackupJson(rawJson: String): Result<CampusDataState> {
    val parsed = CampusLocalStore.decodeBackupJson(rawJson)
    parsed.onSuccess { restored ->
      saveJob?.cancel()
      hasPendingSave = false
      if (store != null) {
        store.forceSaveFromBackup(restored)
      }
      _loadWarning.value = null
      _state.value = restored
      onStatePersisted?.invoke(restored)
    }
    return parsed
  }
}

class CampusViewModelFactory(
  private val context: Context,
  private val onStatePersisted: ((CampusDataState) -> Unit)? = null,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return CampusViewModel(
      store = CampusLocalStore(context.applicationContext),
      onStatePersisted = onStatePersisted,
    ) as T
  }
}
