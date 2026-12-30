package com.deepseek.studyhelper.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.deepseek.studyhelper.AppContainer
import com.deepseek.studyhelper.data.SettingsRepository
import com.deepseek.studyhelper.data.history.HistoryEntity
import com.deepseek.studyhelper.data.history.HistoryRepository
import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.network.DeepSeekApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object ShortcutListEditor {
  fun upsert(list: List<PanelShortcut>, item: PanelShortcut): List<PanelShortcut> {
    val idx = list.indexOfFirst { it.id == item.id }
    return if (idx >= 0) {
      list.toMutableList().apply { set(idx, item) }
    } else {
      list + item
    }
  }

  fun move(list: List<PanelShortcut>, fromIndex: Int, toIndex: Int): List<PanelShortcut> {
    if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
      return list
    }
    return list.toMutableList().apply {
      val item = removeAt(fromIndex)
      add(toIndex, item)
    }
  }

  fun deleteById(list: List<PanelShortcut>, id: String): List<PanelShortcut> {
    return list.filterNot { it.id == id }
  }
}

sealed interface ConnectionTestState {
  data object Idle : ConnectionTestState
  data object Testing : ConnectionTestState
  data class Success(val message: String) : ConnectionTestState
  data class Failure(val message: String) : ConnectionTestState
}

class MainViewModel(
  private val settingsRepository: SettingsRepository,
  private val historyRepository: HistoryRepository,
  private val apiClient: DeepSeekApiClient,
) : ViewModel() {

  val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
  val apiKey: StateFlow<String> = settingsRepository.apiKeyFlow

  val history: StateFlow<List<HistoryEntity>> = historyRepository.observeAll()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _connectionState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
  val connectionState: StateFlow<ConnectionTestState> = _connectionState.asStateFlow()

  fun saveApiKey(key: String) {
    settingsRepository.saveApiKey(key)
    _connectionState.value = ConnectionTestState.Idle
  }

  fun testApiConnection(baseUrl: String, key: String) {
    viewModelScope.launch {
      _connectionState.value = ConnectionTestState.Testing
      val result = apiClient.testConnection(baseUrl, key)
      _connectionState.value = result.fold(
        onSuccess = { ConnectionTestState.Success("连接成功，API Key 与接口地址可用。") },
        onFailure = { ConnectionTestState.Failure(it.message ?: "连接失败") },
      )
    }
  }

  fun updateSettings(transform: (AppSettings) -> AppSettings) {
    settingsRepository.updateSettings(transform)
  }

  fun upsertShortcut(shortcut: PanelShortcut) {
    settingsRepository.updateSettings { current ->
      current.copy(shortcuts = ShortcutListEditor.upsert(current.shortcuts, shortcut))
    }
  }

  fun moveShortcut(fromIndex: Int, toIndex: Int) {
    settingsRepository.updateSettings { current ->
      current.copy(shortcuts = ShortcutListEditor.move(current.shortcuts, fromIndex, toIndex))
    }
  }

  fun deleteShortcut(id: String) {
    settingsRepository.updateSettings { current ->
      current.copy(shortcuts = ShortcutListEditor.deleteById(current.shortcuts, id))
    }
  }

  fun deleteHistory(id: Long) {
    viewModelScope.launch { historyRepository.deleteById(id) }
  }

  fun clearHistory() {
    viewModelScope.launch { historyRepository.clearAll() }
  }

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MainViewModel(
        settingsRepository = container.settingsRepository,
        historyRepository = container.historyRepository,
        apiClient = container.deepSeekApiClient,
      ) as T
    }
  }
}
