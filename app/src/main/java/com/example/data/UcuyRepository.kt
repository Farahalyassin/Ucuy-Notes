package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UcuyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Akun aktif berubah; silakan muat ulang.")
        }
        return uid
    }

    private fun notesCollection(uid: String) =
        db.collection("users").document(uid).collection("notes")

    private fun todosCollection(uid: String) =
        db.collection("users").document(uid).collection("todos")

    private fun transactionsCollection(uid: String) =
        db.collection("users").document(uid).collection("transactions")

    // --- Real-time Streams ---

    fun observeNotes(userId: String): Flow<List<NoteItem>> = flow {
        val path = "users/$userId/notes"
        emitAll(
            notesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(NoteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<NoteItem> { it.pinned }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTodos(userId: String): Flow<List<TodoItem>> = flow {
        val path = "users/$userId/todos"
        emitAll(
            todosCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TodoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<TodoItem> { it.completed }
                                .thenBy { it.parsedPriority.sortOrder }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<FinanceEntry>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            transactionsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FinanceEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<FinanceEntry> { it.occurredAtMillis }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Notes CRUD ---

    suspend fun saveNote(
        userId: String,
        noteId: String?,
        title: String,
        content: String,
        category: NoteCategory,
        pinned: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim().take(MAX_NOTE_TITLE)
        val cleanContent = content.trimEnd().take(MAX_NOTE_CONTENT)
        if (cleanTitle.isEmpty() && cleanContent.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi judul atau catatan terlebih dahulu."))
        }
        val isCreate = noteId.isNullOrBlank()
        var path = "users/$userId/notes/${noteId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            if (isCreate) {
                val docRef = notesCollection(uid).document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category.name,
                    "pinned" to pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = notesCollection(uid).document(noteId)
                path = docRef.path
                val payload = mapOf(
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category.name,
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNotePin(userId: String, noteId: String, pinned: Boolean): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "ID catatan tidak valid." }
            notesCollection(uid).document(noteId).update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "ID catatan tidak valid." }
            notesCollection(uid).document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Todos CRUD ---

    suspend fun saveTodo(
        userId: String,
        todoId: String?,
        title: String,
        details: String,
        priority: TodoPriority,
        completed: Boolean,
        dueDateMillis: Long?
    ): Result<Unit> {
        val cleanTitle = title.trim().take(MAX_TODO_TITLE)
        val cleanDetails = details.trim().take(MAX_TODO_DETAILS)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul tugas tidak boleh kosong."))
        }
        val safeDue = dueDateMillis?.takeIf { it >= 0L }
        val isCreate = todoId.isNullOrBlank()
        var path = "users/$userId/todos/${todoId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            if (isCreate) {
                val docRef = todosCollection(uid).document()
                path = docRef.path
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("title", cleanTitle)
                    put("details", cleanDetails)
                    put("priority", priority.name)
                    put("completed", completed)
                    if (safeDue != null) put("dueDateMillis", safeDue)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val docRef = todosCollection(uid).document(todoId)
                path = docRef.path
                val payload = buildMap<String, Any> {
                    put("title", cleanTitle)
                    put("details", cleanDetails)
                    put("priority", priority.name)
                    put("completed", completed)
                    put("dueDateMillis", safeDue ?: FieldValue.delete())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTodoCompleted(userId: String, todoId: String, completed: Boolean): Result<Unit> {
        val path = "users/$userId/todos/$todoId"
        return try {
            val uid = requireUserId(userId)
            require(todoId.isNotBlank()) { "ID tugas tidak valid." }
            todosCollection(uid).document(todoId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTodo(userId: String, todoId: String): Result<Unit> {
        val path = "users/$userId/todos/$todoId"
        return try {
            val uid = requireUserId(userId)
            require(todoId.isNotBlank()) { "ID tugas tidak valid." }
            todosCollection(uid).document(todoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Finance CRUD ---

    suspend fun saveTransaction(
        userId: String,
        transactionId: String?,
        title: String,
        note: String,
        type: TransactionType,
        category: String,
        amount: Long,
        occurredAtMillis: Long
    ): Result<Unit> {
        val cleanTitle = title.trim().take(MAX_TX_TITLE)
        val cleanNote = note.trim().take(MAX_TX_NOTE)
        val cleanCategory = category.trim().ifEmpty { "Lainnya" }.take(MAX_TX_CATEGORY)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Keterangan transaksi wajib diisi."))
        }
        if (amount <= 0L || amount > MAX_TX_AMOUNT) {
            return Result.failure(IllegalArgumentException("Nominal harus lebih dari Rp 0."))
        }
        val safeOccurred = if (occurredAtMillis > 0L) occurredAtMillis else System.currentTimeMillis()
        val isCreate = transactionId.isNullOrBlank()
        var path = "users/$userId/transactions/${transactionId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            if (isCreate) {
                val docRef = transactionsCollection(uid).document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "note" to cleanNote,
                    "type" to type.name,
                    "category" to cleanCategory,
                    "amount" to amount,
                    "occurredAtMillis" to safeOccurred,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = transactionsCollection(uid).document(transactionId)
                path = docRef.path
                val payload = mapOf(
                    "title" to cleanTitle,
                    "note" to cleanNote,
                    "type" to type.name,
                    "category" to cleanCategory,
                    "amount" to amount,
                    "occurredAtMillis" to safeOccurred,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            transactionsCollection(uid).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Backup Import (Google Drive / Local File) ---

    suspend fun importBackup(userId: String, payload: UcuyBackupPayload): Result<Int> {
        return try {
            val uid = requireUserId(userId)
            var count = 0
            payload.notes.forEach { n ->
                val result = saveNote(
                    userId = uid,
                    noteId = null,
                    title = n.title,
                    content = n.content,
                    category = NoteCategory.fromRaw(n.category),
                    pinned = n.pinned
                )
                if (result.isSuccess) count++
            }
            payload.todos.forEach { t ->
                val result = saveTodo(
                    userId = uid,
                    todoId = null,
                    title = t.title,
                    details = t.details,
                    priority = TodoPriority.fromRaw(t.priority),
                    completed = t.completed,
                    dueDateMillis = t.dueDateMillis
                )
                if (result.isSuccess) count++
            }
            payload.transactions.forEach { f ->
                val result = saveTransaction(
                    userId = uid,
                    transactionId = null,
                    title = f.title,
                    note = f.note,
                    type = TransactionType.fromRaw(f.type),
                    category = f.category,
                    amount = f.amount,
                    occurredAtMillis = f.occurredAtMillis
                )
                if (result.isSuccess) count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val MAX_NOTE_TITLE = 200
        const val MAX_NOTE_CONTENT = 20000
        const val MAX_TODO_TITLE = 240
        const val MAX_TODO_DETAILS = 1000
        const val MAX_TX_TITLE = 160
        const val MAX_TX_NOTE = 500
        const val MAX_TX_CATEGORY = 60
        const val MAX_TX_AMOUNT = 999_999_999_999L
    }
}
