package edu.zzu.campushelper.data

import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import edu.zzu.campushelper.model.ZzuCampus
import java.time.LocalDate

object CampusDefaults {
  fun createInitialState(today: LocalDate = LocalDate.now()): CampusDataState = CampusDataState(
    currentWeek = 15,
    courses = defaultCourses(),
    ddls = defaultDdls(today),
    gpaCourses = defaultGpaCourses(),
    gpaMode = GpaMode.ZZU_4_STEP,
    priorCredits = 42.0,
    priorGpa = 3.45,
    canteenSpots = defaultCanteenSpots(),
    recentDraws = emptyList(),
  )

  fun defaultCourses(): List<CourseItem> = listOf(
    CourseItem(
      id = "c1",
      name = "数据结构与算法",
      location = "南核心教学楼 2-204",
      teacher = "王老师",
      dayOfWeek = 1,
      startPeriod = 1,
      endPeriod = 2,
      startWeek = 1,
      endWeek = 16,
      credit = 4.0,
      colorIndex = 0,
    ),
    CourseItem(
      id = "c2",
      name = "概率论与数理统计",
      location = "北核心教学楼 1-302",
      teacher = "李老师",
      dayOfWeek = 1,
      startPeriod = 5,
      endPeriod = 6,
      startWeek = 1,
      endWeek = 16,
      credit = 3.0,
      colorIndex = 1,
    ),
    CourseItem(
      id = "c3",
      name = "大学物理（下）",
      location = "中核心教学楼 3-105",
      teacher = "张老师",
      dayOfWeek = 2,
      startPeriod = 3,
      endPeriod = 4,
      startWeek = 1,
      endWeek = 16,
      credit = 3.5,
      colorIndex = 2,
    ),
    CourseItem(
      id = "c4",
      name = "离散数学",
      location = "南核心教学楼 1-408",
      teacher = "刘老师",
      dayOfWeek = 3,
      startPeriod = 1,
      endPeriod = 2,
      startWeek = 1,
      endWeek = 16,
      credit = 3.0,
      colorIndex = 3,
    ),
    CourseItem(
      id = "c5",
      name = "数据结构实验",
      location = "信息工程学院楼 406",
      teacher = "王老师",
      dayOfWeek = 3,
      startPeriod = 7,
      endPeriod = 8,
      startWeek = 4,
      endWeek = 16,
      credit = 1.0,
      colorIndex = 4,
    ),
    CourseItem(
      id = "c6",
      name = "大学英语（三）",
      location = "北核心教学楼 2-201",
      teacher = "陈老师",
      dayOfWeek = 4,
      startPeriod = 3,
      endPeriod = 4,
      startWeek = 1,
      endWeek = 16,
      credit = 2.0,
      colorIndex = 5,
    ),
    CourseItem(
      id = "c7",
      name = "大学体育（羽毛球）",
      location = "中心体育馆 2楼",
      teacher = "赵老师",
      dayOfWeek = 5,
      startPeriod = 5,
      endPeriod = 6,
      startWeek = 1,
      endWeek = 16,
      credit = 1.0,
      colorIndex = 2,
    ),
  )

  fun defaultDdls(today: LocalDate = LocalDate.now()): List<DdlItem> = listOf(
    DdlItem(
      id = "d1",
      title = "数据结构二叉树课设报告",
      courseName = "数据结构与算法",
      category = DdlCategory.LAB,
      dueDateIso = today.plusDays(2).toString(),
      note = "提交源码压缩包与 PDF 实验报告到学习通",
    ),
    DdlItem(
      id = "d2",
      title = "大学物理迈克尔逊干涉数据处理",
      courseName = "大学物理（下）",
      category = DdlCategory.HOMEWORK,
      dueDateIso = today.plusDays(4).toString(),
      note = "附不确定度推导过程",
    ),
    DdlItem(
      id = "d3",
      title = "全国大学英语六级（CET-6）",
      courseName = "英语考证",
      category = DdlCategory.COMPETITION,
      dueDateIso = today.plusDays(6).toString(),
      note = "记得提前打印准考证、检查调频耳机电池",
    ),
    DdlItem(
      id = "d4",
      title = "概率论与数理统计期末考试",
      courseName = "概率论与数理统计",
      category = DdlCategory.EXAM,
      dueDateIso = today.plusDays(14).toString(),
      note = "重点复习大数定律、区间估计与假设检验",
    ),
  )

