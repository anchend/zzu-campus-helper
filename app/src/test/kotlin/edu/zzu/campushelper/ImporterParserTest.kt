package edu.zzu.campushelper

import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.MapShopImporter
import edu.zzu.campushelper.data.ZzuPortalImporter
import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.GpaCalculator
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.ui.CampusViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ImporterParserTest {
  @Test
  fun parsesZzuEamsTaskActivityHtml() {
    val sampleHtml = """
      <script>
        activity = new TaskActivity("101","王老师","202","数据结构与算法(CS201)","303","南核心教学楼2-204","011111111111111110000");
        index = 0 * unitCount + 0;
        table0.activities[index][table0.activities[index].length] = activity;
        index = 0 * unitCount + 1;
        table0.activities[index][table0.activities[index].length] = activity;
      </script>
    """.trimIndent()
    val courses = ZzuPortalImporter.parseCoursesFromTextOrHtml(sampleHtml)
    assertEquals(1, courses.size)
    assertEquals("数据结构与算法", courses[0].name)
    assertEquals("南核心教学楼2-204", courses[0].location)
    assertEquals(1, courses[0].dayOfWeek)
    assertEquals(1, courses[0].startPeriod)
    assertEquals(2, courses[0].endPeriod)
    assertEquals(1, courses[0].startWeek)
    assertEquals(16, courses[0].endWeek)
  }

  @Test
  fun parsesPastedGradesWithFiveLevelConversion() {
    val sample = """
      课程名称	学分	最终成绩
      数据结构与算法	4.0	91
      大学物理实验	1.5	优秀
      形势与政策	1.0	良好
    """.trimIndent()
    val grades = ZzuPortalImporter.parseGradesFromTextOrHtml(sample)
    assertEquals(3, grades.size)
    assertEquals(91, grades[0].score)
    assertEquals(4.0, grades[0].credit, 0.001)
    assertEquals(95, grades[1].score)
    assertEquals(85, grades[2].score)
  }

  @Test
  fun parsesShuweiEams5StudentTableVmsJson() {
    val sampleJson = """
      {
        "studentTableVms": [
          {
            "activities": [
              {
                "courseName": "数据结构与算法(CS201)",
                "room": "南核心教学楼 2-204",
                "teachers": ["王老师"],
                "weekday": 2,
                "startUnit": 3,
                "endUnit": 4,
                "weekIndexes": [1, 2, 3, 4, 16],
                "credits": 4.0
              },
              {
                "course": { "nameZh": "概率论与数理统计" },
                "room": { "nameZh": "北核心教学楼 1-302" },
                "teachers": [{ "nameZh": "李老师" }],
                "weekday": 4,
                "startUnit": 5,
                "endUnit": 6,
                "weekIndexes": [1, 15],
                "credit": 3.0
              }
            ]
          }
        ]
      }
    """.trimIndent()
    val courses = ZzuPortalImporter.parseCoursesFromTextOrHtml(sampleJson)
    assertEquals(2, courses.size)
    assertEquals("数据结构与算法", courses[0].name)
    assertEquals(2, courses[0].dayOfWeek)
    assertEquals(3, courses[0].startPeriod)
    assertEquals(4, courses[0].endPeriod)
    assertEquals(16, courses[0].endWeek)
    assertEquals("概率论与数理统计", courses[1].name)
    assertEquals("北核心教学楼 1-302", courses[1].location)
    assertEquals("李老师", courses[1].teacher)
  }

  @Test
  fun parsesRealZzuJwxtScreenshotBlocksAccurately() {
    val sampleFromRealScreenshot = """
      星期一
      大学物理实验A(Ⅰ)
      225042-001
      #1(2周)(1-4节) & 0、物理实验基本知识 人数:30/30
      第二通; 示例学院; 示例专业A202X级1-5班 人数:265/268
      面向对象原理与语言
      221099-001
      (2~16(双)周)(5-6节)主校区 南1-301 张明
      示例专业B202X级3班 人数:60/60
      星期五
      软件项目管理
      (55015-003)
      (1~2,5~10周)(1-2节)主校区 南3-108 陈思远
      示例专业B(实验班)202X级1班 人数:61/60
      离散数学
      (52006-01)
      (1~12周)(1-2节)主校区 南3-107 张明
      示例专业B(实验班)202X级1班 人数:62/60
    """.trimIndent()
    val courses = ZzuPortalImporter.parseZzuFormattedBlocks(sampleFromRealScreenshot)
    assertEquals(4, courses.size)

    // 1. 大学物理实验A(Ⅰ)
    assertEquals("大学物理实验A(Ⅰ)", courses[0].name)
    assertEquals(1, courses[0].dayOfWeek)
    assertEquals(1, courses[0].startPeriod)
    assertEquals(4, courses[0].endPeriod)
    assertEquals(2, courses[0].startWeek)
    assertEquals(2, courses[0].endWeek)
    assertEquals("0、物理实验基本知识", courses[0].location)

    // 2. 面向对象原理与语言（双周）
    assertEquals("面向对象原理与语言", courses[1].name)
    assertEquals(5, courses[1].startPeriod)
    assertEquals(6, courses[1].endPeriod)
    assertEquals(2, courses[1].startWeek)
    assertEquals(16, courses[1].endWeek)
    assertEquals(2, courses[1].weekParity)
    assertEquals("南1-301", courses[1].location)
    assertEquals("张明", courses[1].teacher)

    // 3 & 4. 同格双课：软件项目管理 + 离散数学
    assertEquals("软件项目管理", courses[2].name)
    assertEquals(5, courses[2].dayOfWeek)
    assertEquals(1, courses[2].startWeek)
    assertEquals(10, courses[2].endWeek)
    assertEquals("南3-108", courses[2].location)
    assertEquals("陈思远", courses[2].teacher)

    assertEquals("离散数学", courses[3].name)
    assertEquals(5, courses[3].dayOfWeek)
    assertEquals(1, courses[3].startWeek)
    assertEquals(12, courses[3].endWeek)
    assertEquals("南3-107", courses[3].location)
    assertEquals("张明", courses[3].teacher)
  }

  @Test
  fun parsesSharedCommercialStreetShops() {
    val share = """
      【蜜雪冰城(郑州大学荷园商业街店)】
      郑州大学主校区荷园东侧商业街 人均¥9
      https://surl.amap.com/example
    """.trimIndent()
    val shops = MapShopImporter.parseSharedShopsFromText(share)
    assertEquals(1, shops.size)
    assertTrue(shops[0].name.contains("蜜雪冰城"))
    assertEquals(CampusArea.COMMERCIAL_STREET, shops[0].area)
    assertEquals(9, shops[0].avgPrice)
  }

  @Test
  fun parsesDiscontinuousAndMixedParityWeeksAccurately() {
    assertEquals(listOf(1, 2, 3, 15, 16), ZzuScheduleMeta.parseActiveWeeks("1~3,15~16周"))
    assertEquals(listOf(1, 3, 5, 6, 8, 10, 12, 14, 16), ZzuScheduleMeta.parseActiveWeeks("1~5(单),6~16(双)周"))
    assertEquals(listOf(1, 3, 5, 7, 9, 11, 13, 14, 15), ZzuScheduleMeta.parseActiveWeeks("1~15(单),14周"))
    assertEquals(listOf(2, 4, 6, 8), ZzuScheduleMeta.parseActiveWeeks("1~8周(双)"))
    assertEquals(listOf(14), ZzuScheduleMeta.parseActiveWeeks("第14周"))

    // Legacy saved CourseItem (empty activeWeeks) should still use weeksLabel accurately
    val skippedWeek14 = CourseItem(
      id = "c1",
      name = "材料力学(I)",
      location = "北3_109",
      dayOfWeek = 2,
      startPeriod = 5,
      endPeriod = 6,
      startWeek = 1,
      endWeek = 16,
      weekParity = 0,
      weeksLabel = "1~13,15~16周",
    )
    assertFalse(skippedWeek14.isActiveInWeek(14))
    assertTrue(skippedWeek14.isActiveInWeek(13))
    assertTrue(skippedWeek14.isActiveInWeek(15))

    val mixedParity = CourseItem(
      id = "c2",
      name = "大学物理C(II)",
      location = "北2_102",
      dayOfWeek = 4,
      startPeriod = 3,
      endPeriod = 4,
      startWeek = 1,
      endWeek = 16,
      weekParity = 1, // Simulates old bug where global parity was forced to odd
      weeksLabel = "1~5(单),6~16(双)周",
    )
    assertTrue(mixedParity.isActiveInWeek(14))
    assertTrue(mixedParity.isActiveInWeek(3))
    assertFalse(mixedParity.isActiveInWeek(4))
  }

  @Test
  fun parsesScheduleDatumWithRescheduledWeeks() {
    val datumJson = """
      {
        "result": {
          "lessonList": [
            { "id": 101, "courseName": "材料力学(I)", "credits": 4.0, "teachers": ["张老师"] },
            { "id": 102, "courseName": "大学物理C(II)", "credits": 3.5, "teachers": ["李老师"] }
          ],
          "scheduleList": [
            { "lessonId": 101, "weekday": 2, "startUnit": 5, "endUnit": 6, "weekIndex": 13, "room": { "nameZh": "北3_109" } },
            { "lessonId": 101, "weekday": 2, "startUnit": 5, "endUnit": 6, "weekIndex": 15, "room": { "nameZh": "北3_109" } },
            { "lessonId": 101, "weekday": 5, "startUnit": 7, "endUnit": 8, "weekIndex": 14, "room": { "nameZh": "物_205" } },
            { "lessonId": 102, "weekday": 4, "startTime": 1010, "endTime": 1200, "weekIndex": 14, "room": { "nameZh": "北2_102" } }
          ]
        }
      }
    """.trimIndent()

    val courses = ZzuPortalImporter.parseCoursesFromTextOrHtml(datumJson)
    assertEquals(3, courses.size)

    val week14 = courses.filter { it.isActiveInWeek(14) }
    assertEquals(2, week14.size)
    assertTrue(week14.any { it.name == "材料力学(I)" && it.dayOfWeek == 5 && it.startPeriod == 7 && it.location == "物_205" })
    assertTrue(week14.any { it.name == "大学物理C(II)" && it.dayOfWeek == 4 && it.startPeriod == 3 && it.endPeriod == 4 && it.location == "北2_102" })
    assertFalse(week14.any { it.name == "材料力学(I)" && it.dayOfWeek == 2 })
  }

  @Test
  fun parsesMultipleAnchorsUnderSameCourseAndSpecialNames() {
    val cellBlocks = """
      星期三
      大学物理实验A(Ⅰ)
      225042-001
      #1(2周)(1-4节) & 0、物理实验基本知识
      #2(14周)(1-4节) & 8、惠斯通电桥(307)
      星期四
      大学物理C(II)
      （1~5(单),6~16(双)周）（3-4节）主校区 北2_102 王老师
      专业导论
      (14周)(9节)主校区 南1_102 赵老师
    """.trimIndent()

    val courses = ZzuPortalImporter.parseZzuFormattedBlocks(cellBlocks)
    assertEquals(4, courses.size)

    // Both lab batches under the same course heading must be kept
    assertEquals("大学物理实验A(Ⅰ)", courses[0].name)
    assertEquals(listOf(2), courses[0].activeWeeks)
    assertEquals("大学物理实验A(Ⅰ)", courses[1].name)
    assertEquals(listOf(14), courses[1].activeWeeks)
    assertEquals("8、惠斯通电桥(307)", courses[1].location)

    // Mixed parity with full-width parens must be active in week 14
    assertEquals("大学物理C(II)", courses[2].name)
    assertTrue(courses[2].isActiveInWeek(14))
    assertEquals("北2_102", courses[2].location)

    // Course containing "专业" + single period "(9节)" must not be dropped
    assertEquals("专业导论", courses[3].name)
    assertEquals(9, courses[3].startPeriod)
    assertEquals(9, courses[3].endPeriod)
    assertTrue(courses[3].isActiveInWeek(14))
  }

  @Test
  fun parsesExtractedCoursesResultPreservesDistinctWeeksInSameSlot() {
    val payloadJson = """
      {
        "source": "教务官方 JSON 接口（高精度）",
        "semesterStartDate": "2026-09-07",
        "items": [
          {
            "name": "材料力学(I)",
            "location": "北3_212",
            "teacher": "张老师",
            "dayOfWeek": 4,
            "startPeriod": 7,
            "endPeriod": 8,
            "startWeek": 1,
            "endWeek": 16,
            "weekParity": 0,
            "weeksLabel": "1-13,15-16周",
            "activeWeeks": [1,2,3,4,5,6,7,8,9,10,11,12,13,15,16]
          },
          {
            "name": "材料力学(I)",
            "location": "物_205",
            "teacher": "张老师",
            "dayOfWeek": 5,
            "startPeriod": 7,
            "endPeriod": 8,
            "startWeek": 14,
            "endWeek": 14,
            "weekParity": 0,
            "weeksLabel": "14周",
            "activeWeeks": [14]
          }
        ]
      }
    """.trimIndent()

    val res = ZzuPortalImporter.parseExtractedCoursesResult(payloadJson)
    assertEquals("2026-09-07", res.semesterStartDateIso)
    assertEquals(2, res.courses.size)
    assertFalse(res.courses[0].isActiveInWeek(14))
    assertTrue(res.courses[1].isActiveInWeek(14))
  }

  @Test
  fun parsesExactRealJwxtWrappedCellsAndMultiAnchorCourses() {
    val realCells = """
      星期一
      大学物理实验A(Ⅰ)
      225042-001
      #1 (4周) (1-4节) &2、示波器的使用 (30
      2) 人数:30/30
      第二组; 计算机学院: 人工智能2025级1-5班 人数:266/268
      珠宝玉石鉴赏
      081014-001
      (1~2周) (9-10节) 主校区 北4_401 刘振红
      (3~4周) (9-10节) 主校区 北4_401 刘垒
      (5~16周) (9-10节) 主校区 北4_401 王宇
      全校
      人数:200/200
      星期二
      体育 (III)
      491003-080
      (1~4,6~16周) (5-6节) 主校区 中心体育
      馆 李庆彪
      周二56节跆拳道
      人数:43/43
      《毛泽东思想和中国特色社会主义
      理论体系概论》
      391026-003
      (1~3,6~16周) (7-8节) 主校区 北2_104 袁婷
      婷
      人数:93/95
      星期四
      神奇的基因
      471003-001
      (1~3,17周) (9-10节) 主校区 北2_304 王琪
      (5~16周) (9-10节) 主校区 北2_304 陶玩
      全校
      人数:99/100
      星期五
      离散数学
      152006-011
      (1~2,5~14,16周) (5-6节) 主校区 北3_10
      5 李伦
      人数:62/60
    """.trimIndent()

    val courses = ZzuPortalImporter.parseZzuFormattedBlocks(realCells)
    assertEquals(9, courses.size)

    // 1. Wrapped "(30\n2)" lab room
    assertEquals("2、示波器的使用 (302)", courses[0].location)
    assertEquals(listOf(4), courses[0].activeWeeks)

    // 2-4. 珠宝玉石鉴赏 3 sibling anchors under 1 heading
    assertEquals("珠宝玉石鉴赏", courses[1].name)
    assertEquals("刘振红", courses[1].teacher)
    assertEquals("珠宝玉石鉴赏", courses[2].name)
    assertEquals("刘垒", courses[2].teacher)
    assertEquals("珠宝玉石鉴赏", courses[3].name)
    assertEquals("王宇", courses[3].teacher)

    // 5. Wrapped "中心体育\n馆 李庆彪" + discontinuous weeks skipping week 5
    assertEquals("中心体育馆", courses[4].location)
    assertEquals("李庆彪", courses[4].teacher)
    assertFalse(courses[4].isActiveInWeek(5))
    assertTrue(courses[4].isActiveInWeek(6))

    // 6. 2-line title + wrapped 1-char teacher "袁婷\n婷"
    assertEquals("《毛泽东思想和中国特色社会主义理论体系概论》", courses[5].name)
    assertEquals("袁婷婷", courses[5].teacher)
    assertEquals("北2_104", courses[5].location)

    // 7-8. 神奇的基因 2 anchors, first has discontinuous "1~3,17周"
    assertEquals(listOf(1, 2, 3, 17), courses[6].activeWeeks)
    assertFalse(courses[6].isActiveInWeek(14))
    assertTrue(courses[7].isActiveInWeek(14))

    // 9. Wrapped "北3_10\n5 李伦" + skips week 15
    assertEquals("北3_105", courses[8].location)
    assertEquals("李伦", courses[8].teacher)
    assertFalse(courses[8].isActiveInWeek(15))
    assertTrue(courses[8].isActiveInWeek(14))
  }

  @Test
  fun multiCampusCatalogAndSwitcherStateWorkAcrossAllFourCampuses() {
    val initial = CampusDefaults.createInitialState()
    assertEquals(ZzuCampus.MAIN, initial.selectedCampus)

    // Every ZZU campus must have real default spots & curated catalog matching its areas
    for (campus in ZzuCampus.entries) {
      val defaults = CampusDefaults.defaultCanteenSpotsFor(campus)
      val catalog = CampusDefaults.realCanteenWindowCatalog(campus)
      val areas = CampusArea.areasFor(campus)
      assertTrue("${campus.label} should have default spots", defaults.size >= 10)
      assertTrue("${campus.label} catalog should be >= defaults", catalog.size >= defaults.size)
      assertTrue("${campus.label} should have areas", areas.isNotEmpty())
      assertTrue(defaults.all { it.resolvedCampus() == campus && it.area in areas })
      assertTrue(catalog.all { it.resolvedCampus() == campus && it.campus == campus && it.area in areas })
    }

    // ViewModel campus switching & scoped restore defaults
    val vm = CampusViewModel(store = null, initialState = initial)
    vm.setSelectedCampus(ZzuCampus.NORTH)
    assertEquals(ZzuCampus.NORTH, vm.state.value.selectedCampus)

    val northBefore = vm.state.value.canteenSpots.filter { it.resolvedCampus() == ZzuCampus.NORTH }
    val removedNorth = northBefore.first()
    vm.deleteCanteenSpot(removedNorth.id)
    assertFalse(vm.state.value.canteenSpots.any { it.id == removedNorth.id })

    vm.restoreDefaultCanteenSpots(ZzuCampus.NORTH)
    assertTrue(vm.state.value.canteenSpots.any { it.name == removedNorth.name && it.resolvedCampus() == ZzuCampus.NORTH })
  }

  @Test
  fun mapShopImporterDetectsOtherZzuCampusesFromSharedText() {
    val southShare = """
      【老郑大东苑烩面馆】
      郑州大学南校区东苑餐厅一楼 人均¥13
      https://surl.amap.com/south-example
    """.trimIndent()
    val southShops = MapShopImporter.parseSharedShopsFromText(southShare, defaultCampus = ZzuCampus.MAIN)
    assertEquals(1, southShops.size)
    assertEquals(ZzuCampus.SOUTH, southShops[0].resolvedCampus())
    assertEquals(CampusArea.SOUTH_DONGYUAN, southShops[0].area)

    val northShare = """
      学一食堂手工蒸面  北校区学一食堂  11元
      正弘城霸王茶姬  正弘城1楼  18元
    """.trimIndent()
    val northShops = MapShopImporter.parseSharedShopsFromText(northShare, defaultCampus = ZzuCampus.MAIN)
    assertEquals(2, northShops.size)
    assertEquals(ZzuCampus.NORTH, northShops[0].resolvedCampus())
    assertEquals(CampusArea.NORTH_XUEYI, northShops[0].area)
    assertEquals(ZzuCampus.NORTH, northShops[1].resolvedCampus())
    assertEquals(CampusArea.NORTH_OFF_CAMPUS, northShops[1].area)

    val eastShare = "康复前街热干面  东校区医学院门口  10元"
    val eastShops = MapShopImporter.parseSharedShopsFromText(eastShare, defaultCampus = ZzuCampus.MAIN)
    assertEquals(1, eastShops.size)
    assertEquals(ZzuCampus.EAST, eastShops[0].resolvedCampus())
    assertEquals(CampusArea.EAST_OFF_CAMPUS, eastShops[0].area)
  }

  @Test
  fun computesZzu2024OfficialGpaTableAndSummariesAccurately() {
    val expected = listOf(
      100 to 4.0,
      95 to 4.0,
      90 to 4.0,
      89 to 3.7,
      85 to 3.7,
      84 to 3.2,
      80 to 3.2,
      79 to 2.7,
      75 to 2.7,
      74 to 2.2,
      70 to 2.2,
      69 to 1.7,
      65 to 1.7,
      64 to 1.2,
      60 to 1.2,
      59 to 0.0,
      0 to 0.0,
    )
    for ((score, gp) in expected) {
      assertEquals("Score $score should map to $gp", gp, GpaCalculator.scoreToPoint(score, GpaMode.ZZU_4_STEP), 0.0001)
    }

    // Next bracket hints must follow 2024 official thresholds (60/65/70/75/80/85/90)
    assertEquals("再提 1 分冲到 3.2 档！", GpaCalculator.nextZzuBracketHint(79, GpaMode.ZZU_4_STEP))
    assertEquals("再提 2 分冲到 2.2 档！", GpaCalculator.nextZzuBracketHint(68, GpaMode.ZZU_4_STEP))
    assertEquals("再提 3 分冲到 1.2 档！", GpaCalculator.nextZzuBracketHint(57, GpaMode.ZZU_4_STEP))
    assertNull(GpaCalculator.nextZzuBracketHint(80, GpaMode.ZZU_4_STEP))
    assertNull(GpaCalculator.nextZzuBracketHint(90, GpaMode.ZZU_4_STEP))

    // Weighted GPA summary including 0.25 credit & high-credit course
    val courses = listOf(
      GpaCourse("1", "高等数学", 4.0, 84), // 3.2 * 4 = 12.8
      GpaCourse("2", "大学英语", 2.0, 74), // 2.2 * 2 = 4.4
      GpaCourse("3", "形势与政策", 0.25, 95), // 4.0 * 0.25 = 1.0
      GpaCourse("4", "概率论", 2.0, 62), // 1.2 * 2 = 2.4
    )
    val summary = GpaCalculator.summarize(courses, GpaMode.ZZU_4_STEP, priorCredits = 0.0, priorGpa = 0.0)
    // Total points = 20.6, total credits = 8.25 -> 2.4969... -> 2.50
    assertEquals(8.25, summary.semesterCredits, 0.001)
    assertEquals(2.50, summary.semesterGpa, 0.001)
    assertEquals("0.25", GpaCalculator.formatCredit(0.25))
    assertEquals("4.0", GpaCalculator.formatCredit(4.0))
  }

  @Test
  fun parsesZzu2024FiveLevelAndThreeLevelGradesWithoutFalsePassOnFailed() {
    val sample = """
      课程名称	学分	最终成绩
      毛泽东思想概论	3.0	优
      大学物理实验	1.5	良
      工程训练	1.0	中
      军训	0.5	及格
      高等数学	4.0	不及格
      毕业设计	14.0	通过
      专业实习	2.0	不通过
      创新创业实践	0.25	E
    """.trimIndent()
    val grades = ZzuPortalImporter.parseGradesFromTextOrHtml(sample)
    assertEquals(8, grades.size)
    assertEquals(95, grades[0].score)
    assertEquals(85, grades[1].score)
    assertEquals(75, grades[2].score)
    assertEquals(65, grades[3].score)
    assertEquals(0, grades[4].score) // 不及格 must be 0, NEVER 65!
    assertEquals(14.0, grades[5].credit, 0.001)
    assertEquals(80, grades[5].score) // 通过 -> 80 -> 3.2 GP
    assertEquals(3.2, GpaCalculator.scoreToPoint(grades[5].score, GpaMode.ZZU_4_STEP), 0.001)
    assertEquals(0, grades[6].score) // 不通过 -> 0
    assertEquals(0.25, grades[7].credit, 0.001)
    assertEquals(0, grades[7].score) // E -> 0
  }

  @Test
  fun weekDatesAlwaysAlignToMondayEvenForNonMondayInput() {
    // 2026-09-09 is a Wednesday; weekDates must snap to Monday 2026-09-07
    val dates = ZzuScheduleMeta.weekDates("2026-09-09", 1)!!
    assertEquals(7, dates.size)
    assertEquals(DayOfWeek.MONDAY, dates.first().dayOfWeek)
    assertEquals("2026-09-07", dates.first().toString())
    assertEquals("2026-09-13", dates.last().toString())
  }

  @Test
  fun importedGradesAreLockedAndNonGpaElectivesAreExcludedFromGpa() {
    val sample = """
      课程名称	课程性质	学分	最终成绩	绩点
      数据结构与算法	必修	4.0	90	4.0
      珠宝玉石鉴赏	通识选修	2.0	88	-
      电影音乐赏析	公选	1.5	通过	0
      大学英语	必修	2.0	84	3.2
    """.trimIndent()
    val grades = ZzuPortalImporter.parseGradesFromTextOrHtml(sample)
    assertEquals(4, grades.size)

    // All imported grades must be locked by default so sliders cannot alter them accidentally
    assertTrue(grades.all { it.isLocked })
    assertTrue(grades[0].countInGpa)
    assertFalse(grades[1].countInGpa) // 通识选修 with "-" GPA
    assertFalse(grades[2].countInGpa) // 公选 with 0 GPA despite passing
    assertTrue(grades[3].countInGpa)

    // Summary must exclude non-GPA electives from GPA numerator & denominator
    val summary = GpaCalculator.summarize(grades, GpaMode.ZZU_4_STEP, priorCredits = 0.0, priorGpa = 0.0)
    // Only 数据结构(4.0 * 4.0 = 16.0) + 大学英语(2.0 * 3.2 = 6.4) -> 22.4 / 6.0 = 3.733 -> 3.73
    assertEquals(9.5, summary.semesterCredits, 0.001)
    assertEquals(6.0, summary.gpaCredits, 0.001)
    assertEquals(2, summary.excludedCourseCount)
    assertEquals(3.73, summary.semesterGpa, 0.001)

    // ViewModel must block slider score edits on locked courses until explicitly unlocked
    val vm = CampusViewModel(
      store = null,
      initialState = CampusDefaults.createInitialState().copy(gpaCourses = grades),
    )
    val lockedId = grades[0].id
    vm.updateGpaCourseScore(lockedId, 60)
    assertEquals(90, vm.state.value.gpaCourses.first { it.id == lockedId }.score)

    vm.toggleGpaCourseLocked(lockedId)
    vm.updateGpaCourseScore(lockedId, 85)
    assertEquals(85, vm.state.value.gpaCourses.first { it.id == lockedId }.score)

    // Toggling countInGpa immediately updates excluded state
    val electiveId = grades[1].id
    vm.toggleGpaCourseCountInGpa(electiveId)
    assertTrue(vm.state.value.gpaCourses.first { it.id == electiveId }.countInGpa)
  }
}
