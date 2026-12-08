package com.kape.network.pinning

import com.kape.contracts.di.Qualifiers
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import org.koin.core.annotation.Named
import org.koin.core.annotation.Singleton
import java.security.cert.X509Certificate
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSession

@Singleton(binds = [PinnedHttpClientFactory::class])
internal class PinnedHttpClientFactoryImpl(
    @Named(Qualifiers.CERTIFICATE) private val certificatePem: String,
) : PinnedHttpClientFactory {
    private val trustMaterial by lazy { PinnedTrustMaterial.fromPem(certificatePem) }

    override fun create(
        knownEndpoints: List<EndpointIdentity>,
        socketProtector: SocketProtector?,
    ): HttpClient = pinnedHttpClient(trustMaterial, knownEndpoints, socketProtector)
}

internal fun pinnedHttpClient(
    trust: PinnedTrustMaterial,
    knownEndpoints: List<EndpointIdentity>,
    socketProtector: SocketProtector?,
    requestTimeoutMillis: Long = REQUEST_TIMEOUT_MS,
): HttpClient {
    val commonNameVerifier = CommonNameVerifier(knownEndpoints.toList())

    return HttpClient(OkHttp) {
        engine {
            config {
                // The handshake validates the chain against the pinned certificate through
                // this socket factory, so the hostname verifier only has to check the CN.
                sslSocketFactory(trust.sslSocketFactory, trust.trustManager)
                hostnameVerifier { endpoint, session ->
                    verifyCommonName(commonNameVerifier, endpoint, session)
                }
                socketProtector?.let { socketFactory(ProtectingSocketFactory(it)) }
            }
        }
        install(HttpTimeout) {
            this.requestTimeoutMillis = requestTimeoutMillis
        }
    }
}

internal fun verifyCommonName(
    verifier: CommonNameVerifier,
    endpoint: String,
    session: SSLSession,
): Boolean {
    val leaf =
        try {
            session.peerCertificates.firstOrNull() as? X509Certificate
        } catch (e: SSLPeerUnverifiedException) {
            return false
        }
    val commonName = leaf?.let { commonNameOf(it.subjectX500Principal) }
    return verifier.matches(endpoint, commonName)
}

private const val REQUEST_TIMEOUT_MS = 8_000L