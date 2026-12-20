# Shushil Rubber

Android app for tracking plastic inventory, component drawings and material mixes, production, suppliers and purchase orders. The app uses Jetpack Compose, Firebase Authentication and a named Firestore database. Each Google account owns a separate workspace and can grant employees read access to its production data. The app/ directory is the active project. The original AI Studio ZIP in Git history is an older snapshot.

## Build and test

Open the folder containing settings.gradle.kts in Android Studio. Use JDK 21, Android SDK platform 36.1 and build tools 36.0.0. The Gradle wrapper selects Gradle 9.3.1.

```sh
./gradlew :app:testDebugUnitTest --tests com.example.StockMathTest --tests com.example.OperationsTest --tests com.example.ExampleUnitTest
./gradlew :app:assembleDebug
```

On Windows use gradlew.bat. The debug APK is in app/build/outputs/apk/debug. Android uses its default debug key unless a project debug.keystore is present. For Google sign-in, the Firebase Android app must have the signing certificate SHA-1 for the build being tested. Run ./gradlew :app:signingReport to check it. Keep signing keys private.

## Google sign-in for 1.1.1

The Android package is `com.aistudio.shushilrubber.kmpqvx`. In [Firebase settings](https://console.firebase.google.com/project/gen-lang-client-0732176436/settings/general), select that Android app and add the SHA-1 of the actual signer. For the workspace builds of 1.1 and 1.1.1 it is `46:4D:B5:A7:40:97:93:84:9D:40:24:65:CB:DF:31:4B:63:7E:F4:3D`. Keep other valid fingerprints in place. In [Authentication providers](https://console.firebase.google.com/project/gen-lang-client-0732176436/authentication/providers), enable Google and set a support email. Refresh app/google-services.json from Firebase for future builds. If the web client ID changes, rebuild the APK.

The GitHub Actions build requires the base64-encoded debug keystore in the repository secret ANDROID_DEBUG_KEYSTORE_BASE64. Use a dedicated debug key with the Android debug alias and passwords that the Gradle debug configuration expects. Never upload a release key for this workflow. The workflow stops if the secret is missing so it cannot accidentally distribute a new signing identity on each run.

On a Play Services device, install over the previous workspace build without clearing data. Tap Continue with Google, cancel and retry. Confirm the account chooser appears once per tap, your existing records load, and reopening the app restores your session. Sign out and verify you can switch accounts.

## Stock behavior

- Enter total output including rejected pieces. Automatic weight uses the full output count. Enter actual usage to override it. A 1,000-piece run at 50 grams per piece uses 50 kg. A 60/40 mix deducts 30 kg and 20 kg.
- With auto-deduction on, the log and all material changes commit together. Missing materials stop the save. Turn off auto-deduction for a log-only entry.
- Mark a delivery received once. A credited order locks its grade, quantity and status. Use Plastics for corrections. Deleting a log or order leaves stock unchanged.
- Stock is opening plus purchased minus consumed, displayed with a minimum of zero. Consumption beyond available stock still counts toward total consumption.
- Transactions require a connection. If a concurrent change prevents saving, reopen the latest record and review the values before retrying.
- New drawings are original image files up to 900,000 bytes and 40 megapixels. Saving a part writes its drawing and record in one batch. To migrate an older local attachment, select the original image on its source device and save the part again.

## Version 1.1 operations

**Plan & buy** saves one good-piece target per part and date. Select a date and part, enter a target and review the estimate before saving. An update replaces the previous target for that date. The cost estimate uses component weight, material ratios and inventory prices in rupees per kg plus a per-piece conversion allowance. Enter prices in Plastics first. The allowance is a scenario input and is not saved.

The forecast includes unfinished dated targets through the selected day. Only good pieces logged on the matching day reduce each target. Remove or revise abandoned targets. The forecast uses current part specifications and assumes zero future rejects. A suggested order restores the minimum reserve after projected usage and counts pending or in-transit deliveries expected by the chosen day. Check earlier delivery dates, delayed shipments, supplier details and prices before saving a draft. Suggestions never send orders to suppliers.

**Performance** groups production by calendar month and machine or operator. Reject rate uses total rejects divided by gross output. Estimated reject mass sums each run’s plastic usage multiplied by its own reject rate. This excludes unrecorded purge, runners and setup losses.

**Team access** displays the signed-in Firebase account ID. A workspace owner enters an employee ID and grants access. The employee then enters the owner ID and selects View admin’s workspace. Employees can read all components, drawings, plans and production logs, including notes and operator names. They cannot write to the shared workspace or read its inventory, supplier and order collections. Each employee still owns their separate personal workspace. Revoking a grant prevents future server reads. It cannot erase downloaded copies. The shared view requires a server-confirmed membership.

## Firebase rollout

Deploy firestore.rules to the named database in firebase.json before using this version with real records. The app uses Cloud Firestore for drawing blobs under users/{owner}/drawings/{part}. No public file URL is generated. Production targets use users/{owner}/plans/{date}_{part}. Each read-only grant is a users/{owner}/employees/{employee} document with role viewer. Review access before granting it. The APK does not deploy rules.

For local rule tests use Node 22 or later and JDK 21. Run npm ci, then run the following with Firebase CLI installed. Tests clear only the local emulator data on port 8787.

```sh
firebase emulators:exec --only firestore --project demo-no-project "npm test"
```

## Verification on a test Firebase project

Use an isolated test account and database. Confirm the 60/40 example changes both balances and creates one log. Remove one linked material and check that a failed deduction changes neither the log nor the remaining stock. Open a pending order on two devices and mark it received on both. Confirm the purchased total increases once. Open a material editor, post a receipt elsewhere and verify that saving the older editor cannot overwrite the receipt.

[Original AI Studio project](https://ai.studio/apps/27380f30-6b16-47d5-99dd-c933befcde4c)


## Firebase configuration before building

Download google-services.json from Firebase project settings for Android package com.aistudio.shushilrubber.kmpqvx and place it in app/ locally. Keep it out of Git and source ZIPs. For GitHub Actions, set GOOGLE_SERVICES_JSON to the full JSON file contents and refresh it whenever the configuration changes. Restrict the key to Firebase APIs in Google Cloud.
