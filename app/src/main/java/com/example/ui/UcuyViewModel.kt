package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DriveBackupManager
import com.example.data.FinanceEntry
import com.example.data.NoteCategory
import com.example.data.NoteItem
import com.example.data.TodoItem
import com.example.data.TodoPriority
import com.example.data.TransactionType
import com.example.data.UcuyRepository
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UcuyViewModel(
    private val repository: UcuyRepository,
    val currentUserId: String
) : ViewModel() {

    val notesState: StateFlow<UiState<List<NoteItem>>> = repository.observeNotes(currentUserId)
        .map<List<NoteItem>, UiState<List<NoteItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing notes", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat catatan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val todosState: StateFlow<UiState<List<TodoItem>>> = repository.observeTodos(currentUserId)
        .map<List<TodoItem>, UiState<List<TodoItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing todos", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar tugas."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val financeState: StateFlow<UiState<List<FinanceEntry>>> = repository.observeTransactions(currentUserId)
        .map<List<FinanceEntry>, UiState<List<FinanceEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing transactions", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat catatan keuangan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    // --- Notes Actions ---

    fun saveNote(
        noteId: String?,
        title: String,
        content: String,
        category: NoteCategory,
        pinned: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveNote(currentUserId, noteId, title, content, category, pinned)
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(if (noteId == null) "Catatan disimpan." else "Catatan diperbarui.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan catatan.")
            }
        }
    }

    fun toggleNotePin(note: NoteItem) {
        viewModelScope.launch {
            val result = repository.toggleNotePin(currentUserId, note.id, !note.pinned)
            result.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengubah sematan.")
            }
        }
    }

    fun deleteNote(noteId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteNote(currentUserId, noteId)
            result.onSuccess {
                _snackbarEvents.tryEmit("Catatan dihapus.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus catatan.")
            }
        }
    }

    // --- Todos Actions ---

    fun saveTodo(
        todoId: String?,
        title: String,
        details: String,
        priority: TodoPriority,
        completed: Boolean,
        dueDateMillis: Long?,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTodo(currentUserId, todoId, title, details, priority, completed, dueDateMillis)
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(if (todoId == null) "Tugas ditambahkan." else "Tugas diperbarui.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan tugas.")
            }
        }
    }

    fun toggleTodo(todo: TodoItem) {
        viewModelScope.launch {
            val result = repository.toggleTodoCompleted(currentUserId, todo.id, !todo.completed)
            result.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui status tugas.")
            }
        }
    }

    fun deleteTodo(todoId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteTodo(currentUserId, todoId)
            result.onSuccess {
                _snackbarEvents.tryEmit("Tugas dihapus.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus tugas.")
            }
        }
    }

    // --- Finance Actions ---

    fun saveTransaction(
        transactionId: String?,
        title: String,
        note: String,
        type: TransactionType,
        category: String,
        amount: Long,
        occurredAtMillis: Long,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTransaction(
                currentUserId, transactionId, title, note, type, category, amount, occurredAtMillis
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(if (transactionId == null) "Transaksi dicatat." else "Transaksi diperbarui.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan transaksi.")
            }
        }
    }

    fun deleteTransaction(transactionId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteTransaction(currentUserId, transactionId)
            result.onSuccess {
                _snackbarEvents.tryEmit("Transaksi dihapus.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus transaksi.")
            }
        }
    }

    // --- Backup & Export ---

    fun buildBackupJson(): String {
        val notes = (notesState.value as? UiState.Success)?.data.orEmpty()
        val todos = (todosState.value as? UiState.Success)?.data.orEmpty()
        val finance = (financeState.value as? UiState.Success)?.data.orEmpty()
        return DriveBackupManager.serializeToJson(notes, todos, finance)
    }

    fun buildSummaryText(): String {
        val notes = (notesState.value as? UiState.Success)?.data.orEmpty()
        val todos = (todosState.value as? UiState.Success)?.data.orEmpty()
        val finance = (financeState.value as? UiState.Success)?.data.orEmpty()
        return DriveBackupManager.buildTextSummary(notes, todos, finance)
    }

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val parsed = DriveBackupManager.parseFromJson(jsonText)
            parsed.onSuccess { payload ->
                val total = payload.notes.size + payload.todos.size + payload.transactions.size
                if (total == 0) {
                    _snackbarEvents.tryEmit("File cadangan kosong.")
                } else {
                    val result = repository.importBackup(currentUserId, payload)
                    result.onSuccess { imported ->
                        _snackbarEvents.tryEmit("$imported data berhasil dipulihkan dari cadangan.")
                    }.onFailure { err ->
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memulihkan cadangan.")
                    }
                }
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Format file cadangan tidak valid.")
            }
            _isBusy.value = false
        }
    }

    fun notify(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private companion object {
        const val TAG = "UcuyVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