  fun defaultGpaCourses(): List<GpaCourse> = listOf(
    GpaCourse("g1", "数据结构与算法", 4.0, 88),
    GpaCourse("g2", "大学物理（下）", 3.5, 83),
    GpaCourse("g3", "概率论与数理统计", 3.0, 86),
    GpaCourse("g4", "离散数学", 3.0, 91),
    GpaCourse("g5", "大学英语（三）", 2.0, 85),
    GpaCourse("g6", "大学体育", 1.0, 92),
  )

  fun defaultCanteenSpots(): List<CanteenSpot> =
    ZzuCampus.entries.flatMap { defaultCanteenSpotsFor(it) }

  fun defaultCanteenSpotsFor(campus: ZzuCampus): List<CanteenSpot> = when (campus) {
    ZzuCampus.MAIN -> mainCampusCanteenCatalog().take(14)
    ZzuCampus.SOUTH -> southCampusCanteenCatalog().take(10)
    ZzuCampus.NORTH -> northCampusCanteenCatalog().take(10)
    ZzuCampus.EAST -> eastCampusCanteenCatalog().take(10)
  }

  /**
   * 郑州大学全校区真实食堂楼层窗口 + 商业街与周边精选库
   */
  fun realCanteenWindowCatalog(campus: ZzuCampus? = null): List<CanteenSpot> = when (campus) {
    ZzuCampus.MAIN -> mainCampusCanteenCatalog()
    ZzuCampus.SOUTH -> southCampusCanteenCatalog()
    ZzuCampus.NORTH -> northCampusCanteenCatalog()
    ZzuCampus.EAST -> eastCampusCanteenCatalog()
    null -> mainCampusCanteenCatalog() +
      southCampusCanteenCatalog() +
      northCampusCanteenCatalog() +
      eastCampusCanteenCatalog()
  }

