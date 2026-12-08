package com.kape.regions.common.api

import com.kape.data.GenericEndpoint
import com.privateinternetaccess.regions.RegionEndpoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class PiaRegionEndpointProviderTest {
    @Test
    fun `tries the meta endpoints first, then the public server list`() {
        val meta = GenericEndpoint(endpoint = "10.0.0.1", isProxy = true, usePinnedCertificate = true, certificateCommonName = "cn")

        val endpoints = PiaRegionEndpointProvider { listOf(meta) }.regionEndpoints()

        assertEquals(
            listOf(
                RegionEndpoint("10.0.0.1", true, true, "cn"),
                RegionEndpoint("serverlist.piaservers.net", false, false, null),
            ),
            endpoints,
        )
    }
}