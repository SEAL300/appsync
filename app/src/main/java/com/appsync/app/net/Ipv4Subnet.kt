package com.appsync.app.net

/** IPv4 CIDR membership helper. */
object Ipv4Subnet {
    fun isSameSubnet(a: String, b: String, prefixLength: Int): Boolean {
        if (prefixLength !in 0..32) return false
        fun parse(value: String): Long? {
            val parts = value.split('.')
            if (parts.size != 4) return null
            var result = 0L
            for (part in parts) {
                val octet = part.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                result = (result shl 8) or octet.toLong()
            }
            return result
        }
        val first = parse(a) ?: return false
        val second = parse(b) ?: return false
        val mask = if (prefixLength == 0) 0L else (0xFFFF_FFFFL shl (32 - prefixLength)) and 0xFFFF_FFFFL
        return (first and mask) == (second and mask)
    }
}
