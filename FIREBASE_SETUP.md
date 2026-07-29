# Bias Lab Firebase-only setup

Bias Lab shares Firebase Authentication and Firestore data between its Android
and web clients.

The Android app:

1. Reads the selected JPEG, PNG, WEBP, or PDF through Android's document picker.
2. Sends the document as inline, in-memory data directly to Firebase AI Logic.
3. Clears the in-memory source bytes after the AI request finishes.
4. Saves the structured result in the shared top-level Firestore `runs`
   collection and mirrors it under `users/{uid}/analyses` for compatibility.
   Each record includes the signed-in user's Firebase Authentication UID as
   `userId`.

The original document, its filename, MIME type, and file size are not written to
Firestore or Firebase Storage.

## Firebase Console

Use project `lab-bias` with Android package `com.dental`.

1. Enable Email/Password in Authentication.
2. Create the default Cloud Firestore database.
3. Open **AI Services > AI Logic**, click **Get started**, and configure the
   Gemini Developer API provider.
4. Do not put a Gemini API key in the Android source. Firebase provisions and
   protects access through the Firebase AI Logic SDK.
5. In App Check, register:
   - the debug token printed by `DebugAppCheckProvider` for debug builds
   - Play Integrity and the release SHA-256 for release builds
6. Enable App Check enforcement only after valid AI Logic and Firestore requests
   appear in App Check metrics.
7. Deploy Firestore and Storage rules after every rules change:

```powershell
firebase deploy --only firestore:rules,storage
```

The app uses `gemini-3.5-flash` and requires no custom server deployment.

## Privacy behavior

- Source files stay under the Android document provider selected by the user.
- Bias Lab does not copy source files into its own storage.
- Source bytes exist temporarily in app memory for the Firebase AI request and
  are overwritten immediately afterward.
- Firestore stores only analysis text, findings, extracted metrics, timestamps,
  organization/analyte labels, and the AI model identifier.
- Firebase AI output is decision support and requires qualified human review.
