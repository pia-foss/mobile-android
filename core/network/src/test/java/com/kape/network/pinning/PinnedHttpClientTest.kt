package com.kape.network.pinning

import com.sun.net.httpserver.HttpsConfigurator
import com.sun.net.httpserver.HttpsServer
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.InetSocketAddress
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

// Real TLS handshakes against a local server. The certificates in src/test/resources/pinning are
// test-only and self-signed: "pinned" is the one the client trusts, "rogue" has the same CN but another key.
internal class PinnedHttpClientTest {
    private val servers = mutableListOf<HttpsServer>()

    @AfterEach
    fun tearDown() = servers.forEach { it.stop(0) }

    @Test
    fun `pinned server with the expected common name - request succeeds`() {
        val url = startServer("pinned")

        assertEquals(HttpStatusCode.OK, get(url, KNOWN))
    }

    @Test
    fun `server certificate that is not pinned, even with the expected common name - handshake fails`() {
        val url = startServer("rogue")

        assertThrows<SSLHandshakeException> { get(url, KNOWN) }
    }

    @Test
    fun `pinned server whose common name belongs to another endpoint - rejected`() {
        val url = startServer("pinned")

        assertThrows<SSLPeerUnverifiedException> { get(url, listOf(EndpointIdentity(LOCALHOST, "server-b"))) }
    }

    @Test
    fun `endpoint missing from the known list - rejected`() {
        val url = startServer("pinned")

        assertThrows<SSLPeerUnverifiedException> { get(url, listOf(EndpointIdentity("10.0.0.1", COMMON_NAME))) }
    }

    @Test
    fun `socket protector protects the connection's socket before it connects`() {
        val url = startServer("pinned")
        val protectedSockets = mutableListOf<Pair<Boolean, Boolean>>()

        get(url, KNOWN, SocketProtector { socket -> protectedSockets.add(socket.isBound to socket.isConnected) })

        assertEquals(listOf(true to false), protectedSockets)
    }

    @Test
    fun `invalid certificate PEM - fails closed instead of using the system trust store`() {
        assertThrows<IllegalStateException> { PinnedTrustMaterial.fromPem("not a certificate", JVM_KEYSTORE) }
    }

    private fun get(
        url: String,
        knownEndpoints: List<EndpointIdentity>,
        socketProtector: SocketProtector? = null,
    ): HttpStatusCode {
        val trust = PinnedTrustMaterial.fromPem(resource("pinned.pem").decodeToString(), JVM_KEYSTORE)
        return runBlocking { pinnedHttpClient(trust, knownEndpoints, socketProtector).use { it.get(url).status } }
    }

    private fun startServer(certificate: String): String {
        val keyStore = KeyStore.getInstance("PKCS12").apply { load(resource("$certificate.p12").inputStream(), PASSWORD) }
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(keyStore, PASSWORD) }
        val sslContext = SSLContext.getInstance("TLS").apply { init(keyManagers.keyManagers, null, null) }
        val server =
            HttpsServer.create(InetSocketAddress(LOCALHOST, 0), 0).apply {
                httpsConfigurator = HttpsConfigurator(sslContext)
                createContext("/") { exchange ->
                    exchange.sendResponseHeaders(200, -1)
                    exchange.close()
                }
                start()
            }
        servers += server
        return "https://$LOCALHOST:${server.address.port}/"
    }

    private fun resource(name: String): ByteArray = javaClass.getResourceAsStream("/pinning/$name")!!.use { it.readBytes() }

    private companion object {
        const val LOCALHOST = "127.0.0.1"
        const val COMMON_NAME = "server-a"
        const val JVM_KEYSTORE = "PKCS12"
        val PASSWORD = "testpass".toCharArray()
        val KNOWN = listOf(EndpointIdentity(LOCALHOST, COMMON_NAME))
    }
}