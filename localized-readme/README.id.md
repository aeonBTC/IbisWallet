# Ibis Wallet

Ibis adalah dompet Bitcoin modular self-custody dengan fokus pada desain yang intuitif, privasi, dan kemampuan kustomisasi.

Dirancang untuk pengguna berpengalaman - tanpa panduan langkah demi langkah, tanpa roda bantu.

<img width="4800" height="1680" alt="README-hero" src="https://github.com/user-attachments/assets/e0b0d056-e5d2-4bba-9f33-b2e6de6ffb88" />

[<img src="https://user-images.githubusercontent.com/663460/26973090-f8fdc986-4d14-11e7-995a-e7c5e79ed925.png" alt="Dapatkan APK dari GitHub" height="80">](https://github.com/aeonBTC/ibiswallet/releases)

**Bahasa:** [English](../README.md) · [Español](README.es.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [日本語](README.ja.md) · [简体中文](README.zh-CN.md) · Bahasa Indonesia

## Fitur Utama

### Layer 1 - Bitcoin
- **Multi-Dompet** - Buat, impor, ekspor, dan beralih antar beberapa dompet
- **Multi-Seed** - Mendukung frasa seed BIP39 atau Electrum untuk impor dompet
- **Entropi Dadu** - Buat seed dari lemparan dadu
- **Dompet Multisig** - Buat kuorum SegWit native atau Taproot, atau impor vault multisig native, nested, legacy, atau Taproot yang sudah ada, impor descriptor, koordinasikan penandatanganan PSBT, dan tandatangani secara lokal sebagai cosigner
- **Dompet Watch-only** - Impor xpub/zpub/ypub, output descriptor, atau satu alamat
- **Impor Kunci Privat** - Sapu atau impor kunci privat (format WIF)
- **Silent Payments** - Dukungan penuh BIP-352 - kirim dan terima, dengan server Frigate bawaan
- **Payjoin** - Kirim dan terima Payjoin BIP77 melalui OHTTP, dengan proposal yang ditinjau, siaran fallback, dan perutean Tor opsional per sesi
- **Penandatanganan Dompet Perangkat Keras** - Gunakan kode QR animasi atau berkas .psbt untuk penandatanganan kunci air-gapped
- **Penandatanganan PSBT via NFC** - Kirim PSBT ke dompet perangkat keras lewat ketukan NFC dan terima tanda tangannya dengan cara yang sama
- **Penandatangan Offline** - Jalankan Ibis di ponsel offline sebagai penandatangan cold-storage untuk PSBT watch-only.
- **Perlindungan Debu** - Menandai UTXO yang diduga debu dan mengecualikannya dari pemilihan koin otomatis
- **Kontrol Koin** - Pilih UTXO tertentu, bekukan/buka pembekuan, kirim dari output individual
- **Wajibkan Kontrol Koin** - Opsi untuk memaksa pemilihan UTXO sebelum pengiriman on-chain
- **RBF & CPFP** - Naikkan biaya transaksi yang belum terkonfirmasi, termasuk alur kenaikan biaya PSBT yang aman untuk multisig
- **RBF Secara Bawaan** - Pengiriman on-chain menandai replace-by-fee secara bawaan; dapat dinonaktifkan
- **Batalkan Transaksi** - Batalkan transaksi keluar yang belum terkonfirmasi dengan RBF
- **Siaran Manual** - Siarkan transaksi mentah yang sudah ditandatangani langsung ke jaringan Bitcoin
- **Pengiriman Batch** - Kirim ke banyak penerima dalam satu transaksi
- **Penandatanganan Pesan** - Tandatangani dengan BIP322 (termasuk Taproot), verifikasi tanda tangan BIP322 dan legacy
- **Pembantu Checksum** - Hitung kata checksum yang hilang dari prefiks 11/23 kata
- **Label BIP329** - Label dompet standar industri untuk transaksi dan alamat
- **Pencarian Transaksi** - Cari riwayat transaksi berdasarkan tanggal, alamat, atau label
- **Dibangun dengan** [BDK](https://bitcoindevkit.org/)

### Layer 2 - Lightning Native, Ark, Spark, dan Liquid
- **Integrasi Modular** - Pilih Layer 2 mana yang diaktifkan untuk setiap dompet
- **Lightning** - Hubungkan node jarak jauh melalui LND (LND REST), CLN (clnrest), atau NWC (NIP-47)
- **Ark** - Ark L2 dengan manajemen VTXO, kirim dan terima Lightning, boarding satu transaksi, exit unilateral dengan cadangan exit yang telah ditandatangani sebelumnya, dan penyegaran VTXO terjadwal (Dibangun dengan [Bark](https://github.com/ark-bitcoin/bark))
- **Spark** - Spark L2 dengan kirim dan terima Lightning dan on-chain, serta exit unilateral (Dibangun dengan [Breez-SDK](https://github.com/breez/spark-sdk))
- **Liquid** - Dompet Liquid lengkap dengan transaksi rahasia dan dukungan USDt (Dibangun dengan [LWK](https://github.com/Blockstream/lwk))
- **Dompet Liquid Watch-only** - Impor dompet Liquid watch-only menggunakan descriptor SLIP77
- **Chain Swap** - Swap antara L1 dan L2 dengan mudah (peg SideSwap untuk Liquid)
- **Kontrol Koin** - Pilih UTXO tertentu untuk swap dan pembayaran
- **Label BIP329** - Dukungan label untuk transaksi Ark, Spark, dan Liquid

### Privasi & Keamanan
- **Offline Secara Bawaan** - Aplikasi diluncurkan tanpa koneksi eksternal sama sekali
- **Tor Bawaan** - Integrasi Tor native, tanpa perlu Orbot atau proxy eksternal
- **PIN & Biometrik** - Gunakan keduanya bersamaan (biometrik sebagai utama, PIN sebagai cadangan), nonaktifkan salah satu secara independen, dengan waktu penguncian yang dapat diatur
- **Konfirmasi Pengeluaran** - PIN pengeluaran atau konfirmasi biometrik opsional sebelum menandatangani dan menyiarkan
- **PIN Paksaan** - Atur PIN paksaan yang membuka dompet umpan
- **PIN Hapus** - Atur PIN sekunder yang menghapus semua data dompet di perangkat secara senyap
- **Hapus Otomatis** - Tetapkan ambang pembukaan gagal yang menghapus semua data aplikasi secara otomatis dan permanen
- **Kosongkan Papan Klip** - Opsi untuk mengosongkan papan klip secara otomatis saat aplikasi dikunci atau ditutup
- **Mode Penyamaran** - Samarkan Ibis sebagai aplikasi kalkulator
- **Tombol Privasi** - Sembunyikan semua jumlah dan saldo dompet
- **Hapus Riwayat** - Hapus transaksi dompet tertentu atau seluruh riwayat secara lokal
- **Kunci Dompet** - Kunci dompet tertentu secara independen
- **Metadata yang Diperkuat** - Log dan kesalahan UI yang disanitasi untuk mengurangi metadata yang terlihat oleh OS

### Konektivitas & Server
- **Server Kustom** - Hubungkan ke server Electrum, penjelajah blok, dan estimasi biaya milik Anda sendiri
- **Dukungan NFC** - Siarkan dan terima permintaan pembayaran lewat ketukan NFC
- **Notifikasi Pembaruan** - Aktifkan atau nonaktifkan notifikasi versi baru
- **Penanganan URI Bitcoin** - Daftar sebagai penangan tautan `bitcoin:`

### Lokalisasi
- **Bahasa** - Inggris, Spanyol, Rusia, Portugis (Brasil), Prancis, Jerman, Jepang, Mandarin Sederhana, dan Indonesia
- **Jenis Huruf** - Beberapa pengaturan jenis huruf

### Cadangan & Pemulihan
- **Cadangan Terenkripsi Penuh** - Cadangkan dan pulihkan seluruh status aplikasi termasuk dompet, pengaturan, dan label

## Membangun

Memerlukan Android Studio dengan JDK 17.

```bash
./gradlew :app:assembleDebug      # Debug
./gradlew :app:assembleRelease    # Release
./gradlew testDebugUnitTest       # Pengujian
./gradlew jacocoUnitTestReport    # Buat laporan cakupan
```

**Min SDK:** 26 (Android 8.0) | **Target SDK:** 36 | **ARM** (armeabi-v7a, arm64-v8a)

## Bug Bounty

> [!IMPORTANT]
> **Program bug bounty saat ini ditangguhkan karena kekurangan dana.** Laporan tetap diterima dan akan diakui, tetapi tidak ada hadiah uang yang dibayarkan sampai program dilanjutkan.

Kami menawarkan $1,000 yang dibayar dalam BTC untuk setiap kerentanan kritis di Ibis Wallet yang dapat menyebabkan hilangnya dana pengguna tanpa izin.

Yang masuk cakupan bounty adalah kerentanan yang menyediakan jalur serangan praktis dan realistis yang berujung pada pencurian atau hilangnya dana pengguna secara permanen (mis. kompromi dompet dari jarak jauh, ekstraksi seed, manipulasi transaksi, dll.).

Ibis adalah perangkat lunak beta dan dibuat untuk pengguna Bitcoin berpengalaman. Cadangan seed di luar perangkat diharapkan menjadi praktik standar - masalah yang sepenuhnya dapat dipulihkan dengan memulihkan dari seed, tanpa pencurian oleh pihak ketiga, diakui tetapi tidak termasuk cakupan hadiah.

Masalah dengan tingkat keparahan lebih rendah, kerentanan teoretis tanpa jalur eksploitasi praktis, atau temuan yang tidak menyebabkan hilangnya dana akan diakui tetapi pada umumnya tidak termasuk cakupan hadiah uang.

Penghargaan bug bounty - [15 Agustus 2026](https://github.com/aeonBTC/IbisWallet/releases/tag/v4.7.0-beta)

## Penafian

Ibis ditulis dan diaudit oleh model AI frontier terkini.

Audit - [29 Oktober 2026](https://github.com/aeonBTC/IbisWallet/releases/tag/v5.1.0-beta) · [15 Agustus 2026](https://github.com/aeonBTC/IbisWallet/releases/tag/v4.7.0-beta)

## Donasi

Karena awalnya saya membuat dompet ini untuk diri sendiri, saya tidak mengharapkan donasi. Namun, token tidaklah murah. Jadi jika Anda ingin menunjukkan terima kasih, silakan.

<img width="217" height="200" alt="image" src="https://github.com/user-attachments/assets/ea7993d0-ce33-4578-b534-5ea86cd74038" />

```bash
bc1qwjvn8qf27g6fesna35828u4wjpeh325rlu05a8
```


## Lisensi

Open source. Lihat [LICENSE](../LICENSE) untuk detailnya.
