package id.fjulian.zuno

import id.fjulian.zuno.feature.diagnostics.ProbeStartStatus

internal fun startReaderSnifferHooks(
    requestPreference: () -> Boolean,
    registerPollingFilter: () -> Unit,
    registerRfReceiver: () -> Unit
): ProbeStartStatus {
    val preferred = runCatching(requestPreference).getOrDefault(false)
    registerPollingFilter()
    registerRfReceiver()
    return if (preferred) ProbeStartStatus.READY else ProbeStartStatus.FOREGROUND_PREFERENCE_UNAVAILABLE
}
