package com.appsync.app.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Ipv4SubnetTest {
    @Test fun supportsCommonNon24Prefixes() {
        assertTrue(Ipv4Subnet.isSameSubnet("192.168.10.2", "192.168.11.9", 23))
        assertTrue(Ipv4Subnet.isSameSubnet("10.4.1.2", "10.4.200.9", 16))
        assertTrue(Ipv4Subnet.isSameSubnet("172.20.8.2", "172.20.11.9", 22))
    }

    @Test fun rejectsDifferentNetworksAndMalformedAddresses() {
        assertFalse(Ipv4Subnet.isSameSubnet("192.168.10.2", "192.168.12.9", 23))
        assertFalse(Ipv4Subnet.isSameSubnet("192.168.1.2", "not-an-ip", 24))
        assertFalse(Ipv4Subnet.isSameSubnet("192.168.1.2", "192.168.1.3", 33))
    }
}
