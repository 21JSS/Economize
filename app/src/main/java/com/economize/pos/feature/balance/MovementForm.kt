package com.economize.pos.feature.balance

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.ui.*
import java.time.*

@Composable
fun MovementForm(
    b: Business,
    vm: BusinessViewModel,
    old: FinancialMovementEntity?,
    initialIncome: Boolean,
    dismiss: () -> Unit,
) {
    var income by rememberSaveable { mutableStateOf(initialIncome) }
    var concept by rememberSaveable { mutableStateOf(old?.concept.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(old?.amount?.let(Money::edit).orEmpty()) }
    var category by rememberSaveable {
        mutableStateOf(old?.category ?: if (income) "extra" else "operation")
    }
    var date by rememberSaveable {
        mutableLongStateOf((old?.let { localDate(it.date) } ?: LocalDate.now()).toEpochDay())
    }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val id = rememberSaveable { old?.id ?: newId() }
    val parsed = Money.parse(amount)
    Sheet(if (old == null) s(R.string.record_movement) else s(R.string.edit_movement), dismiss) {
        Choices(
            listOf(true, false),
            income,
            {
                income = it
                category = if (it) "extra" else "operation"
            },
        ) {
            if (it) s(R.string.additional_income) else s(R.string.expense_or_investment)
        }
        Field(
            concept,
            { concept = it.take(140) },
            s(R.string.concept),
            error = if (attempted && concept.isBlank()) s(R.string.concept_required) else null,
        )
        Field(
            amount,
            { amount = it },
            s(R.string.amount) + " · " + b.profile.currency,
            true,
            if ((attempted || amount.isNotBlank()) && parsed == null)
                s(R.string.positive_amount_required)
            else null,
        )
        DayPicker(LocalDate.ofEpochDay(date), s(R.string.date)) { date = it.toEpochDay() }
        Section(s(R.string.category))
        Choices(
            if (income) incomeGroups else expenseGroups.keys.toList(),
            category,
            { category = it },
            { label(it) },
        )
        Field(note, { note = it.take(2000) }, s(R.string.optional_note), multi = true)
        Button(
            {
                attempted = true
                if (concept.isNotBlank() && parsed != null) {
                    val zone = ZoneId.systemDefault()
                    val time =
                        old?.let { Instant.ofEpochMilli(it.date).atZone(zone).toLocalTime() }
                            ?: LocalTime.now()
                    val instant =
                        LocalDate.ofEpochDay(date)
                            .atTime(time)
                            .atZone(zone)
                            .toInstant()
                            .toEpochMilli()
                    val row =
                        FinancialMovementEntity(
                            id,
                            if (income) MovementType.EXTRA else expenseGroups.getValue(category),
                            concept.trim(),
                            parsed,
                            category,
                            instant,
                            note.trim(),
                            old?.createdAt ?: System.currentTimeMillis(),
                        )
                    vm.act(R.string.movement_saved, dismiss) { movement(row) }
                }
            },
            Modifier.fillMaxWidth(),
        ) {
            Text(s(R.string.save_movement))
        }
    }
}
