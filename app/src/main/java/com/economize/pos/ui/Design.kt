package com.economize.pos.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.core.graphics.toColorInt
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.domain.Period
import com.materialkolor.hct.Hct
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable fun s(id: Int): String = stringResource(id)

@Composable
fun PeriodPicker(options: List<Period>, selected: Period, change: (Period) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.horizontalScroll(rememberScrollState())) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = selected == option,
                onClick = { change(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(label(option.name), maxLines = 1) }
        }
    }
}

@Composable
fun label(key: String): String =
    when (key) {
        "blank" -> s(R.string.template_blank)
        "coffee" -> s(R.string.template_cafe)
        "tacos" -> s(R.string.template_tacos)
        "restaurant" -> s(R.string.template_restaurant)
        "boutique" -> s(R.string.template_boutique)
        "system" -> s(R.string.theme_system)
        "light" -> s(R.string.theme_light)
        "dark" -> s(R.string.theme_dark)
        "extra" -> s(R.string.category_extra)
        "direct" -> s(R.string.category_direct)
        "order" -> s(R.string.category_order)
        "other_income" -> s(R.string.category_other_income)
        "supplies" -> s(R.string.category_supplies)
        "packaging" -> s(R.string.category_packaging)
        "operation" -> s(R.string.category_operation)
        "equipment" -> s(R.string.category_equipment)
        "services" -> s(R.string.category_services)
        "transport" -> s(R.string.category_transport)
        "investment" -> s(R.string.category_investment)
        "other" -> s(R.string.category_other)
        "home" -> s(R.string.nav_home)
        "pos" -> s(R.string.nav_sell)
        "catalog" -> s(R.string.nav_menu)
        "balance" -> s(R.string.nav_balance)
        "settings" -> s(R.string.customize)
        "TODAY" -> s(R.string.period_today)
        "WEEK" -> s(R.string.period_week)
        "MONTH" -> s(R.string.period_month)
        "ALL" -> s(R.string.period_all)
        "CUSTOM" -> s(R.string.period_custom)
        "SALES" -> s(R.string.sales)
        "EXTRA" -> s(R.string.extra_income)
        "EXPENSES" -> s(R.string.expenses)
        "INVESTMENTS" -> s(R.string.investments)
        else -> key
    }

val palette =
    listOf("#087F5B", "#2764B2", "#8347A3", "#B85619", "#BC403A", "#B34678", "#007D80", "#5156A4")

@Composable
fun BrandTheme(seed: String, mode: String, content: @Composable () -> Unit) {
    val dark = if (mode == "system") isSystemInDarkTheme() else mode == "dark"
    val scheme =
        remember(seed, dark) {
            val h = Hct.fromInt(seed.toColorInt())
            fun tone(c: Double, light: Int, night: Int, shift: Double = 0.0) =
                Color(
                    Hct.from((h.hue + shift) % 360, c, (if (dark) night else light).toDouble())
                        .toInt()
                )
            val base = if (dark) darkColorScheme() else lightColorScheme()
            base.copy(
                primary = tone(h.chroma, 36, 81),
                onPrimary = tone(h.chroma, 100, 18),
                primaryContainer = tone(h.chroma, 90, 29),
                onPrimaryContainer = tone(h.chroma, 12, 92),
                secondary = tone(20.0, 38, 80),
                onSecondary = tone(20.0, 100, 18),
                secondaryContainer = tone(20.0, 91, 30),
                onSecondaryContainer = tone(20.0, 13, 93),
                tertiary = tone(38.0, 38, 80, 65.0),
                tertiaryContainer = tone(38.0, 90, 30, 65.0),
                onTertiary = tone(38.0, 100, 20, 65.0),
                onTertiaryContainer = tone(38.0, 12, 91, 65.0),
                surface = tone(5.0, 98, 7),
                background = tone(5.0, 98, 7),
                onBackground = tone(5.0, 12, 92),
                surfaceContainer = tone(6.0, 94, 13),
                surfaceContainerHigh = tone(6.0, 91, 18),
                surfaceContainerLow = tone(5.0, 96, 11),
                surfaceContainerHighest = tone(6.0, 89, 23),
                onSurface = tone(6.0, 12, 92),
                onSurfaceVariant = tone(10.0, 32, 77),
                outline = tone(9.0, 46, 63),
                outlineVariant = tone(9.0, 80, 30),
            )
        }
    MaterialTheme(colorScheme = scheme, content = content)
}

val cashStyle = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold)

@Composable
fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

@Composable
fun Section(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

@Composable
fun Muted(text: String) =
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
fun Empty(text: String) =
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(Modifier.fillMaxWidth().padding(22.dp)) { Muted(text) }
    }

@Composable
fun Field(
    value: String,
    change: (String) -> Unit,
    title: String,
    decimal: Boolean = false,
    error: String? = null,
    multi: Boolean = false,
) {
    OutlinedTextField(
        value,
        change,
        Modifier.fillMaxWidth(),
        label = { Text(title) },
        singleLine = !multi,
        maxLines = if (multi) 4 else 1,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text
            ),
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = RoundedCornerShape(14.dp),
    )
}

@Composable
fun <T> Choices(
    options: List<T>,
    selected: T,
    change: (T) -> Unit,
    title: @Composable (T) -> String,
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { value ->
            FilterChip(
                selected == value,
                { change(value) },
                { Text(title(value)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Title(title)
            content()
        }
    }
}

@Composable
fun Confirm(title: String, body: String, action: String, dismiss: () -> Unit, accept: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { Button(accept) { Text(action) } },
        dismissButton = { TextButton(dismiss) { Text(s(R.string.cancel)) } },
    )
}

@Composable
fun Metric(name: String, amount: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Muted(name)
        Text(amount, style = MaterialTheme.typography.titleMedium.merge(cashStyle))
    }
}

fun dateTime(time: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
        .format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))

@Composable
fun DayPicker(day: LocalDate, title: String, onPick: (LocalDate) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    OutlinedButton({
        android.app
            .DatePickerDialog(
                ctx,
                { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) },
                day.year,
                day.monthValue - 1,
                day.dayOfMonth,
            )
            .show()
    }) {
        Text("$title · $day")
    }
}

@Composable
fun CategoryFilter(groups: List<CategoryEntity>, selected: String?, change: (String?) -> Unit) {
    Choices(listOf(null) + groups.map { it.id }, selected, change) { id ->
        groups.find { it.id == id }?.name ?: s(R.string.all_items)
    }
}
