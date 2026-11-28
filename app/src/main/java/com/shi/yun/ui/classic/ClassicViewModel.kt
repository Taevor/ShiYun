package com.shi.yun.ui.classic

import androidx.lifecycle.ViewModel
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.ClassicBookInfo
import com.shi.yun.data.model.ClassicNodeItem
import com.shi.yun.data.repository.WorkRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 典籍详情页 UI 状态定义
 */
sealed interface ClassicUiState {
    data object Loading : ClassicUiState
    data class Success(
        val book: ClassicBookInfo,
        val nodes: List<ClassicNodeItem>,
    ) : ClassicUiState
    data object NotFound : ClassicUiState
    data class Error(val message: String) : ClassicUiState
}

/**
 * 典籍详情页 ViewModel
 *
 * 接收 `classicId`，从 [WorkRepository] 异步加载典籍元数据（名称、作者、简介）及内存组装后的目录树。
 */
class ClassicViewModel(
    private val repository: WorkRepository,
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loadJob: Job? = null
    private var currentClassicId: String? = null

    private val _uiState = MutableStateFlow<ClassicUiState>(ClassicUiState.Loading)
    val uiState: StateFlow<ClassicUiState> = _uiState.asStateFlow()

    fun loadClassic(classicId: String, forceRefresh: Boolean = false) {
        if (classicId.isBlank()) {
            _uiState.value = ClassicUiState.NotFound
            return
        }
        if (!forceRefresh && currentClassicId == classicId && _uiState.value is ClassicUiState.Success) {
            return
        }
        currentClassicId = classicId
        loadJob?.cancel()
        _uiState.value = ClassicUiState.Loading

        loadJob = scope.launch {
            val startMs = System.currentTimeMillis()
            try {
                val book = repository.getClassicById(classicId)
                if (book == null) {
                    _uiState.value = ClassicUiState.NotFound
                    return@launch
                }
                val nodes = repository.getClassicNodes(classicId)
                val duration = System.currentTimeMillis() - startMs
                AppLogger.i(
                    "ClassicViewModel",
                    "典籍详情装载成功: id=$classicId, 书名=${book.name}, 一级节点数=${nodes.size}, 耗时=${duration}ms",
                )
                _uiState.value = ClassicUiState.Success(book = book, nodes = nodes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("ClassicViewModel", "典籍详情装载失败: id=$classicId, 原因=${e.message}", e)
                _uiState.value = ClassicUiState.Error(e.message ?: "加载典籍目录失败")
            }
        }
    }

    fun dispose() {
        loadJob?.cancel()
        scope.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        dispose()
    }
}
