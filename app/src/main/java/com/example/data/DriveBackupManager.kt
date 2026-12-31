package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class UcuyBackupNote(
    val title: String,
    val content: String,
    val category: String,
    val pinned: Boolean
)

data class UcuyBackupTodo(
    val title: String,
    val details: String,
    val priority: String,
    val completed: Boolean,
    val dueDateMillis: Long?
)

data class UcuyBackupTransaction(
    val title: String,
    val note: String,
    val type: String,
    val category: String,
    val amount: Long,
    val occurredAtMillis: Long
)

data class UcuyBackupPayload(
    val notes: List<UcuyBackupNote>,
    val todos: List<UcuyBackupTodo>,
    val transactions: List<UcuyBackupTransaction>
)

object DriveBackupManager {
    private const val BACKUP_APP = "Ucuy Notes"
    private const val BACKUP_VERSION = 1

    fun serializeToJson(
        notes: List<NoteItem>,
        todos: List<TodoItem>,
        transactions: List<FinanceEntry>
    ): String {
        val root = JSONObject().apply {
            put("app", BACKUP_APP)
            put("version", BACKUP_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())

            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("title", n.title)
                        put("content", n.content)
                        put("category", n.category)
                        put("pinned", n.pinned)
                    })
                }
            })

            put("todos", JSONArray().apply {
                todos.forEach { t ->
                    put(JSONObject().apply {
                        put("title", t.title)
                        put("details", t.details)
                        put("priority", t.priority)
                        put("completed", t.completed)
                        if (t.dueDateMillis != null) {
                            put("dueDateMillis", t.dueDateMillis)
                        }
                    })
                }
            })

            put("transactions", JSONArray().apply {
                transactions.forEach { f ->
                    put(JSONObject().apply {
                        put("title", f.title)
                        put("note", f.note)
                        put("type", f.type)
                        put("category", f.category)
                        put("amount", f.amount)
                        put("occurredAtMillis", f.occurredAtMillis)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseFromJson(jsonText: String): Result<UcuyBackupPayload> {
        return try {
            val root = JSONObject(jsonText)
            val appName = root.optString("app")
            if (appName != BACKUP_APP && !root.has("notes") && !root.has("todos") && !root.has("transactions")) {
                return Result.failure(IllegalArgumentException("Format file bukan cadangan Ucuy Notes yang valid."))
            }

            val notes = buildList {
                val arr = root.optJSONArray("notes") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim().take(UcuyRepository.MAX_NOTE_TITLE)
                    val content = o.optString("content", "").trimEnd().take(UcuyRepository.MAX_NOTE_CONTENT)
                    if (title.isEmpty() && content.isBlank()) continue
                    add(
                        UcuyBackupNote(
                            title = title,
                            content = content,
                            category = NoteCategory.fromRaw(o.optString("category")).name,
                            pinned = o.optBoolean("pinned", false)
                        )
                    )
                }
            }

            val todos = buildList {
                val arr = root.optJSONArray("todos") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim().take(UcuyRepository.MAX_TODO_TITLE)
                    if (title.isEmpty()) continue
                    val due = if (o.has("dueDateMillis") && !o.isNull("dueDateMillis")) {
                        o.optLong("dueDateMillis", -1L).takeIf { it >= 0L }
                    } else null
                    add(
                        UcuyBackupTodo(
                            title = title,
                            details = o.optString("details", "").trim().take(UcuyRepository.MAX_TODO_DETAILS),
                            priority = TodoPriority.fromRaw(o.optString("priority")).name,
                            completed = o.optBoolean("completed", false),
                            dueDateMillis = due
                        )
                    )
                }
            }

            val transactions = buildList {
                val arr = root.optJSONArray("transactions") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim().take(UcuyRepository.MAX_TX_TITLE)
                    val amount = o.optLong("amount", 0L)
                    if (title.isEmpty() || amount <= 0L || amount > UcuyRepository.MAX_TX_AMOUNT) continue
                    val occurred = o.optLong("occurredAtMillis", System.currentTimeMillis())
                        .takeIf { it > 0L } ?: System.currentTimeMillis()
                    add(
                        UcuyBackupTransaction(
                            title = title,
                            note = o.optString("note", "").trim().take(UcuyRepository.MAX_TX_NOTE),
                            type = TransactionType.fromRaw(o.optString("type")).name,
                            category = o.optString("category", "Lainnya").trim()
                                .ifEmpty { "Lainnya" }.take(UcuyRepository.MAX_TX_CATEGORY),
                            amount = amount,
                            occurredAtMillis = occurred
                        )
                    )
                }
            }

            Result.success(UcuyBackupPayload(notes = notes, todos = todos, transactions = transactions))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Gagal membaca file cadangan: ${e.localizedMessage ?: "format tidak sesuai"}"))
        }
    }

    fun buildTextSummary(
        notes: List<NoteItem>,
        todos: List<TodoItem>,
        transactions: List<FinanceEntry>
    ): String {
        val totalIncome = transactions.filter { it.parsedType == TransactionType.MASUK }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.parsedType == TransactionType.KELUAR }.sumOf { it.amount }
        val balance = totalIncome - totalExpense
        val activeTodos = todos.filter { !it.completed }

        return buildString {
            appendLine("=== Ringkasan Ucuy Notes ===")
            appendLine()
            appendLine("Keuangan:")
            appendLine("• Pemasukan : ${Formatters.formatRupiah(totalIncome)}")
            appendLine("• Pengeluaran: ${Formatters.formatRupiah(totalExpense)}")
            appendLine("• Saldo     : ${Formatters.formatRupiah(balance)}")
            appendLine()
            appendLine("Tugas Aktif (${activeTodos.size}):")
            if (activeTodos.isEmpty()) {
                appendLine("• Tidak ada tugas aktif.")
            } else {
                activeTodos.take(15).forEach { todo ->
                    appendLine("• [${todo.parsedPriority.label}] ${todo.title}")
                }
            }
            appendLine()
            appendLine("Catatan Penting (${notes.size}):")
            if (notes.isEmpty()) {
                appendLine("• Belum ada catatan.")
            } else {
                notes.take(10).forEach { note ->
                    val heading = note.title.ifBlank { note.content.take(40) }
                    appendLine("• $heading")
                }
            }
        }
    }
}
