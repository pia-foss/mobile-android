package com.kape.settings.ui.vm

import com.kape.data.vpnserver.VpnServer.ServerGroup
import com.kape.data.vpnserver.VpnServerInfo
import com.kape.localprefs.api.DipStore
import com.kape.localprefs.api.SettingsStore
import com.kape.localprefs.data.settings.AutomaticSettings
import com.kape.regions.vpn.data.openVpnApiKey
import com.kape.regions.vpn.domain.usecase.GetVpnServerInfoUseCase
import com.kape.settings.data.OpenVpnSettings
import com.kape.settings.data.Transport
import com.kape.settings.data.VpnProtocols
import com.kape.settings.data.WireGuardSettings
import com.kape.settings.domain.usecase.ReconnectPrompt
import com.kape.settings.domain.usecase.SelectProtocolUseCase
import com.kape.settings.domain.usecase.SetTransportUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ProtocolSettingsViewModelTest {
    private val openVpn = MutableStateFlow(OpenVpnSettings(transport = Transport.UDP, port = "8080"))
    private val wireGuard = MutableStateFlow(WireGuardSettings(useAmnezia = false))
    private val auto = MutableStateFlow(AutomaticSettings(useSmallPackets = false))
    private val dedicatedIpPorts = MutableStateFlow<List<Map<String, List<Int>>>>(emptyList())

    // A stateful fake: like DataStore, a save is visible to the next read.
    private val prefs =
        mockk<SettingsStore> {
            every { selectedProtocol } returns MutableStateFlow(VpnProtocols.WireGuard)
            every { openVpnSettings } returns openVpn
            every { wireGuardSettings } returns wireGuard
            every { autoSettings } returns auto
            coEvery { getOpenVpnSettingsNow() } answers { openVpn.value }
            coEvery { getWireGuardSettingsNow() } answers { wireGuard.value }
            coEvery { getAutoSettingsNow() } answers { auto.value }
            coEvery { setOpenVpnSettings(any()) } answers { openVpn.value = firstArg() }
            coEvery { setWireGuardSettings(any()) } answers { wireGuard.value = firstArg() }
            coEvery { setAutoSettings(any()) } answers { auto.value = firstArg() }
        }
    private val selectProtocol = mockk<SelectProtocolUseCase> { coEvery { this@mockk(any()) } returns Unit }
    private val setTransport = mockk<SetTransportUseCase>()
    private val reconnectPrompt = mockk<ReconnectPrompt> { every { onSettingChanged() } returns true }
    private val serverInfo = VpnServerInfo(udpPorts = listOf(8080, 53, 8080), tcpPorts = listOf(443, 80))

    private lateinit var viewModel: ProtocolSettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel =
            ProtocolSettingsViewModel(
                prefs = prefs,
                selectProtocolUseCase = selectProtocol,
                setTransportUseCase = setTransport,
                reconnectPrompt = reconnectPrompt,
                getServerInfo = mockk<GetVpnServerInfoUseCase> { coEvery { this@mockk() } returns serverInfo },
                dipPrefs =
                    mockk<DipStore> {
                        every { this@mockk.dedicatedIpPorts } returns
                            this@ProtocolSettingsViewModelTest.dedicatedIpPorts
                    },
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `changing an OpenVPN setting saves it and offers to reconnect`() =
        runTest {
            viewModel.setPort("53")
            assertEquals("8080", openVpn.value.port)
            runCurrent()

            assertEquals("53", openVpn.value.port)
            verify(exactly = 1) { reconnectPrompt.onSettingChanged() }
        }

    @Test
    fun `re-selecting the current OpenVPN value does not offer to reconnect`() =
        runTest {
            viewModel.setPort("8080")
            runCurrent()

            coVerify(exactly = 1) { prefs.setOpenVpnSettings(any()) }
            verify(exactly = 0) { reconnectPrompt.onSettingChanged() }
        }

    @Test
    fun `toggling Amnezia offers to reconnect only when the value changes`() =
        runTest {
            viewModel.setWireGuardEnableAmnezia(true)
            runCurrent()
            viewModel.setWireGuardEnableAmnezia(true)
            runCurrent()

            assertTrue(wireGuard.value.useAmnezia)
            verify(exactly = 1) { reconnectPrompt.onSettingChanged() }
        }

    @Test
    fun `toggling automatic small packets offers to reconnect only when the value changes`() =
        runTest {
            viewModel.setAutoEnableSmallPackets(false)
            runCurrent()
            verify(exactly = 0) { reconnectPrompt.onSettingChanged() }

            viewModel.setAutoEnableSmallPackets(true)
            runCurrent()

            assertTrue(auto.value.useSmallPackets)
            verify(exactly = 1) { reconnectPrompt.onSettingChanged() }
        }

    @Test
    fun `transport change offers to reconnect only when the use case reports a change`() =
        runTest {
            coEvery { setTransport(Transport.TCP) } returns true
            coEvery { setTransport(Transport.UDP) } returns false

            viewModel.setTransport(Transport.UDP)
            runCurrent()
            coVerify(exactly = 1) { setTransport(Transport.UDP) }
            verify(exactly = 0) { reconnectPrompt.onSettingChanged() }

            viewModel.setTransport(Transport.TCP)
            runCurrent()
            verify(exactly = 1) { reconnectPrompt.onSettingChanged() }
        }

    @Test
    fun `selecting a protocol goes through the use case`() =
        runTest {
            viewModel.selectProtocol(VpnProtocols.OpenVPN)
            runCurrent()

            coVerify { selectProtocol(VpnProtocols.OpenVPN) }
        }

    @Test
    fun `ports follow the selected transport, without duplicates`() =
        runTest {
            collect { viewModel.ports.collect {} }
            runCurrent()
            assertEquals(mapOf(8080 to "8080", 53 to "53"), viewModel.ports.value)

            openVpn.value = openVpn.value.copy(transport = Transport.TCP)
            runCurrent()
            assertEquals(mapOf(443 to "443", 80 to "80"), viewModel.ports.value)

            openVpn.value = openVpn.value.copy(transport = Transport.AUTO)
            runCurrent()
            assertEquals(emptyMap<Int, String>(), viewModel.ports.value)
        }

    @Test
    fun `dedicated IP ports follow the selected transport, merged across IPs without duplicates`() =
        runTest {
            val udp = ServerGroup.OPENVPN_UDP.openVpnApiKey()!!
            val tcp = ServerGroup.OPENVPN_TCP.openVpnApiKey()!!
            dedicatedIpPorts.value = listOf(mapOf(udp to listOf(1194, 8080), tcp to listOf(443)), mapOf(udp to listOf(8080, 53)))
            collect { viewModel.dipPorts.collect {} }
            runCurrent()

            assertEquals(listOf(1194, 8080, 53), viewModel.dipPorts.value)

            openVpn.value = openVpn.value.copy(transport = Transport.TCP)
            runCurrent()
            assertEquals(listOf(443), viewModel.dipPorts.value)

            openVpn.value = openVpn.value.copy(transport = Transport.AUTO)
            runCurrent()
            assertEquals(emptyList<Int>(), viewModel.dipPorts.value)
        }

    private fun TestScope.collect(block: suspend () -> Unit) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { block() }
    }
}