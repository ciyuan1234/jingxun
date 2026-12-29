package com.kite.ledger.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kite.ledger.data.DigestFilter
import com.kite.ledger.data.DigestItem
import com.kite.ledger.data.DigestKind
import com.kite.ledger.data.DigestRules
import com.kite.ledger.data.DigestTab
import com.kite.ledger.data.RulePreset
import com.kite.ledger.ui.theme.AmountHeroStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainScreenViewModel = viewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermission()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(state.message) {
    val msg = state.message ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.consumeMessage()
  }

  fun copyValue(label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    viewModel.showMessage("已复制：$value")
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = if (state.activeTab == DigestTab.Inbox) "净讯" else "规则",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        DigestTab.entries.forEach { tab ->
          val selected = state.activeTab == tab
          val tint = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          }
          NavigationBarItem(
            selected = selected,
            onClick = { viewModel.selectTab(tab) },
            icon = {
              if (tab == DigestTab.Inbox) InboxIcon(tint, Modifier.size(22.dp))
              else SlidersIcon(tint, Modifier.size(22.dp))
            },
            label = { Text(tab.label) },
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      when (state.activeTab) {
        DigestTab.Inbox -> InboxTabContent(
          state = state,
          onSelectFilter = viewModel::selectFilter,
          onCopy = { item -> copyValue(item.title, item.highlightValue) },
          onToggleDone = viewModel::toggleDone,
          onOpenDetail = viewModel::openDetail,
          onOpenSettings = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
        )
        DigestTab.Rules -> RulesTabContent(
          state = state,
          onOpenSettings = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
          onApplyPreset = viewModel::applyPreset,
          onUpdateRules = viewModel::updateRules,
          onClearDemo = viewModel::clearDemoData,
        )
      }
    }
  }

  val detail = state.selectedItem
  if (detail != null) {
    ModalBottomSheet(
      onDismissRequest = { viewModel.closeDetail() },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      ItemDetailSheet(
        item = detail,
        onCopy = { copyValue(detail.title, detail.highlightValue) },
        onToggleDone = { viewModel.toggleDone(detail.id) },
        onDelete = { viewModel.deleteItem(detail.id) },
      )
    }
  }
}

