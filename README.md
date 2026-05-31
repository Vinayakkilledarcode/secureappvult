# SecureVault

SecureVault is an Android application for securely storing and managing APK files on-device. The app encrypts APKs before storing them, protects access using biometric authentication, and provides tools for importing, organizing, and launching stored applications.

## Overview

SecureVault was built to provide a secure storage solution for APK files. Instead of leaving APKs accessible in standard storage locations, users can import them into an encrypted vault where they remain protected until needed.

The application also includes a built-in browser for downloading APKs, automatic APK detection, and network security features that help identify potentially unsafe HTTPS connections.

## Features

### APK Encryption

* AES-256-GCM encryption for stored APK files
* Android Keystore integration for master key protection
* PBKDF2-SHA512 key derivation
* HMAC-SHA512 integrity verification
* Tamper detection through a custom vault file format

### Authentication

* Fingerprint authentication
* Face unlock support (when available on the device)
* Authentication required before accessing vault contents

### APK Management

* Import APKs from device storage
* Import APKs directly from the built-in browser
* Automatic detection of newly downloaded APKs
* Background monitoring for APK downloads
* Grid-based vault interface for managing stored applications

### Network Security

* HTTPS certificate analysis
* Detection of certificate changes and suspicious issuers
* Detection of expired or invalid certificates
* Detection of weak signature algorithms
* TLS 1.2 and TLS 1.3 enforcement

## Architecture

The application follows the MVVM architecture pattern and is organized into the following components:

* CryptoEngine – encryption and decryption
* MitmDetector – certificate and connection analysis
* TlsPinningEngine – TLS configuration and validation
* ApkImporter – APK import workflow
* VaultRepository – encrypted storage management
* ApkWatcherService – APK monitoring service

## Technology Stack

* Kotlin
* Android SDK (API 26+)
* Android Keystore
* AndroidX Security Crypto
* AndroidX Biometric
* OkHttp
* AndroidX WebKit
* Material 3
* LiveData
* ViewBinding

## Project Structure

```text
app/
└── src/main/
    ├── crypto/
    ├── model/
    ├── receiver/
    ├── service/
    ├── ui/
    │   ├── activities/
    │   ├── adapters/
    │   └── viewmodels/
    └── utils/
```

## Requirements

* Android Studio Hedgehog or newer
* JDK 17
* Android 8.0 (API 26) or higher

## Installation

Clone the repository:

```bash
git clone https://github.com/Vinayakkilledarcode/secureappvult.git
cd secureappvult
```

Build the project:

```bash
./gradlew assembleDebug
```

Install on a connected device:

```bash
./gradlew installDebug
```

## Permissions

The application may request the following permissions depending on the Android version:

* USE_BIOMETRIC
* INTERNET
* READ_EXTERNAL_STORAGE
* MANAGE_EXTERNAL_STORAGE
* REQUEST_INSTALL_PACKAGES
* FOREGROUND_SERVICE
* POST_NOTIFICATIONS

## Security Notes

Stored APKs are encrypted before being written to disk. Encryption keys are protected using the Android Keystore when supported by the device. Network connections made through the built-in browser are checked for certificate-related security issues before content is loaded.

This project is intended for educational and personal use. Users should independently review the implementation before relying on it for sensitive or production environments.

## Author

Vinayak Killedar

GitHub: https://github.com/Vinayakkilledarcode
