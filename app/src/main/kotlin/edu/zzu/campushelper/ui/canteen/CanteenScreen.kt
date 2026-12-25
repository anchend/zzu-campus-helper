package edu.zzu.campushelper.ui.canteen

import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings as SettingsIcon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.AppleSprings
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.CourseColors
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import edu.zzu.campushelper.ui.theme.tabularNumbers
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.UUID
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CanteenScreen(
  selectedCampus: ZzuCampus,
  spots: List<CanteenSpot>,
  recentDraws: List<String>,
  excludeRecentDraws: Boolean = false,
  onSelectCampus: (ZzuCampus) -> Unit,
  onToggleExcludeRecentDraws: (Boolean) -> Unit = {},
  onRecordDraw: (String) -> Unit,
  onSaveSpot: (CanteenSpot) -> Unit,
  onRestoreSpot: (CanteenSpot) -> Unit,
  onDeleteSpot: (String) -> Unit,
  onRestoreDefaults: (ZzuCampus) -> Unit,
  onOpenMapImport: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedAreaName by rememberSaveable { mutableStateOf<String?>(null) }
  val selectedArea = remember(selectedAreaName) {
    selectedAreaName?.let { n -> CampusArea.entries.firstOrNull { it.name == n } }
  }
  var budgetCap by rememberSaveable { mutableStateOf<Int?>(null) }
  var selectedSpot by remember { mutableStateOf<CanteenSpot?>(null) }
  var isSpinning by remember { mutableStateOf(false) }
  var showEditorDialog by remember { mutableStateOf(false) }
  var editingSpot by remember { mutableStateOf<CanteenSpot?>(null) }

  LaunchedEffect(selectedCampus) {
    if (selectedArea != null && selectedArea.campus != selectedCampus) {
      selectedAreaName = null
    }
    if (selectedSpot != null && selectedSpot?.resolvedCampus() != selectedCampus) {
      selectedSpot = null
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  val bottomNavClearance = LocalBottomNavClearance.current
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val listState = rememberLazyListState()
  val context = LocalContext.current
  val reduceMotion = remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }

  val campusAreas = remember(selectedCampus) { CampusArea.areasFor(selectedCampus) }
  val campusSpots = remember(spots, selectedCampus) {
    spots.filter { it.resolvedCampus() == selectedCampus }
  }
  val recentBlockedSet = remember(recentDraws, excludeRecentDraws) {
    if (excludeRecentDraws) recentDraws.take(3).toSet() else emptySet()
  }
  val filteredSpots = remember(campusSpots, selectedArea, budgetCap, recentBlockedSet) {
    val base = campusSpots.filter { spot ->
      val areaOk = selectedArea == null || spot.area == selectedArea
      val budgetOk = budgetCap == null || spot.avgPrice <= budgetCap!!
      areaOk && budgetOk
    }
    if (recentBlockedSet.isEmpty()) {
      base
    } else {
      val nonRecent = base.filterNot { it.name in recentBlockedSet }
      nonRecent.ifEmpty { base }
    }
  }

  val rotation = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  fun openSpotInMap(spot: CanteenSpot) {
    val query = "郑州大学${selectedCampus.label} ${spot.area.label} ${spot.name}"
    val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(query)}"))
    runCatching {
      context.startActivity(geoIntent)
    }.onFailure {
      val webUrl = "https://ditu.amap.com/search?query=${URLEncoder.encode(query, "UTF-8")}"
      runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
      }.onFailure {
        scope.launch { snackbarHostState.showSnackbar("未找到可用地图或浏览器应用") }
      }
    }
  }

  fun spinWheel() {
    val candidates = filteredSpots
    if (isSpinning || candidates.isEmpty()) return
    val winnerIdx = Random.nextInt(candidates.size)
    val sliceAngle = 360f / candidates.size
    val targetOffset = (360f - (winnerIdx + 0.5f) * sliceAngle).mod(360f)
    val currentMod = rotation.value.mod(360f)
    val delta = (targetOffset - currentMod + 360f).mod(360f) + 360f * 5

    if (reduceMotion) {
      scope.launch {
        rotation.snapTo(targetOffset)
        val winner = candidates[winnerIdx]
        selectedSpot = winner
        onRecordDraw(winner.name)
        haptics.confirm()
      }
      return
    }

    isSpinning = true
    scope.launch {
      try {
        rotation.animateTo(
          targetValue = rotation.value + delta,
          animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        )
        val winner = candidates[winnerIdx]
        selectedSpot = winner
        onRecordDraw(winner.name)
        haptics.confirm()
      } finally {
        isSpinning = false
      }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(bottom = bottomNavClearance),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(
          top = statusBarTop + 12.dp,
          bottom = bottomNavClearance + 78.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${selectedCampus.label}干饭转盘",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "${selectedCampus.address} · ${selectedCampus.subtitle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(Modifier.width(8.dp))
            LiquidGlassSurface(
              shape = CircleShape,
              elevation = if (isDark) 10.dp else 8.dp,
              blurRadius = 14.dp,
              modifier = Modifier.height(40.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxHeight()
                  .padding(horizontal = 4.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.13f))
                    .bounceClick(
                      pressedScale = 0.94f,
                      haptic = AppleHapticType.TAP,
                      onClick = onOpenMapImport,
                    )
                    .padding(horizontal = 10.dp),
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      Icons.Rounded.Explore,
                      contentDescription = null,
                      modifier = Modifier.size(15.dp),
                      tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = "地图导入",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                    )
                  }
                }
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .bounceClick(
                      pressedScale = 0.90f,
                      haptic = AppleHapticType.CONFIRM,
                      onClick = onOpenSettings,
                    ),
                ) {
                  Icon(
                    Icons.Rounded.SettingsIcon,
                    contentDescription = "偏好与工具中心",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }
        }

        // Campus Switcher
        item {
          CampusSegmentedSwitcher(
            selectedCampus = selectedCampus,
            enabled = !isSpinning,
            onSelectCampus = { campus ->
              if (campus != selectedCampus) {
                selectedAreaName = null
                selectedSpot = null
                onSelectCampus(campus)
              }
            },
          )
        }

        // Area, Budget & Anti-Repeat Filter Pills
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(7.dp),
              verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              CanteenFilterPill(
                label = if (selectedCampus == ZzuCampus.MAIN) "全部园区" else "全部食堂",
                selected = selectedArea == null,
                enabled = !isSpinning,
                onClick = { selectedAreaName = null },
              )
              campusAreas.forEach { area ->
                CanteenFilterPill(
                  label = area.label,
                  selected = selectedArea == area,
                  enabled = !isSpinning,
                  onClick = {
                    selectedAreaName = if (selectedArea == area) null else area.name
                  },
                )
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(7.dp),
              verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              CanteenFilterPill(
                label = "预算不限",
                selected = budgetCap == null,
                enabled = !isSpinning,
                onClick = { budgetCap = null },
              )
              CanteenFilterPill(
                label = "15元以内省钱档",
                selected = budgetCap == 15,
                enabled = !isSpinning,
                onClick = { budgetCap = if (budgetCap == 15) null else 15 },
              )
              CanteenFilterPill(
                label = "20元以内",
                selected = budgetCap == 20,
                enabled = !isSpinning,
                onClick = { budgetCap = if (budgetCap == 20) null else 20 },
              )
              if (recentDraws.isNotEmpty()) {
                CanteenFilterPill(
                  label = "防吃腻(排除近3次)",
                  selected = excludeRecentDraws,
                  enabled = !isSpinning,
                  onClick = { onToggleExcludeRecentDraws(!excludeRecentDraws) },
                )
              }
            }
          }
        }

        // Wheel Card
        item {
          val wheelCardShape = RoundedCornerShape(24.dp)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(
                elevation = if (isDark) 0.dp else 6.dp,
                shape = wheelCardShape,
                ambientColor = Color.Black.copy(alpha = 0.07f),
                spotColor = Color.Black.copy(alpha = 0.07f),
              )
              .then(
                if (isDark) {
                  Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), wheelCardShape)
                } else {
                  Modifier
                },
              ),
            shape = wheelCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              if (filteredSpots.isEmpty()) {
                Text(
                  text = "当前筛选条件下暂无餐厅，换个预算或园区试试~",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                CanteenSpinningWheel(
                  spots = filteredSpots,
                  rotationDegrees = rotation.value,
                  modifier = Modifier
                    .size(264.dp)
                    .semantics {
                      contentDescription = "干饭转盘，当前包含 ${filteredSpots.size} 个候选档口" +
                        (selectedSpot?.let { "，上次抽中 ${it.name}" } ?: "")
                    },
                )
                Spacer(Modifier.height(16.dp))
                Surface(
                  shape = CircleShape,
                  color = if (isSpinning) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                  } else {
                    MaterialTheme.colorScheme.primary
                  },
                  modifier = Modifier
                    .clip(CircleShape)
                    .bounceClick(
                      enabled = !isSpinning,
                      pressedScale = 0.95f,
                      haptic = AppleHapticType.CONFIRM,
                      onClick = { spinWheel() },
                    ),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp),
                  ) {
                    Icon(
                      Icons.Rounded.Casino,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = if (isSpinning) "正在帮你选饭..." else "转一下 · 决定今天吃啥",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  }
                }
              }
            }
          }
        }

        // Winner Result Card with 1-Tap Map Navigation
        selectedSpot?.let { spot ->
          item {
            val winnerShape = RoundedCornerShape(22.dp)
            val tertiary = MaterialTheme.colorScheme.tertiary
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .shadow(
                  elevation = if (isDark) 0.dp else 5.dp,
                  shape = winnerShape,
                  ambientColor = tertiary.copy(alpha = 0.14f),
                  spotColor = tertiary.copy(alpha = 0.12f),
                )
                .clip(winnerShape)
                .border(
                  width = 0.5.dp,
                  color = tertiary.copy(alpha = if (isDark) 0.40f else 0.25f),
                  shape = winnerShape,
                ),
              shape = winnerShape,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              tonalElevation = 0.dp,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(
                    brush = Brush.verticalGradient(
                      colorStops = arrayOf(
                        0.0f to tertiary.copy(alpha = if (isDark) 0.22f else 0.12f),
                        0.85f to Color.Transparent,
                      ),
                    ),
                  )
                  .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tertiary,
                  ) {
                    Text(
                      text = "就决定是你了 · ${spot.windowInfo.ifBlank { spot.area.label }}",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onTertiary,
                      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                  }
                  Text(
                    text = "人均约 ¥${spot.avgPrice}",
                    style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                    fontWeight = FontWeight.Bold,
                    color = tertiary,
                  )
                }
                Text(
                  text = spot.name,
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.35f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    Icons.Rounded.Restaurant,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = tertiary,
                  )
                  Spacer(Modifier.width(7.dp))
                  Text(
                    text = "招牌：${spot.signatureDishes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                      Icons.Rounded.LocationOn,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                      tint = tertiary,
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                      text = spot.locationHint,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Spacer(Modifier.width(8.dp))
                  OutlinedButton(
                    onClick = { openSpotInMap(spot) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = CircleShape,
                  ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("地图导航", style = MaterialTheme.typography.labelMedium)
                  }
                }
              }
            }
          }
        }

        // Recent Draws
        if (recentDraws.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "最近抽中记录",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                recentDraws.take(6).forEach { name ->
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.border(
                      width = 0.5.dp,
                      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                      shape = CircleShape,
                    ),
                  ) {
                    Text(
                      text = name,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Candidate List Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "转盘候选选项 (${filteredSpots.size}个)",
                style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "点任意档口卡片可修改菜品与均价",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "恢复默认",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                  .clip(CircleShape)
                  .bounceClick(
                    pressedScale = 0.94f,
                    haptic = AppleHapticType.CONFIRM,
                    onClick = {
                      onRestoreDefaults(selectedCampus)
                      scope.launch {
                        snackbarHostState.showSnackbar(
                          message = "已恢复${selectedCampus.label}默认食堂档口",
                          duration = SnackbarDuration.Short,
                        )
                      }
                    },
                  )
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              )
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                  .clip(CircleShape)
                  .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    shape = CircleShape,
                  )
                  .bounceClick(
                    pressedScale = 0.94f,
                    haptic = AppleHapticType.TAP,
                    onClick = {
                      editingSpot = null
                      showEditorDialog = true
                    },
                  ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(3.dp))
                  Text(
                    text = "添加选项",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }

        items(filteredSpots, key = { it.id }) { spot ->
          val spotShape = RoundedCornerShape(18.dp)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(
                elevation = if (isDark) 0.dp else 3.dp,
                shape = spotShape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f),
              )
              .clip(spotShape)
              .then(
                if (isDark) {
                  Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), spotShape)
                } else {
                  Modifier
                },
              )
              .bounceClick(
                enabled = !isSpinning,
                pressedScale = 0.98f,
                haptic = AppleHapticType.TAP,
                onClick = {
                  editingSpot = spot
                  showEditorDialog = true
                },
              ),
            shape = spotShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                  ) {
                    Text(
                      text = spot.windowInfo.ifBlank { spot.area.label },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                  }
                  Text(
                    text = spot.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "${spot.signatureDishes} · 约¥${spot.avgPrice}",
                  style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .bounceClick(
                    enabled = !isSpinning,
                    pressedScale = 0.88f,
                    haptic = AppleHapticType.REJECT,
                    onClick = {
                      val deleted = spot
                      if (selectedSpot?.id == deleted.id) selectedSpot = null
                      onDeleteSpot(deleted.id)
                      scope.launch {
                        val res = snackbarHostState.showSnackbar(
                          message = "已从转盘移出「${deleted.name}」",
                          actionLabel = "撤销",
                          duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                          haptics.confirm()
                          onRestoreSpot(deleted)
                        }
                      }
                    },
                  ),
              ) {
                Icon(
                  Icons.Rounded.DeleteOutline,
                  contentDescription = "从转盘删去${spot.name}",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }
      }

      if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8) {
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(statusBarTop + 18.dp)
            .background(
              brush = Brush.verticalGradient(
                colors = listOf(
                  MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                  Color.Transparent,
                ),
              ),
            ),
        )
      }

      LiquidGlassSurface(
        shape = CircleShape,
        elevation = if (isDark) 16.dp else 12.dp,
        blurRadius = 16.dp,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 18.dp, bottom = bottomNavClearance + 8.dp)
          .size(54.dp)
          .bounceClick(
            pressedScale = 0.91f,
            haptic = AppleHapticType.TAP,
            onClick = {
              editingSpot = null
              showEditorDialog = true
            },
          ),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondary),
        ) {
          Icon(
            Icons.Rounded.Add,
            contentDescription = "添加私藏档口",
            tint = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }
  }

  if (showEditorDialog) {
    CanteenSpotEditorDialog(
      initial = editingSpot,
      initialCampus = selectedCampus,
      onDismiss = { showEditorDialog = false },
      onConfirm = { savedSpot ->
        haptics.confirm()
        onSaveSpot(savedSpot)
        if (selectedSpot?.id == savedSpot.id) {
          selectedSpot = savedSpot
        }
        if (savedSpot.area.campus != selectedCampus) {
          onSelectCampus(savedSpot.area.campus)
        }
        showEditorDialog = false
      },
    )
  }
}

