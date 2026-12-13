package com.example.controller

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingConfirmation(
    val id: String,
    val title: String,
    val description: String,
    val actionLabel: String = "Confirm",
    val onConfirm: () -> Unit,
    val onCancel: () -> Unit = {}
)

class ConfirmationManager {

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    fun requestConfirmation(
        title: String,
        description: String,
        actionLabel: String = "Proceed",
        onConfirm: () -> Unit,
        onCancel: () -> Unit = {}
    ) {
        _pendingConfirmation.value = PendingConfirmation(
            id = System.currentTimeMillis().toString(),
            title = title,
            description = description,
            actionLabel = actionLabel,
            onConfirm = {
                _pendingConfirmation.value = null
                onConfirm()
            },
            onCancel = {
                _pendingConfirmation.value = null
                onCancel()
            }
        )
    }

    fun confirm() {
        val pending = _pendingConfirmation.value
        _pendingConfirmation.value = null
        pending?.onConfirm?.invoke()
    }

    fun cancel() {
        val pending = _pendingConfirmation.value
        _pendingConfirmation.value = null
        pending?.onCancel?.invoke()
    }
}
