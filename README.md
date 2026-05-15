🔐 SecureVault — Android APK Vault with Military-Grade Encryption

SecureVault is an Android application that lets you securely store, encrypt, and launch APKs directly on-device — with biometric authentication, MITM detection, TLS pinning, and AES-256-GCM encryption backed by the Android Keystore.


📱 What It Does
SecureVault acts as a private, encrypted vault for Android APKs. Instead of leaving sensitive apps lying around in your storage, SecureVault:

Encrypts APKs using AES-256-GCM with a hardware-backed Android Keystore master key
Protects access with biometric authentication (fingerprint / face unlock)
Lets you browse the web securely, download APKs, and import them in one tap
Automatically detects MITM attacks and rogue certificates in real-time
Pins TLS connections to TLS 1.2 / 1.3 only, rejecting all weak protocols and cipher suites


✨ Features
🔒 Encryption Engine (V7)

AES-256-GCM encryption with a 12-byte random IV per file
Master key stored in the Android Keystore (hardware-backed on supported devices)
PBKDF2-SHA512 key derivation with 600,000 iterations and a 32-byte salt
HMAC-SHA512 integrity verification on every vault file
Custom binary format with magic bytes SV7!, format version tagging, and tamper detection

🛡️ MITM Detection Engine
Real-time certificate analysis on every HTTPS request:

Certificate fingerprint change detection (proxy swap attacks)
Self-signed certificate detection on known domains
Rogue CA / unexpected issuer detection
Expired or not-yet-valid certificate detection
Suspiciously short validity period detection
Weak signature algorithm detection (MD5 / SHA1)
Private IP address in SAN detection (LAN proxy attacks)
Threat levels: SAFE → LOW → MEDIUM → HIGH → CRITICAL

🌐 TLS Pinning Engine

Forces TLS 1.3 / 1.2 only — rejects SSLv3, TLS 1.0, TLS 1.1
Enforces strong cipher suites only:

TLS_AES_256_GCM_SHA384
TLS_CHACHA20_POLY1305_SHA256
TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384
and more


Real-time MITM alerts displayed inside the secure browser

📦 APK Import & Management

Import from Downloads — scans common download directories automatically
Import via Browser — built-in secure browser with download-complete listener
APK Watcher Service — background foreground service monitors for new APKs
DownloadCompleteReceiver — catches Chrome/browser download completions even when the app is closed
Grid-based vault UI showing all secured apps with name, size, and import date

🔑 Authentication

Biometric authentication gate on every app launch
Splash screen with animated branding
Separate AuthActivity for lock/unlock flow


🧱 Architecture
SecureVaultV8_Final/
├── app/
│   └── src/main/
│       ├── java/com/securevault/app/
│       │   ├── crypto/
│       │   │   ├── CryptoEngine.kt        # AES-256-GCM + PBKDF2 + HMAC
│       │   │   ├── MitmDetector.kt        # Real-time cert threat analysis
│       │   │   └── TlsPinningEngine.kt    # TLS 1.3 enforcer + cipher pinning
│       │   ├── model/
│       │   │   └── VaultedApp.kt          # Data model for a secured APK
│       │   ├── receiver/
│       │   │   └── DownloadCompleteReceiver.kt
│       │   ├── service/
│       │   │   └── ApkWatcherService.kt   # Background APK watcher
│       │   ├── ui/
│       │   │   ├── activities/            # Splash, Auth, Main, Browser, VaultDetail
│       │   │   ├── adapters/              # RecyclerView adapter for vault grid
│       │   │   └── viewmodels/            # VaultViewModel (LiveData)
│       │   └── utils/
│       │       ├── ApkDownloadManager.kt
│       │       ├── ApkImporter.kt         # Import + encrypt flow
│       │       └── VaultRepository.kt     # Encrypted storage layer
│       └── res/                           # Layouts, drawables, themes
Pattern: MVVM with LiveData, single-activity-like navigation via explicit Intents.

🛠️ Tech Stack
LayerTechnologyLanguageKotlinMin SDKAPI 26 (Android 8.0)Target SDKAPI 34 (Android 14)EncryptionAndroid Keystore + AES/GCM/NoPaddingNetworkingOkHttp 4.12Web EngineAndroidX WebKitAuthAndroidX BiometricSecure StorageAndroidX Security CryptoUIMaterial 3, ConstraintLayout, RecyclerView, CardViewArchitectureMVVM + LiveData + ViewBinding

🚀 Getting Started
Prerequisites

Android Studio Hedgehog or newer
Android device / emulator running API 26+
JDK 17

Build & Run
bash# Clone the repository
git clone https://github.com/Vinayakkilledarcode/secureappvult.git
cd secureappvult

# Open in Android Studio, or build from CLI:
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug
Permissions Required
PermissionPurposeUSE_BIOMETRICAuthenticate before vault accessINTERNETSecure browser & APK downloadsREAD_EXTERNAL_STORAGEScan Downloads for APKsMANAGE_EXTERNAL_STORAGEFull Downloads access on Android 11+REQUEST_INSTALL_PACKAGESLaunch encrypted APKsFOREGROUND_SERVICEAPK watcher background servicePOST_NOTIFICATIONSNew APK detection alerts

🔐 Security Design
[APK File]
    │
    ▼
[PBKDF2-SHA512 Key Derivation]  ← 600,000 iterations, 32-byte salt
    │
    ▼
[AES-256-GCM Encryption]  ← 12-byte random IV, 128-bit auth tag
    │
    ▼
[HMAC-SHA512 Integrity Check]  ← Covers full ciphertext
    │
    ▼
[Vault Binary Format: MAGIC | VERSION | SALT | IV | HMAC | CIPHERTEXT]
    │
    ▼
[Android Keystore]  ← Hardware-backed master key, never leaves secure enclave
All network traffic through the built-in browser is analyzed for MITM threats before any data is loaded.

📸 Screenshots

(Add screenshots of Splash, Auth, Main Vault Grid, Browser, and MITM Alert screens here)


📄 License
This project is for educational and personal use. All cryptographic implementations are based on industry-standard algorithms; however, this is not a production security product — use it at your own risk.

👤 Author
Vinayak Killedar

GitHub: @Vinayakkilledarcode



Built with 🔐 and Kotlin. Keep your APKs safe.