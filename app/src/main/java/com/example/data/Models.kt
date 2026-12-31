package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class NoteCategory(val label: String) {
    PENTING("Penting"),
    PRIBADI("Pribadi"),
    KERJA("Kerja"),
    IDE("Ide"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String?): NoteCategory =
            entries.firstOrNull { it.name == raw } ?: PRIBADI
    }
}

enum class TodoPriority(val label: String, val sortOrder: Int) {
    TINGGI("Tinggi", 0),
    SEDANG("Sedang", 1),
    RENDAH("Rendah", 2);

    companion object {
        fun fromRaw(raw: String?): TodoPriority =
            entries.firstOrNull { it.name == raw } ?: SEDANG
    }
}

enum class TransactionType(val label: String) {
    MASUK("Pemasukan"),
    KELUAR("Pengeluaran");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: KELUAR
    }
}

@Keep
@IgnoreExtraProperties
data class NoteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = NoteCategory.PRIBADI.name,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: NoteCategory
        get() = NoteCategory.fromRaw(category)

    val displayTimestamp: Timestamp
        get() = updatedAt ?: createdAt ?: Timestamp.now()
}

@Keep
@IgnoreExtraProperties
data class TodoItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val details: String = "",
    val priority: String = TodoPriority.SEDANG.name,
    val completed: Boolean = false,
    val dueDateMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPriority: TodoPriority
        get() = TodoPriority.fromRaw(priority)

    val displayTimestamp: Timestamp
        get() = updatedAt ?: createdAt ?: Timestamp.now()
}

@Keep
@IgnoreExtraProperties
data class FinanceEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String = "",
    val type: String = TransactionType.KELUAR.name,
    val category: String = "Lainnya",
    val amount: Long = 0L,
    val occurredAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType
        get() = TransactionType.fromRaw(type)

    val displayTimestamp: Timestamp
        get() = updatedAt ?: createdAt ?: Timestamp.now()
}

object FinanceCategories {
    val expenses = listOf("Makan", "Transport", "Belanja", "Tagihan", "Kesehatan", "Hiburan", "Lainnya")
    val incomes = listOf("Gaji", "Usaha", "Bonus", "Hadiah", "Investasi", "Lainnya")
}

object Formatters {
    private val indoLocale: Locale = Locale.forLanguageTag("id-ID")

    fun formatRupiah(amount: Long): String {
        val numberFormat = NumberFormat.getNumberInstance(indoLocale)
        return "Rp ${numberFormat.format(amount)}"
    }

    fun formatShortDate(millis: Long): String {
        val sdf = SimpleDateFormat("d MMM yyyy", indoLocale)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(timestamp: Timestamp): String {
        val sdf = SimpleDateFormat("d MMM, HH:mm", indoLocale)
        return sdf.format(timestamp.toDate())
    }

    fun formatDueLabel(millis: Long): String {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val target = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffDays = ((target.timeInMillis - today.timeInMillis) / (24L * 60 * 60 * 1000)).toInt()
        return when (diffDays) {
            0 -> "Hari ini"
            1 -> "Besok"
            -1 -> "Kemarin"
            else -> SimpleDateFormat("d MMM", indoLocale).format(Date(millis))
        }
    }

    fun startOfTodayPlusDays(days: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun startOfCurrentMonthMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun startOfCurrentWeekMillis(): Long {
        return Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun backupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "ucuy_notes_backup_$stamp.json"
    }
}
