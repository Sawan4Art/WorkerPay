package com.workerpay.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * منطق الحسابات:
 * المستحق = (عدد أيام الحضور × اليومية) − مجموع المسحوبات
 * الرصيد المتاح للسحب = المستحق — لا يجوز سحب أكثر مما استحقه فعلاً.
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

    /** عدد أيام الحضور المسجلة للصنايعي */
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

    /** كشف الحساب المُرسل على واتساب */
    fun statement(worker: Worker, entries: List<Entry>): String {
        val w = entries.filter { it.workerId == worker.id }
            .sortedWith(compareBy({ it.date }, { it.kind }))
        val days = attendDays(entries, worker.id)
        val expenses = totalExpenses(entries, worker.id)
        val g = gross(worker, entries)
        val net = g - expenses

        val lines = StringBuilder()
        lines.append("👤 ${worker.name}\n")
        lines.append("📞 ${worker.phone}\n")
        if (worker.note.isNotBlank()) lines.append("🛠 ${worker.note}\n")
        lines.append("\n🗓 كشف الحساب\n")
        lines.append("————————————\n")
        if (w.isEmpty()) {
            lines.append("لا توجد حركات مسجلة بعد.\n")
        } else {
            for (e in w) {
                if (e.kind == EntryKind.ATTEND) {
                    lines.append("• ${fmtDisplayDate(e.date)} — حضور شغل (+${fmt(worker.dailyRate)})\n")
                } else {
                    val note = if (e.note.isNotBlank()) " — ${e.note}" else ""
                    lines.append("• ${fmtDisplayDate(e.date)} — سحب نقدية (−${fmt(e.amount)})$note\n")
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
