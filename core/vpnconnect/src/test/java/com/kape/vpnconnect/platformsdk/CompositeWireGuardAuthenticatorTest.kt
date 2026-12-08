package com.kape.vpnconnect.platformsdk

import com.kape.platformsdk.vpn.wireguard.WireGuardAuthConfiguration
import com.kape.platformsdk.vpn.wireguard.WireGuardAuthenticator
import com.kape.platformsdk.vpn.wireguard.WireGuardObfuscation
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class CompositeWireGuardAuthenticatorTest {
    private val wgConfiguration: WireGuardAuthConfiguration = mockk()
    private val awgConfiguration: WireGuardAuthConfiguration = mockk()
    private val wg: WireGuardAuthenticator = mockk { coEvery { authenticate(any()) } returns wgConfiguration }
    private val awg: WireGuardAuthenticator = mockk { coEvery { authenticate(any()) } returns awgConfiguration }
    private val authenticator = CompositeWireGuardAuthenticator(wgAuthenticator = wg, awgAuthenticator = awg)

    @Test
    fun `amnezia endpoint - uses the amnezia authenticator`() =
        runTest {
            val amnezia = WireGuardObfuscation.Amnezia(1, 2, 3, 4, 5, 6, 7, 8, 9)

            assertSame(awgConfiguration, authenticator.authenticate(endpoint().copy(obfuscation = amnezia)))
        }

    @Test
    fun `plain endpoint - uses the wireguard authenticator`() =
        runTest {
            assertSame(wgConfiguration, authenticator.authenticate(endpoint()))
        }

    @Test
    fun `unknown obfuscation - uses the wireguard authenticator`() =
        runTest {
            assertSame(wgConfiguration, authenticator.authenticate(endpoint().copy(obfuscation = WireGuardObfuscation.Unknown)))
        }
}