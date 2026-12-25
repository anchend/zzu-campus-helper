package edu.zzu.campushelper.ui.canteen

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.MapShopImporter
import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.model.ZzuCampus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapShopImportOverlay(
  initialCampus: ZzuCampus = ZzuCampus.MAIN,
  onDismiss: () -> Unit,
  onImportSpots: (List<CanteenSpot>) -> Unit,
  onCampusSelected: (ZzuCampus) -> Unit = {},
) {
  BackHandler {
    onDismiss()
  }

  var activeCampus by remember(initialCampus) { mutableStateOf(initialCampus) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var radiusMeters by remember { mutableIntStateOf(2200) }
  var isLoading by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf<String?>(null) }

  var windowFilterArea by remember { mutableStateOf<CampusArea?>(null) }
  val activeAreas = remember(activeCampus) { CampusArea.areasFor(activeCampus) }
  val realWindowCatalog = remember(activeCampus) {
    CampusDefaults.realCanteenWindowCatalog(activeCampus).map { it.copy(isCustom = true) }
  }
  val windowCheckedIds = remember {
    mutableStateMapOf<String, Boolean>()
  }

  var fetchedSpots by remember { mutableStateOf<List<CanteenSpot>>(emptyList()) }
  val checkedIds = remember { mutableStateMapOf<String, Boolean>() }

  var mapUrl by remember { mutableStateOf(MapShopImporter.amapSearchUrl(initialCampus)) }
  var mapProgress by remember { mutableIntStateOf(0) }
  var mapWebViewRef by remember { mutableStateOf<WebView?>(null) }

  var shareText by remember { mutableStateOf("") }
  var amapKey by remember { mutableStateOf("") }
  var amapKeyword by remember { mutableStateOf(initialCampus.amapKeyword) }

  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  DisposableEffect(Unit) {
    onDispose {
      mapWebViewRef?.stopLoading()
      mapWebViewRef?.destroy()
      mapWebViewRef = null
    }
  }

  fun openMapUrl(raw: String) {
    focusManager.clearFocus()
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return
    val u = when {
      trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
      trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
      Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:(?!\d+(?:/|$))""").containsMatchIn(trimmed) -> {
        message = "安全拦截：仅支持 http:// 或 https:// 地图网页地址"
        return
      }
      else -> "https://$trimmed"
    }
    mapUrl = u
    mapWebViewRef?.loadUrl(u)
  }

  fun switchCampus(campus: ZzuCampus) {
    if (activeCampus == campus) return
    activeCampus = campus
    windowFilterArea = null
    fetchedSpots = emptyList()
    checkedIds.clear()
    amapKeyword = campus.amapKeyword
    val newMapUrl = MapShopImporter.amapSearchUrl(campus)
    mapUrl = newMapUrl
    if (selectedTab == 2) {
      mapWebViewRef?.loadUrl(newMapUrl)
    }
    message = null
  }

  fun setCandidates(list: List<CanteenSpot>, sourceHint: String) {
    fetchedSpots = list
    checkedIds.clear()
    list.forEach { checkedIds[it.id] = true }
    message = if (list.isEmpty()) {
      "未获取到新店铺，可换个半径或试试「高德/百度网页 / 口令导入」。"
    } else {
      "已从$sourceHint 获取 ${list.size} 家真实店铺，勾选后点击底部批量加入转盘！"
    }
  }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      topBar = {
        TopAppBar(
          title = { Text("导入${activeCampus.label}食堂与周边店铺", fontWeight = FontWeight.Bold) },
          navigationIcon = {
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "关闭地图搜店")
            }
          },
        )
      },
      bottomBar = {
        val activeList = if (selectedTab == 0) {
          realWindowCatalog.filter { windowFilterArea == null || it.area == windowFilterArea }
        } else {
          fetchedSpots
        }
        val activeMap = if (selectedTab == 0) windowCheckedIds else checkedIds
        if (activeList.isNotEmpty() && selectedTab != 2) {
          val selectedCount = activeList.count { activeMap[it.id] == true }
          Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = {
                  val allSelected = selectedCount == activeList.size
                  activeList.forEach { activeMap[it.id] = !allSelected }
                },
              ) {
                Text(if (selectedCount == activeList.size) "全不选" else "全选")
              }
              Button(
                enabled = selectedCount > 0,
                onClick = {
                  val chosen = activeList.filter { activeMap[it.id] == true }
                  onImportSpots(chosen)
                  if (activeCampus != initialCampus) {
                    onCampusSelected(activeCampus)
                  }
                  onDismiss()
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("导入选中的 $selectedCount 个窗口/店铺", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        FlowRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ZzuCampus.entries.forEach { campus ->
            FilterChip(
              selected = activeCampus == campus,
              onClick = { switchCampus(campus) },
              label = { Text(campus.label) },
            )
          }
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("食堂窗口") },
            icon = { Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("实时地图") },
            icon = { Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
          Tab(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            text = { Text("高德/百度") },
            icon = { Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
          Tab(
            selected = selectedTab == 3,
            onClick = { selectedTab = 3 },
            text = { Text("口令/Key") },
            icon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
        }

        message?.let { msg ->
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = msg,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }

        when (selectedTab) {
          0 -> {
            // Curated Real ZZU Campus Canteen Windows + Commercial Street
            val visibleWindows = realWindowCatalog.filter { windowFilterArea == null || it.area == windowFilterArea }
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "勾选郑大${activeCampus.label}（${activeCampus.address}）真实食堂窗口与周边商圈，批量加入转盘。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                  selected = windowFilterArea == null,
                  onClick = { windowFilterArea = null },
                  label = { Text("全部 (${realWindowCatalog.size})") },
                )
                activeAreas.forEach { area ->
                  FilterChip(
                    selected = windowFilterArea == area,
                    onClick = { windowFilterArea = if (windowFilterArea == area) null else area },
                    label = { Text(area.label) },
                  )
                }
              }
              ShopCandidateList(
                spots = visibleWindows,
                checkedIds = windowCheckedIds,
                emptyHint = "当前筛选下暂无预设档口",
                modifier = Modifier.weight(1f),
              )
            }
          }

          1 -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "以郑州大学${activeCampus.label}（${activeCampus.address}）为中心，实时联网搜索附近地图标注的真实餐厅、奶茶店与小吃店（免费免 Key）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1200 to "1.2km 校内及门口", 2200 to "2.2km 周边商圈", 4000 to "4km 拓展商圈").forEach { (r, label) ->
                  FilterChip(
                    selected = radiusMeters == r,
                    onClick = { radiusMeters = r },
                    label = { Text(label) },
                  )
                }
              }
              Button(
                enabled = !isLoading,
                onClick = {
                  isLoading = true
                  message = "正在联网搜索郑州大学${activeCampus.label}周边真实店铺..."
                  scope.launch {
                    val res = MapShopImporter.fetchRealShopsFromOsm(radiusMeters = radiusMeters, campus = activeCampus)
                    isLoading = false
                    res.onSuccess { list ->
                      setCandidates(list, "开源实时地图")
                    }.onFailure { err ->
                      message = "联网搜索失败：${err.message ?: "网络异常"}，推荐切换「高德/百度网页」抓店！"
                    }
                  }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
              ) {
                if (isLoading) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text("搜索中...")
                } else {
                  Icon(Icons.Rounded.Explore, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("立即联网搜索${activeCampus.label}周边真实店铺", fontWeight = FontWeight.Bold)
                }
              }

              ShopCandidateList(
                spots = fetchedSpots,
                checkedIds = checkedIds,
                emptyHint = "点击上方按钮即可联网搜索郑州大学${activeCampus.label}周边真实餐厅与商圈店铺",
                modifier = Modifier.weight(1f),
              )
            }
          }

          2 -> {
            Column(modifier = Modifier.fillMaxSize()) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  AssistChip(
                    onClick = { openMapUrl(MapShopImporter.amapSearchUrl(activeCampus)) },
                    label = { Text("高德 · ${activeCampus.label}美食") },
                  )
                  AssistChip(
                    onClick = { openMapUrl(MapShopImporter.baiduSearchUrl(activeCampus)) },
                    label = { Text("百度 · ${activeCampus.label}美食") },
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  OutlinedTextField(
                    value = mapUrl,
                    onValueChange = { mapUrl = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { openMapUrl(mapUrl) }),
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(onClick = { openMapUrl(mapUrl) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "访问地图")
                  }
                }
                Text(
                  text = "在下方地图搜索${activeCampus.label}周边餐厅或商圈，结果列表展开后点底部按钮一键提取店铺。",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              if (mapProgress in 1..99) {
                LinearProgressIndicator(progress = { mapProgress / 100f }, modifier = Modifier.fillMaxWidth())
              }

              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                MapBrowseWebView(
                  initialUrl = mapUrl,
                  onWebViewReady = { mapWebViewRef = it },
                  onUrlChanged = { mapUrl = it },
                  onProgressChanged = { mapProgress = it },
                  modifier = Modifier.fillMaxSize(),
                )
              }

              Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Button(
                  onClick = {
                    val wv = mapWebViewRef ?: return@Button
                    wv.evaluateJavascript(MapShopImporter.MAP_SHOP_EXTRACT_JS) { raw ->
                      val list = MapShopImporter.parseExtractedWebShopsJson(raw.orEmpty(), campus = activeCampus)
                      if (list.isEmpty()) {
                        message = "当前地图页暂未识别到店铺卡片（请等搜索结果展开后再点，或切「口令/Key导入」粘贴分享）。"
                      } else {
                        setCandidates(list, "高德/百度地图网页")
                        selectedTab = 1
                      }
                    }
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                  shape = RoundedCornerShape(14.dp),
                ) {
                  Icon(Icons.Rounded.Download, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("从当前地图页面提取店铺", fontWeight = FontWeight.Bold)
                }
              }
            }
          }

          else -> {
            LazyColumn(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              item {
                Card(
                  shape = RoundedCornerShape(16.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. 粘贴高德 / 美团 / 大众点评分享或店铺清单", fontWeight = FontWeight.Bold)
                    Text(
                      text = "支持直接粘贴高德/美团分享文案（自动识别校区），或每行写一家店：\n东苑餐厅老式烩面  南校区东苑一楼  12元\n学一食堂手工蒸面  北校区学一食堂  11元",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                      value = shareText,
                      onValueChange = { shareText = it },
                      label = { Text("粘贴分享文本或店铺列表") },
                      minLines = 3,
                      modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                      enabled = shareText.isNotBlank(),
                      onClick = {
                        val parsed = MapShopImporter.parseSharedShopsFromText(shareText, defaultCampus = activeCampus)
                        setCandidates(parsed, "分享文本解析")
                      },
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text("解析店铺并预览")
                    }
                  }
                }
              }

              item {
                Card(
                  shape = RoundedCornerShape(16.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("2. 高德开放平台 Web Key 精准拉取（可选）", fontWeight = FontWeight.Bold)
                    Text(
                      text = "如果你有免费高德 Web 服务 Key，可直接调用官方周边搜索 API 拉取郑大${activeCampus.label}周边全量餐厅。",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                      value = amapKey,
                      onValueChange = { amapKey = it },
                      label = { Text("高德 Web 服务 API Key") },
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                      value = amapKeyword,
                      onValueChange = { amapKeyword = it },
                      label = { Text("搜索关键词（如：${activeCampus.label} 奶茶 / 火锅）") },
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                      enabled = amapKey.isNotBlank() && !isLoading,
                      onClick = {
                        isLoading = true
                        message = "正在通过高德 API 拉取郑大${activeCampus.label}周边真实店铺..."
                        scope.launch {
                          val res = MapShopImporter.fetchRealShopsFromAmapKey(
                            amapWebKey = amapKey,
                            keyword = amapKeyword,
                            radiusMeters = radiusMeters,
                            campus = activeCampus,
                          )
                          isLoading = false
                          res.onSuccess { list ->
                            setCandidates(list, "高德开放平台 API")
                          }.onFailure { err ->
                            message = err.message ?: "高德 API 请求失败"
                          }
                        }
                      },
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text("用高德 API 拉取附近店铺")
                    }
                  }
                }
              }

              if (fetchedSpots.isNotEmpty()) {
                item {
                  Text("已解析店铺（勾选后点底部导入）：", fontWeight = FontWeight.Bold)
                }
                items(fetchedSpots, key = { it.id }) { spot ->
                  ShopCandidateRow(
                    spot = spot,
                    checked = checkedIds[spot.id] == true,
                    onToggle = { checkedIds[spot.id] = !(checkedIds[spot.id] == true) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ShopCandidateList(
  spots: List<CanteenSpot>,
  checkedIds: MutableMap<String, Boolean>,
  emptyHint: String = "点击上方按钮即可联网搜索郑州大学周边真实餐厅与商圈店铺",
  modifier: Modifier = Modifier,
) {
  if (spots.isEmpty()) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      Text(
        text = emptyHint,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  } else {
    LazyColumn(
      modifier = modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(spots, key = { it.id }) { spot ->
        ShopCandidateRow(
          spot = spot,
          checked = checkedIds[spot.id] == true,
          onToggle = { checkedIds[spot.id] = !(checkedIds[spot.id] == true) },
        )
      }
    }
  }
}

@Composable
private fun ShopCandidateRow(
  spot: CanteenSpot,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onToggle() },
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Checkbox(checked = checked, onCheckedChange = { onToggle() })
      Spacer(Modifier.width(4.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Text(
              text = spot.windowInfo.ifBlank { spot.area.label },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(spot.name, fontWeight = FontWeight.SemiBold)
        }
        Text(
          text = "${spot.signatureDishes} · 约¥${spot.avgPrice} · ${spot.locationHint}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MapBrowseWebView(
  initialUrl: String,
  onWebViewReady: (WebView) -> Unit,
  onUrlChanged: (String) -> Unit,
  onProgressChanged: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      WebView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setBackgroundColor(AndroidColor.WHITE)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        webViewClient = object : WebViewClient() {
          override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString().orEmpty()
            return !(url.startsWith("http://") || url.startsWith("https://"))
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            if (!url.isNullOrBlank()) onUrlChanged(url)
          }
        }
        webChromeClient = object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onProgressChanged(newProgress)
          }
        }
        loadUrl(initialUrl)
        onWebViewReady(this)
      }
    },
    onRelease = { wv ->
      wv.stopLoading()
      wv.destroy()
    },
  )
}