  /**
   * 郑州大学主校区（科学大道 100 号）真实食堂楼层窗口 + 商业街与周边精选库
   */
  private fun mainCampusCanteenCatalog(): List<CanteenSpot> = listOf(
    // --- 柳园（聚英园 / 风华园）---
    CanteenSpot(
      id = "win_ly_jyy_1",
      name = "聚英园 · 广式煲仔饭窗口",
      area = CampusArea.LIUYUAN,
      signatureDishes = "腊味双拼煲仔饭、豉汁排骨煲仔饭（锅巴香脆）",
      avgPrice = 15,
      locationHint = "柳园聚英园餐厅，靠近南门与南操场",
      windowInfo = "聚英园 · 特色饭档",
    ),
    CanteenSpot(
      id = "win_ly_jyy_2",
      name = "聚英园 · 爆肚水晶粉窗口",
      area = CampusArea.LIUYUAN,
      signatureDishes = "麻辣爆肚水晶粉、牛肚宽粉",
      avgPrice = 15,
      locationHint = "聚英园人气窗口，重口味解馋必点",
      windowInfo = "聚英园 · 粉面档",
    ),
    CanteenSpot(
      id = "win_ly_jyy_3",
      name = "聚英园三楼 · 地方风味小炒",
      area = CampusArea.LIUYUAN,
      signatureDishes = "小炒黄牛肉、干锅菜花、自选盖浇饭",
      avgPrice = 18,
      locationHint = "聚英园三楼，适合和室友拼菜改善伙食",
      windowInfo = "聚英园 · 三楼",
    ),
    CanteenSpot(
      id = "win_ly_fhy_1",
      name = "风华园 · 脆皮烤鸭饭窗口",
      area = CampusArea.LIUYUAN,
      signatureDishes = "秘制脆皮烤鸭饭、叉烧双拼饭",
      avgPrice = 14,
      locationHint = "柳园风华园餐厅，出餐快性价比极高",
      windowInfo = "风华园 · 烧腊档",
    ),
    CanteenSpot(
      id = "win_ly_fhy_2",
      name = "风华园 · 酱香麻辣拌/麻辣烫",
      area = CampusArea.LIUYUAN,
      signatureDishes = "麻酱麻辣拌、骨汤麻辣烫（自选称重）",
      avgPrice = 16,
      locationHint = "风华园热门窗口，麻酱浓郁超下饭",
      windowInfo = "风华园 · 自选档",
    ),
    // --- 荷园（匆匆那年 / 荷一 / 荷二 / 清真）---
    CanteenSpot(
      id = "win_hy_ccnn",
      name = "荷园 · 匆匆那年网红餐厅",
      area = CampusArea.HEYUAN,
      signatureDishes = "招牌铁板套餐、黑椒意面、风味盖饭",
      avgPrice = 19,
      locationHint = "荷园生活区核心位置，环境颜值超高",
      windowInfo = "荷园 · 匆匆那年",
    ),
    CanteenSpot(
      id = "win_hy_1",
      name = "荷园一餐厅 · 桂林米粉/广东肠粉",
      area = CampusArea.HEYUAN,
      signatureDishes = "招牌卤菜桂林米粉、鸡蛋瘦肉肠粉、江西瓦罐汤",
      avgPrice = 12,
      locationHint = "荷园一楼，南核下课步行约 5 分钟",
      windowInfo = "荷园一楼 · 南方风味",
    ),
    CanteenSpot(
      id = "win_hy_2",
      name = "荷园二餐厅 · 铁板烤盘饭/石锅拌饭",
      area = CampusArea.HEYUAN,
      signatureDishes = "黑椒鸡排烤盘饭、肥牛石锅拌饭",
      avgPrice = 15,
      locationHint = "荷园二楼，中午赶课出餐快",
      windowInfo = "荷园二楼 · 铁板档",
    ),
    CanteenSpot(
      id = "win_hy_qz",
      name = "荷园清真餐厅 · 新疆大盘鸡拌面",
      area = CampusArea.HEYUAN,
      signatureDishes = "大盘鸡皮带面、羊肉手抓饭、烤包子",
      avgPrice = 16,
      locationHint = "荷园清真餐厅，分量扎实超划算",
      windowInfo = "荷园 · 清真档",
    ),
    // --- 菊园（秋穗园）---
    CanteenSpot(
      id = "win_jy_qsy_3",
      name = "秋穗园三楼 · 旋转小火锅",
      area = CampusArea.JUYUAN,
      signatureDishes = "番茄/牛油一人食小火锅、肥牛卷、响铃卷",
      avgPrice = 24,
      locationHint = "菊园秋穗园三楼，天冷与室友小聚首选",
      windowInfo = "秋穗园 · 三楼",
    ),
    CanteenSpot(
      id = "win_jy_qsy_1",
      name = "秋穗园一楼 · 河南羊肉烩面",
      area = CampusArea.JUYUAN,
      signatureDishes = "滋补羊肉烩面、糖蒜、牛肉拉面",
      avgPrice = 13,
      locationHint = "紧邻南核/中核教学区，下课最近",
      windowInfo = "秋穗园 · 一楼面食",
    ),
    CanteenSpot(
      id = "win_jy_qsy_2",
      name = "秋穗园二楼 · 川香干锅/脆皮鸡饭",
      area = CampusArea.JUYUAN,
      signatureDishes = "麻辣干锅鸡翅、甘梅脆皮鸡拌饭",
      avgPrice = 15,
      locationHint = "秋穗园二楼，口味浓郁下饭",
      windowInfo = "秋穗园 · 二楼风味",
    ),
    CanteenSpot(
      id = "win_jy_qsy_bf",
      name = "秋穗园一楼 · 早八胡辣汤/包子铺",
      area = CampusArea.JUYUAN,
      signatureDishes = "逍遥镇胡辣汤、水煎包、豆浆油条",
      avgPrice = 7,
      locationHint = "南核早八前必经，5 分钟搞定早餐",
      windowInfo = "秋穗园 · 一楼早餐",
    ),
    // --- 松园（竞舸园）---
    CanteenSpot(
      id = "win_sy_jgy_1",
      name = "竞舸园一楼 · 牛肉拉面/刀削面",
      area = CampusArea.SONGYUAN,
      signatureDishes = "兰州牛肉拉面、番茄鸡蛋刀削面、卤蛋",
      avgPrice = 12,
      locationHint = "北核与工科楼下课最近，面量超足",
      windowInfo = "竞舸园 · 一楼面食",
    ),
    CanteenSpot(
      id = "win_sy_jgy_2",
      name = "竞舸园二楼 · 隆江猪脚饭/米线",
      area = CampusArea.SONGYUAN,
      signatureDishes = "隆江猪脚饭、金汤肥牛米线、营养套饭",
      avgPrice = 15,
      locationHint = "靠近北区快递点与北操场，夜跑后顺路",
      windowInfo = "竞舸园 · 二楼特色",
    ),
    // --- 校内商业街 ---
    CanteenSpot(
      id = "win_cs_mixue",
      name = "荷园商业街 · 蜜雪冰城",
      area = CampusArea.COMMERCIAL_STREET,
      signatureDishes = "冰鲜柠檬水、满杯百香果、摩天脆脆",
      avgPrice = 8,
      locationHint = "荷园东侧南北商业街，下课人手一杯",
      windowInfo = "荷园东侧商业街",
    ),
    CanteenSpot(
      id = "win_cs_tastien",
      name = "荷园商业街 · 塔斯汀中国汉堡",
      area = CampusArea.COMMERCIAL_STREET,
      signatureDishes = "香辣鸡腿中国汉堡、藤椒鸡块、粗薯",
      avgPrice = 20,
      locationHint = "荷园商业街热门快餐，换口味首选",
      windowInfo = "荷园东侧商业街",
    ),
    CanteenSpot(
      id = "win_cs_snacks",
      name = "荷园商业街 · 鸡蛋灌饼/烤冷面摊",
      area = CampusArea.COMMERCIAL_STREET,
      signatureDishes = "加肠鸡蛋灌饼、烤冷面、肉夹馍、炒酸奶",
      avgPrice = 11,
      locationHint = "晚自习回寝路过荷园商业街必买夜宵",
      windowInfo = "荷园商业街小吃",
    ),
    CanteenSpot(
      id = "win_cs_kfc",
      name = "柳园南门商圈 · 肯德基 / 瑞幸咖啡",
      area = CampusArea.COMMERCIAL_STREET,
      signatureDishes = "生椰拿铁、疯狂星期四套餐、葡式蛋挞",
      avgPrice = 22,
      locationHint = "柳园南门枢纽商圈，早八提神 & 周末小聚",
      windowInfo = "柳园南门商圈",
    ),
    CanteenSpot(
      id = "win_cs_bbq",
      name = "菊园西北角 · 校内夜宵烧烤摊",
      area = CampusArea.COMMERCIAL_STREET,
      signatureDishes = "羊肉串、烤面筋、锡纸金针菇、烤茄子",
      avgPrice = 26,
      locationHint = "菊园西北角校内宝藏夜宵摊",
      windowInfo = "菊园西北角",
    ),
    // --- 校外周边 ---
    CanteenSpot(
      id = "win_oc_jxj",
      name = "西门聚贤街 · 校外风味小吃街",
      area = CampusArea.OFF_CAMPUS,
      signatureDishes = "胡辣汤、螺蛳粉、地道河南烧烤、川菜小馆",
      avgPrice = 22,
      locationHint = "出主校区西门即达，顺便眉湖散步",
      windowInfo = "西门外聚贤街",
    ),
    CanteenSpot(
      id = "win_oc_zhh",
      name = "高新区正弘汇 · 聚餐与霸王茶姬",
      area = CampusArea.OFF_CAMPUS,
      signatureDishes = "霸王茶姬伯牙绝弦、烤肉自助、日料火锅",
      avgPrice = 55,
      locationHint = "高新区地标商圈，周末出校逛街聚餐",
      windowInfo = "高新区正弘汇",
      campus = ZzuCampus.MAIN,
    ),
  )

