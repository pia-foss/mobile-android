package com.kape.vpnconnect.platformsdk

import com.kape.network.pinning.EndpointIdentity
import com.kape.network.pinning.PinnedHttpClientFactory
import com.kape.network.pinning.SocketProtector
import com.kape.platformsdk.vpn.service.models.IpAddress
import com.kape.platformsdk.vpn.wireguard.WireGuardEndpointConfiguration
import com.kape.platformsdk.vpn.wireguard.WireGuardObfuscation
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.amnezia.awg.crypto.Key
import org.amnezia.awg.crypto.KeyPair

// Answers every request from an interceptor, so nothing reaches the network.
internal class FakePinnedClientFactory(
    private val status: Int = 200,
    private val body: String,
) : PinnedHttpClientFactory {
    val pinnedIdentities = mutableListOf<List<EndpointIdentity>>()
    val protectors = mutableListOf<SocketProtector?>()
    val requests = mutableListOf<Request>()

    override fun create(
        knownEndpoints: List<EndpointIdentity>,
        socketProtector: SocketProtector?,
    ): HttpClient {
        pinnedIdentities += knownEndpoints
        protectors += socketProtector
        return HttpClient(OkHttp) {
            engine {
                addInterceptor { chain ->
                    requests += chain.request()
                    Response
                        .Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(status)
                        .message("")
                        .body(body.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
        }
    }
}

internal fun endpoint(certDn: String = CERT_DN) =
    WireGuardEndpointConfiguration(IpAddress.V4("10.0.0.2"), 1337, IpAddress.V4(AUTH_IP), AUTH_PORT, certDn, WireGuardObfuscation.None)

internal fun publicKeyOf(privateKeyBase64: String): String = KeyPair(Key.fromBase64(privateKeyBase64)).publicKey.toBase64()

internal const val AUTH_IP = "10.0.0.1"
internal const val AUTH_PORT = 1443
internal const val CERT_DN = "server-a"
internal const val VPN_TOKEN = "vpn_token_abc+/="
internal const val SERVER_VIP = "10.10.0.1"
internal const val NO_PRESHARED_KEY = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="