@Composable
private fun CampusSegmentedSwitcher(
  selectedCampus: ZzuCampus,
  enabled: Boolean,
  onSelectCampus: (ZzuCampus) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val campuses = ZzuCampus.entries
  val selectedIndex = campuses.indexOf(selectedCampus).coerceAtLeast(0)
  val trackShape = RoundedCornerShape(16.dp)
  val thumbShape = RoundedCornerShape(12.dp)
  val primary = MaterialTheme.colorScheme.primary

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .height(44.dp)
      .border(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.42f else 0.55f),
        shape = trackShape,
      ),
    shape = trackShape,
    color = if (isDark) {
      MaterialTheme.colorScheme.surfaceContainerLow
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    },
    tonalElevation = 0.dp,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(4.dp),
    ) {
      val slotWidth = maxWidth / campuses.size
      val thumbOffset by animateDpAsState(
        targetValue = slotWidth * selectedIndex,
        animationSpec = AppleSprings.FluidDp,
        label = "campusSegmentOffset",
      )

      Box(
        modifier = Modifier
          .offset(x = thumbOffset)
          .width(slotWidth)
          .fillMaxHeight()
          .shadow(
            elevation = if (isDark) 0.dp else 3.dp,
            shape = thumbShape,
            ambientColor = Color.Black.copy(alpha = 0.08f),
            spotColor = Color.Black.copy(alpha = 0.08f),
          )
          .clip(thumbShape)
          .background(
            if (isDark) {
              primary.copy(alpha = 0.24f)
            } else {
              Color.White
            },
          )
          .border(
            width = 0.5.dp,
            color = if (isDark) {
              primary.copy(alpha = 0.45f)
            } else {
              Color.White.copy(alpha = 0.85f)
            },
            shape = thumbShape,
          ),
      )

      Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        campuses.forEach { campus ->
          val isSelected = campus == selectedCampus
          val labelColor by animateColorAsState(
            targetValue = if (isSelected) {
              primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            animationSpec = tween(170),
            label = "campusSegmentText",
          )

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(thumbShape)
              .semantics {
                selected = isSelected
                contentDescription = "切换到郑州大学${campus.label}（${campus.address}）"
              }
              .bounceClick(
                enabled = enabled,
                pressedScale = 0.95f,
                haptic = AppleHapticType.TICK,
                role = Role.Tab,
                onClick = { onSelectCampus(campus) },
              ),
          ) {
            Text(
              text = campus.shortLabel,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = labelColor,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CanteenFilterPill(
  label: String,
  selected: Boolean,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val bg by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    animationSpec = tween(170),
    label = "canteenPillBg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.onPrimary
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    animationSpec = tween(170),
    label = "canteenPillFg",
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .then(
        if (!selected) {
          Modifier.border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.40f else 0.55f),
            shape = CircleShape,
          )
        } else {
          Modifier
        },
      )
      .semantics { this.selected = selected }
      .bounceClick(
        enabled = enabled,
        pressedScale = 0.94f,
        haptic = AppleHapticType.TICK,
        role = Role.RadioButton,
        onClick = onClick,
      )
      .padding(horizontal = 12.dp, vertical = 6.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.tabularNumbers(),
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = fg,
    )
  }
}

private fun wheelShortLabel(spot: CanteenSpot): String {
  val afterDot = spot.name.substringAfter("·", spot.name).trim()
  val primary = afterDot.substringBefore("/").substringBefore("(").substringBefore("（").trim()
  return primary.ifEmpty { spot.area.label }.take(5)
}

@Composable
private fun CanteenSpinningWheel(
  spots: List<CanteenSpot>,
  rotationDegrees: Float,
  modifier: Modifier = Modifier,
) {
  val pointerColor = MaterialTheme.colorScheme.primary
  val rimColor = MaterialTheme.colorScheme.surfaceContainerLow
  val outerRingColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
  val hubColor = MaterialTheme.colorScheme.onPrimary

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val radius = size.minDimension / 2f - 14.dp.toPx()
      val center = Offset(size.width / 2f, size.height / 2f)
      val topLeft = Offset(center.x - radius, center.y - radius)
      val arcSize = Size(radius * 2f, radius * 2f)
      val sliceAngle = 360f / spots.size
      val labelSizePx = when {
        spots.size > 18 -> 7.5.dp.toPx()
        spots.size > 12 -> 9.dp.toPx()
        else -> 11.dp.toPx()
      }

      rotate(degrees = rotationDegrees, pivot = center) {
        spots.forEachIndexed { index, spot ->
          val startAngle = index * sliceAngle - 90f
          val sliceColor = CourseColors[index.mod(CourseColors.size)]
          drawArc(
            color = sliceColor,
            startAngle = startAngle,
            sweepAngle = sliceAngle,
            useCenter = true,
            topLeft = topLeft,
            size = arcSize,
          )
          val midAngle = startAngle + sliceAngle / 2f
          val shortLabel = wheelShortLabel(spot)
          drawContext.canvas.nativeCanvas.apply {
            save()
            rotate(midAngle, center.x, center.y)
            val paint = Paint().apply {
              color = android.graphics.Color.WHITE
              textSize = labelSizePx
              textAlign = Paint.Align.RIGHT
              isFakeBoldText = true
              isAntiAlias = true
            }
            drawText(shortLabel, center.x + radius - 10.dp.toPx(), center.y + paint.textSize / 3f, paint)
            restore()
          }
        }
      }

      drawCircle(
        color = outerRingColor,
        radius = radius + 2.dp.toPx(),
        center = center,
        style = Stroke(width = 2.dp.toPx()),
      )

      drawCircle(color = rimColor, radius = 22.dp.toPx(), center = center)
      drawCircle(color = pointerColor, radius = 16.dp.toPx(), center = center)
      drawCircle(color = hubColor, radius = 5.dp.toPx(), center = center)

      val pointerPath = Path().apply {
        moveTo(center.x, center.y - radius + 10.dp.toPx())
        lineTo(center.x - 12.dp.toPx(), center.y - radius - 10.dp.toPx())
        lineTo(center.x + 12.dp.toPx(), center.y - radius - 10.dp.toPx())
        close()
      }
      drawPath(path = pointerPath, color = pointerColor)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CanteenSpotEditorDialog(
  initial: CanteenSpot?,
  initialCampus: ZzuCampus,
  onDismiss: () -> Unit,
  onConfirm: (CanteenSpot) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var campus by remember { mutableStateOf(initial?.resolvedCampus() ?: initialCampus) }
  var area by remember { mutableStateOf(initial?.area ?: CampusArea.defaultCustomAreaFor(initialCampus)) }
  var windowInfo by remember { mutableStateOf(initial?.windowInfo ?: "") }
  var dishes by remember { mutableStateOf(initial?.signatureDishes ?: "") }
  var priceText by remember { mutableStateOf((initial?.avgPrice ?: 15).toString()) }
  var hint by remember { mutableStateOf(initial?.locationHint ?: "") }

  val availableAreas = remember(campus) { CampusArea.areasFor(campus) }
  val placeholderName = when (campus) {
    ZzuCampus.MAIN -> "例如：荷园商业街黄焖鸡"
    ZzuCampus.SOUTH -> "例如：东苑餐厅老式烩面"
    ZzuCampus.NORTH -> "例如：学一食堂手工蒸面"
    ZzuCampus.EAST -> "例如：三楼美食广场麻辣烫"
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "添加私藏干饭档口" else "编辑干饭档口", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("档口/店名") },
          placeholder = { Text(placeholderName) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("所属校区：", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ZzuCampus.entries.forEach { c ->
            FilterChip(
              selected = campus == c,
              onClick = {
                campus = c
                if (area.campus != c) {
                  area = CampusArea.defaultCustomAreaFor(c)
                }
              },
              label = { Text(c.label) },
            )
          }
        }
        Text("所在食堂/区域：", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          availableAreas.forEach { a ->
            FilterChip(
              selected = area == a,
              onClick = { area = a },
              label = { Text(a.label) },
            )
          }
        }
        OutlinedTextField(
          value = dishes,
          onValueChange = { dishes = it },
          label = { Text("推荐招牌菜") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it },
            label = { Text("人均(元)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.width(100.dp),
          )
          OutlinedTextField(
            value = windowInfo,
            onValueChange = { windowInfo = it },
            label = { Text("楼层/窗口(选填)") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = hint,
          onValueChange = { hint = it },
          label = { Text("位置/备注") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = {
          onConfirm(
            CanteenSpot(
              id = initial?.id ?: UUID.randomUUID().toString(),
              name = name.trim(),
              area = area,
              signatureDishes = dishes.trim().ifEmpty { "自选招牌菜" },
              avgPrice = (priceText.toIntOrNull() ?: 15).coerceIn(5, 300),
              locationHint = hint.trim().ifEmpty { "${area.campus.label} · ${area.label}私藏推荐" },
              windowInfo = windowInfo.trim(),
              isCustom = initial?.isCustom ?: true,
              campus = area.campus,
            ),
          )
        },
      ) {
        Text(if (initial == null) "加入转盘" else "保存修改")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}
