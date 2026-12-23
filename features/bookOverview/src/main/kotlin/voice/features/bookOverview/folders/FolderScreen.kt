@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue.Expanded
import androidx.compose.material3.SheetValue.Hidden
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.strings.R as StringsR
import voice.core.ui.CenteredContent
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.core.ui.segmentedShape
import voice.features.bookOverview.views.ListBookRow
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@BindingContainer
@ContributesTo(AppScope::class)
object FolderProvider {

  @Provides
  @IntoSet
  fun folderNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.Folder> { key ->
      NavEntry(key) {
        FolderScreen(folderId = key.id)
      }
    }
}

@Composable
fun FolderScreen(folderId: String) {
  val viewModel =
    retain(folderId) {
      rootGraphAs<FolderViewModel.Factory.Provider>().folderViewModelFactory.create(folderId)
    }
  val viewState = viewModel.viewState() ?: return
  var showRenameSheet by remember { mutableStateOf(false) }
  var showDeleteSheet by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = viewState.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(onClick = viewModel::onBackClick) {
            Icon(
              painter = painterResource(UiR.drawable.ic_arrow_back),
              contentDescription = stringResource(StringsR.string.common_action_back),
            )
          }
        },
        actions = {
          IconButton(onClick = { showRenameSheet = true }) {
            Icon(
              painter = painterResource(UiR.drawable.ic_edit),
              contentDescription = stringResource(StringsR.string.folder_rename),
            )
          }
          IconButton(onClick = { showDeleteSheet = true }) {
            Icon(
              painter = painterResource(UiR.drawable.ic_delete),
              contentDescription = stringResource(StringsR.string.folder_delete),
            )
          }
        },
      )
    },
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { padding ->
    CenteredContent(modifier = Modifier.fillMaxSize().padding(padding)) { horizontalPadding ->
      if (viewState.books.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          ShapedIcon(
            icon = UiR.drawable.ic_folder,
            shape = MaterialShapes.Square,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Spacer(Modifier.height(16.dp))
          Text(
            text = stringResource(StringsR.string.folder_empty_title),
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = stringResource(StringsR.string.folder_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      } else {
        LazyColumn(
          contentPadding =
            PaddingValues(
              start = horizontalPadding,
              end = horizontalPadding,
              top = 12.dp,
              bottom = 12.dp + voice.core.ui.LocalMiniplayerBottomPadding.current,
            ),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          itemsIndexed(
            items = viewState.books,
            key = { _, item -> item.book.id.value },
          ) { index, item ->
            ListBookRow(
              book = item.book,
              onBookClick = viewModel::onBookClick,
              onBookLongClick = viewModel::onBookLongClick,
              finished = item.finished,
              shape = segmentedShape(index, viewState.books.size),
            )
          }
          item {
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
          }
        }
      }
    }
  }

  if (showRenameSheet) {
    RenameFolderSheet(
      currentName = viewState.name,
      onConfirm = { newName ->
        showRenameSheet = false
        viewModel.onRename(newName)
      },
      onDismiss = { showRenameSheet = false },
    )
  }

  if (showDeleteSheet) {
    DeleteFolderSheet(
      folderName = viewState.name,
      onConfirm = {
        showDeleteSheet = false
        viewModel.onDelete()
      },
      onDismiss = { showDeleteSheet = false },
    )
  }
}

@Composable
private fun RenameFolderSheet(
  currentName: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember(currentName) { mutableStateOf(currentName) }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState =
      rememberBottomSheetState(initialValue = Hidden, enabledValues = setOf(Hidden, Expanded)),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 24.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text = stringResource(StringsR.string.folder_rename),
        style = MaterialTheme.typography.headlineSmallEmphasized,
      )
      Spacer(Modifier.height(16.dp))
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(stringResource(StringsR.string.folder_rename_label)) },
        singleLine = true,
        keyboardOptions =
          KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
          ),
        keyboardActions =
          KeyboardActions(
            onDone = {
              if (name.trim().isNotEmpty()) onConfirm(name)
            },
          ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(16.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) {
          Text(stringResource(StringsR.string.common_dialog_cancel))
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = { onConfirm(name) },
          enabled = name.trim().isNotEmpty(),
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(StringsR.string.common_action_save))
        }
      }
    }
  }
}

@Composable
private fun DeleteFolderSheet(
  folderName: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState =
      rememberBottomSheetState(initialValue = Hidden, enabledValues = setOf(Hidden, Expanded)),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 24.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text = folderName,
        style = MaterialTheme.typography.headlineSmallEmphasized,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = stringResource(StringsR.string.folder_delete_message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(16.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) {
          Text(stringResource(StringsR.string.common_dialog_cancel))
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = onConfirm,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(StringsR.string.folder_delete))
        }
      }
    }
  }
}
