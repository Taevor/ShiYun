package com.shi.yun.ui.author

import androidx.lifecycle.ViewModel
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.AuthorProfile
import com.shi.yun.data.model.Work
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
 * 作者详情页 UI 状态定义
 */
sealed interface AuthorUiState {
    data object Loading : AuthorUiState
    data class Success(
        val author: AuthorProfile,
        val works: List<Work>,
    ) : AuthorUiState
    data object NotFound : AuthorUiState
    data class Error(val message: String) : AuthorUiState
}

/**
 * 作者详情页 ViewModel
 *
 * 接收 `authorId`，从 [WorkRepository] 异步加载作者档案及该作者的全部作品列表。
 */
class AuthorViewModel(
    private val repository: WorkRepository,
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loadJob: Job? = null
    private var currentAuthorId: String? = null

    private val _uiState = MutableStateFlow<AuthorUiState>(AuthorUiState.Loading)
    val uiState: StateFlow<AuthorUiState> = _uiState.asStateFlow()

    fun loadAuthor(authorId: String, forceRefresh: Boolean = false) {
        if (authorId.isBlank()) {
            _uiState.value = AuthorUiState.NotFound
            return
        }
        if (!forceRefresh && currentAuthorId == authorId && _uiState.value is AuthorUiState.Success) {
            return
        }
        currentAuthorId = authorId
        loadJob?.cancel()
        _uiState.value = AuthorUiState.Loading

        loadJob = scope.launch {
            val startMs = System.currentTimeMillis()
            try {
                val author = repository.getAuthorById(authorId)
                if (author == null) {
                    _uiState.value = AuthorUiState.NotFound
                    return@launch
                }
                val works = repository.getWorksByAuthorId(authorId)
                val duration = System.currentTimeMillis() - startMs
                AppLogger.i(
                    "AuthorViewModel",
                    "作者档案装载成功: id=$authorId, 姓名=${author.name}, 作品数=${works.size}, 耗时=${duration}ms"
                )
                _uiState.value = AuthorUiState.Success(author = author, works = works)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("AuthorViewModel", "作者档案装载失败: id=$authorId, 原因=${e.message}", e)
                _uiState.value = AuthorUiState.Error(e.message ?: "加载作者信息失败")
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
