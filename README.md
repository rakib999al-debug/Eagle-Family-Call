# Eagle Family Call — incremental GitHub update

This ZIP is an overlay for the existing `rakib999al-debug/Eagle-Family-Call` repository. It is NOT a complete replacement repository.

## Apply it

1. Download and extract this ZIP.
2. Upload/copy its contents into the ROOT of the existing repository (`main` branch).
3. When GitHub asks to replace files, replace only the same-path files included here.
4. Do not delete other existing files. In particular, keep `app/google-services.json` already in the repository. It is the existing `eagle-family-call` Firebase configuration.
5. Commit the changes after all files are uploaded.

## Included changes

- Replaces `app/src/main/java/com/eagle/familycall/MainActivity.kt`, `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`, and this README.
- Adds the AI Studio app screens, repository, model, WebRTC, FCM receiver, foreground service, theme and launcher resources.
- Adds Firebase setup notes and an incoming-call rules snippet.
- Adds Gradle wrapper scripts/JAR because the current repository did not contain them. The existing `gradle/wrapper/gradle-wrapper.properties` is intentionally preserved (Gradle 8.11.1).

## Not production-ready yet

The code has not been successfully built or tested on physical devices. FCM receiving code exists, but there is no trusted push-sending backend. STUN-only WebRTC cannot guarantee connections across all carrier networks; TURN is still needed. Read `FIREBASE_SETUP.md` before changing Firebase Rules. Never upload service-account credentials or permanent TURN secrets.
