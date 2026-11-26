package com.workerpay.app

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * منطق الحسابات:
 * المستحق = (عدد أيام الحضور × اليومية) − مجموع المسحوبات
 * الرصيد المتاح للسحب = المستحق — لا يجوز سحب أكثر مما استحقه فعلاً.
 *
 * + التصفية الأسبوعية كل خميس: الرصيد بيترصّ من آخر تصفية،
 *   ولو الخميس عدى من غير تصفية الكشف بيكمل عادي (كل الحركات بتتراكم لحد تصفية جاية).
 */
object Accounting {

    private val localeArLatn: Locale = Locale.forLanguageTag("ar-EG-u-nu-latn")

    /** تنسيق مبالغ بأرقام لاتينية وبدون كسور زائدة: 600 / 1,200.5 */
    private val moneyFmt = java.text.DecimalFormat("#,##0.##", java.text.DecimalFormatSymbols(Locale.US))

    fun fmt(n: Double): String = moneyFmt.format(n)

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** عرض التاريخ بشكل مقروء: 25 نوفمبر 2026 */
    fun fmtDisplayDate(iso: String): String = try {
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)
        if (d != null) SimpleDateFormat("d MMMM yyyy", localeArLatn).format(d) else iso
    } catch (_: Exception) {
        iso
    }

    /** اسم اليوم بالعربي (السبت..الجمعة) */
    fun dayNameArabic(iso: String): String {
        return try {
            val cal = Calendar.getInstance()
            cal.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso) ?: return ""
            when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SATURDAY -> "السبت"
                Calendar.SUNDAY -> "الأحد"
                Calendar.MONDAY -> "الاثنين"
                Calendar.TUESDAY -> "الثلاثاء"
                Calendar.WEDNESDAY -> "الأربعاء"
                Calendar.THURSDAY -> "الخميس"
                Calendar.FRIDAY -> "الجمعة"
                else -> ""
            }
        } catch (_: Exception) { "" }
    }

    /** تاريخ + اسم اليوم معًا: «الخميس 26 نوفمبر 2026» */
    fun fmtDateWithDay(iso: String): String {
        val day = dayNameArabic(iso)
        return if (day.isEmpty()) fmtDisplayDate(iso) else "$day ${fmtDisplayDate(iso)}"
    }

    // ————————————— التصفية الأسبوعية (كل خميس) —————————————

    /** مفتاح الأسبوع ISO: سنة الأسبوع × 100 + رقم الأسبوع */
    fun weekKey(iso: String): Int {
        return try {
            val cal = Calendar.getInstance()
            cal.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso) ?: return 0
            cal.setMinimalDaysInFirstWeek(4)
            (cal.get(Calendar.WEEK_OF_YEAR) + cal.get(Calendar.YEAR) * 100)
        } catch (_: Exception) { 0 }
    }

    /** هل التاريخ ده يوم خميس؟ */
    fun isThursday(iso: String): Boolean = dayNameArabic(iso) == "الخميس"

    /** مفتاح الأسبوع الحالي (بنفس معادلة weekKey) */
    fun currentWeekKey(): Int = weekKey(today())

    /**
     * تصفية الأسبوع: بتتم من آخر تصفية (أو من الأول لو مفيش):
     * - الرصيد الحالي بيتسجل كتصفية
     * - كل الحركات لحد دلوقتي بتعدّي «مصفّاة» ومش داخلة في الرصيد الجديد
     * - الكشف الجديد بيكمل من اليوم اللي بعد التصفية
     */
    fun settledEntries(workerId: Long, entries: List<Entry>, settlements: List<Settlement>): List<Entry> {
        val last = settlements
            .filter { it.workerId == workerId }
            .maxByOrNull { it.weekKey }
            ?: return emptyList()
        // الحركات اللي قبل التصفية أو في نفس يومها
        return entries.filter { it.workerId == workerId && it.date <= last.date }
    }

    /** الرصيد بعد آخر تصفية (للعرض في القائمة) */
    fun netDueSinceSettlement(worker: Worker, entries: List<Entry>, settlements: List<Settlement>): Double {
        val settled = settledEntries(worker.id, entries, settlements)
        return netDue(worker, settled)
    }

    /** آخر تصفية لصنايعي */
    fun lastSettlement(workerId: Long, settlements: List<Settlement>): Settlement? =
        settlements.filter { it.workerId == workerId }.maxByOrNull { it.weekKey }

    /** عنوان الأسبوع للعرض: أسبوع رقم كذا */
    fun weekLabel(weekKey: Int): String = "أسبوع ${weekKey % 100}"

    /** الرصيد = المستحق − المسحوب (المعادلة الأصلية) */
    fun attendDays(entries: List<Entry>, workerId: Long): Int =
        entries.count { it.workerId == workerId && it.kind == EntryKind.ATTEND }

    /** مجموع المسحوبات (المصاريف) */
    fun totalExpenses(entries: List<Entry>, workerId: Long): Double =
        entries.filter { it.workerId == workerId && it.kind == EntryKind.EXPENSE }.sumOf { it.amount }

    /** إجمالي المستحق عن الأيام المشتغلة (قبل خصم المسحوبات) */
    fun gross(worker: Worker, entries: List<Entry>): Double =
        attendDays(entries, worker.id) * worker.dailyRate

    /** الرصيد المتبقي = المستحق − المسحوب */
    fun netDue(worker: Worker, entries: List<Entry>): Double =
        gross(worker, entries) - totalExpenses(entries, worker.id)

    /** التحقق من طلب سحب جديد: يرفض أي مبلغ أكبر من الرصيد المتاح */
    fun canWithdraw(worker: Worker, entries: List<Entry>, amount: Double): Boolean =
        amount in 0.0..netDue(worker, entries)

    /** رسالة توضح الحد الأقصى المسموح سحبه دلوقتي */
    fun withdrawLimitMessage(worker: Worker, entries: List<Entry>): String =
        "أقصى مبلغ تقدر تسحبه دلوقتي ${fmt(maxOf(0.0, netDue(worker, entries)))} جنيه"

    // ————————————— كشف الحساب —————————————

    /** مفتاح تجميع اليوم */
    private data class DayGroup(val date: String)

    /**
     * كشف الحساب المُرسل على واتساب:
     * - كل يوم بيظهر بسطر واحد مجمّع: التاريخ + اسم اليوم
     *   وتحته تفاصيل المسحوبات لو فيه أكثر من واحد في نفس اليوم
     */
    fun statement(worker: Worker, entries: List<Entry>, settlements: List<Settlement> = emptyList()): String {
        val w = entries.filter { it.workerId == worker.id }
            .sortedWith(compareBy({ it.date }, { it.kind }))
        val settled = settledEntries(worker.id, entries, settlements)
        // الحركات الجديدة = كل الحركات − الحركات المصفّاة (بالمعرّف)
        val settledIds = settled.map { it.id }.toHashSet()
        val active = w.filterNot { settledIds.contains(it.id) }

        val days = attendDays(active, worker.id)
        val expenses = totalExpenses(active, worker.id)
        val g = gross(worker, active)
        val net = g - expenses

        val lines = StringBuilder()
        lines.append("👤 ${worker.name}\n")
        lines.append("📞 ${worker.phone}\n")
        if (worker.note.isNotBlank()) lines.append("🛠 ${worker.note}\n")
        lines.append("\n🗓 كشف الحساب\n")
        if (lastSettlement(worker.id, settlements) != null) {
            lines.append("(من آخر تصفية ${fmtDisplayDate(lastSettlement(worker.id, settlements)!!.date)})\n")
        }
        lines.append("————————————\n")

        if (active.isEmpty()) {
            lines.append("لا توجد حركات جديدة بعد آخر تصفية.\n")
        } else {
            // تجميع باليوم: كل يوم سطر رئيسي + تفاصيل مسحوباته
            val byDay = active.groupBy { it.date }
            for ((date, dayEntries) in byDay) {
                val attends = dayEntries.count { it.kind == EntryKind.ATTEND }
                val withdrawals = dayEntries.filter { it.kind == EntryKind.EXPENSE }
                lines.append("📅 ${fmtDateWithDay(date)}\n")
                if (attends > 0) {
                    lines.append("   ✅ حضور شغل (+${fmt(worker.dailyRate * attends)})\n")
                }
                for (wd in withdrawals) {
                    val note = if (wd.note.isNotBlank()) " — ${wd.note}" else ""
                    lines.append("   💸 سحب نقدية (−${fmt(wd.amount)})$note\n")
                }
            }
        }
        lines.append("————————————\n")
        lines.append("اليومية: ${fmt(worker.dailyRate)} جنيه\n")
        lines.append("عدد أيام الشغل: $days يوم\n")
        lines.append("إجمالي المستحق: ${fmt(g)} جنيه\n")
        lines.append("إجمالي المسحوب: ${fmt(expenses)} جنيه\n")
        lines.append("الرصيد المتبقي له: ${fmt(net)} جنيه\n")
        return lines.toString()
    }
}
