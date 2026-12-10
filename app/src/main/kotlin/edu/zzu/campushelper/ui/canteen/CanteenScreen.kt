package edu.zzu.campushelper.ui.canteen

import android.graphics.Paint
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.ui.theme.CourseColors
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CanteenScreen(
  spots: List<CanteenSpot>,
  recentDraws: List<String>,
  onRecordDraw: (String) -> Unit,
  onAddCustomSpot: (String, CampusArea, String, Int, String) -> Unit,
  onRestoreSpot: (CanteenSpot) -> Unit,
  onDeleteSpot: (String) -> Unit,
  onRestoreDefaults: () -> Unit,
  onOpenMapImport: () -> Unit,
  onOpenThemePicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedArea by remember { mutableStateOf<CampusArea?>(null) }
  var budgetCap by remember { mutableStateOf<Int?>(null) }
  var selectedSpot by remember { mutableStateOf<CanteenSpot?>(null) }
  var isSpinning by remember { mutableStateOf(false) }
  var showAddDialog by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  val reduceMotion = remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }

  val filteredSpots = remember(spots, selectedArea, budgetCap) {
    spots.filter { spot ->
      val areaOk = selectedArea == null || spot.area == selectedArea
      val budgetOk = budgetCap == null || spot.avgPrice <= budgetCap!!
      areaOk && budgetOk
    }
  }

  val rotation = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  fun spinWheel() {
    if (isSpinning || filteredSpots.isEmpty()) return
    val winnerIdx = Random.nextInt(filteredSpots.size)
    val sliceAngle = 360f / filteredSpots.size
    val targetOffset = (360f - (winnerIdx + 0.5f) * sliceAngle).mod(360f)
    val currentMod = rotation.value.mod(360f)
    val delta = (targetOffset - currentMod + 360f).mod(360f) + 360f * 5

    if (reduceMotion) {
      scope.launch {
        rotation.snapTo(targetOffset)
        val winner = filteredSpots[winnerIdx]
        selectedSpot = winner
        onRecordDraw(winner.name)
      }
      return
    }

    isSpinning = true
    scope.launch {
      rotation.animateTo(
        targetValue = rotation.value + delta,
        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
      )
      val winner = filteredSpots[winnerIdx]
      selectedSpot = winner
      onRecordDraw(winner.name)
      isSpinning = false
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets(0),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddDialog = true },
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "添加私藏档口")
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      contentPadding = PaddingValues(top = 10.dp, bottom = 92.dp),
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
              text = "主校区干饭转盘",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "荷园 · 柳园 · 菊园 · 松园 · 商业街 · 正弘汇",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenThemePicker) {
              Icon(Icons.Rounded.Palette, contentDescription = "切换主题配色")
            }
            Button(
              onClick = onOpenMapImport,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(5.dp))
              Text("窗口/地图导入", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      // Area & Budget Filter Chips
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = selectedArea == null,
              onClick = { selectedArea = null },
              label = { Text("全部园区") },
            )
            CampusArea.entries.forEach { area ->
              FilterChip(
                selected = selectedArea == area,
                onClick = { selectedArea = if (selectedArea == area) null else area },
                label = { Text(area.label) },
              )
            }
          }
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = budgetCap == null,
              onClick = { budgetCap = null },
              label = { Text("预算不限") },
            )
            FilterChip(
              selected = budgetCap == 15,
              onClick = { budgetCap = if (budgetCap == 15) null else 15 },
              label = { Text("15元以内省钱档") },
            )
            FilterChip(
              selected = budgetCap == 20,
              onClick = { budgetCap = if (budgetCap == 20) null else 20 },
              label = { Text("20元以内") },
            )
          }
        }
      }

      // Wheel Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
              Spacer(Modifier.height(14.dp))
              Button(
                onClick = { spinWheel() },
                enabled = !isSpinning,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
              ) {
                Icon(Icons.Rounded.Casino, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  text = if (isSpinning) "正在帮你选饭..." else "转一下 · 决定今天吃啥",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Winner Result Card
      selectedSpot?.let { spot ->
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.tertiary,
                ) {
                  Text(
                    text = "就决定是你了 · ${spot.windowInfo.ifBlank { spot.area.label }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
                Text(
                  text = "人均约 ¥${spot.avgPrice}",
                  style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
              Text(
                text = spot.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Rounded.Restaurant,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "招牌：${spot.signatureDishes}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Rounded.LocationOn,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = spot.locationHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
              }
            }
          }
        }
      }

      // Recent Draws
      if (recentDraws.isNotEmpty()) {
        item {
          Text(
            text = "最近抽中记录",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(4.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            recentDraws.take(6).forEach { name ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
              ) {
                Text(
                  text = name,
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
              }
            }
          }
        }
      }

      // Candidate List Header with direct Add & Restore Defaults actions
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "转盘候选选项 (${filteredSpots.size}个)",
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = onRestoreDefaults) {
              Text("恢复默认", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
              onClick = { showAddDialog = true },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(3.dp))
              Text("添加选项", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }
      items(filteredSpots, key = { it.id }) { spot ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                  Text(
                    text = spot.windowInfo.ifBlank { spot.area.label },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
                Text(
                  text = spot.name,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              Spacer(Modifier.height(3.dp))
              Text(
                text = "${spot.signatureDishes} · 约¥${spot.avgPrice}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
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
                    onRestoreSpot(deleted)
                  }
                }
              },
            ) {
              Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "从转盘删去${spot.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }

  if (showAddDialog) {
    AddCanteenSpotDialog(
      onDismiss = { showAddDialog = false },
      onConfirm = { name, area, dishes, price, hint ->
        onAddCustomSpot(name, area, dishes, price, hint)
        showAddDialog = false
      },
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
  val rimColor = MaterialTheme.colorScheme.surface
  val hubColor = MaterialTheme.colorScheme.onPrimary

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val radius = size.minDimension / 2f - 14.dp.toPx()
      val center = Offset(size.width / 2f, size.height / 2f)
      val topLeft = Offset(center.x - radius, center.y - radius)
      val arcSize = Size(radius * 2f, radius * 2f)
      val sliceAngle = 360f / spots.size
      val labelSizePx = if (spots.size > 10) 9.5.dp.toPx() else 11.dp.toPx()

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
          // Radially aligned distinctive short shop label so slices never collide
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

      // Center Hub
      drawCircle(color = rimColor, radius = 22.dp.toPx(), center = center)
      drawCircle(color = pointerColor, radius = 16.dp.toPx(), center = center)
      drawCircle(color = hubColor, radius = 5.dp.toPx(), center = center)

      // Top Pointer Triangle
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
private fun AddCanteenSpotDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, CampusArea, String, Int, String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var area by remember { mutableStateOf(CampusArea.COMMERCIAL_STREET) }
  var dishes by remember { mutableStateOf("") }
  var priceText by remember { mutableStateOf("15") }
  var hint by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("添加私藏干饭档口", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("档口/店名") },
          placeholder = { Text("例如：荷园商业街黄焖鸡") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("所在园区：", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          CampusArea.entries.forEach { a ->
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
          label = { Text("推荐菜品") },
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
            value = hint,
            onValueChange = { hint = it },
            label = { Text("位置/备注") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = {
          onConfirm(name, area, dishes, priceText.toIntOrNull() ?: 15, hint)
        },
      ) {
        Text("加入转盘")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}
