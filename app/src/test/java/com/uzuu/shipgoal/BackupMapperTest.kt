package com.uzuu.shipgoal

import com.uzuu.shipgoal.data.mapper.BackupMapper
import java.time.format.DateTimeParseException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupMapperTest {
    @Test fun malformedVersionCannotBeCoercedToLegacyFormat() {
        for (version in listOf("null", "false", "1.7", "\"invalid\"", "4294967297")) {
            assertThrows(IllegalArgumentException::class.java) {
                BackupMapper.decodeJson("""{"schemaVersion":$version,"orders":[],"expenses":[]}""")
            }
        }
    }

    @Test fun legacyFormatCannotSilentlyDiscardTransactions() {
        val record = """{"id":"a","date":"2026-01-01","time":"12:00","amount":10,"income":false,"category":"A","note":""}"""
        for (prefix in listOf("", "\"schemaVersion\":1,")) {
            assertThrows(IllegalArgumentException::class.java) {
                BackupMapper.decodeJson("""{$prefix"orders":[],"expenses":[],"records":[$record]}""")
            }
        }
    }

    @Test fun unversionedOrdersSupportLegacyAndMissingTime() {
        val data = BackupMapper.decodeJson("""
            {"expenses":[],"orders":[
                {"id":"a","amount":10,"time":"8:04"},
                {"id":"b","amount":20,"timeLabel":"19:20"},
                {"id":"c","amount":30}
            ]}
        """.trimIndent())
        assertEquals(listOf("08:04", "19:20", "00:00"), data.orders.map { it.timeLabel })
        assertEquals(data, BackupMapper.decodeJson(BackupMapper.encodeJson(data)))
    }

    @Test fun invalidOrderTimeFailsBeforeImport() {
        for (key in listOf("timeLabel", "time")) {
            assertThrows(DateTimeParseException::class.java) {
                BackupMapper.decodeJson("""
                    {"schemaVersion":2,"expenses":[],"records":[],
                        "orders":[{"id":"a","amount":10,"$key":"25:61"}]}
                """.trimIndent())
            }
        }
    }
}
