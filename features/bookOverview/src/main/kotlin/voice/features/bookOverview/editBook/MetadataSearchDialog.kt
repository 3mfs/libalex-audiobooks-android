package voice.features.bookOverview.editBook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.audiobookshelf.ServerMetadata
import voice.core.strings.R as StringsR

@Composable
internal fun MetadataSearchDialog(
  state: EditBookState,
  onSearch: (String, String, String) -> Unit,
  onSelect: (ServerMetadata) -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember { mutableStateOf(state.title) }
  var author by remember { mutableStateOf(state.author) }
  var provider by remember { mutableStateOf("audible") }
  var selected by remember { mutableStateOf<ServerMetadata?>(null) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.book_metadata_search)) },
    text = {
      Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
        val result = selected
        if (result == null) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(StringsR.string.book_edit_title_label)) }, singleLine = true)
          OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text(stringResource(StringsR.string.book_edit_author_label)) }, singleLine = true)
          Row {
            listOf("audible", "google", "openlibrary").forEach { option ->
              FilterChip(selected = provider == option, onClick = { provider = option }, label = { Text(option) }, modifier = Modifier.padding(end = 4.dp))
            }
          }
          TextButton(onClick = { onSearch(title, author, provider) }, enabled = title.isNotBlank() && !state.searchingMetadata) {
            Text(stringResource(StringsR.string.book_metadata_search))
          }
          if (state.searchingMetadata) Text(stringResource(StringsR.string.book_metadata_searching))
          if (state.metadataSearchFailed) Text(stringResource(StringsR.string.book_metadata_failed))
          if (state.metadataResults?.isEmpty() == true) Text(stringResource(StringsR.string.book_metadata_empty))
          state.metadataResults?.forEach { item ->
            Column(Modifier.fillMaxWidth().clickable { selected = item }.padding(vertical = 10.dp)) {
              Text(item.title)
              Text(listOfNotNull(item.author.takeIf { it.isNotBlank() }, item.narrator, item.publishedYear).joinToString(" · "))
            }
          }
        } else {
          MetadataField(stringResource(StringsR.string.book_metadata_title), result.title) { selected = result.copy(title = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_author), result.author) { selected = result.copy(author = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_narrator), result.narrator) { selected = result.copy(narrator = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_subtitle), result.subtitle) { selected = result.copy(subtitle = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_series), result.series) { selected = result.copy(series = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_series_position), result.part) { selected = result.copy(part = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_publisher), result.publisher) { selected = result.copy(publisher = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_published_year), result.publishedYear) { selected = result.copy(publishedYear = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_genres), result.genres?.joinToString(", ")) { selected = result.copy(genres = it.split(",").map(String::trim).filter(String::isNotEmpty)) }
          MetadataField(stringResource(StringsR.string.book_metadata_language), result.language) { selected = result.copy(language = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_isbn), result.isbn) { selected = result.copy(isbn = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_asin), result.asin) { selected = result.copy(asin = it) }
          MetadataField(stringResource(StringsR.string.book_metadata_description), result.description) { selected = result.copy(description = it) }
        }
      }
    },
    confirmButton = {
      if (selected != null) TextButton(onClick = { selected?.let(onSelect) }) { Text(stringResource(StringsR.string.book_metadata_use)) }
    },
    dismissButton = {
      TextButton(onClick = { if (selected != null) selected = null else onDismiss() }) { Text(stringResource(StringsR.string.common_dialog_cancel)) }
    },
  )
}

@Composable
private fun MetadataField(label: String, value: String?, onChange: (String) -> Unit) {
  if (value != null) {
    OutlinedTextField(
      value = value,
      onValueChange = onChange,
      label = { Text(label) },
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
  }
}
