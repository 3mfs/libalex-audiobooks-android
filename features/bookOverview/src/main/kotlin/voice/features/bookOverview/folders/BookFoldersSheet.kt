@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.folders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue.Expanded
import androidx.compose.material3.SheetValue.Hidden
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.core.ui.bookText
import voice.core.ui.segmentedShape

@Composable
internal fun BookFoldersSheet(
  viewState: BookFoldersSheetState,
  onToggleFolder: (String) -> Unit,
  onNewFolderNameChange: (String) -> Unit,
  onCreateFolder: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState =
    rememberBottomSheetState(
      initialValue = Hidden,
      enabledValues = setOf(Hidden, Expanded),
    )
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp)
          .padding(bottom = 24.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        ShapedIcon(
          icon = UiR.drawable.ic_folder,
          shape = MaterialShapes.Square,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1F)) {
          Text(
            text = stringResource(StringsR.string.book_folders_sheet_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
          )
          Text(
            text = viewState.bookTitle,
            style = MaterialTheme.typography.bodyMedium.bookText(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(Modifier.height(16.dp))
      if (viewState.folders.isEmpty()) {
        Text(
          text = stringResource(StringsR.string.book_folders_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          viewState.folders.forEachIndexed { index, folder ->
            val shape = segmentedShape(index, viewState.folders.size)
            Surface(
              shape = shape,
              color = MaterialTheme.colorScheme.surfaceContainer,
              modifier =
                Modifier.fillMaxWidth().clip(shape).clickable(role = Role.Checkbox) {
                  onToggleFolder(folder.id)
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  painterResource(UiR.drawable.ic_folder),
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                  text = folder.name,
                  style = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.weight(1F),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Checkbox(
                  checked = folder.checked,
                  onCheckedChange = null,
                )
              }
            }
          }
        }
      }
      Spacer(Modifier.height(16.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = viewState.newFolderName,
          onValueChange = onNewFolderNameChange,
          label = { Text(stringResource(StringsR.string.book_folders_new_label)) },
          singleLine = true,
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Sentences,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { onCreateFolder() }),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.weight(1F),
        )
        Button(
          onClick = onCreateFolder,
          enabled = viewState.createEnabled,
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(StringsR.string.book_folders_create))
        }
      }
    }
  }
}
