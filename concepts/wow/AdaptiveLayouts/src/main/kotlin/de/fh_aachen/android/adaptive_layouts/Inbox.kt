// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.adaptive_layouts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

@Serializable data object MessageList : NavKey
@Serializable data class MessageDetail(val id: Int) : NavKey

/*
 * List-detail with Navigation 3: the back stack is the same on every device - [MessageList] or
 *  [MessageList, MessageDetail(7)]. What changes is how the entries on top of it are SHOWN:
 *   - narrow window: only the top entry, as always (list, or the open message),
 *   - wide window:   list and message side by side; without a message, a placeholder.
 *  That decision is made by a scene strategy. Each entry only says which pane it belongs to
 *  (metadata = listPane / detailPane); the screens contain no 'if tablet' at all.
 *  ListDetailSceneStrategy (material3-adaptive-navigation3) builds a Material ListDetailPaneScaffold
 *  from those entries.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun InboxPane(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(MessageList)
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>()

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        modifier = modifier,
        sceneStrategies = listOf(listDetailStrategy),
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
        entryProvider = entryProvider {
            entry<MessageList>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = { DetailPlaceholder() }        // the right pane before anything is selected
                )
            ) {
                MessageListScreen(
                    selectedId = (backStack.lastOrNull() as? MessageDetail)?.id,
                    onOpen = { message -> backStack.openMessage(message.id) },
                )
            }
            entry<MessageDetail>(
                metadata = ListDetailSceneStrategy.detailPane()
            ) { key ->
                MessageDetailScreen(message = messageById(key.id), onClose = { backStack.removeLastOrNull() })
            }
        }
    )
}

// Opening another message replaces the open one instead of stacking them:
//  Back from any message goes to the list, not through every message read before.
private fun NavBackStack<NavKey>.openMessage(id: Int) {
    if (lastOrNull() is MessageDetail) removeAt(lastIndex)
    add(MessageDetail(id))
}

@Composable
private fun MessageListScreen(selectedId: Int?, onOpen: (Message) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(stringResource(R.string.inbox_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(messages, key = { it.id }) { message ->
                // in two panes, the open message stays highlighted in the list
                val selected = message.id == selectedId
                ListItem(
                    headlineContent = { Text(message.subject, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    overlineContent = { Text(message.from) },
                    supportingContent = { Text(message.body, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(message) },
                )
            }
        }
    }
}

@Composable
private fun MessageDetailScreen(message: Message, onClose: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // One pane: Close goes back to the list. Two panes: the list is already visible,
            //  Close returns to the placeholder - the same back stack operation in both cases.
            TextButton(onClick = onClose) {
                Icon(painterResource(R.drawable.icon_arrow_back), contentDescription = null)
                Text(stringResource(R.string.inbox_close), modifier = Modifier.padding(start = 8.dp))
            }
            Text(message.subject, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.inbox_from, message.from), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(message.body, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun DetailPlaceholder() {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.inbox_placeholder),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
