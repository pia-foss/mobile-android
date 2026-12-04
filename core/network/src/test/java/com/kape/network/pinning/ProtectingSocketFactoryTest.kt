package com.kape.network.pinning

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class ProtectingSocketFactoryTest {
    private val loopback = InetAddress.getLoopbackAddress()

    @Test
    fun `every connecting overload protects a bound socket before it connects`() {
        ServerSocket(0, 50, loopback).use { server ->
            val port = server.localPort
            val overloads =
                listOf<ProtectingSocketFactory.() -> Socket>(
                    { createSocket(loopback.hostAddress, port) },
                    { createSocket(loopback, port) },
                    { createSocket(loopback.hostAddress, port, loopback, 0) },
                    { createSocket(loopback, port, loopback, 0) },
                )

            overloads.forEachIndexed { index, connect ->
                val protectedSockets = mutableListOf<Pair<Boolean, Boolean>>()
                val factory = ProtectingSocketFactory { protectedSockets.add(it.isBound to it.isConnected) }

                factory.connect().use { socket ->
                    assertEquals(listOf(true to false), protectedSockets, "overload $index")
                    assertTrue(socket.isConnected, "overload $index")
                    assertEquals(port, socket.port, "overload $index")
                }
            }
        }
    }
}