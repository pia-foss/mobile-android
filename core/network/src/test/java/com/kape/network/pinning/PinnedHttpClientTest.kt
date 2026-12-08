package com.kape.network.pinning

import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.lang.reflect.Proxy
import java.net.InetAddress
import java.net.ServerSocket
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSession
import kotlin.concurrent.thread

// Real TLS handshakes against a local server. The certificates in src/test/resources/pinning are
// test-only and self-signed: "pinned" is the one the client trusts, "rogue" has the same CN but another key.
internal class PinnedHttpClientTest {
    private val servers = mutableListOf<ServerSocket>()

    @AfterEach
    fun tearDown() = servers.forEach { it.close() }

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

    @Test
    fun `factory with invalid certificate PEM - fails closed`() {
        assertThrows<IllegalStateException> { PinnedHttpClientFactoryImpl("not a certificate").create(KNOWN) }
    }

    @Test
    fun `server slower than the request timeout - request times out`() {
        val url = startServer("pinned", responseDelayMs = 1_000)

        assertThrows<HttpRequestTimeoutException> { get(url, KNOWN, requestTimeoutMillis = 100) }
    }

    @Test
    fun `session without verified peer certificates - rejected`() {
        val session =
            Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SSLSession::class.java)) { _, _, _ ->
                throw SSLPeerUnverifiedException("no peer certificates")
            } as SSLSession

        assertFalse(verifyCommonName(CommonNameVerifier(KNOWN), LOCALHOST, session))
    }

    private fun get(
        url: String,
        knownEndpoints: List<EndpointIdentity>,
        socketProtector: SocketProtector? = null,
        requestTimeoutMillis: Long = 8_000,
    ): HttpStatusCode {
        val trust = PinnedTrustMaterial.fromPem(resource("pinned.pem").decodeToString(), JVM_KEYSTORE)
        return runBlocking {
            pinnedHttpClient(trust, knownEndpoints, socketProtector, requestTimeoutMillis).use { it.get(url).status }
        }
    }

    private fun startServer(
        certificate: String,
        responseDelayMs: Long = 0,
    ): String {
        val keyStore = KeyStore.getInstance("PKCS12").apply { load(resource("$certificate.p12").inputStream(), PASSWORD) }
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(keyStore, PASSWORD) }
        val sslContext = SSLContext.getInstance("TLS").apply { init(keyManagers.keyManagers, null, null) }
        val server = sslContext.serverSocketFactory.createServerSocket(0, 0, InetAddress.getByName(LOCALHOST))
        servers += server
        thread(isDaemon = true) {
            while (!server.isClosed) {
                // A client that rejects the certificate fails the handshake here; keep serving.
                runCatching {
                    server.accept().use { socket ->
                        val request = socket.getInputStream().bufferedReader()
                        do {
                            val line = request.readLine()
                        } while (!line.isNullOrEmpty())
                        Thread.sleep(responseDelayMs)
                        socket.getOutputStream().write(OK_RESPONSE.toByteArray())
                    }
                }
            }
        }
        return "https://$LOCALHOST:${server.localPort}/"
    }

    private fun resource(name: String): ByteArray = javaClass.getResourceAsStream("/pinning/$name")!!.use { it.readBytes() }

    private companion object {
        const val LOCALHOST = "127.0.0.1"
        const val COMMON_NAME = "server-a"
        const val JVM_KEYSTORE = "PKCS12"
        const val OK_RESPONSE = "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        val PASSWORD = "testpass".toCharArray()
        val KNOWN = listOf(EndpointIdentity(LOCALHOST, COMMON_NAME))
    }
}