package com.kape.regions.shadowsocks.domain.usecase

import com.kape.regions.shadowsocks.RecordingShadowsocksRegionRepository
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

internal class RefreshShadowsocksServersUseCaseTest {
    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `refreshes the repository servers for the locale`(suspends: Boolean) =
        runTest {
            val repository = RecordingShadowsocksRegionRepository(suspends)

            RefreshShadowsocksServersUseCase(repository)("fr")

            assertEquals(listOf("fr"), repository.refreshedLocales)
        }
}