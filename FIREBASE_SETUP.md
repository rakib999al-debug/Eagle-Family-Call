# Firebase setup notes — Eagle Family Call

This project is configured for the existing Firebase project `eagle-family-call` and the Realtime Database in `asia-southeast1`.

## Existing database schema preserved

The app uses these existing paths:

- `users/{uid}` with `approvalStatus`, `name`, `email`, `country`, `eagleId`, `online`, and `fcmToken`
- `eagleIdLookup/{eagleId}`
- `approvedMembers/{uid}`
- `contactRequests/{receiverUid}/{senderUid}`
- `outgoingRequests/{senderUid}/{receiverUid}`
- `contacts/{uid}/{otherUid}`
- `calls/{callId}`
- `incomingCalls/{calleeUid}/{callId}`

Do not replace the whole database ruleset with the incoming-call snippet. Merge the `incomingCalls` section from `FIREBASE_INCOMING_CALLS_RULES.json` into the existing root `rules` object. Keep the existing secure rules for users, contacts, approvedMembers, and calls. The existing `/calls/{callId}` rules must allow the authenticated caller to create the call before the caller writes the corresponding incoming index entry.

The `incomingCalls` entry is a boolean `true`. The receiving account can read only its own inbox. A participant may remove an inbox entry when a call is cancelled or answered/rejected/ended. Call data itself remains under `/calls/{callId}` and must remain readable only to its caller and callee.

## Important call-security checks

- Keep call reads limited to the caller and callee; do not grant read access to `/calls` as a collection.
- The app listens to `/incomingCalls/{currentUid}` and then reads individual `/calls/{callId}` records.
- Ensure `approvedMembers/{uid}` is set to `true` only by the trusted admin approval flow.
- Ensure caller ICE candidate writes are permitted while the call is `ringing` or `accepted`; ICE gathering may continue briefly after acceptance.
- Ensure callee ICE candidate writes are permitted only after acceptance.
- Validate status transitions and participant identity in the existing `/calls` rules. Client-side checks are not a security boundary.

## FCM limitation

The app contains an FCM message receiver and saves the device FCM token to `users/{uid}/fcmToken`. This ZIP does **not** contain a trusted push-sending backend. An Android client must never send FCM messages using a server key or service-account credential. To deliver incoming-call pushes while the app is closed, add a trusted backend (for example, a Cloud Function or another authenticated server) that verifies the caller, checks approval/contact membership, and sends an FCM data message. Confirm the current Firebase billing requirements before deploying Cloud Functions; do not enable billing without the account owner's decision.

Without that backend, incoming-call discovery works only while the receiving app is running and connected to Realtime Database. Do not describe background/closed-app ringing as complete.

## TURN server

The WebRTC client currently uses public STUN servers only. STUN may work on many networks but cannot guarantee connectivity across carrier NATs or restrictive networks. Configure a TURN service with short-lived credentials from a trusted backend before relying on calls between all Qatar and Bangladesh networks. Never hardcode permanent TURN credentials in the APK.
