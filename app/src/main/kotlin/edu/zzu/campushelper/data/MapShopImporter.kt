package edu.zzu.campushelper.data

import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CanteenSpot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
private data class RawMapWebShop(
  val name: String = "",
  val address: String = "",
  val price: Int = 18,
  val tag: String = "",
)

object MapShopImporter {
  // 郑州大学主校区（科学大道 100 号）中心坐标
  const val ZZU_MAIN_LAT = 34.8170
  const val ZZU_MAIN_LON = 113.5360

  const val URL_AMAP_ZZU_SEARCH = "https://ditu.amap.com/search?query=%E9%83%91%E5%B7%9E%E5%A4%A7%E5%AD%A6%E4%B8%BB%E6%A0%A1%E5%8C%BA%E5%95%86%E4%B8%9A%E8%A1%97%E7%BE%8E%E9%A3%9F"
  const val URL_BAIDU_ZZU_SEARCH = "https://map.baidu.com/mobile/webapp/search/search/qt=s&wd=%E9%83%91%E5%B7%9E%E5%A4%A7%E5%AD%A6%E4%B8%BB%E6%A0%A1%E5%8C%BA%E7%BE%8E%E9%A3%9F/"

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  /**
   * 方式 A：通过免费开放的 OpenStreetMap Overpass API 实时拉取郑州大学主校区及商业街/周边真实餐饮 POI（无需 API Key）。
   */
  suspend fun fetchRealShopsFromOsm(radiusMeters: Int = 2200): Result<List<CanteenSpot>> = withContext(Dispatchers.IO) {
    runCatching {
      val query = """
        [out:json][timeout:18];
        (
          node["amenity"~"restaurant|fast_food|cafe|food_court|ice_cream|bubble_tea"](around:$radiusMeters,$ZZU_MAIN_LAT,$ZZU_MAIN_LON);
          way["amenity"~"restaurant|fast_food|cafe|food_court"](around:$radiusMeters,$ZZU_MAIN_LAT,$ZZU_MAIN_LON);
          node["shop"~"bakery|beverages|tea|coffee|pastry"](around:$radiusMeters,$ZZU_MAIN_LAT,$ZZU_MAIN_LON);
        );
        out center tags 60;
      """.trimIndent()

      val endpoints = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
      )

      var responseBody: String? = null
      var lastError: Exception? = null
      for (endpoint in endpoints) {
        try {
          val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = 16000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("User-Agent", "ZzuCampusHelper/1.0")
          }
          val postData = "data=" + URLEncoder.encode(query, "UTF-8")
          conn.outputStream.use { it.write(postData.toByteArray(Charsets.UTF_8)) }
          if (conn.responseCode in 200..299) {
            responseBody = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            break
          }
          conn.disconnect()
        } catch (e: Exception) {
          lastError = e
        }
      }

      val body = responseBody ?: throw (lastError ?: IllegalStateException("地图服务暂时不可用，可尝试「内置地图网页抓店」"))
      val root = json.parseToJsonElement(body).jsonObject
      val elements = root["elements"]?.jsonArray ?: JsonArray(emptyList())

