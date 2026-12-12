# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line number information for debugging stack traces, plus annotations
# used by JNA/UniFFI structure layout metadata.
-keepattributes SourceFile,LineNumberTable,*Annotation*

# Hide the original source file name (show "SourceFile" instead)
-renamesourcefileattribute SourceFile

# ==================== Security: Strip debug/verbose logs in release ====================
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# ==================== Enums persisted via .name/valueOf() ====================
# These enums are stored as strings in SharedPreferences/backups.
# R8 must not obfuscate their entry names or valueOf()/values() will break.
-keepclassmembers enum github.aeonbtc.ibiswallet.data.model.AddressType { *; }
-keepclassmembers enum github.aeonbtc.ibiswallet.data.model.WalletNetwork { *; }
-keepclassmembers enum github.aeonbtc.ibiswallet.data.local.SecureStorage$SecurityMethod { *; }
-keepclassmembers enum github.aeonbtc.ibiswallet.data.local.SecureStorage$LockTiming { *; }

# ==================== BDK (Bitcoin Dev Kit) ====================
# BDK uses generated UniFFI/JNA bindings. JNA inspects callback signatures and
# NativeMapped value types reflectively during static initialization, so keep
# the binding package intact in minified release builds.
-keep class org.bitcoindevkit.** { *; }
-keep interface org.bitcoindevkit.** { *; }

# ==================== LWK (Liquid Wallet Kit) ====================
# LWK's generated Android bindings live in the `lwk` package, not
# `com.blockstream.lwk`. Its AAR already ships the keep rules; adding them
# here again only duplicated the retained surface.

# ==================== Spark SDK ====================
# Breez Spark's generated Android bindings live in the `breez_sdk_spark`
# package and uses generated UniFFI/JNA bindings. Keep it intact.
-keep class breez_sdk_spark.** { *; }
-keep interface breez_sdk_spark.** { *; }

# ==================== Bark SDK (Ark) ====================
# Second Bark Android bindings are UniFFI/JNA-generated under uniffi.bark
# plus thin Kotlin helpers under tech.second.bark.
-keep class uniffi.bark.** { *; }
-keep interface uniffi.bark.** { *; }
-keep class tech.second.bark.** { *; }
-keep interface tech.second.bark.** { *; }

# ==================== Payjoin Dev Kit (BIP 77) ====================
# UniFFI/JNA-generated bindings for payjoin-ffi 0.26.0.
-keep class org.payjoindevkit.** { *; }
-keep interface org.payjoindevkit.** { *; }

# ==================== Layer 2 enums persisted via .name/valueOf() ====================
-keepclassmembers enum github.aeonbtc.ibiswallet.data.model.WalletLayer { *; }
-keepclassmembers enum github.aeonbtc.ibiswallet.data.model.Layer2Provider { *; }
-keepclassmembers enum github.aeonbtc.ibiswallet.data.model.SwapDirection { *; }
-keepclassmembers enum github.aeonbtc.ibiswallet.data.model.SwapService { *; }

# ==================== JNA (used by BDK via UniFFI) ====================
# BDK's native code accesses JNA fields/classes via JNI reflection (e.g.
# Pointer.peer). R8 must not rename or strip them.
-keep class com.sun.jna.** { *; }
-keepclassmembers class com.sun.jna.** { *; }
-keep class * extends com.sun.jna.Structure { *; }
-keep class * implements com.sun.jna.Structure$ByValue { *; }
-keep class * implements com.sun.jna.Structure$ByReference { *; }
-keep @com.sun.jna.Structure$FieldOrder class * { *; }
-keepclassmembers class * extends com.sun.jna.Structure {
    public *;
}
# JNA bundles desktop AWT helpers that reference java.awt.*: not available on Android
-dontwarn java.awt.**

# ==================== Tor ====================
-keep class org.torproject.jni.** { *; }

# ==================== BC-UR / Hummingbird ====================
-keep class com.sparrowwallet.hummingbird.** { *; }

# ==================== OkHttp ====================
# OkHttp ships its own consumer rules; just suppress platform warnings.
-dontwarn okhttp3.**
-dontwarn okio.**

# ==================== Compose ====================
# Compose ships its own consumer rules: no blanket keep needed.

# ==================== Crypto ====================
# javax.crypto/java.security are platform classes and are not packaged; keeping
# them only added noise. security-crypto's consumer rules cover its reflection.
-keep class androidx.security.crypto.** { *; }

# ==================== CameraX ====================
# CameraX ships its own consumer rules: no blanket keep needed.

# ==================== Biometric ====================
# Defensive: BiometricFragment is instantiated via reflection internally
-keep class androidx.biometric.** { *; }

# ==================== TOFU SSL ====================
# TofuTrustManager implements X509TrustManager (accessed by JVM SSL subsystem)
-keep class github.aeonbtc.ibiswallet.util.TofuTrustManager { *; }
-keep class github.aeonbtc.ibiswallet.util.CertificateMismatchException { *; }
-keep class github.aeonbtc.ibiswallet.util.CertificateFirstUseException { *; }

# ==================== Google Error Prone Annotations ====================
# Referenced by Tink (used by security-crypto) at compile time only; not needed at runtime.
-dontwarn com.google.errorprone.annotations.**

# ==================== ZXing (QR) ====================
# Only keep the classes we actually use for encoding/decoding QR codes.
-keep class com.google.zxing.MultiFormatReader { *; }
-keep class com.google.zxing.BinaryBitmap { *; }
-keep class com.google.zxing.RGBLuminanceSource { *; }
-keep class com.google.zxing.common.GlobalHistogramBinarizer { *; }
-keep class com.google.zxing.qrcode.QRCodeWriter { *; }
-keep class com.google.zxing.qrcode.decoder.ErrorCorrectionLevel { *; }
-keep class com.google.zxing.BarcodeFormat { *; }
-keep class com.google.zxing.EncodeHintType { *; }
# ZXing uses ServiceLoader to discover format readers/writers
-keep class * implements com.google.zxing.Reader
-keep class * implements com.google.zxing.Writer
