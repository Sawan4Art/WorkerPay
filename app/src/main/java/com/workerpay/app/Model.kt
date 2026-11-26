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
