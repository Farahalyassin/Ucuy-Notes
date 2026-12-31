package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Formatters
import com.example.data.TodoItem
import com.example.data.TodoPriority
import com.example.data.UcuyRepository
import com.example.data.UiState
import com.example.ui.theme.LocalUcuyColors

private enum class TodoFilter(val label: String) {
    AKTIF("Aktif"),
    SELESAI("Selesai"),
    SEMUA("Semua")
}

@Composable
fun TodosScreen(
    state: UiState<List<TodoItem>>,
    isExpanded: Boolean = false,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit
) {
    if (isExpanded) {
        when (state) {
            is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            is UiState.Error -> ErrorStateBox(message = state.message)
            is UiState.Success -> TodosExpandedContent(
                items = state.data,
                onToggleTodo = onToggleTodo,
                onEditTodo = onEditTodo
            )
        }
        return
    }

    var filter by remember { mutableStateOf(TodoFilter.AKTIF) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "To-Do List",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (state is UiState.Success && state.data.isNotEmpty()) {
            val completedCount = state.data.count { it.completed }
            val totalCount = state.data.size
            val progress = completedCount.toFloat() / totalCount.toFloat()

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$completedCount dari $totalCount tugas selesai",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(TodoFilter.entries) { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filter = item },
                    label = { Text(item.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("filter_todo_${item.name.lowercase()}")
                )
            }
        }

        when (state) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> ErrorStateBox(message = state.message)

            is UiState.Success -> {
                val filtered = remember(state.data, filter) {
                    when (filter) {
                        TodoFilter.AKTIF -> state.data.filter { !it.completed }
                        TodoFilter.SELESAI -> state.data.filter { it.completed }
                        TodoFilter.SEMUA -> state.data
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStateBox(
                        icon = Icons.Outlined.CheckCircle,
                        title = if (filter == TodoFilter.SELESAI) "Belum ada tugas selesai"
                        else stringResource(R.string.empty_todos_title),
                        subtitle = stringResource(R.string.empty_todos_subtitle)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { todo ->
                            TodoCard(
                                todo = todo,
                                onToggle = { onToggleTodo(todo) },
                                onClick = { onEditTodo(todo) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodoCard(
    todo: TodoItem,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val ucuyColors = LocalUcuyColors.current
    val priorityColor = when (todo.parsedPriority) {
        TodoPriority.TINGGI -> ucuyColors.expense
        TodoPriority.SEDANG -> ucuyColors.pinAccent
        TodoPriority.RENDAH -> MaterialTheme.colorScheme.primary
    }

    val checkBg by animateColorAsState(
        targetValue = if (todo.completed) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        animationSpec = spring(),
        label = "todo_check_bg"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("todo_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .testTag("todo_checkbox")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(checkBg)
                        .border(
                            width = if (todo.completed) 0.dp else 1.8.dp,
                            color = if (todo.completed) MaterialTheme.colorScheme.primary else priorityColor,
                            shape = CircleShape
                        )
                ) {
                    if (todo.completed) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selesai",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = todo.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (todo.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (todo.completed) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (todo.details.isNotBlank()) {
                    Text(
                        text = todo.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(priorityColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = todo.parsedPriority.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = priorityColor
                        )
                    }

                    if (todo.dueDateMillis != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = Formatters.formatDueLabel(todo.dueDateMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoEditorSheet(
    existingTodo: TodoItem?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, details: String, priority: TodoPriority, completed: Boolean, dueDateMillis: Long?) -> Unit,
    onDelete: (todoId: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existingTodo) { mutableStateOf(existingTodo?.title ?: "") }
    var details by remember(existingTodo) { mutableStateOf(existingTodo?.details ?: "") }
    var priority by remember(existingTodo) { mutableStateOf(existingTodo?.parsedPriority ?: TodoPriority.SEDANG) }
    var dueDateMillis by remember(existingTodo) { mutableStateOf(existingTodo?.dueDateMillis) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existingTodo == null) "Tugas Baru" else "Edit Tugas",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (existingTodo != null) {
                    IconButton(
                        onClick = { onDelete(existingTodo.id) },
                        modifier = Modifier.testTag("todo_editor_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus tugas",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= UcuyRepository.MAX_TODO_TITLE) title = it },
                label = { Text("Apa yang perlu dikerjakan?") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("todo_title_input")
            )

            OutlinedTextField(
                value = details,
                onValueChange = { if (it.length <= UcuyRepository.MAX_TODO_DETAILS) details = it },
                label = { Text("Detail (opsional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Prioritas",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TodoPriority.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Text(
                text = "Tenggat Waktu",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    "Tanpa Tanggal" to null,
                    "Hari Ini" to Formatters.startOfTodayPlusDays(0),
                    "Besok" to Formatters.startOfTodayPlusDays(1),
                    "Minggu Depan" to Formatters.startOfTodayPlusDays(7)
                )
                items(options) { (label, millis) ->
                    val selected = if (millis == null) dueDateMillis == null
                    else dueDateMillis != null && Formatters.formatDueLabel(dueDateMillis!!) == Formatters.formatDueLabel(millis)
                    FilterChip(
                        selected = selected,
                        onClick = { dueDateMillis = millis },
                        label = { Text(label) }
                    )
                }
            }

            Button(
                onClick = {
                    onSave(
                        title,
                        details,
                        priority,
                        existingTodo?.completed ?: false,
                        dueDateMillis
                    )
                },
                enabled = title.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("todo_editor_save")
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