@Composable
private fun InboxTabContent(
  state: DigestUiState,
  onSelectFilter: (DigestFilter) -> Unit,
  onCopy: (DigestItem) -> Unit,
  onToggleDone: (String) -> Unit,
  onOpenDetail: (DigestItem) -> Unit,
  onOpenSettings: () -> Unit,
) {
  val items = state.filteredItems

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 顶部单行状态卡（把视觉重心留给关键信息列表）
    item {
      Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${state.pendingCount} 条待处理",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          )
          Text(
            text = if (state.notificationAccessGranted) {
              "已降噪 ${state.noiseCount} 条"
            } else {
              "开启监听"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (state.notificationAccessGranted) {
              MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            } else {
              MaterialTheme.colorScheme.error
            },
            modifier = if (state.notificationAccessGranted) Modifier else Modifier.clickable(onClick = onOpenSettings),
          )
        }
      }
    }

    // 分类筛选（全部 2 字，单屏放齐不滚动）
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        DigestFilter.entries.forEach { filter ->
          FilterChip(
            selected = state.filter == filter,
            onClick = { onSelectFilter(filter) },
            label = { Text(filter.label) },
          )
        }
      }
    }

    // 关键通知列表
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (items.isEmpty()) {
          Text(
            text = "这里很安静，暂时没有需要处理的关键通知。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
          )
        } else {
          Column {
            items.forEachIndexed { idx, item ->
              DigestItemRow(
                item = item,
                onCopy = { onCopy(item) },
                onToggleDone = { onToggleDone(item.id) },
                onClick = { onOpenDetail(item) },
              )
              if (idx < items.lastIndex) {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                  modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DigestItemRow(
  item: DigestItem,
  onCopy: () -> Unit,
  onToggleDone: () -> Unit,
  onClick: () -> Unit,
) {
  val (glyph, bg, fg) = when (item.kind) {
    DigestKind.Otp -> Triple("码", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
    DigestKind.Pickup -> Triple("件", Color(0xFFD7F3DF), Color(0xFF0E6E35))
    DigestKind.Payment -> Triple("账", Color(0xFFD6E9FF), Color(0xFF0B57D0))
    DigestKind.Schedule -> Triple("程", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    DigestKind.Noise -> Triple("噪", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
  }
  val copyable = item.kind == DigestKind.Otp || item.kind == DigestKind.Pickup

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(CircleShape)
        .background(bg),
      contentAlignment = Alignment.Center,
    ) {
      Text(glyph, style = MaterialTheme.typography.titleMedium, color = fg)
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = item.title,
        style = MaterialTheme.typography.bodyLarge.copy(
          textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
        ),
        color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${item.sourceApp} ${formatShortTime(item.timestampMillis)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }

    Spacer(Modifier.width(8.dp))

    if (copyable && item.highlightValue.isNotBlank()) {
      FilledTonalButton(
        onClick = onCopy,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.height(34.dp),
      ) {
        Text(
          text = item.highlightValue,
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        )
      }
    } else if (item.highlightValue.isNotBlank()) {
      Text(
        text = item.highlightValue,
        style = MaterialTheme.typography.labelLarge.copy(
          fontSize = 14.sp,
          fontFeatureSettings = "tnum",
        ),
        color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onToggleDone),
      )
    }
  }
}

@Composable
private fun RulesTabContent(
  state: DigestUiState,
  onOpenSettings: () -> Unit,
  onApplyPreset: (RulePreset) -> Unit,
  onUpdateRules: ((DigestRules) -> DigestRules) -> Unit,
  onClearDemo: () -> Unit,
) {
  var ignoreDraft by rememberSaveable { mutableStateOf(state.rules.ignoreKeywords) }
  LaunchedEffect(state.rules.ignoreKeywords) {
    if (ignoreDraft != state.rules.ignoreKeywords) {
      ignoreDraft = state.rules.ignoreKeywords
    }
  }
  val activePreset = RulePreset.entries.find { it.rules == state.rules }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 一张合并设置卡：模板 + 权限 + 开关 + 忽略词
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            RulePreset.entries.forEach { preset ->
              FilterChip(
                selected = activePreset == preset,
                onClick = {
                  ignoreDraft = preset.rules.ignoreKeywords
                  onApplyPreset(preset)
                },
                label = { Text(preset.label) },
              )
            }
          }
          Text(
            text = activePreset?.summary ?: "已自定义",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("通知使用权", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onOpenSettings) {
              Text(if (state.notificationAccessGranted) "已开启" else "去开启")
            }
          }
          ToggleRow("总开关", state.rules.enabled) { v -> onUpdateRules { it.copy(enabled = v) } }
          ToggleRow("验证码", state.rules.extractOtp) { v -> onUpdateRules { it.copy(extractOtp = v) } }
          ToggleRow("取件码", state.rules.extractPickup) { v -> onUpdateRules { it.copy(extractPickup = v) } }
          ToggleRow("扣款与订阅", state.rules.extractPayment) { v -> onUpdateRules { it.copy(extractPayment = v) } }
          ToggleRow("出行与日程", state.rules.extractSchedule) { v -> onUpdateRules { it.copy(extractSchedule = v) } }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

          OutlinedTextField(
            value = ignoreDraft,
            onValueChange = {
              ignoreDraft = it
              onUpdateRules { r -> r.copy(ignoreKeywords = it) }
            },
            label = { Text("忽略词（逗号分隔）") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
          )
          if (state.hasDemoItems) {
            TextButton(onClick = onClearDemo, modifier = Modifier.align(Alignment.End)) {
              Text("清空示例")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ItemDetailSheet(
  item: DigestItem,
  onCopy: () -> Unit,
  onToggleDone: () -> Unit,
  onDelete: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp)
      .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(item.title, style = MaterialTheme.typography.headlineSmall)
    Text(
      text = "${item.kind.label}  ${item.sourceApp}  ${formatShortTime(item.timestampMillis)}",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (item.rawText.isNotBlank()) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = item.rawText,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(14.dp),
        )
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (item.highlightValue.isNotBlank() && (item.kind == DigestKind.Otp || item.kind == DigestKind.Pickup)) {
        Button(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("复制 ${item.highlightValue}") }
      }
      OutlinedButton(onClick = onToggleDone, modifier = Modifier.weight(1f)) {
        Text(if (item.isDone) "恢复待处理" else "标记已处理")
      }
      TextButton(onClick = onDelete) {
        Text("删除", color = MaterialTheme.colorScheme.error)
      }
    }
  }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onChange)
  }
}

@Composable
private fun InboxIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val s = size.minDimension * 0.09f
    drawRoundRect(color, Offset(size.width * 0.14f, size.height * 0.18f), Size(size.width * 0.72f, size.height * 0.64f), CornerRadius(size.minDimension * 0.14f), Stroke(s))
    val p = Path().apply {
      moveTo(size.width * 0.14f, size.height * 0.56f)
      lineTo(size.width * 0.36f, size.height * 0.56f)
      lineTo(size.width * 0.42f, size.height * 0.66f)
      lineTo(size.width * 0.58f, size.height * 0.66f)
      lineTo(size.width * 0.64f, size.height * 0.56f)
      lineTo(size.width * 0.86f, size.height * 0.56f)
    }
    drawPath(p, color, style = Stroke(s, join = StrokeJoin.Round, cap = StrokeCap.Round))
  }
}

@Composable
private fun SlidersIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val s = size.minDimension * 0.09f
    val y1 = size.height * 0.32f
    val y2 = size.height * 0.68f
    drawLine(color, Offset(size.width * 0.14f, y1), Offset(size.width * 0.86f, y1), s, StrokeCap.Round)
    drawCircle(color, size.minDimension * 0.10f, Offset(size.width * 0.36f, y1))
    drawLine(color, Offset(size.width * 0.14f, y2), Offset(size.width * 0.86f, y2), s, StrokeCap.Round)
    drawCircle(color, size.minDimension * 0.10f, Offset(size.width * 0.66f, y2))
  }
}

private fun formatShortTime(ts: Long): String =
  SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(ts))
