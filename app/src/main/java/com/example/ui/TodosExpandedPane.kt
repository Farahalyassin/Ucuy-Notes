package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TodoItem
import com.example.data.UiState

// Wide-screen & compact TodosScreen implementation lives in TodosScreen.kt — this file keeps
// the split-pane logic cleanly modular.
@Composable
internal fun TodosExpandedContent(
    items: List<TodoItem>,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit
) {
    val active = remember(items) { items.filter { !it.completed } }
    val done = remember(items) { items.filter { it.completed } }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1180.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "To-Do List",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (items.isNotEmpty()) {
                val progress = done.size.toFloat() / items.size.toFloat()
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${done.size} dari ${items.size} tugas selesai",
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
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "AKTIF (${active.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            if (active.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Outlined.CheckCircle,
                    title = stringResource(R.string.empty_todos_title),
                    subtitle = stringResource(R.string.empty_todos_subtitle)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 104.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(active, key = { it.id }) { todo ->
                        TodoCard(
                            todo = todo,
                            onToggle = { onToggleTodo(todo) },
                            onClick = { onEditTodo(todo) }
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.9f)
                .fillMaxHeight()
                .padding(top = 18.dp, bottom = 20.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                    RoundedCornerShape(22.dp)
                )
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(22.dp)
                )
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SELESAI (${done.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (done.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Belum ada tugas selesai",
                    subtitle = "Centang tugas di sebelah kiri untuk memindahkannya ke sini."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 48.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(done, key = { it.id }) { todo ->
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
