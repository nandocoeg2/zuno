package id.fjulian.zuno

import java.util.concurrent.atomic.AtomicBoolean

internal class ReaderPollingFilters {
    private val cancelled = AtomicBoolean(false)
    private val registered = mutableSetOf<String>()

    fun register(registerPattern: (String) -> Boolean): Int {
        for (pattern in patterns) {
            if (cancelled.get()) break
            if (pattern !in registered && runCatching { registerPattern(pattern) }.getOrDefault(false)) {
                registered.add(pattern)
            }
        }
        return registered.size
    }

    fun cancel() {
        cancelled.set(true)
    }

    fun unregister(removePattern: (String) -> Boolean): Int {
        val failures = registered.count { !runCatching { removePattern(it) }.getOrDefault(false) }
        registered.clear()
        return failures
    }

    companion object {
        val patterns: List<String> = (0..0xff).map {
            "${it.toString(16).uppercase().padStart(2, '0')}.*"
        }
    }
}

internal class Android15PollingFilterCache {
    var filters = ReaderPollingFilters()
        private set
    private var observedOff = false

    fun onAdapterPowerChanged(enabled: Boolean) {
        if (!observedOff) {
            filters.cancel()
            filters = ReaderPollingFilters()
        }
        observedOff = !enabled
    }
}
