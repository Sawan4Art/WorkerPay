package com.workerpay.app

import kotlinx.serialization.Serializable

/** صنايعي / عامل: بياناته الأساسية تتسجل مرة واحدة */
@Serializable
data class Worker(
    val id: Long,
    val name: String,            // الاسم كما يكتبه المستخدم
    val phone: String,           // الرقم بصيغة أرقام عادية (هيتطبع بالتطبيع قبل الاستخدام)
    val dailyRate: Double,       // اليومية بالجنيه
    val note: String = "",       // ملاحظة/الشغل بتاعه (مثال: نجار / نقّاش)
    val pin: String = "",        // الرمز السري للتأكيد على التصفية (4 أرقام من الصنايعي نفسه)
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** حركة يومية على حساب الصنايعي */
@Serializable
data class Entry(
    val id: Long,
    val workerId: Long,
    val date: String,            // yyyy-MM-dd
    val kind: EntryKind,         // ATTEND | EXPENSE
    val amount: Double,         // للمصروف: المبلغ المسحوب
    val note: String = ""
)

enum class EntryKind { ATTEND, EXPENSE }

/**
 * تصفية أسبوعية (تتم كل خميس):
 * - weekKey: معرّف الأسبوع (سنة-رقم أسبوع ISO) اللي اتصفيت
 * - amount: الرصيد اللي اتصفى وقتها (المستحق − المسحوب)
 * - عند التصفية بيتسجل النظام أن الأسبوع ده خلص، والكشف بعدها
 *   بيبدأ من نقطة صفر (الحركات القديمة بتفضل موجودة للسجل بس مش داخلة في الرصيد)
 */
@Serializable
data class Settlement(
    val id: Long,
    val workerId: Long,
    val weekKey: Int,            // معرّف الأسبوع ISO (getWeekYear()*100 + get(WEEK_OF_YEAR))
    val date: String,            // تاريخ التصفية (yyyy-MM-dd)
    val amount: Double,          // المبلغ المصفّى وقت التصفية
    val confirmedPin: Boolean = false   // اتصفى بالرمز السري؟
)
