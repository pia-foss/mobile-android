package com.kape.connection.ui.vm

import com.kape.connection.domain.usecase.ConnectOnLaunchUseCase
import com.kape.connection.domain.usecase.ConnectUseCase
import com.kape.connection.domain.usecase.DisconnectUseCase
import com.kape.connection.domain.usecase.DisplayedServer
import com.kape.connection.domain.usecase.ObserveDisplayedServerUseCase
import com.kape.connection.domain.usecase.ObserveScreenElementsUseCase
import com.kape.connection.domain.usecase.ObserveShortcutRequestsUseCase
import com.kape.connection.domain.usecase.ShortcutRequest
import com.kape.connection.vpnServer
import com.kape.contracts.ConnectionInfoProvider
import com.kape.contracts.DedicatedIpHome
import com.kape.contracts.PermissionStatus
import com.kape.contracts.Router
import com.kape.data.ConnectionStatus
import com.kape.data.Settings
import com.kape.data.VpnPermission
import com.kape.data.VpnRegionSelection
import com.kape.localprefs.api.ConnectionStore
import com.kape.rating.data.RatingDialogType
import com.kape.rating.utils.RatingTool
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ConnectionViewModelTest {
    private val de = vpnServer("de")
    private var vpnAllowed = true
    private var inConnectState = false
    private var connected = false
    private val shortcuts = MutableSharedFlow<ShortcutRequest>(extraBufferCapacity = 4)
    private val ratingPrompts = MutableStateFlow<RatingDialogType?>(null)

    private val router = mockk<Router> { justRun { updateDestination(any()) } }
    private val connect = mockk<ConnectUseCase> { every { this@mockk(any(), any(), any()) } returns Job() }
    private val disconnect = mockk<DisconnectUseCase> { every { this@mockk() } returns Job() }
    private val ratingTool =
        mockk<RatingTool> {
            every { showRating } returns ratingPrompts
            coJustRun { updateRatingDate() }
        }
    private val connectionInfo =
        mockk<ConnectionInfoProvider> {
            every { status } returns MutableStateFlow(ConnectionStatus.DISCONNECTED)
            every { isInConnectState() } answers { inConnectState }
            every { isConnected() } answers { connected }
            justRun { requestClientIp() }
        }

    private lateinit var viewModel: ConnectionViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = createViewModel()
    }

    private fun createViewModel(
        connectOnLaunch: ConnectOnLaunchUseCase = mockk { coJustRun { this@mockk(any()) } },
        shortcutRequests: Flow<ShortcutRequest> = shortcuts,
    ) = ConnectionViewModel(
        router = router,
        permissions = mockk<PermissionStatus> { every { isVpnProfileInstalled() } answers { vpnAllowed } },
        connectionInfo = connectionInfo,
        connect = connect,
        disconnect = disconnect,
        quickConnect = mockk(),
        switchToAutomaticProtocol = mockk(),
        snooze = mockk(),
        ratingTool = ratingTool,
        problemDetector = mockk { every { showNudge } returns MutableStateFlow(false) },
        dedicatedIpHome =
            mockk<DedicatedIpHome> {
                every { observeSignupBannerVisible() } returns flowOf(false)
                coJustRun { renewDedicatedIps() }
            },
        appUpdateStatus = mockk { every { hasUpdateAvailable } returns MutableStateFlow(false) },
        paymentIssueChecker = mockk(),
        connectionPrefs = mockk<ConnectionStore> { coEvery { getSelectedVpnServerNow() } returns de },
        observeDisplayedServer =
            mockk<ObserveDisplayedServerUseCase> {
                every { this@mockk() } returns
                    flowOf(DisplayedServer(de, isOptimal = false, showOptimalLocationInfo = false))
            },
        observeScreenElements = mockk<ObserveScreenElementsUseCase> { every { this@mockk() } returns emptyFlow() },
        connectOnLaunch = connectOnLaunch,
        observeShortcutRequests = mockk<ObserveShortcutRequestsUseCase> { every { this@mockk() } returns shortcutRequests },
        networkStatus = mockk { every { isOnline } returns MutableStateFlow(true) },
    )

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the button connects to the displayed server`() =
        runTest {
            runCurrent()

            viewModel.onConnectionButtonClicked()

            verify { connect(de, true, any()) }
        }

    @Test
    fun `the button disconnects while connecting, before the tunnel is up`() =
        runTest {
            runCurrent()
            inConnectState = true

            viewModel.onConnectionButtonClicked()

            verify { disconnect() }
            verify(exactly = 0) { connect(any(), any(), any()) }
        }

    @Test
    fun `without VPN permission, the button asks for it`() =
        runTest {
            vpnAllowed = false

            viewModel.onConnectionButtonClicked()

            verify { router.updateDestination(VpnPermission) }
            verify(exactly = 0) { connect(any(), any(), any()) }
        }

    @Test
    fun `the change-server and settings shortcuts navigate`() =
        runTest {
            runCurrent()

            shortcuts.emit(ShortcutRequest.ChangeServer)
            shortcuts.emit(ShortcutRequest.OpenSettings)
            runCurrent()

            verifyOrder {
                router.updateDestination(VpnRegionSelection)
                router.updateDestination(Settings)
            }
        }

    @Test
    fun `the connect shortcut connects to the selected server`() =
        runTest {
            runCurrent()

            shortcuts.emit(ShortcutRequest.Connect)
            runCurrent()

            verify(exactly = 1) { connect(de, true, any()) }
        }

    @Test
    fun `the connect shortcut does nothing while connecting, before the tunnel is up`() =
        runTest {
            runCurrent()
            inConnectState = true

            shortcuts.emit(ShortcutRequest.Connect)
            runCurrent()

            verify(exactly = 0) { connect(any(), any(), any()) }
        }

    @Test
    fun `a pending connect shortcut waits for connect-on-launch, so it does not start a second connection`() =
        runTest {
            val launchFinished = CompletableDeferred<Unit>()
            val connectOnLaunch =
                mockk<ConnectOnLaunchUseCase> {
                    coEvery { this@mockk(any()) } coAnswers {
                        launchFinished.await()
                        inConnectState = true
                    }
                }
            createViewModel(connectOnLaunch, shortcutRequests = flowOf(ShortcutRequest.Connect))

            runCurrent()
            coVerify { connectOnLaunch(any()) }
            verify(exactly = 0) { connect(any(), any(), any()) }

            launchFinished.complete(Unit)
            runCurrent()

            verify(exactly = 0) { connect(any(), any(), any()) }
        }

    @Test
    fun `a thumbs down asks for feedback, and answering it asks again later`() =
        runTest {
            ratingPrompts.value = RatingDialogType.General
            runCurrent()
            assertEquals(RatingDialogType.General, viewModel.ratingPrompt.value)

            viewModel.onRatingThumbsDown()
            assertEquals(RatingDialogType.Feedback, viewModel.ratingPrompt.value)

            viewModel.onFeedbackFinished()
            runCurrent()
            assertNull(viewModel.ratingPrompt.value)
            coVerify { ratingTool.updateRatingDate() }
        }
}