package com.kape.regions.shadowsocks.domain.usecase

import com.kape.regions.shadowsocks.RecordingShadowsocksRegionRepository
import com.kape.regions.shadowsocks.server
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

internal class SelectShadowsocksServerUseCaseTest {
    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `selects the server in the repository`(suspends: Boolean) =
        runTest {
            val repository = RecordingShadowsocksRegionRepository(suspends)

            SelectShadowsocksServerUseCase(repository)(server("1.1.1.1"))

            assertEquals(server("1.1.1.1"), repository.selected.value)
        }
}