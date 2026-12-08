package com.kape.vpnconnect.platformsdk

import com.kape.connection.model.AwgObfuscationSettings
import com.kape.localprefs.api.ConnectionStore
import com.kape.network.pinning.EndpointIdentity
import com.kape.platformsdk.vpn.service.models.IpAddress
import com.kape.vpnconnect.domain.ConnectionDataSource
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.Socket

internal class PiaAwgAuthenticatorTest {
    private val connectionSource = mockk<ConnectionDataSource> { every { getVpnToken() } returns VPN_TOKEN }
    private val connectionPrefs =
        mockk<ConnectionStore> {
            coJustRun { setGateway(any()) }
            coJustRun { setAwgObfuscation(any()) }
        }

    private val protectedSockets = mutableListOf<Socket>()
    private var protectResult = true

    private fun authenticator(clients: FakePinnedClientFactory) =
        PiaAwgAuthenticator(clients, connectionSource, connectionPrefs) {
            protectedSockets += it
            protectResult
        }

    @Test
    fun `adds a key over a client pinned to the endpoint and returns the server's configuration`() =
        runTest {
            val clients = FakePinnedClientFactory(body = response(OBFUSCATION_JSON))

            val config = authenticator(clients).authenticate(endpoint())

            assertEquals(listOf(listOf(EndpointIdentity(AUTH_IP, CERT_DN))), clients.pinnedIdentities)
            val request = clients.requests.single()
            assertEquals("https://$AUTH_IP:$AUTH_PORT/add-awg-key", request.url.toString().substringBefore('?'))
            assertEquals(VPN_TOKEN, request.url.queryParameter("pt"))
            assertEquals(publicKeyOf(config.clientPrivateKey), request.url.queryParameter("pubkey"))
            assertNull(request.header("Authorization"))

            assertEquals("server-public-key", config.serverPublicKey)
            assertEquals("10.10.0.5", config.internalIp)
            assertEquals(listOf("10.0.0.243"), config.dnsServers)
            assertEquals(IpAddress.V4(SERVER_VIP), config.gatewayIp)
            assertEquals(NO_PRESHARED_KEY, config.psk)
            assertEquals(OBFUSCATION.toAmnezia(), config.obfuscation)
            coVerify { connectionPrefs.setGateway(SERVER_VIP) }
            coVerify { connectionPrefs.setAwgObfuscation(OBFUSCATION) }
        }

    @Test
    fun `no obfuscation in the response - clears the saved obfuscation`() =
        runTest {
            val config = authenticator(FakePinnedClientFactory(body = response(obfuscation = null))).authenticate(endpoint())

            assertNull(config.obfuscation)
            coVerify { connectionPrefs.setAwgObfuscation(null) }
        }

    @Test
    fun `server rejects the key - throws without saving anything`() =
        runTest {
            val clients = FakePinnedClientFactory(403, body = "")

            assertThrows<IllegalStateException> { authenticator(clients).authenticate(endpoint()) }

            coVerify(exactly = 0) { connectionPrefs.setGateway(any()) }
            coVerify(exactly = 0) { connectionPrefs.setAwgObfuscation(any()) }
        }

    @Test
    fun `reuses the pinned client per endpoint identity`() =
        runTest {
            val clients = FakePinnedClientFactory(body = response(OBFUSCATION_JSON))
            val authenticator = authenticator(clients)

            authenticator.authenticate(endpoint())
            authenticator.authenticate(endpoint())
            authenticator.authenticate(endpoint(certDn = "server-b"))

            assertEquals(
                listOf(listOf(EndpointIdentity(AUTH_IP, CERT_DN)), listOf(EndpointIdentity(AUTH_IP, "server-b"))),
                clients.pinnedIdentities,
            )
        }

    @Test
    fun `the pinned client protects its sockets from the tunnel and reports whether it could`() =
        runTest {
            val clients = FakePinnedClientFactory(body = response(OBFUSCATION_JSON))
            authenticator(clients).authenticate(endpoint())
            val protector = clients.protectors.single()!!
            val socket = Socket()

            assertTrue(protector.protect(socket))
            protectResult = false
            assertFalse(protector.protect(socket))

            assertEquals(listOf(socket, socket), protectedSockets)
        }

    private fun response(obfuscation: String?) =
        """
        {"status":"OK","server_key":"server-public-key","server_port":1337,"server_ip":"10.0.0.2",
         "server_vip":"$SERVER_VIP","peer_ip":"10.10.0.5","peer_pubkey":"ignored","dns_servers":["10.0.0.243"]
         ${obfuscation?.let { ""","obfuscation":$it""" } ?: ""}}
        """.trimIndent()

    private companion object {
        const val OBFUSCATION_JSON = """{"jc":4,"jmin":40,"jmax":70,"s1":10,"s2":20,"h1":1,"h2":2,"h3":3,"h4":4}"""
        val OBFUSCATION = AwgObfuscationSettings(4, 40, 70, 10, 20, 1, 2, 3, 4)
    }
}