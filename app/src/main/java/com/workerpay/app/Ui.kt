package com.workerpay.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** شاشة جذرية داخلية بسيطة بدل Navigation-Compose (شاشات قليلة) */
@Composable
fun NavRoot(vm: AppViewModel) {
    var current by remember { mutableStateOf<Route>(Route.List) }
    when (val r = current) {
        is Route.List -> WorkersListScreen(
            vm,
            onOpenWorker = { current = Route.Detail(it) },
            onAddWorker = { current = Route.Edit(null) },
            onEditWorker = { current = Route.Edit(it) },
            onBulkDay = { current = Route.BulkDay(it) }
        )
        is Route.Detail -> WorkerDetailScreen(vm, r.workerId,
            onBack = { current = Route.List },
            onEdit = { current = Route.Edit(r.workerId) }
        )
        is Route.Edit -> WorkerEditScreen(vm, r.workerId,
            onBack = { current = Route.List }
        )
        is Route.BulkDay -> BulkDayScreen(vm, r.date,
            onBack = { current = Route.List }
        )
        is Route.Update -> UpdateScreen(vm,
            onBack = { current = Route.List }
        )
    }
}

private sealed interface Route {
    data object List : Route
    data class Detail(val workerId: Long) : Route
    data class Edit(val workerId: Long?) : Route
    data class BulkDay(val date: String) : Route
    data object Update : Route
}

@Composable
fun StatusBar(vm: AppViewModel) {
    val st by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(st.message) {
        if (st.message.isNotEmpty()) {
            snackbarHostState.showSnackbar(st.message, duration = SnackbarDuration.Short)
            vm.clearMessage()
        }
    }
    SnackbarHost(hostState = snackbarHostState)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTitle(text: String, onBack: (() -> Unit)? = null) {
    TopAppBar(
        title = { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF1B5E20),
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White
        )
    )
}

@Composable
fun EmptyList(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color(0xFF757575), textAlign = TextAlign.Center, fontSize = 16.sp)
    }
}

