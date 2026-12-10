package edu.zzu.campushelper

import edu.zzu.campushelper.model.GpaCalculator
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import org.junit.Assert.assertEquals
import org.junit.Test

class GpaCalculatorTest {
  @Test
  fun zzuStepScaleMatchesOfficialBrackets() {
    assertEquals(4.0, GpaCalculator.scoreToPoint(95, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(4.0, GpaCalculator.scoreToPoint(90, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.7, GpaCalculator.scoreToPoint(85, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.3, GpaCalculator.scoreToPoint(82, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(3.0, GpaCalculator.scoreToPoint(78, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(1.0, GpaCalculator.scoreToPoint(60, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(0.0, GpaCalculator.scoreToPoint(59, GpaMode.ZZU_4_STEP), 0.001)
  }

  @Test
  fun linearScalesComputeCorrectly() {
    assertEquals(4.0, GpaCalculator.scoreToPoint(90, GpaMode.LINEAR_5), 0.001)
    assertEquals(5.0, GpaCalculator.scoreToPoint(100, GpaMode.LINEAR_5), 0.001)
    assertEquals(0.0, GpaCalculator.scoreToPoint(59, GpaMode.LINEAR_5), 0.001)

    assertEquals(3.6, GpaCalculator.scoreToPoint(90, GpaMode.LINEAR_4), 0.001)
    assertEquals(4.0, GpaCalculator.scoreToPoint(100, GpaMode.LINEAR_4), 0.001)
    assertEquals(0.0, GpaCalculator.scoreToPoint(55, GpaMode.LINEAR_4), 0.001)
  }

  @Test
  fun summarizeComputesSemesterAndCumulativeGpa() {
    val courses = listOf(
      GpaCourse("1", "数据结构", 4.0, 90), // 4.0 * 4 = 16.0
      GpaCourse("2", "大学物理", 2.0, 82), // 3.3 * 2 = 6.6
    )
    // Semester GPA = 22.6 / 6.0 = 3.7666 -> 3.77
    // With prior 10 credits at 3.50 (35.0): total = 57.6 / 16.0 = 3.60
    val summary = GpaCalculator.summarize(
      courses = courses,
      mode = GpaMode.ZZU_4_STEP,
      priorCredits = 10.0,
      priorGpa = 3.50,
    )
    assertEquals(3.77, summary.semesterGpa, 0.001)
    assertEquals(3.60, summary.cumulativeGpa, 0.001)
    assertEquals(6.0, summary.semesterCredits, 0.001)
    assertEquals(16.0, summary.totalCredits, 0.001)
  }
}
