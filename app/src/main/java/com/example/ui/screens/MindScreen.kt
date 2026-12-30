package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MindEntryEntity
import com.example.ui.CutieViewModel
import com.example.ui.components.CutieGlassCard
import com.example.ui.components.GradientTitleText
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SafeMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy

private val mindCategories = listOf("All", "Personal", "Rules", "Mood", "People", "Tasks", "Secret")

@Composable
fun MindScreen(viewModel: CutieViewModel) {
    val entries by viewModel.mindEntries.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<MindEntryEntity?>(null) }

    val filtered = remember(entries, searchQuery, selectedCategory) {
        entries.filter { e ->
            val catOk = selectedCategory == "All" || e.category.equals(selectedCategory, ignoreCase = true)
            val qOk = searchQuery.isBlank() ||
                e.title.contains(searchQuery, ignoreCase = true) ||
                e.content.contains(searchQuery, ignoreCase = true)
            catOk && qOk
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column {
                    GradientTitleText(text = "CUTIE MIND", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${entries.count { it.isActive }} active memories injected into Cutie's brain",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NeonCyan) },
                    placeholder = { Text("Search memory or rule...", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(mindCategories) { cat ->
                        val sel = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (sel) CyberViolet.copy(alpha = 0.35f) else CardNavy)
                                .border(1.dp, if (sel) NeonCyan else Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(cat, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    CutieGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = NeonPink, modifier = Modifier.size(28.dp))
                            Text(
                                "Nayi memory ya rule add karne ke liye + button dabayein. Cutie har baat mein ise yaad rakhegi!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    CutieGlassCard(
                        borderColor = if (entry.isActive) SafeMint.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Switch(
                                checked = entry.isActive,
                                onCheckedChange = { viewModel.toggleMindEntry(entry) },
                                colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = SafeMint)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(entry.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = {
                                editingEntry = entry
                                showDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit memory", tint = NeonCyan, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.deleteMindEntry(entry.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingEntry = null
                showDialog = true
            },
            containerColor = NeonCyan,
            contentColor = VoidNavy,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_mind_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Mind Memory")
        }
    }

    if (showDialog) {
        MindEntryDialog(
            initial = editingEntry,
            onDismiss = { showDialog = false },
            onSave = { title, content, cat ->
                val target = editingEntry
                if (target == null) viewModel.addMindEntry(title, content, cat)
                else viewModel.updateMindEntry(target, title, content, cat)
                showDialog = false
            }
        )
    }
}

@Composable
private fun MindEntryDialog(
    initial: MindEntryEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Personal") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardNavy,
        title = { Text(if (initial == null) "Add to Cutie's Mind" else "Edit Memory", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Mera Favourite Song)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mind_title_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Cutie ko kya yaad rakhna chahiye?") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mind_content_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(mindCategories.filter { it != "All" }) { cat ->
                        val sel = category == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (sel) NeonCyan.copy(alpha = 0.25f) else Color.Transparent)
                                .border(1.dp, if (sel) NeonCyan else Color.White.copy(alpha = 0.2f), RoundedCornerShape(50))
                                .clickable { category = cat }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(cat, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, category) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidNavy),
                modifier = Modifier.testTag("mind_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
