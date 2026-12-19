package com.mcpay.data.db

import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun validStatus_convertsBidirectionally() {
        TransactionStatus.values().forEach { status ->
            val serialized = converters.fromStatus(status)
            assertEquals(status.name, serialized)
            val deserialized = converters.toStatus(serialized)
            assertEquals(status, deserialized)
        }
    }

    @Test
    fun unknownStatus_safelyFallsBackToUnknown() {
        assertEquals(TransactionStatus.UNKNOWN, converters.toStatus("REFUNDED"))
        assertEquals(TransactionStatus.UNKNOWN, converters.toStatus("REMOVED_STATUS"))
        assertEquals(TransactionStatus.UNKNOWN, converters.toStatus("RANDOM_STATUS"))
        assertEquals(TransactionStatus.UNKNOWN, converters.toStatus(""))
    }

    @Test
    fun validRail_convertsBidirectionally() {
        TransactionRail.values().forEach { rail ->
            val serialized = converters.fromRail(rail)
            assertEquals(rail.name, serialized)
            val deserialized = converters.toRail(serialized)
            assertEquals(rail, deserialized)
        }
    }

    @Test
    fun unknownRail_safelyFallsBackToIvr() {
        assertEquals(TransactionRail.IVR, converters.toRail("SOUNDBOX"))
        assertEquals(TransactionRail.IVR, converters.toRail("NFC"))
        assertEquals(TransactionRail.IVR, converters.toRail(""))
    }

    @Test
    fun validDirection_convertsBidirectionally() {
        TransactionDirection.values().forEach { dir ->
            val serialized = converters.fromDirection(dir)
            assertEquals(dir.name, serialized)
            val deserialized = converters.toDirection(serialized)
            assertEquals(dir, deserialized)
        }
    }

    @Test
    fun unknownDirection_safelyFallsBackToSent() {
        assertEquals(TransactionDirection.SENT, converters.toDirection("UNKNOWN_DIR"))
        assertEquals(TransactionDirection.SENT, converters.toDirection(""))
    }
}
