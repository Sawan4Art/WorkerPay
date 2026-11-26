package com.workerpay.app

import android.content.Context
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

/** كل ما بتظهره الشاشات: العمال + الحركات + التصفيات + حالة مؤقتة (تحميل/رسالة) */
data class UiState(
    val workers: List<Worker> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val message: String = ""    // رسالة توست/سناك بار قصيرة
)

/**
 * الـ ViewModel المركزي: كل العمليات (إضافة عامل، حضور، سحب، تعديل، حذف، تصفية)
 * بتمر من هنا عشان تضمن إعادة الحساب والتخزين.
 */
class AppViewModel(private val ctx: Context) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val ids = AtomicLong(System.currentTimeMillis())

    init {
        reload()
    }

    fun reload() {
        _state.value = _state.value.copy(
            workers = Store.loadWorkers(ctx).filterNot { it.archived },
            entries = Store.loadEntries(ctx),
            settlements = Store.loadSettlements(ctx)
        )
    }

    fun postMessage(msg: String) {
        _state.value = _state.value.copy(message = msg)
    }

    fun clearMessage() {
        if (_state.value.message.isNotEmpty())
            _state.value = _state.value.copy(message = "")
    }

    /** إضافة أو تعديل عامل. بيرجع null لو الرقم مكرر لنفس الرقم المعروض. */
    fun saveWorker(
        editing: Worker?,
        name: String,
        phone: String,
        rate: Double,
        note: String,
        pin: String = editing?.pin ?: ""
    ): String? {
        val norm = Phone.normalize(phone)
        if (!Phone.isValid(norm)) return Phone.invalidMessage(phone)
        if (name.isBlank()) return "اكتب الاسم"
        if (rate <= 0.0) return "اليومية لازم تكون أكبر من صفر"
        val dup = _state.value.workers.any {
            it.id != (editing?.id ?: -1L) && Phone.normalize(it.phone) == norm
        }
        if (dup) return "الرقم ده مسجل قبل كده لنفس صنايعي تاني"

        val list = _state.value.workers.toMutableList()
        if (editing == null) {
            list.add(
                Worker(
                    id = ids.incrementAndGet(),
                    name = name.trim(),
                    phone = norm,
                    dailyRate = rate,
                    note = note.trim(),
                    pin = pin.trim()
                )
            )
        } else {
            val i = list.indexOfFirst { it.id == editing.id }
            if (i >= 0) list[i] = editing.copy(
                name = name.trim(),
                phone = norm,
                dailyRate = rate,
                note = note.trim(),
                pin = pin.trim()
            )
        }
        Store.saveWorkers(ctx, list)
        reload()
        return null
    }

    /** حضور يوم شغل (لسه مش موجود لنفس اليوم) */
    fun addAttendance(workerId: Long, date: String): Boolean {
        val exists = _state.value.entries.any { it.workerId == workerId && it.kind == EntryKind.ATTEND && it.date == date }
        if (exists) return false
        val list = _state.value.entries.toMutableList()
        list.add(Entry(id = ids.incrementAndGet(), workerId = workerId, date = date, kind = EntryKind.ATTEND, amount = 0.0))
        Store.saveEntries(ctx, list)
        reload()
        return true
    }

    /** تسجيل سحب/مصروف بقاعدة عدم تجاوز الرصيد المتاح */
    fun addExpense(workerId: Long, date: String, amount: Double, note: String): String? {
        if (amount <= 0.0) return "اكتب مبلغ أكبر من صفر"
        val worker = _state.value.workers.firstOrNull { it.id == workerId } ?: return "الصنايعي مش موجود"
        if (!Accounting.canWithdraw(worker, _state.value.entries, amount)) {
            return Accounting.withdrawLimitMessage(worker, _state.value.entries)
        }
        val list = _state.value.entries.toMutableList()
        list.add(Entry(id = ids.incrementAndGet(), workerId = workerId, date = date, kind = EntryKind.EXPENSE, amount = amount, note = note.trim()))
        Store.saveEntries(ctx, list)
        reload()
        return null
    }

    /** حذف حركة واحدة (لو دخلت بالغلط) */
    fun deleteEntry(entryId: Long) {
        val list = _state.value.entries.filterNot { it.id == entryId }
        Store.saveEntries(ctx, list)
        reload()
    }

    /** حذف/أرشفة عامل مع كل حركاته وتصفياته */
    fun deleteWorker(workerId: Long) {
        Store.saveWorkers(ctx, _state.value.workers.filterNot { it.id == workerId })
        Store.saveEntries(ctx, _state.value.entries.filterNot { it.workerId == workerId })
        Store.saveSettlements(ctx, _state.value.settlements.filterNot { it.workerId == workerId })
        reload()
    }

    /** أرشفة بدون حذف (بيخفيه من القائمة الرئيسية) */
    fun archiveWorker(workerId: Long, archived: Boolean) {
        val list = _state.value.workers.map { if (it.id == workerId) it.copy(archived = archived) else it }
        Store.saveWorkers(ctx, list)
        reload()
    }

    /** إغلاق يوم شغل جماعي: حضور للكل المحددين في نفس التاريخ */
    fun bulkAttendance(date: String, workerIds: List<Long>): Int {
        var added = 0
        for (id in workerIds) if (addAttendance(id, date)) added++
        return added
    }

    // ————————————— التصفية الأسبوعية —————————————

    /**
     * تصفية الأسبوع بالرمز السري:
     * - لازم يكون فيه PIN مسجل للصنايعي
     * - لازم الرمز يطابق
     * - بتتسجل تصفية بالمبلغ الحالي وتخلص الأسبوع
     */
    fun settleWorker(workerId: Long, pinAttempt: String): String? {
        val worker = _state.value.workers.firstOrNull { it.id == workerId }
            ?: return "الصنايعي مش موجود"

        if (worker.pin.isBlank()) return "لازم تسجّل رمز سري للصنايعي الأول من صفحة تعديل بياناته"

        if (worker.pin != pinAttempt.trim()) return "الرمز السري غلط — اكتب الرمز الصح"

        val amount = Accounting.netDue(worker, _state.value.entries)
        val wk = Accounting.currentWeekKey()
        val existing = _state.value.settlements.any { it.workerId == workerId && it.weekKey == wk }
        if (existing) return "الأسبوع ده اتصفّى خلاص"

        val list = _state.value.settlements.toMutableList()
        list.add(
            Settlement(
                id = ids.incrementAndGet(),
                workerId = workerId,
                weekKey = wk,
                date = Accounting.today(),
                amount = amount,
                confirmedPin = true
            )
        )
        Store.saveSettlements(ctx, list)
        reload()
        return null
    }

    /** هل الأسبوع الحالي مصفّى؟ (للبانر التلقائي) */
    fun isWeekSettled(workerId: Long): Boolean {
        val wk = Accounting.currentWeekKey()
        return _state.value.settlements.any { it.workerId == workerId && it.weekKey == wk }
    }
}
