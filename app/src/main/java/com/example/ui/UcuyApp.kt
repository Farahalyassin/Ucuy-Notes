package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.FinanceEntry
import com.example.data.NoteItem
import com.example.data.TodoItem
import com.example.data.UcuyRepository
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class UcuyTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val fabLabelRes: Int?
) {
    NOTES(
        R.string.nav_notes,
        Icons.Rounded.Description,
        Icons.Outlined.Description,
        R.string.action_add_note
    ),
    TODOS(
        R.string.nav_todos,
        Icons.Rounded.CheckCircle,
        Icons.Outlined.CheckCircle,
        R.string.action_add_todo
    ),
    FINANCE(
        R.string.nav_finance,
        Icons.Rounded.AccountBalanceWallet,
        Icons.Outlined.AccountBalanceWallet,
        R.string.action_add_transaction
    ),
    BACKUP(
        R.string.nav_account,
        Icons.Rounded.CloudUpload,
        Icons.Outlined.CloudUpload,
        null
    )
}

@Composable
fun AppContent(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            UcuyMainShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userName = user.displayName.orEmpty(),
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange
            )
        }
    }
}

@Composable
private fun UcuyMainShell(
    currentUserId: String,
    userEmail: String,
    userName: String,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: UcuyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                UcuyViewModel(UcuyRepository(db), currentUserId)
            }
        }
    )

    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val todosState by viewModel.todosState.collectAsStateWithLifecycle()
    val financeState by viewModel.financeState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var activeTab by remember { mutableStateOf(UcuyTab.NOTES) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var showNoteEditor by remember { mutableStateOf(false) }
    var desktopCreatingNote by remember { mutableStateOf(false) }

    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var showTodoSheet by remember { mutableStateOf(false) }

    var editingTx by remember { mutableStateOf<FinanceEntry?>(null) }
    var showFinanceSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 2.dp
                    ) {
                        UcuyTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                val fabLabelRes = activeTab.fabLabelRes
                if (fabLabelRes != null && !showNoteEditor) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            when (activeTab) {
                                UcuyTab.NOTES -> {
                                    if (isExpanded) {
                                        editingNote = null
                                        desktopCreatingNote = true
                                    } else {
                                        editingNote = null
                                        showNoteEditor = true
                                    }
                                }
                                UcuyTab.TODOS -> {
                                    editingTodo = null
                                    showTodoSheet = true
                                }
                                UcuyTab.FINANCE -> {
                                    editingTx = null
                                    showFinanceSheet = true
                                }
                                UcuyTab.BACKUP -> Unit
                            }
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(fabLabelRes)) },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("primary_fab")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = "U",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        UcuyTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(targetState = activeTab, label = "tab_crossfade") { tab ->
                        when (tab) {
                            UcuyTab.NOTES -> {
                                if (isExpanded) {
                                    NotesExpandedScreen(
                                        state = notesState,
                                        selectedNote = editingNote,
                                        creatingNew = desktopCreatingNote,
                                        isBusy = isBusy,
                                        onSelectNote = { note ->
                                            desktopCreatingNote = false
                                            editingNote = note
                                        },
                                        onNewNote = {
                                            editingNote = null
                                            desktopCreatingNote = true
                                        },
                                        onTogglePin = { viewModel.toggleNotePin(it) },
                                        onSaveNote = { id, title, content, category, pinned ->
                                            viewModel.saveNote(
                                                noteId = id,
                                                title = title,
                                                content = content,
                                                category = category,
                                                pinned = pinned,
                                                onComplete = {
                                                    desktopCreatingNote = false
                                                    if (id == null) editingNote = null
                                                }
                                            )
                                        },
                                        onDeleteNote = { id ->
                                            viewModel.deleteNote(
                                                noteId = id,
                                                onComplete = {
                                                    editingNote = null
                                                    desktopCreatingNote = false
                                                }
                                            )
                                        }
                                    )
                                } else {
                                    NotesScreen(
                                        state = notesState,
                                        onEditNote = { note ->
                                            editingNote = note
                                            showNoteEditor = true
                                        },
                                        onTogglePin = { viewModel.toggleNotePin(it) }
                                    )
                                }
                            }

                            UcuyTab.TODOS -> TodosScreen(
                                state = todosState,
                                isExpanded = isExpanded,
                                onToggleTodo = { viewModel.toggleTodo(it) },
                                onEditTodo = { todo ->
                                    editingTodo = todo
                                    showTodoSheet = true
                                }
                            )

                            UcuyTab.FINANCE -> FinanceScreen(
                                state = financeState,
                                isExpanded = isExpanded,
                                onEditTransaction = { entry ->
                                    editingTx = entry
                                    showFinanceSheet = true
                                }
                            )

                            UcuyTab.BACKUP -> BackupScreen(
                                userEmail = userEmail,
                                userName = userName,
                                notesState = notesState,
                                todosState = todosState,
                                financeState = financeState,
                                themeMode = themeMode,
                                isExpanded = isExpanded,
                                onThemeModeChange = onThemeModeChange,
                                onBuildBackupJson = { viewModel.buildBackupJson() },
                                onImportBackupJson = { viewModel.importBackupJson(it) },
                                onBuildSummaryText = { viewModel.buildSummaryText() },
                                onNotify = { viewModel.notify(it) },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showNoteEditor && !isExpanded) {
            NoteEditorOverlay(
                existingNote = editingNote,
                isBusy = isBusy,
                onDismiss = {
                    showNoteEditor = false
                    editingNote = null
                },
                onSave = { title, content, category, pinned ->
                    viewModel.saveNote(
                        noteId = editingNote?.id,
                        title = title,
                        content = content,
                        category = category,
                        pinned = pinned,
                        onComplete = {
                            showNoteEditor = false
                            editingNote = null
                        }
                    )
                },
                onDelete = { noteId ->
                    viewModel.deleteNote(
                        noteId = noteId,
                        onComplete = {
                            showNoteEditor = false
                            editingNote = null
                        }
                    )
                }
            )
        }

        if (showTodoSheet) {
            TodoEditorSheet(
                existingTodo = editingTodo,
                isBusy = isBusy,
                onDismiss = {
                    showTodoSheet = false
                    editingTodo = null
                },
                onSave = { title, details, priority, completed, dueDateMillis ->
                    viewModel.saveTodo(
                        todoId = editingTodo?.id,
                        title = title,
                        details = details,
                        priority = priority,
                        completed = completed,
                        dueDateMillis = dueDateMillis,
                        onComplete = {
                            showTodoSheet = false
                            editingTodo = null
                        }
                    )
                },
                onDelete = { todoId ->
                    viewModel.deleteTodo(
                        todoId = todoId,
                        onComplete = {
                            showTodoSheet = false
                            editingTodo = null
                        }
                    )
                }
            )
        }

        if (showFinanceSheet) {
            FinanceEditorSheet(
                existingEntry = editingTx,
                isBusy = isBusy,
                onDismiss = {
                    showFinanceSheet = false
                    editingTx = null
                },
                onSave = { title, note, type, category, amount, occurredAtMillis ->
                    viewModel.saveTransaction(
                        transactionId = editingTx?.id,
                        title = title,
                        note = note,
                        type = type,
                        category = category,
                        amount = amount,
                        occurredAtMillis = occurredAtMillis,
                        onComplete = {
                            showFinanceSheet = false
                            editingTx = null
                        }
                    )
                },
                onDelete = { txId ->
                    viewModel.deleteTransaction(
                        transactionId = txId,
                        onComplete = {
                            showFinanceSheet = false
                            editingTx = null
                        }
                    )
                }
            )
        }
    }
}