      val spots = mutableListOf<CanteenSpot>()
      for (el in elements) {
        val obj = el.jsonObject
        val tags = obj["tags"]?.jsonObject ?: continue
        val name = tags["name:zh"]?.jsonPrimitive?.contentOrNull
          ?: tags["name"]?.jsonPrimitive?.contentOrNull
          ?: continue
        if (name.isBlank()) continue

        val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull
          ?: obj["center"]?.jsonObject?.get("lat")?.jsonPrimitive?.doubleOrNull
          ?: ZZU_MAIN_LAT
        val lon = obj["lon"]?.jsonPrimitive?.doubleOrNull
          ?: obj["center"]?.jsonObject?.get("lon")?.jsonPrimitive?.doubleOrNull
          ?: ZZU_MAIN_LON

        val distanceM = haversineMeters(ZZU_MAIN_LAT, ZZU_MAIN_LON, lat, lon)
        val amenity = tags["amenity"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val shop = tags["shop"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val cuisine = tags["cuisine"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val address = tags["addr:street"]?.jsonPrimitive?.contentOrNull
          ?: tags["addr:full"]?.jsonPrimitive?.contentOrNull
          ?: ""

        val area = inferZzuArea(name = name, address = address, distanceMeters = distanceM)
        val (dishHint, estPrice) = inferCategoryAndPrice(amenity, shop, cuisine, name)
        val distText = if (distanceM < 1000) "距主校区中心约 ${distanceM}m" else "距主校区中心约 %.1fkm".format(distanceM / 1000.0)
        val locHint = listOf(address.takeIf { it.isNotBlank() }, distText, "来自实时地图").filterNotNull().joinToString(" · ")

        spots += CanteenSpot(
          id = "osm_${UUID.randomUUID()}",
          name = name.trim(),
          area = area,
          signatureDishes = dishHint,
          avgPrice = estPrice,
          locationHint = locHint,
          isCustom = true,
        )
      }
      spots.distinctBy { it.name }.sortedBy { it.area.ordinal }
    }
  }

  /**
   * 方式 B（可选高德官方 Web 服务 API）：若用户填入自己申请的免费高德 Web Key，直接拉取高德精准餐饮 POI。
   */
  suspend fun fetchRealShopsFromAmapKey(
    amapWebKey: String,
    keyword: String = "美食",
    radiusMeters: Int = 2000,
  ): Result<List<CanteenSpot>> = withContext(Dispatchers.IO) {
    runCatching {
      val key = amapWebKey.trim()
      require(key.isNotEmpty()) { "请先填写高德 Web 服务 API Key" }
      val encodedKw = URLEncoder.encode(keyword.ifBlank { "美食" }, "UTF-8")
      // 郑州大学主校区高德 GCJ-02 近似坐标：113.5360,34.8170
      val urlStr = "https://restapi.amap.com/v3/place/around?key=$key&location=113.5360,34.8170&keywords=$encodedKw&types=050000&radius=$radiusMeters&offset=25&page=1&extensions=all"
      val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10000
        readTimeout = 12000
      }
      val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      conn.disconnect()

      val root = json.parseToJsonElement(body).jsonObject
      val status = root["status"]?.jsonPrimitive?.contentOrNull
      if (status != "1") {
        val info = root["info"]?.jsonPrimitive?.contentOrNull ?: "请求失败"
        throw IllegalStateException("高德接口返回错误：$info")
      }
      val pois = root["pois"]?.jsonArray ?: JsonArray(emptyList())
      pois.mapNotNull { el ->
        val p = el.jsonObject
        val name = p["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (name.isBlank()) return@mapNotNull null
        val address = p["address"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val typeStr = p["type"]?.jsonPrimitive?.contentOrNull.orEmpty().split(";").lastOrNull().orEmpty()
        val distM = p["distance"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 800
        val cost = (p["biz_ext"] as? JsonObject)?.get("cost")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.roundToInt()
        val price = cost?.takeIf { it in 5..300 } ?: inferCategoryAndPrice("", "", typeStr, name).second
        val area = inferZzuArea(name, address, distM)
        CanteenSpot(
          id = "amap_${UUID.randomUUID()}",
          name = name,
          area = area,
          signatureDishes = typeStr.ifBlank { "高德真实餐饮店铺" },
          avgPrice = price,
          locationHint = listOf(address.takeIf { it.isNotBlank() }, "距主校区约 ${distM}m", "高德地图").filterNotNull().joinToString(" · "),
          isCustom = true,
        )
      }.distinctBy { it.name }
    }
  }

  /**
   * 方式 C：注入到内置高德/百度地图 H5 页面，一键抓取当前搜索结果列表里的真实店铺。
   */
  val MAP_SHOP_EXTRACT_JS: String = """
    (function() {
      var results = [];
      var seen = {};
      function addShop(name, address, price, tag) {
        if (!name) return;
        name = name.replace(/\s+/g, ' ').trim();
        if (name.length < 2 || name.length > 32) return;
        if (/^(搜索|路线|导航|到这去|查看详情|更多|筛选|排序|综合|距离|好评|地图|登录|下载)/.test(name)) return;
        if (seen[name]) return;
        seen[name] = true;
        results.push({
          name: name,
          address: (address || '').replace(/\s+/g, ' ').trim().slice(0, 48),
          price: price || 18,
          tag: (tag || '').replace(/\s+/g, ' ').trim().slice(0, 24)
        });
      }

      var selectors = [
        '.poibox', '.poi-item', '.list-item', '[class*="poi-item"]', '[class*="search-item"]',
        '[class*="list_item"]', '[class*="PlaceItem"]', 'li[data-index]', 'article'
      ];
      var nodes = document.querySelectorAll(selectors.join(','));
      for (var i = 0; i < nodes.length; i++) {
        var txt = (nodes[i].innerText || '').trim();
        if (txt.length < 4 || txt.length > 350) continue;
        var lines = txt.split(/\n+/).map(function(s){ return s.trim(); }).filter(Boolean);
        if (lines.length === 0) continue;
        var rawName = lines[0].replace(/^\d+[\.、\s]+/, '').trim();
        var priceM = txt.match(/(?:人均|¥|￥)\s*(\d{1,3})/);
        var price = priceM ? parseInt(priceM[1], 10) : 18;
        var addr = lines.find(function(l, idx){
          return idx > 0 && (l.indexOf('路') !== -1 || l.indexOf('街') !== -1 || l.indexOf('园') !== -1 || l.indexOf('郑大') !== -1 || l.indexOf('科学大道') !== -1 || l.indexOf('m') !== -1 || l.indexOf('米') !== -1);
        }) || (lines[1] || '');
        var tag = lines.find(function(l, idx){
          return idx > 0 && l !== addr && l.length <= 16 && !/^\d/.test(l);
        }) || '地图真实店铺';
        addShop(rawName, addr, price, tag);
      }

      // Fallback: look for heading/title tags inside search lists
      if (results.length === 0) {
        var titles = document.querySelectorAll('h2, h3, h4, [class*="poi-name"], [class*="title"], [class*="name"]');
        for (var j = 0; j < titles.length; j++) {
          var t = (titles[j].innerText || '').trim();
          if (t.length >= 2 && t.length <= 28 && /[\u4e00-\u9fa5]/.test(t)) {
            addShop(t, '高德/百度地图搜索结果', 18, '商业街/周边美食');
          }
          if (results.length >= 25) break;
        }
      }
      return JSON.stringify(results.slice(0, 30));
    })();
  """.trimIndent()

  fun parseExtractedWebShopsJson(rawResult: String): List<CanteenSpot> {
    val trimmed = rawResult.trim()
    val unquoted = if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
      runCatching { json.decodeFromString<String>(trimmed) }.getOrElse { trimmed }
    } else {
      trimmed
    }
    if (unquoted.isBlank() || unquoted == "null") return emptyList()
    val rawList = runCatching {
      json.decodeFromString<List<RawMapWebShop>>(unquoted)
    }.getOrElse { emptyList() }
    return rawList.filter { it.name.isNotBlank() }.map { item ->
      val area = inferZzuArea(item.name, item.address, 600)
      CanteenSpot(
        id = "mapweb_${UUID.randomUUID()}",
        name = item.name.trim(),
        area = area,
        signatureDishes = item.tag.ifBlank { "地图导入真实店铺" },
        avgPrice = item.price.coerceIn(5, 300),
        locationHint = item.address.ifBlank { "通过内置地图网页导入" },
        isCustom = true,
      )
    }
  }

  /**
   * 方式 D：粘贴高德地图 / 美团 / 大众点评 / 小红书分享的店铺文本，自动提取店名、人均、地址并归类。
   */
  fun parseSharedShopsFromText(text: String): List<CanteenSpot> {
    val priceRegex = Regex("(?:人均|约|¥|￥)\\s*(\\d{1,3})")
    val bracketTitleRegex = Regex("[【\\[]([^】\\]]{2,26})[】\\]]")

    val blocks = text
      .replace("\r\n", "\n")
      .split("\n")
      .map { it.trim() }
      .filter { it.length >= 2 && !it.startsWith("http://") && !it.startsWith("https://") }

    if (blocks.isEmpty()) return emptyList()

    // Check if user pasted a single multi-line share card (e.g. Amap/Meituan share) vs multi-line list
    val hasUrlInOriginal = text.contains("http://") || text.contains("https://") || text.contains("高德地图") || text.contains("美团") || text.contains("大众点评")
    if (hasUrlInOriginal && blocks.size <= 6) {
      val joined = blocks.joinToString(" ")
      val name = bracketTitleRegex.find(joined)?.groupValues?.get(1)?.trim()
        ?: blocks.first().replace(Regex("^(我分享了|推荐|发现好店|地点[:：]?)"), "").trim()
      val price = priceRegex.find(joined)?.groupValues?.get(1)?.toIntOrNull() ?: inferCategoryAndPrice("", "", "", name).second
      val addr = blocks.drop(1).firstOrNull { !it.startsWith("http") } ?: "地图/平台分享导入"
      val area = inferZzuArea(name, joined, 700)
      return listOf(
        CanteenSpot(
          id = "share_${UUID.randomUUID()}",
          name = name.take(28),
          area = area,
          signatureDishes = inferCategoryAndPrice("", "", "", name).first,
          avgPrice = price.coerceIn(5, 300),
          locationHint = addr.take(48),
          isCustom = true,
        ),
      )
    }

    // Otherwise parse line-by-line (e.g. "蜜雪冰城 荷园商业街 9元")
    return blocks.mapNotNull { line ->
      val parts = line.split(Regex("[\\t,，|]+|\\s{2,}")).map { it.trim() }.filter { it.isNotBlank() }
      val name = bracketTitleRegex.find(line)?.groupValues?.get(1)
        ?: parts.firstOrNull()?.replace(Regex("^\\d+[.、\\s]+"), "")?.trim()
        ?: return@mapNotNull null
      if (name.length < 2) return@mapNotNull null
      val price = priceRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
        ?: parts.lastOrNull()?.replace("元", "")?.toIntOrNull()
        ?: inferCategoryAndPrice("", "", "", name).second
      val addr = parts.getOrNull(1) ?: "商业街/主校区周边"
      CanteenSpot(
        id = "paste_${UUID.randomUUID()}",
        name = name.take(28),
        area = inferZzuArea(name, line, 600),
        signatureDishes = inferCategoryAndPrice("", "", "", name).first,
        avgPrice = price.coerceIn(5, 300),
        locationHint = addr.take(48),
        isCustom = true,
      )
    }.distinctBy { it.name }
  }

  private fun inferZzuArea(name: String, address: String, distanceMeters: Int): CampusArea {
    val all = "$name $address"
    return when {
      all.contains("商业街") || all.contains("蜜雪") || all.contains("瑞幸") || all.contains("肯德基") ||
        all.contains("塔斯汀") || all.contains("华莱士") || all.contains("奶茶") || all.contains("烧烤") ||
        all.contains("汉堡") || all.contains("炸鸡") -> CampusArea.COMMERCIAL_STREET
      all.contains("荷园") || all.contains("匆匆那年") -> CampusArea.HEYUAN
      all.contains("柳园") || all.contains("聚英园") || all.contains("风华园") -> CampusArea.LIUYUAN
      all.contains("菊园") || all.contains("秋穗园") -> CampusArea.JUYUAN
      all.contains("松园") || all.contains("竞舸园") -> CampusArea.SONGYUAN
      distanceMeters <= 1100 -> CampusArea.COMMERCIAL_STREET
      else -> CampusArea.OFF_CAMPUS
    }
  }

  private fun inferCategoryAndPrice(amenity: String, shop: String, cuisine: String, name: String): Pair<String, Int> {
    val lower = "$amenity $shop $cuisine $name".lowercase()
    return when {
      lower.contains("coffee") || lower.contains("cafe") || lower.contains("咖啡") || lower.contains("瑞幸") || lower.contains("库迪") ->
        "咖啡饮品 / 提神特调" to 15
      lower.contains("tea") || lower.contains("奶茶") || lower.contains("蜜雪") || lower.contains("茶") || lower.contains("古茗") || lower.contains("沪上") ->
        "现制茶饮 / 果茶奶茶" to 13
      lower.contains("bakery") || lower.contains("面包") || lower.contains("蛋糕") || lower.contains("烘焙") ->
        "烘焙面包 / 甜品小食" to 16
      lower.contains("fast_food") || lower.contains("burger") || lower.contains("汉堡") || lower.contains("炸鸡") || lower.contains("肯德基") || lower.contains("麦当劳") || lower.contains("塔斯汀") ->
        "汉堡炸鸡 / 快捷套餐" to 22
      lower.contains("火锅") || lower.contains("烤肉") || lower.contains("烧烤") ->
        "火锅烧烤 / 聚餐夜宵" to 42
      lower.contains("面") || lower.contains("粉") || lower.contains("粥") || lower.contains("饺") ->
        "面食米粉 / 家常简餐" to 15
      else -> "特色餐饮 / 主食小吃" to 20
    }
  }

  private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
    val r = 6371000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return (r * c).roundToInt()
  }
}
