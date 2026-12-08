# Bingoal

Event bingo for Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform. Version 1.0.0.

An organizer turns an event into a bingo board. Attendees walk the venue, photograph the targets and visit the sponsor booths on their board, and race to complete rows, columns and diagonals. The game keeps working when the venue Wi-Fi doesn't.

The app follows the phone's light or dark setting; Auto, Light and Dark can be picked on the home screen.

## For contest judges

Please judge the **prodRelease** build. It is the real app, the one event organizers and players use: it talks to the production backend, one phone takes one role at a time, and its icon has no ribbon.

- On Android, download the prodRelease APK from the [latest release](https://github.com/Alfiyansya/Bingoal/releases/latest) and install the one for your device's ABI: `arm64-v8a` for almost every phone and for emulators on Apple Silicon, `armeabi-v7a` for older 32-bit phones. To build it yourself, run `./gradlew :app:androidApp:installProdRelease`, which installs the right one; without a release key it is signed with your debug key.
- On iOS, use the Release configuration, which is the prod environment.
- To play on an emulator or simulator, join the demo room described under [Try it](#try-it). It lives on the production backend and accepts gallery photos.

The dev and staging builds, whose icons carry a **DEV** or **STAGING** ribbon, are for development only. They use a separate test backend, so the demo room codes don't work there.

## Screenshots

Playing (iOS):

| Home | Board | Photo target | Booth mission |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/home.jpg" width="200" alt="Home screen with the logo and the Create, Join and Booth Mode buttons"> | <img src="screenshots/board.jpg" width="200" alt="3×3 bingo board with a completed middle row"> | <img src="screenshots/photo-mission.jpg" width="200" alt="Photo mission showing the target poster to find"> | <img src="screenshots/booth-mission.jpg" width="200" alt="Booth mission showing the booth's logo"> |

| BINGO | Leaderboard | Light mode | Light mode board |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/bingo.jpg" width="200" alt="BINGO celebration with confetti and the line bonus"> | <img src="screenshots/leaderboard.jpg" width="200" alt="Leaderboard with scores, progress and bingo lines"> | <img src="screenshots/home-light.jpg" width="200" alt="Home screen in light mode"> | <img src="screenshots/board-light.jpg" width="200" alt="Bingo board in light mode"> |

Running a room (iOS):

| New mission | Lobby | Live dashboard | Booth Mode |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/new-mission.jpg" width="200" alt="New Mission sheet for a booth with its logo"> | <img src="screenshots/lobby.jpg" width="200" alt="Room Master lobby with the room code, booth codes and ready players"> | <img src="screenshots/dashboard.jpg" width="200" alt="Room Master's live dashboard with the leaderboard"> | <img src="screenshots/booth-mode.jpg" width="200" alt="Booth Mode showing a single-use QR with its countdown"> |

The same UI on Android, where photos are taken with the in-app camera:

| Board | In-app camera |
|:---:|:---:|
| <img src="screenshots/android-board.jpg" width="200" alt="The same bingo board on Android"> | <img src="screenshots/android-camera.jpg" width="200" alt="In-app camera with a shutter button"> |

## Roles

All three roles are in one app.

| Role | What they do |
|---|---|
| Room Master | Creates a room (3×3, 4×4 or 5×5 board), adds missions, opens the lobby, starts the game, watches the live dashboard and closes the room. |
| Player | Joins with a 6-character code, marks themselves ready, completes missions, shows their own QR to the players they meet, follows the leaderboard and celebrates each BINGO. |
| Booth Keeper | Runs Booth Mode for one sponsor booth and shows a single-use QR to each player who finishes the booth's challenge. |

## Missions

- **Photo target.** The Room Master photographs an object, or picks a picture from the gallery. Players find it at the venue and take a photo of it with the in-app camera. ML Kit Object Detection finds the objects in both photos, so the target counts wherever it sits in the frame.
- **Booth QR.** The booth's phone signs a QR that works once and expires after 15 seconds; the player photographs it. The Room Master can add the booth's logo, which players see on the board and on the mission.
- **Meet players.** Networking: the player photographs the own QR of 1 to 10 other players, set by the Room Master. Each player opens **My QR** on their board; their phone signs it and renews it every 10 seconds, so a shared screenshot soon stops working. The same person counts once per mission, and your own QR never counts.

The centre cell of a 3×3 or 5×5 board is free. Each mission is worth 5 to 100 points, set by the Room Master, and every completed line adds a bonus.

## Game flow

1. The Room Master sets up the room and its missions, then opens it. The lobby shows the room code, the booth codes and who is ready.
2. Players join and mark themselves ready. When the Room Master starts the game, every player gets a 5-second countdown, then the board.
3. A mission completes on the player's phone at once, online or not. The phone sends its results when it can, and the server checks each one again: a photo that doesn't match or a reused QR reopens the mission.
4. The Room Master closes the room. Players see their final score and the standings; the Room Master sees the top three.

## Try it

The demo room is open on the production backend, so use a prod build:

- **Join a Room** with code **`77XYPL`**. It is a demo room, so photo missions also accept pictures from the gallery, which makes it playable on an emulator or simulator.
- **Booth Mode** with code **`HSR3P5`** shows the Demo Booth's QR. Photograph it from a second device to complete "Visit the demo booth".
- The seven photo targets are posters drawn in code. This command saves them to `demo/targets` to print or show on another screen:

  ```bash
  ./gradlew :core:jvmTest --tests '*DemoRoom*' --rerun
  ```

## How it is built

```
core/          Game rules, shared by the apps and the server: board and lines, photo matching,
               booth QR tokens, judging and the leaderboard (Android, iOS, JVM, JS)
app/shared/    The whole app in Compose Multiplatform, plus small platform parts for the camera,
               ML Kit and the clipboard
app/androidApp Android entry point
app/iosApp     iOS entry point (SwiftUI host) and the ML Kit object finder in Swift
supabase/      The bingoal Edge Function, database migrations, deploy script and smoke test
branding/      The logo and the app icons, drawn by Icons.java (java branding/Icons.java)
```

The code follows Clean Architecture: source dependencies point inward only, and the pre-commit hook blocks an import that points outward.

| Ring | Where |
|---|---|
| Entities | `core`: `Protocol`, `RoomRules`, `Bingo`, `PhotoMatch`, `BoothToken` |
| Use cases | `id.alfiansyah.bingoal` in `app/shared`: `AppModel` (one method per use case), `Game`, `Saved`, and the ports they need, `Backend` and `SavedStore` |
| Adapters | `id.alfiansyah.bingoal.data`: `Api` (Ktor, implements `Backend`), `Storage` (Okio, implements `SavedStore`); `Edge.kt` for the server |
| Frameworks and drivers | `id.alfiansyah.bingoal.ui`: the Compose screens, and `App.kt`, which wires the adapters in; CameraX, ML Kit, UIKit, `MainActivity`, the SwiftUI host, the Edge Function and Postgres |

- **Shared code.** About 89% of the app's code is common Kotlin: 2,664 lines in `commonMain` against 336 lines of Android, iOS and Swift code (not counting blank lines, comments, imports and package lines).
- **One set of rules on every side.** The Supabase Edge Function (TypeScript on Deno) owns HTTP and the database. It judges results with `core` compiled to JavaScript, so the server applies exactly the rules the phones do.
- **Photo matching.**
  - ML Kit finds up to five objects in a photo. The box around each object, and the centre square of the photo, are reduced to a 32×32 fingerprint of edge directions and colours.
  - A photo counts when one of them reaches a cosine similarity of 0.7 with the target.
  - The server checks the submitted fingerprint against the stored target again.
- **Booth QR tokens.** Tokens are signed with HMAC-SHA256 using the booth's secret, which only the booth's phone and the server know. A player's phone checks the expiry offline; the server checks the signature and accepts each token once.
- **Player QR tokens.** The same token under another prefix, signed with a secret the player's phone makes and sends once when it joins. Joining again never replaces it. The scanning phone checks the expiry; the server checks each signature and that the players are different.
- **Server time.** QR expiry is stamped and checked in server time. Each phone takes its clock offset from the `Date` header of the server's answers and saves it, so a phone whose clock is minutes off, even a booth phone that restarts offline, still shows and accepts valid QRs.
- **Offline first.** Rooms, missions and results are saved on the phone. An outbox holds what the server hasn't judged yet.

| Area | Android | iOS |
|---|---|---|
| Camera | CameraX, inside the app | UIImagePickerController |
| Object detection | ML Kit `object-detection` | ML Kit `GoogleMLKit/ObjectDetection` via CocoaPods |
| QR reading | ML Kit barcode scanning | Core Image `CIDetector` |

Main libraries: Kotlin 2.4, Compose Multiplatform 1.12, Ktor 3.6, kotlinx.serialization, Okio, qrose, navigationevent-compose.

## Building

You need:

- JDK 21
- Android Studio with AGP 9.1
- Xcode 27 and CocoaPods 1.16 for iOS
- Node.js for the smoke test
- The Supabase CLI to deploy the backend

Once per clone, turn on the git hooks. The pre-commit hook blocks a commit that holds a secret, or one that makes an inner layer import an outer one:

```bash
git config core.hooksPath .githooks
```

### Android

```bash
./gradlew :app:androidApp:installDevDebug
```

There are three environments, each as a debug and a release build:

| Variant | App name | Backend | Demo rooms | Roles per phone | Chucker and LeakCanary |
|---|---|---|---|---|---|
| devDebug, devRelease | BingoalDev, green DEV ribbon | Bingoal-staging | Can be created | All three at once | Debug only |
| stagingDebug, stagingRelease | BingoalStaging, orange STAGING ribbon | Bingoal-staging | No | One | Debug only |
| prodDebug, prodRelease | Bingoal | Bingoal (production) | No | One | Debug only |

Dev and staging install next to prod (`id.alfiansyah.bingoal.dev`, `.staging`). Each environment's backend URL and rules are in `Env` in [`AppModel.kt`](app/shared/src/commonMain/kotlin/id/alfiansyah/bingoal/AppModel.kt). On iOS, Debug runs as dev and Release as prod.

### iOS

Install the pods once, then open the workspace (not the `.xcodeproj`) and run the `app.iosApp` scheme:

```bash
cd app/iosApp && pod install
```

```bash
open app/iosApp/iosApp.xcworkspace
```

Android Studio can run the iOS app too, but it must also build the workspace. If its iOS run fails with "Library 'GTMSessionFetcher' not found", it is building the `.xcodeproj` without the pods. Quit Android Studio, set `PROJECT_FILE` in `.idea/xcode.xml` to `$PROJECT_DIR$/app/iosApp/iosApp.xcworkspace`, and reopen it.

ML Kit for iOS ships no binaries for the Apple Silicon simulator, so the Podfile links it into device builds only. On a simulator, photos are matched on their centre square; object detection needs a real iPhone.

### Backend

There are two Supabase projects, each running the same `bingoal` Edge Function and migrations: **Bingoal** for prod, and **Bingoal-staging** for the dev and staging builds. The app picks the function's URL from `Env.apiUrl` in [`AppModel.kt`](app/shared/src/commonMain/kotlin/id/alfiansyah/bingoal/AppModel.kt). To run your own:

1. Apply [`supabase/migrations`](supabase/migrations) to a Supabase project.
2. Change the project refs in [`supabase/deploy.sh`](supabase/deploy.sh) and the URLs in `Env`.
3. Deploy. The script compiles `core` to JavaScript and deploys the function to prod, or to staging when given `staging`:

   ```bash
   supabase login
   ```

   ```bash
   ./supabase/deploy.sh staging
   ```

   ```bash
   ./supabase/deploy.sh
   ```

## Tests

```bash
./gradlew :core:allTests
```

```bash
./gradlew :app:shared:testAndroidHostTest :app:shared:iosSimulatorArm64Test
```

```bash
node supabase/smoke.mjs https://yqeewryluvjarjqfvmkx.supabase.co/functions/v1/bingoal
```

`core` tests cover the board, photo matching, booth tokens, proofs and the room rules. They run on the JVM, on Node.js (the server build) and on the iOS simulator. `app/shared` tests cover the use cases with in-memory fakes of the server and the storage (offline sync, server verdicts, switching rooms mid-sync), the player's game, saved data, room setup and photo zoom, on the JVM and the iOS simulator. The smoke test plays a short game against the deployed function and leaves one throwaway room behind. Pass `https://uzgedfiuezgognfefszs.supabase.co/functions/v1/bingoal` to test staging instead.

To tune the photo threshold with real venue photos, put them in `calibration/` as described in [`PhotoCalibration.kt`](core/src/jvmTest/kotlin/id/alfiansyah/bingoal/PhotoCalibration.kt). The folder is ignored by git because the photos may show people.

## Known limits in 1.0.0

- The photo fingerprint is lightweight and was tuned on synthetic images. Matching a 3D object photographed from a very different angle can still fail, and the threshold should be tuned with real venue photos.
- Picking photos from the gallery is allowed only in demo rooms; real rooms need the camera.
- On iOS, object detection runs on real devices only.
- Anyone with the room code can join, so a determined cheater could join under several names and meet themselves. Meet missions stop shared screenshots, not fake accounts.
