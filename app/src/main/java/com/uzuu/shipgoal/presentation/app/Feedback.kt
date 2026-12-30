package com.uzuu.shipgoal.presentation.app

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

data class ToastMessage(val message: String, val actionLabel: String?, val onAction: (() -> Unit)?)

@Singleton
class Feedback @Inject constructor(private val scope: CoroutineScope) {
    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast = _toast.asStateFlow()
    private var timer: Job? = null

    fun show(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        timer?.cancel()
        _toast.value = ToastMessage(message, actionLabel, onAction)
        timer = scope.launch { delay(4500L); _toast.value = null }
    }

    fun dismiss() {
        timer?.cancel()
        _toast.value = null
    }

    fun action() {
        val callback = toast.value?.onAction
        dismiss()
        callback?.invoke()
    }
}
