# BrokeBackBrothers: calories, workouts and brotherly competition

One app for Android and iPhone. Track what you eat and how you train, then see your brother's progress side by side.
Built on MacroTrack, so all of MacroTrack's food tracking comes along.

## What's in it

| Tab | What it does |
|---|---|
| **Today** | Calories left, protein/carbs/fat bars, meals by Breakfast/Lunch/Dinner/Snacks, plus today's training and weigh-in |
| **Food** | Everything from MacroTrack: say or type a meal, instant search of ~150k products, barcode scanning, Quick add, saved meals, meal photos and **Meal ideas** that fit your remaining macros |
| **Train** | Log lifts set by set ("last time" shown for each exercise) from a library of 128 exercises: search, or browse by muscle group with a **Weights / Cables / Calisthenics** switch. Every exercise has a **▶ Demo**: an animated astronaut doing the movement (posed from real form guides and checked so no joint bends past its limit; see `tools/demo_motions.py`) with the working muscles lit up, the muscles it works, form tips and a video link. Also cardio with estimated calories burned, saved **routines**, **weigh-ins** with a trend chart, and **personal records** |
| **Bros** | Pixel astronauts (front and back) whose muscle panels light up with this week's sets, for you and your brother (resets every Monday), then your brother's progress: today head-to-head, last 7 days (days on target, protein goal hits, streaks, workouts, sets, cardio), a week calendar, weight change chart, his food log, his workouts and best lifts, and his routines (copy one with a tap). Friend codes and your account are at the bottom |
| **Setup** | Maintenance calorie calculator and goals (same as MacroTrack). On Android, also **Message your brother**: a note that pops up in his iPhone app (one way; checked every 30 seconds while his app is open, with a ✓ when he's seen it) |

**Muscle figures:** each set counts 1 for the muscles an exercise mainly works and ½ for the muscles that help. This "fractional sets" method tracked muscle growth best in Pelland et al.'s 2025 meta-analysis. For example, bench press = 1 chest + ½ shoulders + ½ triceps.
Colours step up at 1, 4, 10 and 20 sets a week; 10–20 is the usual target. The exercise-to-muscle table is in `Muscles.kt`. Exercises you type yourself are matched by keywords such as "curl" or "row".

Each phone keeps its own data and works offline. When you're signed in, each change uploads within a few seconds. The Bros tab refreshes every minute while it's open.
Your weigh-ins also update your weight in Setup, so your calorie target follows your trend.

## How it's built

- **Kotlin Compose Multiplatform**: one codebase (`composeApp/src/commonMain`) builds the Android app and the iPhone app.
  MacroTrack's search, speech parsing, portion math and screens were moved over with small changes.
- Phone-specific parts:
  - Android (`androidMain`): Google barcode scanner, speech recognizer, camera.
  - iPhone (`iosApp/iosApp/Hooks.swift`): Apple's VisionKit scanner, Speech framework and camera.
- **Sync**: Firebase Authentication (email + password) and Cloud Firestore, called over their REST APIs (`Cloud.kt`). Nothing extra to install on either phone.
  `firestore.rules` lets each of you write only your own data. Each of you can read the other's data only after you've both added each other's code.

---

## 1. Set up syncing (Firebase, free, about 10 minutes, once)

1. Go to <https://console.firebase.google.com>, click **Create a project**, name it (e.g. `bbb-bros`). You can turn Google Analytics off.
2. **Build → Authentication → Get started → Sign-in method → Email/Password → Enable → Save.**
3. **Build → Firestore Database → Create database.** Pick a location near you and choose **production mode**.
4. Still in Firestore, open the **Rules** tab. Replace everything with the contents of [`firestore.rules`](firestore.rules) and click **Publish**.
5. **Project settings** (gear icon) → **General** → under *Your apps* click the **Web** icon (`</>`), register an app (any nickname; skip hosting).
   It shows a `firebaseConfig`. Copy `apiKey` and `projectId`.
6. In this repository on GitHub, open [`composeApp/src/commonMain/kotlin/com/bbb/app/FirebaseConfig.kt`](composeApp/src/commonMain/kotlin/com/bbb/app/FirebaseConfig.kt), click the pencil, paste the two values between the quotes, and **Commit changes**.
   That push rebuilds both apps.

Free-tier limits (50k reads and 20k writes a day) are far more than two people use.

## 2. Get it on your Android phone

**One-time: set the signing password.** In GitHub: **Settings → Secrets and variables → Actions → Secrets → New repository secret**.
Name it `ANDROID_KEY_PASSWORD` and paste the password you were given. It unlocks `composeApp/release.keystore`, so every APK is signed with the same key and installs over the last one without losing your data.
Without it, each build uses a throwaway key and you'd have to uninstall before every update.


Every push to `main` builds the app. Open the repository's **Releases → "BBB for Android"** page on your phone and tap **BBB.apk**.
Allow "install unknown apps" when asked. To update later, install the new APK over the old one; your data stays.

(The build is also attached to each run under **Actions → Android → Artifacts**.)

## 3. Get it on your brother's iPhone (TestFlight)

You need the paid Apple Developer account for this part. Do these steps once, from any computer:

1. **Pick a bundle ID.** It must be unique to you, e.g. `com.yourname.bbb`.
   In GitHub: **Settings → Secrets and variables → Actions → Variables → New repository variable**: name `IOS_BUNDLE_ID`, value your bundle ID.
2. **Create the app record**: <https://appstoreconnect.apple.com> → **Apps → + → New App**. Choose iOS, name **BBB** (add something if the name's taken, e.g. "BBB Bros"), and a SKU like `bbb`.
   For the bundle ID: if yours isn't listed, first register it at <https://developer.apple.com/account/resources/identifiers> (App IDs → App → your bundle ID; no extra capabilities needed).
3. **Create an API key** for GitHub to sign and upload with: App Store Connect → **Users and Access → Integrations → App Store Connect API → Team Keys → +**.
   Name it `GitHub`, Access **Admin** (needed so it can create the signing certificate). Download the `.p8` file (you can only download it once). Note the **Key ID** and the **Issuer ID** shown above the list.
4. Find your **Team ID**: <https://developer.apple.com/account> → Membership details.
5. In GitHub: **Settings → Secrets and variables → Actions → Secrets → New repository secret**, add four:
   - `APPLE_TEAM_ID`: your Team ID
   - `ASC_KEY_ID`: the Key ID
   - `ASC_ISSUER_ID`: the Issuer ID
   - `ASC_KEY_P8`: open the `.p8` file in a text editor and paste **all** of it, including the `-----BEGIN PRIVATE KEY-----` and `-----END PRIVATE KEY-----` lines
6. Run it: **Actions → iOS → Run workflow**. It takes about 20–30 minutes. After that, every push to `main` uploads a new build automatically.
7. **Add your brother as a tester**: App Store Connect → your app → **TestFlight → Internal Testing → +** to make a group, then add him.
   He has to be a user on your team first: **Users and Access → +**, role *Developer* or *Marketing* is enough.
   He installs **TestFlight** from the App Store, accepts the email invite, and installs BBB.
   New builds appear in TestFlight within about 30 minutes of each push.

Without the secrets, the iOS workflow still checks that the iPhone app builds, but doesn't upload anything.

## Try the iPhone version without an iPhone

[Appetize.io](https://appetize.io) runs an iPhone simulator in your web browser. The free plan gives 30 minutes a month, in sessions of up to 3 minutes.
Every push to `main` makes a simulator build. It also checks on GitHub that the app starts without crashing.

**Upload by hand:**
1. **Actions → iOS →** the latest run on `main` → **Artifacts → BBB-simulator-for-Appetize**. Download it and unzip it once. Inside are `BBB-simulator.zip` and a launch screenshot.
2. Upload `BBB-simulator.zip` (don't unzip it) at <https://appetize.io/upload>, choose iOS, and open the link it gives you.

**Or automatically:** in Appetize, go to Account → API token and create a token. Add it in GitHub as the secret `APPETIZE_API_TOKEN`.
The next run on `main` uploads the build and prints the link in the **Send to Appetize** step. Save the key from that link as the repository *variable* `APPETIZE_PUBLIC_KEY`, so later builds update the same link instead of making new ones.

What a simulator can't do: it has no camera, so barcode scanning and meal photos won't work, and voice input may not work.
Everything else does, including creating an account and syncing with a real phone.

## 4. Connect your two phones

1. Each of you opens **Bros → Create account** (name, email, password).
2. Each of you gets a 6-character **code**. Text yours to your brother.
3. Each of you types the other's code under **His code → Add**.

Once you've both added each other, the Bros tab fills in. If only one of you has added the other, it shows "Waiting for … to add your code".
Signing in on a new phone (with an empty app) brings back the last two years of your log.

---

## Optional

- **USDA API key**: food lookups use USDA's shared `DEMO_KEY`, which only allows a few lookups an hour. A free key from <https://fdc.nal.usda.gov/api-key-signup> goes in **Setup → Food database**.
- **Offline product index**: the monthly **Build search data** workflow builds the ~150k-product index from Open Food Facts, publishes it as the `search-data` release and rebuilds both apps. Until the first run finishes, product search works online only.
- **Working on a Mac**: `cd iosApp && brew install xcodegen && xcodegen`, then open `BBB.xcodeproj` in Xcode. Set your team under Signing & Capabilities and run on a phone or simulator.
  Android Studio opens the root folder for the Android app. Run `bash tools/fetch_fonts.sh` once first.

*Calorie and burn estimates are a starting point, not medical advice.*