  /**
   * 郑州大学南校区（大学北路 75 号 · 原老郑大）真实食堂与大学路商圈精选库
   */
  private fun southCampusCanteenCatalog(): List<CanteenSpot> = listOf(
    // --- 东苑餐厅 ---
    CanteenSpot(
      id = "win_sc_dy_1",
      name = "东苑一楼 · 河南老式烩面/拉面",
      area = CampusArea.SOUTH_DONGYUAN,
      signatureDishes = "滋补羊肉烩面、手工牛肉拉面、卤蛋糖蒜",
      avgPrice = 12,
      locationHint = "南校区东苑餐厅一楼，老郑大经典面食档",
      windowInfo = "东苑 · 一楼面食",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_dy_2",
      name = "东苑二楼 · 自选小炒/称重快餐",
      area = CampusArea.SOUTH_DONGYUAN,
      signatureDishes = "农家小炒肉、干锅千叶豆腐、番茄炒蛋",
      avgPrice = 14,
      locationHint = "东苑餐厅二楼自选区，菜品丰富出餐快",
      windowInfo = "东苑 · 二楼自选",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_dy_3",
      name = "东苑餐厅 · 铁板烤盘饭/石锅拌饭",
      area = CampusArea.SOUTH_DONGYUAN,
      signatureDishes = "黑椒鸡排烤盘饭、肥牛芝士石锅拌饭",
      avgPrice = 15,
      locationHint = "东苑特色窗口，午饭热门不踩雷",
      windowInfo = "东苑 · 铁板档",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_dy_bf",
      name = "东苑一楼 · 早八胡辣汤/水煎包",
      area = CampusArea.SOUTH_DONGYUAN,
      signatureDishes = "逍遥镇胡辣汤、韭菜水煎包、现磨豆浆油条",
      avgPrice = 7,
      locationHint = "早八必经早餐窗口，热乎管饱",
      windowInfo = "东苑 · 一楼早餐",
      campus = ZzuCampus.SOUTH,
    ),
    // --- 园中苑 ---
    CanteenSpot(
      id = "win_sc_yzy_1",
      name = "园中苑 · 砂锅刀削面/土豆粉",
      area = CampusArea.SOUTH_YUANZHONGYUAN,
      signatureDishes = "三鲜砂锅刀削面、番茄肥牛砂锅土豆粉",
      avgPrice = 13,
      locationHint = "南校区园中苑餐厅，汤浓暖胃性价比高",
      windowInfo = "园中苑 · 砂锅档",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_yzy_2",
      name = "园中苑 · 脆皮烤鸭/烧腊双拼饭",
      area = CampusArea.SOUTH_YUANZHONGYUAN,
      signatureDishes = "广式脆皮烤鸭饭、蜜汁叉烧双拼饭",
      avgPrice = 15,
      locationHint = "园中苑人气米饭窗口，配菜清爽",
      windowInfo = "园中苑 · 烧腊档",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_yzy_3",
      name = "园中苑 · 麻辣香锅/川味冒菜",
      area = CampusArea.SOUTH_YUANZHONGYUAN,
      signatureDishes = "自选麻辣香锅、红油牛肉冒菜、小酥肉",
      avgPrice = 18,
      locationHint = "适合和室友拼锅改善伙食，重口味超下饭",
      windowInfo = "园中苑 · 川味档",
      campus = ZzuCampus.SOUTH,
    ),
    // --- 学苑/清真 ---
    CanteenSpot(
      id = "win_sc_xy_1",
      name = "学苑清真 · 新疆大盘鸡拌面",
      area = CampusArea.SOUTH_XUEYUAN,
      signatureDishes = "大盘鸡皮带面、羊肉手抓饭、现烤馕饼",
      avgPrice = 16,
      locationHint = "南校区学苑清真风味窗口，分量扎实",
      windowInfo = "学苑 · 清真档",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_xy_2",
      name = "学苑餐厅 · 黄焖鸡米饭/盖浇饭",
      area = CampusArea.SOUTH_XUEYUAN,
      signatureDishes = "招牌黄焖鸡米饭、鱼香肉丝盖饭、免费加饭",
      avgPrice = 14,
      locationHint = "学苑日常干饭主力，经济实惠出餐稳",
      windowInfo = "学苑 · 盖饭档",
      campus = ZzuCampus.SOUTH,
    ),
    // --- 大学路商圈 ---
    CanteenSpot(
      id = "win_sc_oc_1",
      name = "桃源路校门 · 鸡蛋灌饼/老式炸串",
      area = CampusArea.SOUTH_OFF_CAMPUS,
      signatureDishes = "加肠鸡蛋灌饼、烤冷面、老郑州炸串、肉夹馍",
      avgPrice = 12,
      locationHint = "出南校区门口即达，晚自习解馋夜宵首选",
      windowInfo = "桃源路小吃",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_oc_2",
      name = "郑大市场/康宁街 · 烟火风味小馆",
      area = CampusArea.SOUTH_OFF_CAMPUS,
      signatureDishes = "柳州螺蛳粉、武汉热干面、家常川菜小炒",
      avgPrice = 20,
      locationHint = "南校区周边经典老店聚集地，烟火气十足",
      windowInfo = "康宁街周边",
      campus = ZzuCampus.SOUTH,
    ),
    CanteenSpot(
      id = "win_sc_oc_3",
      name = "大学路二七商圈 · 茶饮咖啡与聚餐",
      area = CampusArea.SOUTH_OFF_CAMPUS,
      signatureDishes = "蜜雪冰城、瑞幸咖啡、海底捞/烤肉聚餐",
      avgPrice = 38,
      locationHint = "紧邻市区核心商圈，周末逛街聚会超方便",
      windowInfo = "大学路商圈",
      campus = ZzuCampus.SOUTH,
    ),
  )

