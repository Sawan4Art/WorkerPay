package com.workerpay.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * نظام التحديثات الهوائية (OTA):
 * - يقرأ version.json من الريبو (raw.githubusercontent) ويقارنه بـ versionCode المحلي
 * - يحمّل الأيبكي الجديد في ملفات التطبيق الداخلية
 * - يفتح نافذة تنصيب APK عبر FileProvider (ACTION_INSTALL_PACKAGE)
 */
object Updater {

    /** رابط ملف بيانات الإصدار في الريبو */
    private const val VERSION_URL =
        "https://raw.githubusercontent.com/Sawan4Art/WorkerPay/main/ota/version.json"

    /** اسم ملف الأيبكي المحمّل محليًا */
    private const val APK_NAME = "workerpay-update.apk"

    private val checking = AtomicBoolean(false)

    data class UpdateInfo(val versionCode: Long, val versionName: String, val apkUrl: String, val notes: String)

    // ————————————— فحص الإصدار —————————————

    /**
     * يفحص وجود إصدار أحدث. يرجع UpdateInfo لو فيه تحديث، أو null لو نسختك آخر نسخة/فشل الفحص.
     */
    suspend fun check(ctx: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!checking.compareAndSet(false, true)) return@withContext null
        try {
            val conn = URL(VERSION_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("Cache-Control", "no-cache")
            try {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                // إزالة أسطر التعليقات (# أو //) — JSON الصارم لا يقبلها
                val clean = body.lineSequence()
                    .map { it.trim() }
                    .filterNot { it.startsWith("#") || it.startsWith("//") }
                    .joinToString("\n")
                val obj = JSONObject(clean)
                val remoteCode = obj.optLong("versionCode", 0L)
                if (remoteCode > localVersionCode(ctx)) {
                    UpdateInfo(
                        versionCode = remoteCode,
                        versionName = obj.optString("versionName", "؟"),
                        apkUrl = obj.optString("apkUrl", ""),
                        notes = obj.optString("notes", "")
                    )
                } else null
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        } finally {
            checking.set(false)
        }
    }

    fun localVersionCode(ctx: Context): Long = try {
        val pm = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pm.longVersionCode else pm.versionCode.toLong()
    } catch (_: Exception) { 0L }

    fun localVersionName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "؟"
    } catch (_: Exception) { "؟" }

    // ————————————— تحميل + تنصيب —————————————

    /**
     * يحمّل ملف APK الجديد ويرجع المسار المحلي، أو null لو فشل.
     * onProgress: (bytesRead, totalBytes)
     */
    suspend fun downloadApk(ctx: Context, url: String, onProgress: (Long, Long) -> Unit): File? =
        withContext(Dispatchers.IO) {
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 20000
                conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                try {
                    val total = if (Build.VERSION.SDK_INT >= 21) {
                        conn.contentLengthLong
                    } else {
                        conn.contentLength.toLong()
                    }
                    val target = File(ctx.filesDir, APK_NAME)
                    var read = 0L
                    conn.inputStream.use { input ->
                        target.outputStream().use { out ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                read += n
                                onProgress(read, total)
                            }
                        }
                    }
                    if (target.length() < 1024) { target.delete(); return@withContext null }
                    target
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                null
            }
        }

    /** الملف المحمّل إن وُجد سابقًا */
    fun downloadedFile(ctx: Context): File? {
        val f = File(ctx.filesDir, APK_NAME)
        return if (f.exists() && f.length() > 1024) f else null
    }

    /** يفتح شاشة تنصيب الأندرويد للـ APK المحمّل */
    fun installApk(ctx: Context): Boolean = try {
        val file = downloadedFile(ctx) ?: return false
        val uri = if (Build.VERSION.SDK_INT >= 24) {
            androidx.core.content.FileProvider.getUriForFile(
                ctx, "${ctx.packageName}.fileprovider", file
            )
        } else {
            Uri.fromFile(file)
        }
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    /** هل التطبيق مسموح له يطلب تنصيب حزم؟ */
    fun canRequestPackageInstalls(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 26) ctx.packageManager.canRequestPackageInstalls() else true

    /** يفتح إعدادات «السماح بالتنصيب من هذا المصدر» */
    fun openInstallSettings(ctx: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= 26) {
            val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${ctx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        } else true
    } catch (_: Exception) {
        false
    }

    /** مسح ملف التحديث (تحرير مساحة) */
    fun cleanup(ctx: Context) {
        downloadedFile(ctx)?.delete()
    }
}
