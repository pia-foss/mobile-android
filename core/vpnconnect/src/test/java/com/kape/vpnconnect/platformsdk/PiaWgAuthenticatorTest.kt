package com.kape.vpnconnect.platformsdk

import com.kape.localprefs.prefs.ConnectionPrefs
import com.kape.network.pinning.EndpointIdentity
import com.kape.platformsdk.vpn.service.models.IpAddress
import com.kape.vpnconnect.domain.ConnectionDataSource
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.Socket
import java.util.Base64

internal class PiaWgAuthenticatorTest {
    private val connectionSource = mockk<ConnectionDataSource> { every { getVpnToken() } returns VPN_TOKEN }
    private val connectionPrefs = mockk<ConnectionPrefs> { coJustRun { setGateway(any()) } }
    private val protectedSockets = mutableListOf<Socket>()

    private fun authenticator(clients: FakePinnedClientFactory) =
        PiaWgAuthenticator(clients, connectionSource, connectionPrefs) { protectedSockets.add(it) }

    @Test
    fun `adds a key over a client pinned to the endpoint and returns the server's configuration`() =
        runTest {
            val clients = FakePinnedClientFactory(body = RESPONSE)

            val config = authenticator(clients).authenticate(endpoint())

            assertEquals(listOf(listOf(EndpointIdentity(AUTH_IP, CERT_DN))), clients.pinnedIdentities)
            val request = clients.requests.single()
            assertEquals("https://$AUTH_IP:$AUTH_PORT/addKey", request.url.toString().substringBefore('?'))
            val expectedAuth = "Basic " + Base64.getEncoder().encodeToString(VPN_TOKEN.toByteArray())
            assertEquals(expectedAuth, request.header("Authorization"))
            assertEquals(publicKeyOf(config.clientPrivateKey), request.url.queryParameter("pubkey"))

            assertEquals("server-public-key", config.serverPublicKey)
            assertEquals("10.10.0.5", config.internalIp)
            assertEquals(listOf("10.0.0.243"), config.dnsServers)
            assertEquals(IpAddress.V4(SERVER_VIP), config.gatewayIp)
            assertEquals(NO_PRESHARED_KEY, config.psk)
            coVerify { connectionPrefs.setGateway(SERVER_VIP) }
        }

    @Test
    fun `server rejects the key - throws without saving the gateway`() =
        runTest {
            val clients = FakePinnedClientFactory(401, body = "")

            assertThrows<IllegalStateException> { authenticator(clients).authenticate(endpoint()) }

            coVerify(exactly = 0) { connectionPrefs.setGateway(any()) }
        }

    @Test
    fun `reuses the pinned client per endpoint identity`() =
        runTest {
            val clients = FakePinnedClientFactory(body = RESPONSE)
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
    fun `the pinned client protects its sockets from the tunnel`() =
        runTest {
            val clients = FakePinnedClientFactory(body = RESPONSE)
            authenticator(clients).authenticate(endpoint())
            val socket = Socket()

            assertTrue(clients.protectors.single()!!.protect(socket))

            assertEquals(listOf(socket), protectedSockets)
        }

    private companion object {
        val RESPONSE =
            """
            {"status":"OK","server_key":"server-public-key","server_port":1337,"server_ip":"10.0.0.2",
             "server_vip":"$SERVER_VIP","peer_ip":"10.10.0.5","peer_pubkey":"ignored","dns_servers":["10.0.0.243"]}
            """.trimIndent()
    }
}