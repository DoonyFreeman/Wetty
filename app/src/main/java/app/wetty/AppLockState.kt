package app.wetty

internal enum class AppLockPurpose { Unlock, Enable, Disable }

// Only enabled is persisted. An authenticated session and outstanding requests stay in memory.
internal data class AppLockState(
    val enabled: Boolean,
    private val authenticated: Boolean = !enabled,
    val pending: AppLockPurpose? = null,
    val generation: Long = 0,
    private val lastOpenAt: Long? = null
) {
    val locked: Boolean get() = enabled && !authenticated

    fun request(purpose: AppLockPurpose): AppLockState =
        if (pending != null) this else copy(pending = purpose, generation = generation + 1)

    fun finish(id: Long, success: Boolean): AppLockState {
        if (id != generation || pending == null) return this
        if (!success) return copy(pending = null)
        return copy(
            enabled = when (pending) {
                AppLockPurpose.Enable -> true
                AppLockPurpose.Disable -> false
                else -> enabled
            },
            authenticated = true,
            lastOpenAt = null,
            pending = null
        )
    }

    fun background(now: Long? = null): AppLockState =
        if (enabled) copy(authenticated = false, lastOpenAt = now.takeIf { authenticated && pending == null }) else this

    fun foreground(now: Long, grace: Boolean, protected: Boolean = enabled): AppLockState {
        if (protected != enabled) return AppLockState(enabled = protected, generation = generation + 1)
        val at = lastOpenAt ?: return this
        return copy(authenticated = grace && now - at in 0L until 30_000L, lastOpenAt = null)
    }

    fun reset(): AppLockState = AppLockState(enabled = false, generation = generation + 1)
}
