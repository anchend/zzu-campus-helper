package edu.zzu.campushelper

import edu.zzu.campushelper.data.MapShopImporter
import edu.zzu.campushelper.data.ZzuPortalImporter
import edu.zzu.campushelper.model.CampusArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
