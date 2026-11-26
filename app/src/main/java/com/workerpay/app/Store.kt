package com.workerpay.app

import android.content.Context
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * تخزين محلي بسيط على شكل ملفات JSON (عمال + حركات + تصفيات) في internal storage.
 * بديل خفيف عن Room يكفي تمامًا لعدد معقول من الصنايعية.
 */
object Store {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val workersFile = "workers.json"
    private val entriesFile = "entries.json"
    private val settlementsFile = "settlements.json"

    private fun file(ctx: Context, name: String): File = File(ctx.filesDir, name)

    fun loadWorkers(ctx: Context): List<Worker> =
        runCatching {
            json.decodeFromString(ListSerializer(Worker.serializer()), file(ctx, workersFile).readText())
        }.getOrDefault(emptyList())

    fun saveWorkers(ctx: Context, workers: List<Worker>) {
        file(ctx, workersFile).writeText(json.encodeToString(ListSerializer(Worker.serializer()), workers))
    }

    fun loadEntries(ctx: Context): List<Entry> =
        runCatching {
            json.decodeFromString(ListSerializer(Entry.serializer()), file(ctx, entriesFile).readText())
        }.getOrDefault(emptyList())

    fun saveEntries(ctx: Context, entries: List<Entry>) {
        file(ctx, entriesFile).writeText(json.encodeToString(ListSerializer(Entry.serializer()), entries))
    }

    fun loadSettlements(ctx: Context): List<Settlement> =
        runCatching {
            json.decodeFromString(ListSerializer(Settlement.serializer()), file(ctx, settlementsFile).readText())
        }.getOrDefault(emptyList())

    fun saveSettlements(ctx: Context, settlements: List<Settlement>) {
        file(ctx, settlementsFile).writeText(json.encodeToString(ListSerializer(Settlement.serializer()), settlements))
    }
}
