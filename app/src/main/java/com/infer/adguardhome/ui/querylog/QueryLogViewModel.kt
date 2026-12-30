package com.infer.adguardhome.ui.querylog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.infer.adguardhome.data.api.QueryLogItemDto
import com.infer.adguardhome.data.api.RewriteEntryDto
import com.infer.adguardhome.data.repository.AdGuardRepository
import com.infer.adguardhome.data.repository.ServerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QueryLogUiState(
    val items: List<QueryLogItemDto> = emptyList(),
    val oldest: String = "",
    val search: String = "",
    val statusFilter: String = "all",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val liveMode: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val generation: Int = 0,
)

@HiltViewModel
class QueryLogViewModel @Inject constructor(
    private val repository: AdGuardRepository,
    private val serverRepository: ServerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QueryLogUiState())
    val uiState: StateFlow<QueryLogUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var liveJob: Job? = null
    private var refreshJob: Job? = null
    private var pageJob: Job? = null
    private var requestEpoch = 0L

    private fun invalidateRequests(): Long {
        requestEpoch += 1
        refreshJob?.cancel()
        pageJob?.cancel()
        return requestEpoch
    }

    private fun replaceResults(update: (QueryLogUiState) -> QueryLogUiState) {
        invalidateRequests()
        _uiState.update { state ->
            update(state).copy(items = emptyList(), oldest = "", hasMore = false,
                isLoading = true, isRefreshing = false, isLoadingMore = false, error = null)
        }
    }

    init {
        viewModelScope.launch {
            serverRepository.activeServer.collectLatest {
                searchJob?.cancel()
                replaceResults { state -> state.copy(generation = state.generation + 1, message = null) }
                refresh()
            }
        }
    }

    fun applyInitialSearch(query: String) {
        if (query.isNotBlank() && query != _uiState.value.search) {
            searchJob?.cancel()
            replaceResults { it.copy(search = query) }
            refresh()
        }
    }

    fun onSearchChanged(query: String) {
        searchJob?.cancel()
        replaceResults { it.copy(search = query) }
        searchJob = viewModelScope.launch {
            delay(350)
            refresh()
        }
    }

    fun onStatusFilterSelected(status: String) {
        if (status == _uiState.value.statusFilter) return
        searchJob?.cancel()
        replaceResults { it.copy(statusFilter = status) }
        refresh()
    }

    fun toggleLiveMode() {
        val next = !_uiState.value.liveMode
        _uiState.update { it.copy(liveMode = next) }
        liveJob?.cancel()
        if (next) {
            liveJob = viewModelScope.launch {
                while (isActive) {
                    delay(4_000)
                    // Do not jump back to newest entries while the user is browsing older pages.
                    if (_uiState.value.items.size <= 50 && searchJob?.isActive != true) {
                        refresh(silent = true)
                    }
                }
            }
        }
    }

    fun refresh(silent: Boolean = false) {
        if (silent && (refreshJob?.isActive == true || pageJob?.isActive == true)) return
        val current = _uiState.value
        val epoch = invalidateRequests()
        _uiState.update {
            it.copy(
                isLoading = !silent && it.items.isEmpty(),
                isRefreshing = !silent && it.items.isNotEmpty(),
                isLoadingMore = false,
                error = if (silent) it.error else null,
            )
        }
        refreshJob = viewModelScope.launch {
            val res = repository.getQueryLog(
                olderThan = null,
                limit = 50,
                search = current.search,
                responseStatus = current.statusFilter,
            )
            if (epoch != requestEpoch || !isActive) return@launch
            _uiState.update { state ->
                if (res.isSuccess) {
                    val data = res.getOrNull()
                    val list = data?.data.orEmpty()
                    state.copy(
                        items = list,
                        oldest = data?.oldest.orEmpty(),
                        hasMore = list.size >= 50 && !data?.oldest.isNullOrBlank(),
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                } else {
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = res.exceptionOrNull()?.localizedMessage ?: "Ошибка загрузки журнала",
                    )
                }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore ||
            refreshJob?.isActive == true || !state.hasMore || state.oldest.isBlank()) return
        val epoch = requestEpoch
        _uiState.update { it.copy(isLoadingMore = true) }
        pageJob = viewModelScope.launch {
            val res = repository.getQueryLog(
                olderThan = state.oldest,
                limit = 50,
                search = state.search,
                responseStatus = state.statusFilter,
            )
            if (epoch != requestEpoch || !isActive) return@launch
            _uiState.update { cur ->
                if (res.isSuccess) {
                    val data = res.getOrNull()
                    val more = data?.data.orEmpty()
                    val nextOldest = data?.oldest.orEmpty()
                    cur.copy(
                        items = cur.items + more,
                        oldest = nextOldest,
                        hasMore = more.isNotEmpty() && nextOldest.isNotBlank() && nextOldest != state.oldest,
                        isLoadingMore = false,
                    )
                } else {
                    cur.copy(isLoadingMore = false, error = res.exceptionOrNull()?.localizedMessage)
                }
            }
        }
    }

    fun toggleDomainBlock(domain: String, block: Boolean) {
        val generation = _uiState.value.generation
        viewModelScope.launch {
            val res = repository.toggleDomainRule(domain, block)
            if (generation != _uiState.value.generation) return@launch
            _uiState.update {
                it.copy(
                    message = if (res.isSuccess) {
                        if (block) "Домен $domain заблокирован" else "Домен $domain добавлен в исключения"
                    } else {
                        res.exceptionOrNull()?.localizedMessage ?: "Ошибка изменения правила"
                    }
                )
            }
        }
    }

    fun addRewrite(domain: String, answer: String) {
        val generation = _uiState.value.generation
        viewModelScope.launch {
            val res = repository.addRewrite(RewriteEntryDto(domain.trim(), answer.trim()))
            if (generation != _uiState.value.generation) return@launch
            _uiState.update {
                it.copy(
                    message = if (res.isSuccess) "DNS-перезапись добавлена" else res.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun clearLog() {
        val generation = _uiState.value.generation
        searchJob?.cancel()
        invalidateRequests()
        viewModelScope.launch {
            val res = repository.clearQueryLog()
            if (generation != _uiState.value.generation) return@launch
            if (res.isSuccess) {
                replaceResults { it.copy(message = "Журнал очищен") }
            } else {
                _uiState.update { it.copy(message = res.exceptionOrNull()?.localizedMessage) }
            }
            refresh()
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
