package com.economize.pos

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.economize.pos.data.*
import com.economize.pos.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

sealed interface LoadState {
    data object Loading : LoadState

    data object Failed : LoadState

    data class Ready(val business: Business) : LoadState
}

@HiltViewModel
class BusinessViewModel
@Inject
constructor(private val repository: BusinessRepository, private val files: BusinessFiles) :
    ViewModel() {
    private val retry = MutableStateFlow(0)
    @OptIn(ExperimentalCoroutinesApi::class)
    val state =
        retry
            .flatMapLatest {
                repository.changes
                    .map<Business, LoadState> { LoadState.Ready(it) }
                    .onStart { emit(LoadState.Loading) }
                    .catch { emit(LoadState.Failed) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoadState.Loading)

    fun reload() {
        retry.value++
    }

    private val working = MutableStateFlow(false)
    val busy = working.asStateFlow()
    private val notices = Channel<Int>(Channel.BUFFERED)
    val messages = notices.receiveAsFlow()
    private val failure = MutableStateFlow<Int?>(null)
    val error = failure.asStateFlow()

    fun dismissError() {
        failure.value = null
    }

    fun act(
        success: Int? = null,
        done: () -> Unit = {},
        invalidMessage: Int = R.string.invalid_operation,
        operation: suspend BusinessRepository.() -> Unit,
    ) {
        if (!working.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                repository.operation()
                done()
                if (success != null) notices.send(success)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (invalid: IllegalArgumentException) {
                failure.value = invalidMessage
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                failure.value = R.string.duplicate_record
            } catch (e: Exception) {
                failure.value = R.string.storage_failed
            } finally {
                working.value = false
            }
        }
    }

    fun changeQuantity(id: String, delta: Int?) {
        viewModelScope.launch {
            try {
                repository.quantity(id, delta)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure.value = R.string.cart_update_failed
            }
        }
    }

    fun logo(uri: Uri, done: (String) -> Unit) = act { done(files.logo(uri)) }

    fun export(uri: Uri, csv: Boolean) =
        act(R.string.file_exported) { files.write(uri, archive(), csv) }

    fun restoreFile(uri: Uri, done: () -> Unit) =
        act(R.string.backup_restored, done, R.string.invalid_backup) { restore(files.read(uri)) }
}
