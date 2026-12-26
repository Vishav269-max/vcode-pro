package com.vcodepro.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.ProviderPresets
import com.vcodepro.app.ui.ApprovalDialog
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.screens.AboutScreen
import com.vcodepro.app.ui.screens.AppearanceScreen
import com.vcodepro.app.ui.screens.ChatScreen
import com.vcodepro.app.ui.screens.ChatsScreen
import com.vcodepro.app.ui.screens.FileEditorScreen
import com.vcodepro.app.ui.screens.ProviderEditorScreen
import com.vcodepro.app.ui.screens.ProvidersScreen
import com.vcodepro.app.ui.screens.SettingsScreen
import com.vcodepro.app.ui.screens.SkillsScreen
import com.vcodepro.app.ui.screens.WorkspaceFilesScreen

sealed interface VcScreen {
    data object Chats : VcScreen
    data class Chat(val sessionId: String?) : VcScreen
    data object Providers : VcScreen
    data class ProviderEditor(val providerId: String?) : VcScreen
    data object Settings : VcScreen
    data class WorkspaceFiles(val workspaceId: String? = null) : VcScreen
    data class FileEditor(val workspaceId: String, val path: String) : VcScreen
    data object Skills : VcScreen
    data object Appearance : VcScreen
    data object About : VcScreen
}

@Composable
fun AppRoot(store: AppStore) {
    val stack = remember { mutableStateListOf<VcScreen>(VcScreen.Chats) }
    val hostState = remember { SnackbarHostState() }
    val colors = VcTheme.colors

    fun push(screen: VcScreen) {
        stack.add(screen)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    LaunchedEffect(store.notice) {
        val message = store.notice ?: return@LaunchedEffect
        hostState.showSnackbar(message = message, withDismissAction = false, duration = SnackbarDuration.Short)
        store.consumeNotice()
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        val screen = stack.lastOrNull() ?: VcScreen.Chats
        when (screen) {
            VcScreen.Chats -> ChatsScreen(
                store = store,
                onNewChat = { push(VcScreen.Chat(null)) },
                onOpenChat = { id -> push(VcScreen.Chat(id)) },
                onOpenFiles = { push(VcScreen.WorkspaceFiles(null)) },
                onOpenSettings = { push(VcScreen.Settings) },
            )
            is VcScreen.Chat -> ChatScreen(
                store = store,
                sessionId = screen.sessionId,
                onBack = { pop() },
                onOpenProviders = { push(VcScreen.Providers) },
                onOpenProviderEditor = { id -> push(VcScreen.ProviderEditor(id)) },
                onOpenFiles = { workspaceId -> push(VcScreen.WorkspaceFiles(workspaceId)) },
                onSessionStarted = { id ->
                    if (stack.isNotEmpty()) {
                        stack[stack.lastIndex] = VcScreen.Chat(id)
                    }
                },
                onDeleted = { pop() },
            )
            VcScreen.Providers -> ProvidersScreen(
                store = store,
                onBack = { pop() },
                onEditProvider = { id -> push(VcScreen.ProviderEditor(id)) },
            )
            is VcScreen.ProviderEditor -> ProviderEditorScreen(
                store = store,
                providerId = screen.providerId,
                onBack = { pop() },
                onSaved = { pop() },
            )
            VcScreen.Settings -> SettingsScreen(
                store = store,
                onBack = { pop() },
                onOpenProviders = { push(VcScreen.Providers) },
                onOpenFiles = { push(VcScreen.WorkspaceFiles(null)) },
                onOpenSkills = { push(VcScreen.Skills) },
                onOpenAppearance = { push(VcScreen.Appearance) },
                onOpenAbout = { push(VcScreen.About) },
            )
            is VcScreen.WorkspaceFiles -> WorkspaceFilesScreen(
                store = store,
                initialWorkspaceId = screen.workspaceId,
                onBack = { pop() },
                onOpenFile = { workspaceId, path -> push(VcScreen.FileEditor(workspaceId, path)) },
            )
            is VcScreen.FileEditor -> FileEditorScreen(
                store = store,
                workspaceId = screen.workspaceId,
                path = screen.path,
                onBack = { pop() },
            )
            VcScreen.Skills -> SkillsScreen(store = store, onBack = { pop() })
            VcScreen.Appearance -> AppearanceScreen(store = store, onBack = { pop() })
            VcScreen.About -> AboutScreen(onBack = { pop() })
        }

        store.approval?.let { request ->
            ApprovalDialog(request = request, onDecision = { decision -> store.resolveApproval(decision) })
        }

        SnackbarHost(
            hostState = hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 84.dp),
        ) { data ->
            Snackbar(
                containerColor = colors.surfaceRaised,
                contentColor = colors.text,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(text = data.visuals.message, color = colors.text, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
