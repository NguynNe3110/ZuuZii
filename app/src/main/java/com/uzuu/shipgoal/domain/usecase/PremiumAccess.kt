package com.uzuu.shipgoal.domain.usecase

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Session-scoped UI access. Only a verified backend response may supply an expiry. */
class PremiumAccess(private val scope: CoroutineScope) {
    private val _active = MutableStateFlow(false)
    val active = _active.asStateFlow()
    private var expiration: Job? = null
    private var session: Any? = null

    internal fun reset(signedIn: Boolean) {
        expiration?.cancel()
        session = if (signedIn) Any() else null
        _active.value = false
    }

    // Capture this handle before fetching entitlements. A late response cannot unlock another session.
    internal fun currentSession(): Any? = session

    internal fun applyVerifiedExpiry(requestSession: Any, expiresAtMillis: Long?) {
        if (session !== requestSession) return
        expiration?.cancel()
        _active.value = expiresAtMillis != null && expiresAtMillis > System.currentTimeMillis()
        if (!_active.value) return
        expiration = scope.launch {
            delay((requireNotNull(expiresAtMillis) - System.currentTimeMillis()).coerceAtLeast(0))
            if (session === requestSession) _active.value = false
        }
    }
}
