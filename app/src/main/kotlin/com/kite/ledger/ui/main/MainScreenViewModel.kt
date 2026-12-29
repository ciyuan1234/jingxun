package com.kite.ledger.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kite.ledger.data.DigestFilter
import com.kite.ledger.data.DigestItem
import com.kite.ledger.data.DigestKind
import com.kite.ledger.data.DigestRepository
import com.kite.ledger.data.DigestRules
import com.kite.ledger.data.DigestTab
import com.kite.ledger.data.RulePreset
import com.kite.ledger.service.PaymentNotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class DigestUiState(
  val activeTab: DigestTab = DigestTab.Inbox,
  val filter: DigestFilter = DigestFilter.All,
  val items: List<DigestItem> = emptyList(),
  val noiseCount: Int = 0,
  val rules: DigestRules = DigestRules(),
  val notificationAccessGranted: Boolean = false,
  val selectedItem: DigestItem? = null,
  val message: String? = null,
) {
  val filteredItems: List<DigestItem>
    get() = when (filter) {
      DigestFilter.All -> items
      DigestFilter.Otp -> items.filter { it.kind == DigestKind.Otp }
      DigestFilter.Pickup -> items.filter { it.kind == DigestKind.Pickup }
      DigestFilter.Payment -> items.filter { it.kind == DigestKind.Payment }
      DigestFilter.Schedule -> items.filter { it.kind == DigestKind.Schedule }
    }

  val pendingCount: Int
    get() = items.count { !it.isDone }

  val hasDemoItems: Boolean
    get() = items.any { it.id.startsWith("demo_") }
}

private data class DigestFlags(
  val activeTab: DigestTab = DigestTab.Inbox,
  val filter: DigestFilter = DigestFilter.All,
  val notificationAccessGranted: Boolean = false,
  val selectedItem: DigestItem? = null,
  val message: String? = null,
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {
  private val repo = DigestRepository.getInstance(application)
  private val flags = MutableStateFlow(
    DigestFlags(
      notificationAccessGranted = PaymentNotificationListenerService.isPermissionGranted(application),
    ),
  )

  val uiState: StateFlow<DigestUiState> = combine(
    repo.items,
    repo.noiseCount,
    repo.rules,
    flags,
  ) { items, noise, rules, f ->
    DigestUiState(
      activeTab = f.activeTab,
      filter = f.filter,
      items = items,
      noiseCount = noise,
      rules = rules,
      notificationAccessGranted = f.notificationAccessGranted,
      selectedItem = f.selectedItem,
      message = f.message,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = DigestUiState(
      items = repo.items.value,
      noiseCount = repo.noiseCount.value,
      rules = repo.rules.value,
      notificationAccessGranted = flags.value.notificationAccessGranted,
    ),
  )

  fun refreshPermission() {
    flags.update {
      it.copy(notificationAccessGranted = PaymentNotificationListenerService.isPermissionGranted(getApplication()))
    }
  }

  fun selectTab(tab: DigestTab) = flags.update { it.copy(activeTab = tab) }
  fun selectFilter(filter: DigestFilter) = flags.update { it.copy(filter = filter) }
  fun openDetail(item: DigestItem) = flags.update { it.copy(selectedItem = item) }
  fun closeDetail() = flags.update { it.copy(selectedItem = null) }
  fun consumeMessage() = flags.update { it.copy(message = null) }
  fun showMessage(text: String) = flags.update { it.copy(message = text) }

  fun toggleDone(itemId: String) {
    repo.toggleDone(itemId)
    flags.update { it.copy(selectedItem = null) }
  }

  fun deleteItem(itemId: String) {
    repo.deleteItem(itemId)
    flags.update { it.copy(selectedItem = null, message = "已移除") }
  }

  fun clearDemoData() {
    repo.clearDemoData()
    showMessage("已清空示例")
  }

  fun updateRules(transform: (DigestRules) -> DigestRules) = repo.updateRules(transform)

  fun applyPreset(preset: RulePreset) {
    repo.updateRules { preset.rules }
    showMessage("已应用「${preset.label}」模板")
  }
}
