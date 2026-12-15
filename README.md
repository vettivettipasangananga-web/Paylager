# PayLedger

PayLedger is a native Android app for manually recording UPI payments. Records are stored on-device in a Room database. A manually entered record is **UNVERIFIED**: the app does not connect to a payment provider or confirm that a payment was received.

## Features

- Dashboard with today's, weekly and monthly totals
- Add, edit and delete manual payment records
- Customer name, amount, UPI app, date and optional note
- Transaction history with text search and date filters
- CSV export using Android's document picker
- Persistent light/dark theme preference
- No collection of UPI PINs, passwords or OTPs

## Build

Requirements: JDK 17, Android SDK Platform 35 and Gradle 8.7.

```shell
gradle --version
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

The `Android build` workflow builds the debug APK for pushes and pull requests to `main`, and for manual runs. Download the `payledger-debug-apk` artifact from a successful workflow run.

Application ID: `com.pv.payledger` · Minimum Android: API 23 · Target Android: API 35.
