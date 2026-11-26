package com.workerpay.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * اختبارات منطق الحسابات — سيناريو محمود بالحرف:
 * يوميته 600، اشتغل 4 أيام، سحب 550 × 3 أيام متتالية،
 * في اليوم الرابع عايز يسحب 800 → لازم يُسمح بـ 750 فقط.
 */
class AccountingTest {

    private fun worker() = Worker(id = 1L, name = "محمود", phone = "+201012345678", dailyRate = 600.0)

    private fun entries(days: Int, withdrawals: List<Double>): List<Entry> {
        val list = mutableListOf<Entry>()
        var eid = 0L
        repeat(days) { d ->
            list.add(Entry(id = ++eid, workerId = 1, date = "2026-11-%02d".format(d + 1), kind = EntryKind.ATTEND, amount = 0.0))
        }
        withdrawals.forEachIndexed { i, amount ->
            list.add(Entry(id = ++eid, workerId = 1, date = "2026-11-%02d".format(i + 1), kind = EntryKind.EXPENSE, amount = amount, note = ""))
        }
        return list
    }

    @Test
    fun `mahmoud scenario - 4 days 600 - 3x550 leaves 750`() {
        val w = worker()
        // اشتغل 3 أيام وسحب 550 كل يوم → في اليوم الرابع يسأل عن 800
        val after3 = entries(3, listOf(550.0, 550.0, 550.0))
        assertEquals(1800.0, Accounting.gross(w, after3), 0.0)
        assertEquals(150.0, Accounting.netDue(w, after3), 0.0)

        // اليوم الرابع: حضور + محاولة سحب 800 → تُرفض، والمتاح 750
        val after4 = entries(4, listOf(550.0, 550.0, 550.0))
        assertEquals(750.0, Accounting.netDue(w, after4), 0.0)
        assertFalse(Accounting.canWithdraw(w, after4, 800.0))
        assertTrue(Accounting.canWithdraw(w, after4, 750.0))
        assertEquals(
            "أقصى مبلغ تقدر تسحبه دلوقتي 750 جنيه",
            Accounting.withdrawLimitMessage(w, after4)
        )
    }

    @Test
    fun `statement contains name phone and totals`() {
        val w = worker()
        val e = entries(4, listOf(550.0, 550.0, 550.0))
        val s = Accounting.statement(w, e)
        assertTrue(s.contains("محمود"))
        assertTrue(s.contains("+201012345678"))
        assertTrue(s.contains("4 يوم"))      // عدد أيام الشغل
        assertTrue(s.contains("2,400"))      // إجمالي المستحق 4×600
        assertTrue(s.contains("1,650"))      // إجمالي المسحوب 3×550
        assertTrue(s.contains("750"))        // الرصيد المتبقي
    }

    @Test
    fun `cannot withdraw before attending any day`() {
        val w = worker()
        val none = entries(0, emptyList())
        assertEquals(0.0, Accounting.netDue(w, none), 0.0)
        assertFalse(Accounting.canWithdraw(w, none, 100.0))
    }

    @Test
    fun `exact balance withdrawal allowed`() {
        val w = worker()
        val e = entries(1, emptyList())
        assertTrue(Accounting.canWithdraw(w, e, 600.0))
        assertFalse(Accounting.canWithdraw(w, e, 600.01))
    }

    @Test
    fun `arabic digits in phone normalized`() {
        // ١٢٣٤٥٦٧٨٩٠١ = 12345678901: مش صيغة موبايل مصرية → يُترك كما هو ويرفضه التحقق
        assertEquals("12345678901", Phone.normalize("١٢٣٤٥٦٧٨٩٠١"))
        assertFalse(Phone.isValid(Phone.normalize("١٢٣٤٥٦٧٨٩٠١")))
        assertEquals("+201012345678", Phone.normalize("01012345678"))
        assertEquals("+201012345678", Phone.normalize("201012345678"))
        assertEquals("+201012345678", Phone.normalize("+20 10 123 45678"))
        // 0020 1234567890 1 → +2012345678901 (كل الخانات)
        assertEquals("+2012345678901", Phone.normalize("0020 1234567890 1"))
        assertTrue(Phone.isValid(Phone.normalize("01012345678")))
        assertFalse(Phone.isValid(Phone.normalize("01012")))
    }
}