/** دائرة حروف الاسم الأولى */
@Composable
fun NameAvatar(name: String, size: Int = 48) {
    val letter = name.trim().firstOrNull()?.toString() ?: "؟"
    Box(
        Modifier.size(size.dp).background(Color(0xFF1B5E20), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(letter, color = Color.White, fontSize = (size * 0.45).sp, fontWeight = FontWeight.Bold)
    }
}

/* ————————————————— قائمة الصنايعية ————————————————— */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkersListScreen(
    vm: AppViewModel,
    onOpenWorker: (Long) -> Unit,
    onAddWorker: () -> Unit,
    onEditWorker: (Long) -> Unit,
    onBulkDay: (String) -> Unit,
    onOpenUpdate: () -> Unit = {}
) {
    val st by vm.state.collectAsState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("حسابات الصنايعية", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { onOpenUpdate() }) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = "التحديثات الهوائية")
                    }
                    IconButton(onClick = { onBulkDay(Accounting.today()) }) {
                        Icon(Icons.Default.Check, contentDescription = "إغلاق يوم جماعي")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1B5E20),
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddWorker,
                containerColor = Color(0xFF1B5E20),
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("صنايعي جديد")
            }
        },
        snackbarHost = { StatusBar(vm) }
    ) { pad ->
        if (st.workers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                EmptyList("مفيش صنايعية مسجلين لسه.\nاضغط «صنايعي جديد» وسجّل محمود وأول يوم شغل.")
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(st.workers, key = { it.id }) { w ->
                    val net = Accounting.netDue(w, st.entries)
                    Card(
                        onClick = { onOpenWorker(w.id) },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF7EF))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NameAvatar(w.name)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(w.name, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                                     maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "يومية ${Accounting.fmt(w.dailyRate)} · ${Accounting.attendDays(st.entries, w.id)} يوم",
                                    fontSize = 13.sp, color = Color(0xFF616161)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${Accounting.fmt(net)} ج",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = if (net > 0.0) Color(0xFF1B5E20) else Color(0xFF9E9E9E)
                                )
                                Text("المتبقي له", fontSize = 11.sp, color = Color(0xFF9E9E9E))
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ————————————————— تفاصيل صنايعي ————————————————— */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerDetailScreen(vm: AppViewModel, workerId: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val st by vm.state.collectAsState()
    val ctx = LocalContext.current
    val w = st.workers.firstOrNull { it.id == workerId } ?: run { onBack(); return }
    val entries = st.entries.filter { it.workerId == workerId }.sortedWith(compareBy({ it.date }, { it.kind }))

    var showWithdraw by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { AppTitle(w.name, onBack) },
        snackbarHost = { StatusBar(vm) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val ok = WhatsApp.sendStatement(ctx, w.phone, Accounting.statement(w, st.entries))
                    if (!ok) vm.postMessage("اتفضل انسخ الكشف من المعاينة وابعته من واتساب")
                },
                containerColor = Color(0xFF128C7E),
                contentColor = Color.White
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("إرسال كشف الحساب")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(12.dp)) {

            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF7EF))) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NameAvatar(w.name, 56)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(w.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(Phone.display(w.phone), fontSize = 14.sp, color = Color(0xFF616161))
                            if (w.note.isNotBlank()) Text(w.note, fontSize = 13.sp, color = Color(0xFF757575))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        InfoCell("اليومية", "${Accounting.fmt(w.dailyRate)} ج", Modifier.weight(1f))
                        InfoCell("أيام الشغل", "${Accounting.attendDays(st.entries, w.id)}", Modifier.weight(1f))
                        InfoCell("المسحوب", "${Accounting.fmt(Accounting.totalExpenses(st.entries, w.id))} ج", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "الرصيد المتبقي له: ${Accounting.fmt(Accounting.netDue(w, st.entries))} جنيه",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { if (vm.addAttendance(w.id, Accounting.today())) vm.postMessage("اتسجل حضور اليوم") else vm.postMessage("حضور اليوم متسجل قبل كده") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                ) { Text("حضور اليوم", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Button(
                    onClick = { showWithdraw = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) { Text("سحب نقدية", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(0.6f)) {
                    Icon(Icons.Default.Edit, contentDescription = null, Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("سجل الحركات", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))

            if (entries.isEmpty()) {
                EmptyList("لسه مفيش حركات.\nسجّل حضور أو سحب.")
            } else {
                entries.reversed().forEach { e ->
                    val label = if (e.kind == EntryKind.ATTEND) {
                        "حضور شغل  +${Accounting.fmt(w.dailyRate)}"
                    } else {
                        "سحب نقدية  −${Accounting.fmt(e.amount)}" + if (e.note.isNotBlank()) " · ${e.note}" else ""
                    }
                    Card(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (e.kind == EntryKind.ATTEND) Color(0xFFE8F5E9) else Color(0xFFFDECEA)
                        )
                    ) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(Accounting.fmtDisplayDate(e.date), fontSize = 12.sp, color = Color(0xFF9E9E9E))
                            }
                            IconButton(onClick = { vm.deleteEntry(e.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFB0BEC5), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showPreview = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("معاينة كشف الحساب") }

            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD32F2F))
            ) { Text("حذف الصنايعي نهائيًا") }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showWithdraw) {
        WithdrawDialog(w, vm, onDismiss = { showWithdraw = false })
    }
    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text("معاينة الكشف") },
            text = { Text(Accounting.statement(w, st.entries), fontSize = 13.sp, lineHeight = 20.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val ok = WhatsApp.sendStatement(ctx, w.phone, Accounting.statement(w, st.entries))
                    showPreview = false
                    if (!ok) vm.postMessage("انسخ الكشف وابعته من واتساب")
                }) { Text("إرسال على واتساب") }
            },
            dismissButton = { TextButton(onClick = { showPreview = false }) { Text("إغلاق") } }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف ${w.name}؟") },
            text = { Text("هيتحذف الصنايعي وكل حركاته. متقدرش ترجعها.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteWorker(w.id); confirmDelete = false; onBack() }) { Text("حذف", color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
fun InfoCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(label, fontSize = 11.sp, color = Color(0xFF757575))
    }
}

@Composable
fun WithdrawDialog(w: Worker, vm: AppViewModel, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val st by vm.state.collectAsState()
    val limit = Accounting.netDue(w, st.entries)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سحب نقدية — ${w.name}") },
        text = {
            Column {
                Text("المتاح له دلوقتي: ${Accounting.fmt(limit)} جنيه", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it },
                    label = { Text("المبلغ (جنيه)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("ملاحظة (اختياري)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.trim().toDoubleOrNull()
                if (amt == null) {
                    vm.postMessage("اكتب المبلغ بالأرقام")
                } else {
                    val err = vm.addExpense(w.id, Accounting.today(), amt, note)
                    if (err == null) { onDismiss(); vm.postMessage("اتسجل السحب") }
                    else vm.postMessage(err)
                }
            }) { Text("تسجيل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

/* ————————————————— إضافة / تعديل صنايعي ————————————————— */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerEditScreen(vm: AppViewModel, workerId: Long?, onBack: () -> Unit) {
    val st by vm.state.collectAsState()
    val editing = workerId?.let { id -> st.workers.firstOrNull { it.id == id } }

    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var phone by remember(editing) { mutableStateOf(editing?.phone ?: "") }
    var rate by remember(editing) { mutableStateOf(editing?.dailyRate?.let { Accounting.fmt(it) } ?: "") }
    var note by remember(editing) { mutableStateOf(editing?.note ?: "") }

    Scaffold(topBar = { AppTitle(if (editing == null) "صنايعي جديد" else "تعديل بيانات", onBack) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                phone, { phone = it },
                label = { Text("الموبايل (مثال: 01012345678)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                rate, { rate = it },
                label = { Text("اليومية (جنيه)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                note, { note = it },
                label = { Text("الشغل بتاعه (اختياري — مثال: نجار)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val r = parseArabicNumber(rate.trim())
                    if (r == null) { vm.postMessage("اليومية لازم تكون رقم"); return@Button }
                    val err = vm.saveWorker(editing, name, phone, r, note)
                    if (err == null) { vm.postMessage("تم الحفظ"); onBack() }
                    else vm.postMessage(err)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
            ) { Text(if (editing == null) "حفظ الصنايعي" else "حفظ التعديلات") }
            Text("مثال محمود: الاسم «محمود»، الموبايل 01012345678، اليومية 600.", fontSize = 12.sp, color = Color(0xFF9E9E9E))
        }
    }
}

/** قراءة أرقام بتحويل الأرقام العربية لأرقام عادية */
fun parseArabicNumber(s: String): Double? {
    val normalized = s.map {
        when (it) {
            '٠' -> '0'; '١' -> '1'; '٢' -> '2'; '٣' -> '3'; '٤' -> '4'
            '٥' -> '5'; '٦' -> '6'; '٧' -> '7'; '٨' -> '8'; '٩' -> '9'
            ',' -> '.'
            else -> it
        }
    }.joinToString("")
    return normalized.toDoubleOrNull()
}

/* ————————————————— إغلاق يوم جماعي ————————————————— */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDayScreen(vm: AppViewModel, date: String, onBack: () -> Unit) {
    val st by vm.state.collectAsState()
    val selected = remember(st.workers) { mutableStateMapOf<Long, Boolean>() }

    Scaffold(topBar = { AppTitle("إغلاق يوم شغل — ${Accounting.fmtDisplayDate(date)}", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
            Text("علّم على اللي اشتغلوا النهارده:", fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            if (st.workers.isEmpty()) {
                EmptyList("مفيش صنايعية لسه.")
            } else {
                LazyColumn(Modifier.weight(1f)) {
                    items(st.workers, key = { it.id }) { w ->
                        val checked = selected.getOrDefault(w.id, false)
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (checked) Color(0xFFE8F5E9) else Color.White
                            )
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp).clickable { selected[w.id] = !checked },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { selected[w.id] = it })
                                Spacer(Modifier.width(8.dp))
                                Text(w.name, fontSize = 16.sp)
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        val ids = selected.filter { it.value }.keys.toList()
                        if (ids.isEmpty()) vm.postMessage("علّم على صنايعية الأول")
                        else {
                            val n = vm.bulkAttendance(date, ids)
                            vm.postMessage("اتسجل حضور $n صنايعي")
                            onBack()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                ) { Text("تسجيل الحضور للجميع") }
            }
        }
    }
}
