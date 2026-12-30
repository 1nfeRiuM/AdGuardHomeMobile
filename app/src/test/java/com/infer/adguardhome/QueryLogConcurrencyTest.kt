package com.infer.adguardhome

import androidx.lifecycle.viewModelScope
import com.infer.adguardhome.core.network.AdGuardClientFactory
import com.infer.adguardhome.core.security.CredentialCipher
import com.infer.adguardhome.data.api.QueryLogItemDto
import com.infer.adguardhome.data.api.QueryLogResponseDto
import com.infer.adguardhome.data.demo.DemoAdGuardRepository
import com.infer.adguardhome.data.local.ServerDao
import com.infer.adguardhome.data.local.ServerEntity
import com.infer.adguardhome.data.repository.AdGuardRepository
import com.infer.adguardhome.data.repository.ServerRepository
import com.infer.adguardhome.ui.querylog.QueryLogViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QueryLogConcurrencyTest {
    private class FakeDao : ServerDao {
        val active = MutableStateFlow<ServerEntity?>(ServerEntity(id = 1, name = "One", host = "one.test", isActive = true))
        override fun observeAll() = active.map { listOfNotNull(it) }
        override fun observeActive() = active
        override suspend fun getActive() = active.value
        override suspend fun getAll() = listOfNotNull(active.value)
        override suspend fun getById(id: Long) = active.value?.takeIf { it.id == id }
        override suspend fun insert(entity: ServerEntity): Long { active.value = entity; return entity.id }
        override suspend fun update(entity: ServerEntity) { active.value = entity }
        override suspend fun delete(entity: ServerEntity) { active.value = null }
        override suspend fun clearActive() { active.value = null }
        override suspend fun markActive(id: Long) { active.value = active.value?.copy(id = id) }
        override suspend fun updateVersion(id: Long, version: String) = Unit
    }

    @Test
    fun `old responses cannot replace a new search or changed server`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val dao = FakeDao()
        val users = ServerRepository(dao, CredentialCipher(), AdGuardClientFactory(Json))
        val repo = object : AdGuardRepository by DemoAdGuardRepository() {
            override suspend fun getQueryLog(olderThan: String?, limit: Int, search: String?, responseStatus: String?): Result<QueryLogResponseDto> {
                val id = dao.active.value?.id
                // Simulate transport which returns even after cancellation.
                withContext(NonCancellable) {
                    delay(if (search.isNullOrBlank() || id == 1L) 1500 else 20)
                }
                return Result.success(QueryLogResponseDto(data = listOf(QueryLogItemDto(time = "$id:$search"))))
            }
        }
        val model = QueryLogViewModel(repo, users)
        try {
            runCurrent()
            model.onSearchChanged("new")
            advanceTimeBy(350)
            runCurrent()
            dao.active.value = ServerEntity(id = 2, name = "Two", host = "two.test", isActive = true)
            runCurrent()
            advanceTimeBy(30)
            runCurrent()
            assertEquals("2:new", model.uiState.value.items.single().time)
            advanceTimeBy(2000)
            runCurrent()
            assertEquals("2:new", model.uiState.value.items.single().time)
            assertFalse(model.uiState.value.isLoading)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
