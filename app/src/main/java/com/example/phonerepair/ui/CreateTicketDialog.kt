package com.example.phonerepair.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.phonerepair.model.CatalogDevice
import com.example.phonerepair.ui.theme.TextSecondary

@Composable
fun CreateTicketDialog(
    catalog: List<CatalogDevice>,
    catalogFetchedAt: Long?,
    catalogRefreshing: Boolean,
    catalogError: Boolean,
    onRetryCatalog: () -> Unit,
    onConfirm: (deviceName: String, catalogId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var manualName by remember { mutableStateOf("") }
    val canCreateManual = manualName.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая заявка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Название можно ввести сразу, каталог для этого не нужен.",
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = manualName,
                    onValueChange = { manualName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Название устройства") }
                )
                HorizontalDivider()
                CatalogStatus(
                    fetchedAt = catalogFetchedAt,
                    refreshing = catalogRefreshing,
                    error = catalogError,
                    onRetry = onRetryCatalog
                )
                if (catalog.isNotEmpty()) {
                    Text(
                        text = "Или выберите устройство из сохранённого каталога",
                        color = TextSecondary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                    ) {
                        items(catalog, key = { it.id }) { device ->
                            Text(
                                text = device.name,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onConfirm(device.name, device.id) }
                                    .padding(vertical = 10.dp)
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(manualName.trim(), null) },
                enabled = canCreateManual
            ) {
                Text("Создать вручную")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun CatalogStatus(
    fetchedAt: Long?,
    refreshing: Boolean,
    error: Boolean,
    onRetry: () -> Unit
) {
    when {
        refreshing && fetchedAt == null -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Загружаем каталог поставщика...")
            }
        }
        fetchedAt != null -> {
            Text(
                text = "Каталог обновлён ${formatFetchedAt(fetchedAt)}. Без сети показана сохранённая копия, она может устареть.",
                color = TextSecondary
            )
            if (error) {
                Text("Сейчас сервер недоступен. Можно повторить загрузку.")
                TextButton(onClick = onRetry) {
                    Text("Повторить загрузку каталога")
                }
            }
        }
        error -> {
            Text("Каталог ещё не сохранён на устройстве, а сервер недоступен. Создайте заявку вручную или повторите загрузку.")
            TextButton(onClick = onRetry) {
                Text("Повторить загрузку каталога")
            }
        }
    }
}
