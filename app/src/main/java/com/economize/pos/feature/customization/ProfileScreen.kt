package com.economize.pos.feature.customization

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.ui.*

@Composable
fun ProfileScreen(b: Business, vm: BusinessViewModel, first: Boolean, done: () -> Unit) {
    val original = b.profile
    var name by rememberSaveable(original.name) { mutableStateOf(original.name) }
    var trade by rememberSaveable(original.trade) { mutableStateOf(original.trade) }
    var template by rememberSaveable(original.template) { mutableStateOf(original.template) }
    var code by rememberSaveable(original.currency) { mutableStateOf(original.currency) }
    var seed by rememberSaveable(original.seed) { mutableStateOf(original.seed) }
    var theme by rememberSaveable(original.appearance) { mutableStateOf(original.appearance) }
    var chart by rememberSaveable(original.showChart) { mutableStateOf(original.showChart) }
    var logo by remember(original.logo) { mutableStateOf(original.logo) }
    var advanced by rememberSaveable { mutableStateOf(!first) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val validSeed = seed.matches(Regex("#[0-9a-fA-F]{6}"))
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { vm.logo(it) { image -> logo = image } }
        }
    BrandTheme(if (validSeed) seed else original.seed, theme) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (first) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                "Economize",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Title(s(R.string.setup_business))
                            Text(
                                s(R.string.setup_description),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else Title(label("settings"))
                Section(s(R.string.business_identity))
                Field(
                    name,
                    { name = it.take(100) },
                    s(R.string.business_name),
                    error = if (attempted && name.isBlank()) s(R.string.name_required) else null,
                )
                Field(trade, { trade = it.take(140) }, s(R.string.trade))
                val trades = templates.drop(1).map { label(it) }
                Choices(trades, trade, { trade = it }, { it })
                Section(s(R.string.initial_template))
                Choices(templates, template, { template = it }, { label(it) })
                if (!first && template != original.template) Muted(s(R.string.template_append))
                Section(s(R.string.currency))
                if (b.ledger.currencyLocked) Muted(s(R.string.currency_locked))
                Choices(
                    if (b.ledger.currencyLocked) listOf(code) else currencySymbols.keys.toList(),
                    code,
                    { code = it },
                    { it },
                )
                if (first)
                    TextButton({ advanced = !advanced }) {
                        Text(
                            if (advanced) s(R.string.hide_appearance)
                            else s(R.string.customize_appearance)
                        )
                    }
                if (advanced) {
                    Section(s(R.string.logo))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BusinessLogo(logo, 52.dp)
                        TextButton({
                            picker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        }) {
                            Text(s(R.string.choose_image))
                        }
                        if (logo != null) TextButton({ logo = null }) { Text(s(R.string.remove)) }
                    }
                    Section(s(R.string.brand_color))
                    val names =
                        listOf(
                            s(R.string.emerald),
                            s(R.string.blue),
                            s(R.string.purple),
                            s(R.string.orange),
                            s(R.string.red),
                            s(R.string.pink),
                            s(R.string.turquoise),
                            s(R.string.indigo),
                        )
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        palette.forEachIndexed { i, hex ->
                            val desc = names[i]
                            Box(
                                Modifier.size(48.dp)
                                    .clickable { seed = hex }
                                    .semantics {
                                        contentDescription = desc
                                        selected = seed.equals(hex, true)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(hex.toColorInt()),
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    if (seed.equals(hex, true))
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("✓", color = Color.White)
                                        }
                                }
                            }
                        }
                    }
                    Field(
                        seed,
                        { seed = it.take(7) },
                        s(R.string.hex_color),
                        error = if (!validSeed) s(R.string.hex_format) else null,
                    )
                    Section(s(R.string.appearance))
                    Choices(appearances, theme, { theme = it }, { label(it) })
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text(s(R.string.preview))
                            Text(
                                name.ifBlank { s(R.string.my_business) },
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s(R.string.show_chart), Modifier.weight(1f))
                        Switch(chart, { chart = it })
                    }
                }
                if (!first) BackupSection(vm, done)
            }
            Surface(tonalElevation = 2.dp) {
                Button(
                    {
                        attempted = true
                        if (name.isNotBlank() && validSeed) {
                            val profile =
                                BusinessProfile(
                                    name.trim(),
                                    trade.trim(),
                                    code,
                                    currencySymbols.getValue(code),
                                    seed,
                                    theme,
                                    template,
                                    logo,
                                    true,
                                    chart,
                                )
                            vm.act(R.string.settings_saved, done) { profile(profile) }
                        }
                    },
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .heightIn(min = 48.dp),
                ) {
                    Text(if (first) s(R.string.open_business) else s(R.string.save_changes))
                }
            }
        }
    }
}

@Composable
private fun BackupSection(vm: BusinessViewModel, done: () -> Unit) {
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val backup =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) {
            it?.let { vm.export(it, false) }
        }
    val csv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            it?.let { vm.export(it, true) }
        }
    val restore =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            pending = it?.toString()
        }
    HorizontalDivider()
    Section(s(R.string.local_backup))
    OutlinedButton({ backup.launch("economize-respaldo.json") }) { Text(s(R.string.export_json)) }
    OutlinedButton({ csv.launch("economize-historial.csv") }) { Text(s(R.string.export_csv)) }
    OutlinedButton({
        restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    }) {
        Text(s(R.string.restore_backup))
    }
    pending?.let { path ->
        Confirm(
            s(R.string.replace_business),
            s(R.string.restore_warning),
            s(R.string.restore),
            { pending = null },
        ) {
            pending = null
            vm.restoreFile(path.toUri(), done)
        }
    }
}
