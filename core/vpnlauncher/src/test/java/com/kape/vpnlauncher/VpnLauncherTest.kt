package com.kape.vpnlauncher

import com.kape.contracts.ConnectionManager
import com.kape.contracts.PermissionStatus
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class VpnLauncherTest {
    private val permissionStatus = mockk<PermissionStatus>()
    private val connectionManager = mockk<ConnectionManager>(relaxed = true)
    private val launcher = VpnLauncher(permissionStatus, connectionManager, TestScope(UnconfinedTestDispatcher()))

    @Test
    fun `launchVpn connects when the vpn profile is installed`() {
        every { permissionStatus.isVpnProfileInstalled() } returns true

        launcher.launchVpn()

        coVerify(exactly = 1) { connectionManager.connectToLastKnownOrOptimalServer() }
    }

    @Test
    fun `launchVpn does not connect when the vpn profile is missing`() {
        every { permissionStatus.isVpnProfileInstalled() } returns false

        launcher.launchVpn()

        coVerify(exactly = 0) { connectionManager.connectToLastKnownOrOptimalServer() }
    }

    @Test
    fun `stopVpn disconnects`() {
        launcher.stopVpn()

        coVerify(exactly = 1) { connectionManager.disconnect() }
    }
}