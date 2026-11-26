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

    private fun worker() = Worker(id = 1L, name = "محمود", phone = "+201012345678", dailyRate = 600.0, pin = "1234")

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

    // ————————————— اختبارات التصفية والخميس —————————————

    @Test
    fun `thursday detection and day names in arabic`() {
        // 26 نوفمبر 2026 يوم خميس بالفعل (كتب التقرير يومه)
        assertTrue(Accounting.isThursday("2026-11-26"))
        assertFalse(Accounting.isThursday("2026-11-25"))   // الأربعاء
        assertEquals("الخميس", Accounting.dayNameArabic("2026-11-26"))
        assertEquals("الأربعاء", Accounting.dayNameArabic("2026-11-25"))
        assertEquals("الجمعة", Accounting.dayNameArabic("2026-11-27"))
        // التاريخ + اليوم معًا
        assertTrue(Accounting.fmtDateWithDay("2026-11-26").contains("الخميس"))
    }

    @Test
    fun `settlement marks week as settled and statement shows only new entries`() {
        val w = worker()
        // محمود اشتغل 3 أيام (1-2-3 نوفمبر) وسحب 550 كل يوم → رصيد 150
        val e = entries(3, listOf(550.0, 550.0, 550.0))
        // تصفية يوم 4 نوفمبر بمبلغ الرصيد وقتها
        val settlements = listOf(
            Settlement(id = 1L, workerId = 1, weekKey = Accounting.weekKey("2026-11-04"),
                       date = "2026-11-04", amount = 150.0, confirmedPin = true)
        )
        // الحركات دي كلها قبل يوم التصفية → بتعدّي مصفّاة
        assertEquals(6, Accounting.settledEntries(1, e, settlements).size)
        // الكشف بعد التصفية مبيعرضش الحركات القديمة — بس الجديدة
        val after = e + Entry(id = 99L, workerId = 1, date = "2026-11-05", kind = EntryKind.ATTEND, amount = 0.0)
        val s = Accounting.statement(w, after, settlements)
        assertTrue(s.contains("(من آخر تصفية"))
        assertFalse(s.contains("1 نوفمبر"))
        assertTrue(s.contains("5 نوفمبر"))
        // الرصيد في الكشف = من الحركات الجديدة بس = 600
        assertTrue(s.contains("600 جنيه"))
    }

    @Test
    fun `week key groups days of same week`() {
        // 23-26 نوفمبر 2026 (الاثنين-الخميس) كلها نفس الأسبوع ISO (48)
        val wk1 = Accounting.weekKey("2026-11-23")
        assertEquals(wk1, Accounting.weekKey("2026-11-26"))
        // 27 نوفمبر (الجمعة) نفس الأسبوع ISO كمان — البرنامج بيصنف بالأسبوع مش بيوم
        assertEquals(wk1, Accounting.weekKey("2026-11-27"))
        // أسبوع تاني مختلف تمامًا
        assertTrue(Accounting.weekKey("2026-11-30") != wk1)
    }

    @Test
    fun `statement groups by day with day names and withdrawal details`() {
        val w = worker()
        // يوم واحد فيه سحبين منفصلين
        val e = listOf(
            Entry(id = 1, workerId = 1, date = "2026-11-26", kind = EntryKind.ATTEND, amount = 0.0),
            Entry(id = 2, workerId = 1, date = "2026-11-26", kind = EntryKind.EXPENSE, amount = 100.0, note = "غاز"),
            Entry(id = 3, workerId = 1, date = "2026-11-26", kind = EntryKind.EXPENSE, amount = 50.0, note = "مواصلات")
        )
        val s = Accounting.statement(w, e)
        // اسم اليوم بيظهر في الكشف
        assertTrue(s.contains("الخميس"))
        // تفاصيل المسحوبات بنفس اليوم بيظهروا تحت اليوم
        assertTrue(s.contains("سحب نقدية (−100) — غاز"))
        assertTrue(s.contains("سحب نقدية (−50) — مواصلات"))
        // الحضور مجمّع مرة واحدة
        assertTrue(s.contains("حضور شغل (+600)"))
        // الإجماليات
        assertTrue(s.contains("600"))
        assertTrue(s.contains("150"))
        assertTrue(s.contains("450"))
    }

    @Test
    fun `settlement statement shows only new entries after settlement`() {
        val w = worker()
        val old = listOf(
            Entry(id = 1, workerId = 1, date = "2026-11-18", kind = EntryKind.ATTEND, amount = 0.0),
            Entry(id = 2, workerId = 1, date = "2026-11-19", kind = EntryKind.ATTEND, amount = 0.0)
        )
        val new = listOf(
            Entry(id = 3, workerId = 1, date = "2026-11-25", kind = EntryKind.ATTEND, amount = 0.0)
        )
        val all = old + new
        val settlements = listOf(
            Settlement(id = 1L, workerId = 1, weekKey = Accounting.weekKey("2026-11-19"),
                       date = "2026-11-19", amount = 1200.0, confirmedPin = true)
        )
        val s = Accounting.statement(w, all, settlements)
        // الكشف بعد التصفية بيبين بس الحركات الجديدة
        assertTrue(s.contains("(من آخر تصفية"))
        assertTrue(s.contains("1 يوم"))
        assertTrue(s.contains("600"))
        // مفيش حركات قديمة بتظهر تاني
        assertFalse(s.contains("18 نوفمبر"))
    }

    @Test
    fun `pin stored on worker and four digits`() {
        val w = worker()
        assertEquals("1234", w.pin)
        assertTrue(w.pin.length == 4)
    }
}
