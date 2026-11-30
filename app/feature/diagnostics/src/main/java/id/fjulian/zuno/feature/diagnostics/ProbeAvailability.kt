package id.fjulian.zuno.feature.diagnostics

import id.fjulian.zuno.core.model.NfcCapabilityInfo

enum class ProbeAvailability {
    UNAVAILABLE,
    DISABLED,
    UNSUPPORTED,
    READY
}

fun NfcCapabilityInfo.availabilityFor(mode: ProbeMode): ProbeAvailability = when {
    !available -> ProbeAvailability.UNAVAILABLE
    mode == ProbeMode.READER_SNIFFER && !androidHce -> ProbeAvailability.UNSUPPORTED
    !enabled -> ProbeAvailability.DISABLED
    else -> ProbeAvailability.READY
}