  /**
   * 郑州大学北校区（文化路 97 号 · 原郑州工业大学）真实食堂与文化路商圈精选库
   */
  private fun northCampusCanteenCatalog(): List<CanteenSpot> = listOf(
    // --- 学一食堂 ---
    CanteenSpot(
      id = "win_nc_x1_1",
      name = "学一食堂 · 老郑工手工蒸面/手擀面",
      area = CampusArea.NORTH_XUEYI,
      signatureDishes = "卤肉豆角蒸面、番茄鸡蛋手擀面、葱油饼",
      avgPrice = 11,
      locationHint = "北校区老牌人气窗口，面条筋道碳水管饱",
      windowInfo = "学一 · 经典面食",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_x1_2",
      name = "学一食堂 · 实惠大伙炒菜窗口",
      area = CampusArea.NORTH_XUEYI,
      signatureDishes = "木须肉、宫保鸡丁、青椒土豆丝、红烧肉",
      avgPrice = 12,
      locationHint = "学一日常干饭主力，价格亲民分量足",
      windowInfo = "学一 · 大伙快餐",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_x1_bf",
      name = "学一食堂 · 牛肉馅饼/胡辣汤早餐",
      area = CampusArea.NORTH_XUEYI,
      signatureDishes = "现烙牛肉馅饼、油馍头、胡辣汤、八宝粥",
      avgPrice = 7,
      locationHint = "北校区早八同学必打卡早餐档",
      windowInfo = "学一 · 早点档",
      campus = ZzuCampus.NORTH,
    ),
    // --- 学二食堂 ---
    CanteenSpot(
      id = "win_nc_x2_1",
      name = "学二食堂 · 烤肉拌饭/铁板炒饭",
      area = CampusArea.NORTH_XUEER,
      signatureDishes = "脆皮鸡烤肉拌饭、黑椒牛柳铁板饭",
      avgPrice = 14,
      locationHint = "学二热门米饭窗口，下课赶时间首选",
      windowInfo = "学二 · 铁板烤肉",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_x2_2",
      name = "学二食堂 · 川湘风味小炒/干锅",
      area = CampusArea.NORTH_XUEER,
      signatureDishes = "小炒黄牛肉、干锅花菜、水煮肉片",
      avgPrice = 17,
      locationHint = "重口味下饭专区，和室友拼菜很划算",
      windowInfo = "学二 · 风味小炒",
      campus = ZzuCampus.NORTH,
    ),
    // --- 学三/清真 ---
    CanteenSpot(
      id = "win_nc_x3_1",
      name = "学三清真 · 兰州牛肉拉面/大盘鸡",
      area = CampusArea.NORTH_XUESAN_HALAL,
      signatureDishes = "清真牛肉拉面、新疆大盘鸡拌面、手抓饭",
      avgPrice = 15,
      locationHint = "北校区清真风味档口，汤清肉香分量足",
      windowInfo = "学三 · 清真档",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_x3_2",
      name = "学三食堂 · 江西瓦罐汤/过桥米线",
      area = CampusArea.NORTH_XUESAN_HALAL,
      signatureDishes = "排骨玉米瓦罐汤、番茄肥牛米线、卤肉饭",
      avgPrice = 14,
      locationHint = "天冷喝汤首选，暖心清淡不油腻",
      windowInfo = "学三 · 汤粉档",
      campus = ZzuCampus.NORTH,
    ),
    // --- 美食广场 ---
    CanteenSpot(
      id = "win_nc_fp_1",
      name = "北区美食广场 · 麻酱麻辣拌/麻辣烫",
      area = CampusArea.NORTH_FOOD_PLAZA,
      signatureDishes = "黏糊麻酱麻辣拌、骨汤麻辣烫（自选称重）",
      avgPrice = 16,
      locationHint = "美食广场高人气档口，麻酱香浓",
      windowInfo = "美食广场 · 麻辣拌",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_fp_2",
      name = "北区美食广场 · 脆皮鸡/广式煲仔饭",
      area = CampusArea.NORTH_FOOD_PLAZA,
      signatureDishes = "甘梅脆皮鸡饭、腊味双拼煲仔饭",
      avgPrice = 15,
      locationHint = "锅巴焦香、出餐稳定，换口味不踩雷",
      windowInfo = "美食广场 · 特色饭",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_fp_3",
      name = "北区美食广场 · 校园茶饮/汉堡轻食",
      area = CampusArea.NORTH_FOOD_PLAZA,
      signatureDishes = "冰鲜柠檬水、手打果茶、香辣鸡腿堡",
      avgPrice = 12,
      locationHint = "课间加餐与下午茶随手买",
      windowInfo = "美食广场 · 饮品小吃",
      campus = ZzuCampus.NORTH,
    ),
    // --- 文化路商圈 ---
    CanteenSpot(
      id = "win_nc_oc_1",
      name = "文化路东风路 · 老城区地道小吃",
      area = CampusArea.NORTH_OFF_CAMPUS,
      signatureDishes = "老式烧饼夹菜、羊肉烩面、胡辣汤、煎饼果子",
      avgPrice = 18,
      locationHint = "出校门沿文化路步行即达，地道老郑州味",
      windowInfo = "文化路周边",
      campus = ZzuCampus.NORTH,
    ),
    CanteenSpot(
      id = "win_nc_oc_2",
      name = "正弘城/农科路 · 周末改善聚餐",
      area = CampusArea.NORTH_OFF_CAMPUS,
      signatureDishes = "霸王茶姬、烤肉自助、日料火锅、精酿小馆",
      avgPrice = 48,
      locationHint = "金水区热门商圈，考完试聚餐约饭好去处",
      windowInfo = "正弘城商圈",
      campus = ZzuCampus.NORTH,
    ),
  )

