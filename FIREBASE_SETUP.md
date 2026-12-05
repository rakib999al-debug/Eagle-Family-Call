# Firebase Setup & Architecture Guide — Eagle Family Call

## 1. Existing Firebase Project
This project is configured for your existing Firebase project:
- **Project ID:** `eagle-family-call`
- **Package Name (`applicationId`):** `com.eagle.familycall`
- **Realtime Database URL:** `https://eagle-family-call-default-rtdb.asia-southeast1.firebasedatabase.app`
- **Admin UID:** `MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1`
- **Admin Email:** `mbshawon666@gmail.com`

`app/google-services.json` is already preserved in the project. If you ever regenerate it from Firebase Console, download the updated file for `com.eagle.familycall` and place it at `app/google-services.json`. Never commit service-account JSON keys into the Android app.

## 2. Enable Required Firebase Products
In the Firebase Console for `eagle-family-call`:
1. **Authentication** → Enable **Email/Password** sign-in provider.
2. **Realtime Database** → Verify database in `asia-southeast1` is active.
3. **Cloud Messaging (FCM)** → Enabled automatically via `google-services.json`.

## 3. Deploy Realtime Database Rules
Copy the contents of `database.rules.json` into **Firebase Console → Realtime Database → Rules** and click **Publish** (or deploy with `firebase deploy --only database`).

Key security protections enforced by `database.rules.json`:
- Only authenticated, admin-approved users can access family features.
- Users cannot self-approve (`approved` is writable only by Admin UID `MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1`).
- Permanent `eagleId` cannot be overwritten once assigned, and `/eagle_ids/{eagleId}` cannot be claimed by another user.
- Users can only read their own `/incoming_calls/{uid}` and `/call_history/{uid}`.
- Only call participants (`callerId` and `calleeId`) can read or update `/calls/{callId}` and write their respective ICE candidate lists.

## 4. TURN Server Configuration (Recommended for Qatar ⇄ Bangladesh NATs)
STUN servers (`stun.l.google.com:19302`) handle most direct networks, but symmetric carrier NATs on mobile data between Qatar and Bangladesh require a TURN relay.

Do **not** hardcode TURN credentials in Kotlin source code. Instead, configure them via build-time environment variables or the AI Studio Secrets panel:
- `TURN_URL` (e.g. `turn:your-turn-host.example.com:3478`)
- `TURN_USERNAME`
- `TURN_CREDENTIAL`

`app/build.gradle.kts` exposes these safely through `BuildConfig.TURN_URL`, `BuildConfig.TURN_USERNAME`, and `BuildConfig.TURN_CREDENTIAL`, which `WebRtcClient` automatically appends to its `IceServer` list when non-empty.

## 5. Background Incoming Call Push Notifications (FCM)
Android clients must **never** embed an FCM Server Key or Firebase Admin service account to send push messages directly.

### Option A: Firebase Cloud Functions (Requires Blaze Plan)
Create an `onCreate` Realtime Database trigger on `/incoming_calls/{calleeId}/{callId}` using `firebase-admin` to look up `/users/{calleeId}/fcmToken` and send a high-priority data-only FCM message (`callId`, `callerId`, `callerName`, `callType`, `timestamp`).

### Option B: Spark-Plan Compatible Trusted Relay (Zero Firebase Billing Upgrade)
If keeping Firebase on the free **Spark** plan:
1. Deploy a lightweight free-tier HTTPS endpoint (e.g., Cloudflare Worker or Vercel Serverless Function) holding your Firebase Admin credential in its server environment variables.
2. Have the caller pass their Firebase ID token (`auth.currentUser.getIdToken(true)`) to that trusted endpoint after writing `/incoming_calls/{calleeId}/{callId}`.
3. The server verifies the Firebase ID token, confirms the caller is `approved` and listed in `/calls/{callId}`, reads `/users/{calleeId}/fcmToken`, and dispatches the high-priority FCM data payload.

Note: Without an active FCM relay sending high-priority data pushes when the app is terminated, Android Doze mode restricts background listeners; in-app real-time signaling still works immediately whenever the app is open or foregrounded.
