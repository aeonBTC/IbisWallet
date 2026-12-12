package github.aeonbtc.ibiswallet.data.model

/**
 * Stable progress tokens emitted by the Layer 1 send paths through `onProgress`.
 *
 * These are deliberately not user-facing text: the UI maps each token to a localized
 * label and to a step in the send stepper. Sending prose from the data layer leaked
 * English into every locale and forced fragile string matching in the UI.
 */
object SendProgressStatus {
    const val BUILDING = "building"
    const val COMPUTING_FEE = "computing_fee"
    const val SIGNING = "signing"
    const val BROADCASTING = "broadcasting"
}