  /**
   * 郑州大学东校区（大学北路 40 号 · 原河南医科大学）真实食堂与医学院商圈精选库
   */
  private fun eastCampusCanteenCatalog(): List<CanteenSpot> = listOf(
    // --- 一楼餐厅 ---
    CanteenSpot(
      id = "win_ec_f1_1",
      name = "东校区一楼 · 河南烩面/牛肉拉面",
      area = CampusArea.EAST_FLOOR1,
      signatureDishes = "滋补羊肉烩面、红烧牛肉面、卤蛋豆干",
      avgPrice = 12,
      locationHint = "东校区一楼教工/基础餐厅，面食筋道出餐快",
      windowInfo = "东区一楼 · 面食档",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_f1_2",
      name = "东校区一楼 · 营养自选大伙窗口",
      area = CampusArea.EAST_FLOOR1,
      signatureDishes = "红烧茄子、清炒时蔬、糖醋里脊、免费例汤",
      avgPrice = 13,
      locationHint = "荤素搭配均衡，日常早中晚餐最省心",
      windowInfo = "东区一楼 · 基础餐",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_f1_bf",
      name = "东校区一楼 · 医学院早八早餐档",
      area = CampusArea.EAST_FLOOR1,
      signatureDishes = "胡辣汤、鲜肉大包、煎饼果子、热豆浆",
      avgPrice = 7,
      locationHint = "早八实验课前 5 分钟搞定元气早餐",
      windowInfo = "东区一楼 · 早餐档",
      campus = ZzuCampus.EAST,
    ),
    // --- 二楼学生餐厅 ---
    CanteenSpot(
      id = "win_ec_f2_1",
      name = "东校区二楼 · 川湘小炒/盖浇饭",
      area = CampusArea.EAST_FLOOR2,
      signatureDishes = "辣椒炒肉盖饭、鱼香茄子、农家回锅肉",
      avgPrice = 15,
      locationHint = "东校区二楼学生餐厅现炒窗口，锅气十足",
      windowInfo = "东区二楼 · 小炒档",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_f2_2",
      name = "东校区二楼 · 重庆鸡公煲/黄焖鸡",
      area = CampusArea.EAST_FLOOR2,
      signatureDishes = "香辣重庆鸡公煲、焖锅土豆鸡块米饭",
      avgPrice = 16,
      locationHint = "酱香浓郁配米饭一绝，医学生高回购档口",
      windowInfo = "东区二楼 · 焖锅档",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_f2_3",
      name = "东校区二楼 · 清真大盘鸡/手抓饭",
      area = CampusArea.EAST_FLOOR2,
      signatureDishes = "清真大盘鸡拌面、孜然羊肉炒面、烤包子",
      avgPrice = 16,
      locationHint = "东校区清真风味窗口，用料实在",
      windowInfo = "东区二楼 · 清真档",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_f2_4",
      name = "东校区二楼 · 隆江猪脚饭/烧腊",
      area = CampusArea.EAST_FLOOR2,
      signatureDishes = "软糯隆江猪脚饭、叉烧滑蛋双拼饭",
      avgPrice = 15,
      locationHint = "配卤汁酸菜超下饭，午餐出餐迅速",
      windowInfo = "东区二楼 · 烧腊档",
      campus = ZzuCampus.EAST,
    ),
    // --- 三楼美食广场 ---
    CanteenSpot(
      id = "win_ec_p3_1",
      name = "三楼美食广场 · 骨汤麻辣烫/冒菜",
      area = CampusArea.EAST_PLAZA3,
      signatureDishes = "自选骨汤麻辣烫、藤椒牛肉冒菜、宽粉",
      avgPrice = 17,
      locationHint = "东校区三楼美食广场人气王，配菜丰富",
      windowInfo = "三楼广场 · 麻辣烫",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_p3_2",
      name = "三楼美食广场 · 石锅拌饭/铁板烧",
      area = CampusArea.EAST_PLAZA3,
      signatureDishes = "肥牛芝士石锅拌饭、铁板黑椒鸡排饭",
      avgPrice = 17,
      locationHint = "三楼流行风味档口，热气腾腾口感丰富",
      windowInfo = "三楼广场 · 石锅铁板",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_p3_3",
      name = "三楼美食广场 · 减脂轻食/意面沙拉",
      area = CampusArea.EAST_PLAZA3,
      signatureDishes = "鸡胸肉荞麦面沙拉、黑椒牛肉意面、全麦三明治",
      avgPrice = 19,
      locationHint = "控卡期与夜跑后清爽选择",
      windowInfo = "三楼广场 · 轻食档",
      campus = ZzuCampus.EAST,
    ),
    // --- 医学院商圈 ---
    CanteenSpot(
      id = "win_ec_oc_1",
      name = "康复前街/大学路 · 医学院周边美食",
      area = CampusArea.EAST_OFF_CAMPUS,
      signatureDishes = "热干面、螺蛳粉、胡辣汤、瑞幸/蜜雪冰城",
      avgPrice = 16,
      locationHint = "紧邻郑大一附院与医学院生活圈，外食超方便",
      windowInfo = "康复前街商圈",
      campus = ZzuCampus.EAST,
    ),
    CanteenSpot(
      id = "win_ec_oc_2",
      name = "二七万象城/中原路 · 周末聚餐商圈",
      area = CampusArea.EAST_OFF_CAMPUS,
      signatureDishes = "海底捞、日式烤肉、霸王茶姬、甜品咖啡",
      avgPrice = 52,
      locationHint = "步行/地铁直达万象城，聚会改善伙食好去处",
      windowInfo = "二七万象城",
      campus = ZzuCampus.EAST,
    ),
  )
}
