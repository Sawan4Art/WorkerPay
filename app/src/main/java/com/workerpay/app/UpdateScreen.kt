package com.workerpay.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * شاشة التحديثات الهوائية: فحص تلقائي عند الفتح + فحص يدوي،
 * تحميل APK بشريط تقدم، وزر تنصيب (مع طلب السماح بالتنصيب الجانبي لو مطلوب).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateScreen(vm: AppViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var info by remember { mutableStateOf<Updater.UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var downloaded by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }        // 0..1
    var readBytes by remember { mutableStateOf(0L) }
    var totalBytes by remember { mutableStateOf(-1L) }
    var installTried by remember { mutableStateOf(false) }

    // فحص تلقائي أول ما الشاشة تتفتح
    LaunchedEffect(Unit) {
        val res = Updater.check(ctx)
        info = res
        error = res == null
        checking = false
    }

    Scaffold(
        topBar = { AppTitle("التحديثات الهوائية", onBack) },
        snackbarHost = { StatusBar(vm) }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = Color(0xFF1B5E20),
                modifier = Modifier.size(64.dp)
            )
            Text(
                "نسختك الحالية: v${Updater.localVersionName(ctx)}",
                fontSize = 16.sp, fontWeight = FontWeight.Bold
            )

            when {
                // ————— بيفحص —————
                checking -> Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF7EF))
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("بفحص التحديثات…", fontSize = 15.sp)
                    }
                }

                // ————— فشل الفحص —————
                error -> Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFDECEA))
                ) {
                    Text(
                        "تعذّر الوصول لخدمة التحديث.\nاتأكد من الإنترنت وجرّب تاني.",
                        Modifier.padding(14.dp), fontSize = 14.sp
                    )
                }

                // ————— آخر نسخة —————
                info == null -> Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
                ) {
                    Text(
                        "✅ نسختك آخر نسخة — مفيش تحديث دلوقتي.",
                        Modifier.padding(14.dp), fontSize = 15.sp, color = Color(0xFF1B5E20)
                    )
                }

                // ————— فيه تحديث —————
                else -> {
                    val i = info!!
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "☁ تحديث جديد متاح: v${i.versionName}",
                                fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                color = Color(0xFF1565C0)
                            )
                            if (i.notes.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(i.notes, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                        }
                    }

                    if (!downloading && !downloaded) {
                        Button(
                            onClick = {
                                downloading = true
                                scope.launch {
                                    val f = Updater.downloadApk(ctx, i.apkUrl) { r, t ->
                                        progress = if (t > 0) r.toFloat() / t else 0f
                                        readBytes = r
                                        totalBytes = t
                                    }
                                    downloading = false
                                    downloaded = f != null
                                    if (f == null) vm.postMessage("فشل تحميل التحديث — جرّب تاني")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تحميل التحديث")
                        }
                    }

                    if (downloading) {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(
                                    "جارٍ التحميل… ${readBytes / 1048576} م.ب" +
                                        (if (totalBytes > 0) " من ${totalBytes / 1048576} م.ب" else ""),
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                if (totalBytes > 0) {
                                    LinearProgressIndicator(
                                        progress = { progress }, modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    if (downloaded) {
                        Button(
                            onClick = {
                                installTried = true
                                val ok = Updater.installApk(ctx)
                                if (!ok) {
                                    vm.postMessage("اسمح بالتنصيب من المصدر ده أولًا")
                                    Updater.openInstallSettings(ctx)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                        ) { Text("تنصيب التحديث دلوقتي") }

                        if (installTried) {
                            Text(
                                "لو التنصيب مش بدأ: فعّل «السماح من هذا المصدر» من الإعدادات اللي اتفتحت، وارجع اضغط تنصيب تاني.",
                                fontSize = 12.sp, color = Color(0xFF757575)
                            )
                        }
                    }
                }
            }

            // ————— فحص يدوي —————
            OutlinedButton(
                onClick = {
                    checking = true; error = false; downloaded = false
                    scope.launch {
                        val res = Updater.check(ctx)
                        info = res
                        error = res == null
                        checking = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("فحص التحديثات تاني") }

            Spacer(Modifier.height(12.dp))
        }
    }
}
