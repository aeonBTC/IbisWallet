package github.aeonbtc.ibiswallet.tor

private val BOOTSTRAP_PROGRESS_REGEX = Regex("""PROGRESS=(\d+)""", RegexOption.IGNORE_CASE)

/**
 * Appends Tor bootstrap progress to a user-facing status label, e.g.
 * "Bootstrapping 42%". Returns [label] unchanged while the percentage is unknown.
 */
fun formatTorBootstrappingLabel(
    label: String,
    progress: Int?,
): String = if (progress == null) label else "$label $progress%"

/**
 * Extracts the percentage from a control-port `status/bootstrap-phase` reply,
 * for example `NOTICE BOOTSTRAP PROGRESS=42 TAG=conn_done`.
 */
fun parseTorBootstrapProgress(bootstrapPhase: String): Int? =
    BOOTSTRAP_PROGRESS_REGEX.find(bootstrapPhase)
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()
        ?.coerceIn(0, 100)
