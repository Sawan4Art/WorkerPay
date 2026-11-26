package com.workerpay.app

import android.content.Context
import android.content.Intent
import android.net.Uri

/** أدوات أرقام الموبايل المصرية وتطبيعها قبل الفتح على واتساب */
object Phone {

    private val arabicDigits = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9'
    )

    /**
     * تطبيع الرقم:
     * - يحوّل الأرقام العربية-الهندية (٠١٢٣) لأرقام لاتينية
     * - يشيل المسافات والرموز
     * - موبايل مصري بدون كود دولة (01xxxxxxxxx) يتحول إلى +201xxxxxxxxx
     * - مكتوب 0020... أو 20... يتحول لـ +...
     */
    fun normalize(raw: String): String {
        val s = raw.trim().map { arabicDigits[it] ?: it }
            .joinToString("")
            .filter { it.isDigit() || it == '+' }

        if (s.startsWith("+")) return s
        if (s.startsWith("00")) return "+" + s.removePrefix("00").removePrefix("0")
        if (s.startsWith("01") && s.length == 11) return "+2" + s   // 01012345678 -> +201012345678
        if (s.startsWith("20") && s.length == 12) return "+" + s
        return s
    }

    /** صالح للإرسال على واتساب؟ (كود دولة + 8..15 خانة) */
    fun isValid(normalized: String): Boolean {
        if (!normalized.startsWith("+")) return false
        val digits = normalized.removePrefix("+")
        return digits.length in 8..15
    }

    /** رسالة الخطأ المناسبة لو الرقم مش صالح */
    fun invalidMessage(raw: String): String {
        val n = normalize(raw)
        return if (!n.startsWith("+"))
            "الرقم ناقص كود الدولة — اكتبه بالشكل ده: 01012345678"
        else
            "الرقم بعد التطبيع ($n) مش مكتوب صح — راجعه تاني"
    }

    /** تنسيق الرقم للعرض: 0101 234 5678 */
    fun display(normalized: String): String =
        normalized.removePrefix("+").replace(Regex("(\\d{4})(\\d{3})(\\d{4})"), "$1 $2 $3")
}

/** فتح واتساب على رقم الصنايعي مع كشف الحساب جاهز في نص الرسالة */
object WhatsApp {

    /**
     * محاولة الإرسال:
     * 1) فتح واتساب مباشرة على المحادثة والكشف مكتوب في الرسالة (wa.me?text=...)
     * 2) لو واتساب مش موجود/فشل: قائمة مشاركة عامة (المستخدم ينسخها لواتساب)
     */
    fun sendStatement(ctx: Context, rawPhone: String, message: String): Boolean {
        val norm = Phone.normalize(rawPhone)
        if (!Phone.isValid(norm)) return false
        val uri = Uri.parse("https://wa.me/${norm.removePrefix("+")}?text=${Uri.encode(message)}")
        val direct = Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.whatsapp") }
        return try {
            ctx.startActivity(direct)
            true
        } catch (_: Exception) {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            try {
                ctx.startActivity(Intent.createChooser(share, "إرسال كشف الحساب"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
