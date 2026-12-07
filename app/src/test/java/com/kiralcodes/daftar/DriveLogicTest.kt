package com.kiralcodes.daftar

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveLogicTest {
    private fun file(id: String, name: String, created: String) = """{"id":"$id","name":"$name","createdTime":"$created","size":"120"}"""

    @Test fun namesCarryTheKindAndRoundTrip() {
        val name = DriveLogic.fileName(CopyKind.SAFETY, 0L)
        assertEquals("daftar-safety-19700101-000000.json", name)
        assertEquals(CopyKind.SAFETY, DriveLogic.kindOf(name))
        assertEquals(CopyKind.AUTO, DriveLogic.kindOf(DriveLogic.fileName(CopyKind.AUTO, 1L)))
        assertNull(DriveLogic.kindOf("notes.json"))
    }

    @Test fun listIsReadNewestFirstAndForeignFilesAreIgnored() {
        val json = """{"files":[""" + listOf(
            file("a", "daftar-auto-20261201-100000.json", "2026-12-01T10:00:00.000Z"),
            file("b", "other.txt", "2026-12-05T10:00:00.000Z"),
            file("c", "daftar-manual-20261203-100000.json", "2026-12-03T10:00:00.000Z"),
        ).joinToString(",") + "]}"
        val copies = DriveLogic.parseList(json)
        assertEquals(listOf("c", "a"), copies.map { it.id })
        assertEquals(120L, copies[0].size)
        assertEquals(emptyList<DriveCopy>(), DriveLogic.parseList("{}"))
    }

    @Test fun onlyTheNewestOfEachKindAreKept() {
        val autos = (1..9).map { DriveCopy("a$it", "x", CopyKind.AUTO, it * 1000L, 1L) }
        val safeties = (1..4).map { DriveCopy("s$it", "x", CopyKind.SAFETY, it * 1000L, 1L) }
        val manuals = listOf(DriveCopy("m1", "x", CopyKind.MANUAL, 20000L, 1L))
        val prune = DriveLogic.toPrune(autos + safeties + manuals)
        // 10 daily/manual copies: the 3 oldest go, the newest 7 stay. 4 safety copies: the 2 oldest go.
        assertEquals(setOf("a1", "a2", "a3", "s1", "s2"), prune.toSet())
        assertEquals(emptyList<String>(), DriveLogic.toPrune(autos.take(7)))
    }

    @Test fun uploadBodyHasTheFolderAndTheFile() {
        val meta = DriveLogic.metadata("daftar-auto-x.json")
        val parsed = JSONObject(meta)
        assertEquals("appDataFolder", parsed.getJSONArray("parents").getString(0))
        val body = String(DriveLogic.multipart(meta, "{\"people\":[]}", "BND"), Charsets.UTF_8)
        assertTrue(body.startsWith("--BND\r\n"))
        assertTrue(body.contains(meta))
        assertTrue(body.contains("{\"people\":[]}"))
        assertTrue(body.endsWith("\r\n--BND--"))
    }

    @Test fun onlyTheAppFolderScopeIsAskedForDriveAccess() {
        assertEquals("https://www.googleapis.com/auth/drive.appdata", DriveLogic.SCOPE)
    }
}
