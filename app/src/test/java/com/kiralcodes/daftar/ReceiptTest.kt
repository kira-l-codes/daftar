package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 1.25.0: the receipt photos — their names, their counts, and how they ride in the ledger and in the backup. */
class ReceiptTest {
    private val today = LocalDate.of(2026, 12, 10)

    private fun tx(id: String, d: String, pics: List<String> = emptyList(), cat: String = "food") =
        Tx(id, TxKind.EXPENSE, "a1", "", Cur.USD, 4500, cat, d, "", "", emptyList(), pics)

    private fun ledger(vararg txs: Tx) = LedgerData(accounts = listOf(Account("a1", "كاش")), txs = txs.toList())

    @Test fun namesAreTheAppsOwn() {
        assertTrue(ReceiptLogic.validName("pm3k9x1.jpg"))
        assertTrue(ReceiptLogic.validName("p1a2.jpg"))
        assertFalse(ReceiptLogic.validName("../../secret.jpg"))
        assertFalse(ReceiptLogic.validName("photo.PNG"))
        assertFalse(ReceiptLogic.validName("pm3k9x1.jpg.exe"))
        assertFalse(ReceiptLogic.validName(""))
        assertFalse(ReceiptLogic.validName(null))
    }

    @Test fun newNamesAreUnique() {
        val a = ReceiptLogic.newName(1_700_000_000_000, 1234)
        val b = ReceiptLogic.newName(1_700_000_000_001, 1234)
        assertTrue(ReceiptLogic.validName(a))
        assertTrue(ReceiptLogic.validName(b))
        assertTrue(a != b)
    }

    @Test fun cleaningDropsBadNamesRepeatsAndExtraPhotos() {
        val clean = ReceiptLogic.clean(listOf("p1.jpg", "p1.jpg", "bad.png", "p2.jpg", "p3.jpg", "p4.jpg"))
        assertEquals(listOf("p1.jpg", "p2.jpg", "p3.jpg"), clean)
        assertEquals(ReceiptLogic.MAX_PICS, clean.size)
    }

    @Test fun countsAndOrdering() {
        val d = ledger(
            tx("t1", "2026-12-09", listOf("p1.jpg")),
            tx("t2", "2026-12-10"),
            tx("t3", "2026-11-02", listOf("p2.jpg")),
            tx("t4", "2026-12-01"),
        )
        assertEquals(2, ReceiptLogic.withPhoto(d))
        assertEquals(listOf("t1", "t3"), ReceiptLogic.receipts(d).map { it.id })
        assertEquals(listOf("t3"), ReceiptLogic.receiptsIn(d, "2026-11").map { it.id })
        assertEquals(listOf("t2", "t4"), ReceiptLogic.withoutPhoto(d).map { it.id })
    }

    @Test fun orphanFilesAreTheOnesNoMovementPointsAt() {
        val d = ledger(tx("t1", "2026-12-09", listOf("p1.jpg", "p2.jpg")))
        assertEquals(listOf("p3.jpg"), ReceiptLogic.orphans(d, listOf("p1.jpg", "p2.jpg", "p3.jpg")))
        assertEquals(setOf("p1.jpg", "p2.jpg"), ReceiptLogic.referenced(d))
    }

    @Test fun photosRideInTheLedgerAndBadOnesAreDropped() {
        val d = ledger(tx("t1", "2026-12-09", listOf("p1.jpg", "p2.jpg")))
        val back = Ledger.decode(Ledger.encode(d))
        assertEquals(listOf("p1.jpg", "p2.jpg"), back?.txs?.first()?.pics)

        val hostile = """{"v":1,"accounts":[{"id":"a1","name":"كاش"}],"txs":[{"id":"t1","k":"e","acc":"a1","c":"usd","a":4500,"cat":"food","d":"2026-12-09","pic":["../../etc/passwd","p9.jpg"]}]}"""
        assertEquals(listOf("p9.jpg"), Ledger.decode(hostile)?.txs?.first()?.pics)
    }

    @Test fun aMovementWithNoPhotosWritesNoPhotoList() {
        val json = Ledger.encode(ledger(tx("t1", "2026-12-09")))
        assertFalse(json.contains("\"pic\""))
    }

    @Test fun anOlderFileReadsAsAMovementWithNoPhotos() {
        val old = """{"v":1,"accounts":[{"id":"a1","name":"كاش"}],"txs":[{"id":"t1","k":"e","acc":"a1","c":"usd","a":4500,"cat":"food","d":"2026-12-09","n":""}]}"""
        val back = Ledger.decode(old)
        assertEquals(1, back?.txs?.size)
        assertTrue(back!!.txs.first().pics.isEmpty())
    }

    @Test fun theDriveNameSaysWhetherTheCopyCarriesPhotos() {
        assertTrue(DriveLogic.fileName(CopyKind.AUTO, 1_700_000_000_000L, zip = true).endsWith(".zip"))
        assertTrue(DriveLogic.fileName(CopyKind.AUTO, 1_700_000_000_000L).endsWith(".json"))
        assertEquals(CopyKind.AUTO, DriveLogic.kindOf(DriveLogic.fileName(CopyKind.AUTO, 1_700_000_000_000L, zip = true)))
        assertEquals(CopyKind.SAFETY, DriveLogic.kindOf(DriveLogic.fileName(CopyKind.SAFETY, 1_700_000_000_000L, zip = true)))
        assertNull(DriveLogic.kindOf("daftar-auto-20261210-120000.txt"))
    }

    @Test fun theCardLineSaysWhatWasPaid() {
        val d = ledger(tx("t1", "2026-12-09", listOf("p1.jpg")))
        val line = ReceiptLogic.card(d, d.txs.first(), today)
        assertTrue(line.contains("45"))
        assertTrue(line.contains("09/12/2026"))
    }
}
