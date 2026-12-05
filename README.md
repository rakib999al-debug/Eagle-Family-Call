# Eagle Family Call

Private, ad-free Android voice and video calling application built for family communication between Qatar and Bangladesh.

## Features
- **Permanent Family ID (`EAGLE-XXXXXX`)**: Automatically generated once per account with collision verification, persisted in Firebase Realtime Database (`/users/{uid}/eagleId` and `/eagle_ids/{eagleId}`), displayed on Home & Profile with 1-tap Copy ID.
- **Email/Password Authentication & Admin Approval**: Registration with country selection (Qatar / Bangladesh), password reset, Pending Approval screen, and Admin Console (`mbshawon666@gmail.com`).
- **Real WebRTC Audio & Video Calling**: Two-way voice and video calls with Unified Plan `PeerConnection`, shared `EglBase`, STUN + optional TURN support, front/rear camera switching, mute, speakerphone, call timer, ICE reconnection on Wi-Fi/mobile switches, and 45-second missed call timeout.
- **iOS 26-Inspired Liquid Glass UI**: Clean white canvas, translucent rounded glass cards, floating bottom dock (`Family`, `Calls`, `Contacts`, `Profile`), custom Eagle-Receiver branding, and adaptive launcher icons.
- **Contacts & Call History**: Search by Family ID, send/accept/reject contact requests, remove contacts, live online/offline presence, and complete call logs.
- **Settings**: DataStore-persisted preferences for audio/video quality, notifications, vibration, online visibility, glass depth, and live permissions management.

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Architecture:** MVVM (`EagleViewModel`, `FamilyRepository`, `SettingsRepository`)
- **Backend:** Firebase Authentication, Firebase Realtime Database, Firebase Cloud Messaging, Firebase App Check
- **Media:** WebRTC (`io.getstream:stream-webrtc-android:1.0.5`)

## Build & Setup
1. See [FIREBASE_SETUP.md](FIREBASE_SETUP.md) to publish `database.rules.json` and optionally configure TURN / FCM push relay.
2. Open in Android Studio or run via GitHub Actions (`.github/workflows/android-build.yml`) to generate `app-debug.apk`.
