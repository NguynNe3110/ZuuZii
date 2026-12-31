package com.uzuu.shipgoal

import com.uzuu.shipgoal.data.remote.DriveBackup
import com.uzuu.shipgoal.data.remote.DriveHttp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DriveBackupTest {
    private val calls = mutableListOf<String>()
    private val json = """{"schemaVersion":4,"note":"sổ"}"""
    private val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(json.toByteArray()).joinToString("") { "%02x".format(it) }
    private var listing = """{"files":[]}"""
    private val drive = DriveBackup(object : DriveHttp() {
        override fun request(token: String, path: String, method: String, body: String?, type: String): String {
            calls += "$method $path $type $body"
            return when {
                path.contains("spaces=") -> listing
                method == "POST" -> """{"sha256Checksum":"$digest"}"""
                else -> json
            }
        }
    })

    @Test fun createsPrivateSnapshot() = runBlocking {
        drive.upload("token", json)
        drive.upload("token", json)
        assertEquals(2, calls.size)
        assertTrue(calls.all { it.startsWith("POST upload/drive/v3/files?uploadType=multipart") })
        assertTrue(calls.last().contains(""""parents":["appDataFolder"]"""))
        assertTrue(calls.last().contains(digest))
        assertTrue(calls.last().contains("zuuzii.json"))
        assertTrue(calls.last().contains("sổ"))
    }

    @Test fun legacyFileCanBeSelectedWithoutOverwritingIt() = runBlocking {
        listing = """{"files":[{"id":"abc","name":"shipgoal.json","modifiedTime":"2026-01-01T00:00:00Z"}],"nextPageToken":"a+b"}"""
        val page = drive.list("token")
        assertEquals(json, drive.download("token", page.files.single()))
        assertTrue(calls.last().startsWith("GET drive/v3/files/abc?alt=media"))
        drive.list("token", page.next)
        assertTrue(calls.last().contains("pageToken=a%2Bb"))
    }

    @Test fun checksNewVersionsAndIgnoresUnrelatedFiles() = runBlocking {
        listing = """{"files":[{"id":"x","name":"other.json"},
            {"id":"y","name":"zuuzii.json","modifiedTime":"2026-01-01T00:00:00Z",
            "appProperties":{"sha256":"$digest"}}]}"""
        val version = drive.list("token").files.single()
        assertEquals("y", version.id)
        assertEquals(json, drive.download("token", version))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { drive.download("token", version.copy(checksum = "corrupt")) }
        }
        Unit
    }

    @Test fun noSnapshotDoesNotCreateOne() = runBlocking {
        assertTrue(drive.list("token").files.isEmpty())
        assertEquals(1, calls.size)
    }

    @Test fun rejectsOversizeBeforeSending() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { drive.upload("token", "ồ".repeat(2_000_000)) }
        }
        assertTrue(calls.isEmpty())
    }
}
