# Ibis Wallet

Ibis is a self-custodial modular Bitcoin wallet with a focus on intuitive design, privacy, and customizability.

Designed for experienced users - no hand-holding, no training wheels.

<img width="4800" height="1680" alt="README-hero" src="https://github.com/user-attachments/assets/e0b0d056-e5d2-4bba-9f33-b2e6de6ffb88" />

[<img src="https://user-images.githubusercontent.com/663460/26973090-f8fdc986-4d14-11e7-995a-e7c5e79ed925.png" alt="Get APK from GitHub" height="80">](https://github.com/aeonBTC/ibiswallet/releases)

**Languages:** English · [Español](localized-readme/README.es.md) · [Русский](localized-readme/README.ru.md) · [Português (Brasil)](localized-readme/README.pt-BR.md) · [Français](localized-readme/README.fr.md) · [Deutsch](localized-readme/README.de.md) · [日本語](localized-readme/README.ja.md) · [简体中文](localized-readme/README.zh-CN.md) · [Bahasa Indonesia](localized-readme/README.id.md)

## Key Features

### Layer 1 - Bitcoin
- **Multi-Wallet** - Create, import, export, and switch between multiple wallets
- **Multi-Seed** - Supports BIP39 or Electrum seed phrases for wallet imports
- **Dice Entropy** - Generate seeds from dice rolls
- **Multisig Wallets** - Generate native SegWit or Taproot quorums or import existing native, nested, legacy, or Taproot multisig vaults, import descriptors, coordinate PSBT signing, and sign locally as a cosigner
- **Watch-only Wallets** - Import xpub/zpub/ypub, output descriptors, or single address
- **Import Private Key** - Sweep or import private keys (WIF format)
- **Silent Payments** - Full BIP-352 support - send and receive, with Frigate default server
- **Payjoin** - Send and receive BIP77 Payjoin over OHTTP, with reviewed proposals, fallback broadcast, and optional Tor routing per session
- **Hardware Wallet Signing** - Use animated QR codes or .psbt files for air-gapped key signing
- **NFC PSBT Signing** - Send PSBTs to a hardware wallet via NFC tap and receive the signature back the same way
- **Offline Signer** - Run Ibis on an offline phone as a cold-storage signer for watch-only PSBTs.
- **Dust Protection** - Flags suspected dust and keeps it out of automatic coin selection
- **Coin Control** - Select specific UTXOs, freeze/unfreeze, send from individual outputs
- **Require Coin Control** - Option to force UTXO selection before on-chain sends
- **RBF & CPFP** - Bump fees on unconfirmed transactions, including multisig-safe PSBT fee bump flows
- **RBF by Default** - On-chain sends signal replace-by-fee by default; can be disabled
- **Cancel Transactions** - Cancel unconfirmed outgoing transactions with RBF
- **Manual Broadcast** - Broadcast any signed raw transaction directly to the Bitcoin network
- **Batch Sending** - Send to multiple recipients in a single transaction
- **Message Signing** - Sign with BIP322 (including Taproot), verify BIP322 and legacy signatures
- **Checksum Helper** - Calculate missing checksum word from 11/23-word prefix
- **BIP329 Labels** - Industry-standard wallet labels for transactions and addresses
- **Transaction Search** - Search transaction history by date, address, or label
- **Built on** [BDK](https://bitcoindevkit.org/)

### Layer 2 - Native Lightning, Ark, Spark, and Liquid
- **Modular Integration** - Choose which Layer 2 to enable for each wallet
- **Lightning** - Connect a remote node over LND (LND REST), CLN (clnrest), or NWC (NIP-47)
- **Ark** - Ark L2 with VTXO management, Lightning send and receive, single-transaction boarding, unilateral exits with presigned exit backups, and scheduled VTXO refreshes (Built on [Bark](https://github.com/ark-bitcoin/bark))
- **Spark** - Spark L2 with Lightning and on-chain send and receive, and unilateral exits (Built on [Breez-SDK](https://github.com/breez/spark-sdk))
- **Liquid** - Full Liquid wallet with confidential transactions and USDt support (Built on [LWK](https://github.com/Blockstream/lwk))
- **Watch-only Liquid Wallets** - Import Liquid watch-only wallets using SLIP77 descriptors
- **Chain Swaps** - Easily swap between L1 and L2 (SideSwap pegs for Liquid)
- **Coin Control** - Select specific UTXOs for swaps and payments
- **BIP329 Labels** - Label support for Ark, Spark, and Liquid transactions

### Privacy & Security
- **Offline by Default** - App launches with zero external connections
- **Built-in Tor** - Native Tor integration, no need for Orbot or external proxies
- **PIN & Biometrics** - Use both together (biometric primary, PIN as fallback), disable either independently, with configurable lock timing
- **Spend Confirmation** - Optional Spend PIN or biometric re-prompt before signing and broadcasting
- **Duress PIN** - Configure a duress PIN that opens a decoy wallet
- **Wipe PIN** - Configure secondary PIN that silently erases all wallet data on the device
- **Auto-Wipe** - Set a threshold for failed unlocks that automatically and irreversibly wipes all app data
- **Clear Clipboard** - Option to automatically wipe the clipboard when the app locks or is closed
- **Cloak Mode** - Disguise Ibis as a calculator app
- **Privacy Toggle** - Hide all wallet amounts and balances
- **Wipe History** - Locally wipe specific wallet transactions or entire history
- **Wallet Locks** - Lock specific wallets independently
- **Hardened Metadata** - Sanitized logs and UI errors for reduced OS-visible metadata

### Connectivity & Servers
- **Custom Servers** - Connect to your own Electrum, block explorer, and fee estimation servers
- **NFC Support** - Broadcast and receive payment requests via NFC tap
- **Update Notifications** - Toggle new version update notifications
- **Bitcoin URI Handling** - Register as a handler for `bitcoin:` links

### Localization
- **Languages** - English, Spanish, Russian, Portuguese (Brazil), French, German, Japanese, Simplified Chinese, and Indonesian
- **Typeface** - Multiple typeface settings

### Backup & Restore
- **Full Encrypted Backups** - Backup and restore the entire app state including wallets, settings, and labels

## Building

Requires Android Studio with JDK 17.

```bash
./gradlew :app:assembleDebug      # Debug
./gradlew :app:assembleRelease    # Release
./gradlew testDebugUnitTest       # Tests
./gradlew jacocoUnitTestReport    # Generate coverage report
```

**Min SDK:** 26 (Android 8.0) | **Target SDK:** 36 | **ARM** (armeabi-v7a, arm64-v8a)

## Bug Bounty

> [!IMPORTANT]
> **Bug bounty program is currently suspended due to lack of funds.** Reports are welcome and will be acknowledged, but no monetary rewards will be paid until the program resumes.

We are offering $1,000 paid in BTC for any critical vulnerabilities in Ibis Wallet that could lead to unauthorized loss of user funds.

In scope for the bounty are vulnerabilities that provide a practical, realistic attack path resulting in theft or permanent loss of funds for users (e.g. remote compromise of the wallet, seed extraction, transaction manipulation, etc.).

Ibis is beta software and built for experienced Bitcoin users. Off-device seed backups are expected standard practice - issues fully recoverable by restoring from seed, with no third-party theft, are acknowledged but out of scope for rewards.

Lower severity issues, theoretical vulnerabilities without a practical exploit path, or findings that do not lead to fund loss will be acknowledged but are generally out of scope for monetary rewards.

Bug bounty awards - [August 15th, 2026](https://github.com/aeonBTC/IbisWallet/releases/tag/v4.7.0-beta)

## Disclaimer

Ibis is coded and audited by the most current frontier AI models.

Audits - [October 29th, 2026](https://github.com/aeonBTC/IbisWallet/releases/tag/v5.1.0-beta) · [August 15th, 2026](https://github.com/aeonBTC/IbisWallet/releases/tag/v4.7.0-beta)

## Donations

As I originally made this wallet for myself, I do not expect donations. However, tokens aren't cheap. So if you wish to show thanks, please do.

<img width="217" height="200" alt="image" src="https://github.com/user-attachments/assets/ea7993d0-ce33-4578-b534-5ea86cd74038" />

```bash
bc1qwjvn8qf27g6fesna35828u4wjpeh325rlu05a8
```


## License

Open source. See [LICENSE](LICENSE) for details.
