# Gawah

**Gawah** means "witness" in Hindi. It is an Android app for people who pledge gold for a loan. You record your gold at home, read the lender's paper with the camera, and the app compares the two. Each of five checks gives one of three answers: **Match**, **Different** or **Can't tell**. When something differs, the app gives you one clear question to ask the lender, and can say it aloud in Hindi or English.

It works with no internet. The app has no internet permission, and nothing leaves the phone.

## The problem

When gold is pledged, the lender writes down its purity (carat), its weights and the loan amount. The borrower signs, often quickly, often without being able to check the paper. A lower carat or a lower net weight on paper means the gold counts for less, and so does the most the person can borrow against it. Gawah does not test gold and never says anyone is wrong. It only shows where the paper and the person's own record **differ**, and helps them ask about it before signing.

## Install

**Version 1.0:** open the [latest release](https://github.com/Sumit642-ai/gawah/releases/latest) on an Android phone (Android 8 or newer) and tap the `.apk` file. Android will ask to allow installs from the browser once.

**Latest test build:** `https://github.com/Sumit642-ai/gawah/releases/download/dev-latest/gawah.apk` (every push to `main` replaces it).

To try it without any paper: open the app and tap **Try a sample**. It reads a made-up certificate bundled in the app.

## Screens

Taken on an Android emulator in CI with the bundled sample (`.github/workflows/screens.yml`). The sample paper is made up.

| Home | Record my gold | Read the paper |
|---|---|---|
| <img src="docs/screens/home.png" width="240"> | <img src="docs/screens/record.png" width="240"> | <img src="docs/screens/scan.png" width="240"> |
| **Check what was read** | **Result** | **What to do next** |
| <img src="docs/screens/confirm.png" width="240"> | <img src="docs/screens/result.png" width="240"> | <img src="docs/screens/next.png" width="240"> |
| **Result in Hindi** | **Reading test (hidden)** | **App icon** |
| <img src="docs/screens/result-hindi.png" width="240"> | <img src="docs/screens/readtest.png" width="240"> | <img src="docs/screens/icon.png" width="240"> |

The path: **Home → Record my gold** (once, at home: carat, weight and stones on three wheels, an optional photo and hallmark photo) → **Check a loan paper** (photo of the lender's paper; each entry found lights up) → **Check what was read** (nothing is checked until you confirm every entry, or mark it "Can't read" / "Not on paper") → **Result** (one question to ask, or all five checks) → **What to do next** (ask, ask for it in writing, then complain in writing; RBI Ombudsman at cms.rbi.org.in).

## The five checks

All checks are pure Kotlin in [`core/Checks.kt`](app/src/main/java/com/gawah/app/core/Checks.kt). Weights are whole milligrams and money whole rupees, so there is no rounding from decimals. A missing or unreadable value always gives **Can't tell**, never Match.

| # | Check | Rule | Source |
|---|---|---|---|
| 1 | Every entry is there | Carat, gross weight, stone weight, net weight and a photo of the gold are on the paper. Not on the paper = Different; can't be read = Can't tell. | What a pledge paper needs for the other checks to be possible (this project's rule). |
| 2 | Weights add up | Gross − stones = net, within 0.05 g. Stones as heavy as the whole piece = Different. | Arithmetic. |
| 3 | Purity against your record | Paper carat = the carat you recorded (from your hallmark, if you typed it from a hallmark photo). No record or "Not sure" = Can't tell. | Hallmark fineness grades stamped on Indian jewellery (BIS hallmarking): 916 = 22K, 750 = 18K, 585 = 14K and so on. |
| 4 | Loan is within RBI's limit | Gold value = net g × today's 22 carat price × (paper carat / 22). Loan ≤ 85% of that up to ₹2.5 lakh, 80% above ₹2.5 lakh up to ₹5 lakh, 75% above ₹5 lakh. No price typed = Can't tell. | RBI's loan-to-value limits for gold loans taken for consumption, by loan size (RBI directions on lending against gold collateral, 2025). The limits live in one file, [`RbiLimits.kt`](app/src/main/java/com/gawah/app/core/RbiLimits.kt). |
| 5 | Every entry could be read | Any entry marked "Can't read" = Can't tell. | This project's rule: an unread value is never treated as fine. |

When purity differs and the paper's carat is lower, the result also shows how much that can lower the most you can borrow: the limit at your carat minus the limit at the paper's carat, at the same percentage. Only one question is shown, by priority: purity, weights, a missing entry, the loan limit, then an unreadable entry.

The app never says the lender is wrong. It says "differs" and asks a question.

## Architecture

```
app/src/main/java/com/gawah/app/
  core/        Pure Kotlin, no Android: unit tested
    Model.kt        Paper entries (Value / Not on paper / Can't read / Not read), the home record
    Checks.kt       The five checks, the question to ask, the headline
    RbiLimits.kt    85 / 80 / 75 % limits in one place
    PaperParser.kt  Finds the five entries in recognised text, by position (label → value)
    Deskew.kt       Levels a tilted photo before pairing labels and values
    ReadTest.kt     Scores the reading test (correct / wrong / not read)
    Format.kt       Grams, Indian digit grouping (1,50,000), rupees
  data/        Room database: the one home record, and its photos in app-private storage
  ui/
    GawahApp.kt     Navigation between the screens
    GawahModel.kt   Screen state: the record draft, what was read, the confirmed paper, the result
    Platform.kt     On-phone text recognition (ML Kit, bundled model), images, text-to-speech
    screens/        Home, Record, Scan, Confirm, Result, Next, the hidden reading test
    parts/          Glass surfaces, buttons, number wheel, language switch
    theme/          Colours, type (Hind, Tiro Devanagari Hindi), motion
```

- One activity, Jetpack Compose and Navigation Compose. CameraX for the camera.
- Text recognition runs on the phone with ML Kit's **bundled** Latin model: nothing is downloaded, nothing is sent.
- The reader pairs each label (Purity / Karat / Fineness, Gross wt, Stone wt / Deduction / Less, Net wt, Loan amount / Sanctioned) with the value on its right, or below it in a table or a form box. It accepts `g`, `gm`, `gms`, `grams`, `Rs`, `Rs.`, `₹`, `INR`, `1,50,000`, `/-`, and purity as `22K`, `916` or `91.6%`. It fixes O/0, l/1 and S/5 only inside numbers. When two readings are possible it leaves the entry **not read**: a wrong value is worse than a missing one.
- Voice: Android text-to-speech in hi-IN or en-IN. The bars move only while it is really speaking. If the phone has no voice for the language, one line says so, and tapping it opens the phone's voice settings.

## Test results

**Unit tests:** 75, run by GitHub Actions on every push (`app/src/test`). They cover the five checks, each edge of the 85 / 80 / 75 % limits, missing and unreadable values, stones equal to gross, "Not sure", the brief's sample (limits ₹1,70,000 and ₹1,54,545, effect ₹15,455, only purity differs), the reader's label and value forms, tables, tilt, and the reading-test scoring.

**Reading test:** `tools/make_test_certificates.py` draws 20 made-up certificates ([`app/src/main/assets/testset/`](app/src/main/assets/testset/), answers in `expected.json`). They use four layouts (two columns, "Label: value" lines, a table, form boxes), all the label, unit and money forms above, missing entries, and photo damage: tilt up to 6°, shadow, blur and JPEG noise. A hidden page (tap the Home title 7 times) reads all 20 with the same code the camera uses. 20 papers × 6 entries = 120.

| Run | Correct | Wrong | Not read |
|---|---|---|---|
| First run, before any fixes | 104 | 1 | 15 |
| After fixing what the first run showed | 118 | 0 | 2 |

Read these numbers with care: the reader was fixed after seeing the first run **on these same 20 papers**, so the second row is better than a new paper would get. The papers are clean digital drawings, not photos of printed paper. Measured on an Android emulator in CI, about 4 seconds a paper.

**Robustness** (emulator, debug build, run in CI by [`tools/screens.sh`](tools/screens.sh); screenshots in the `screens-latest` pre-release):

| Test | What happened |
|---|---|
| Font size 1.3× | Every screen fits or scrolls. Nothing cut off. 0 crashes. |
| Turning the phone | The Result stays when the phone is turned. Screens scroll in landscape. 0 crashes. (Screens opened fresh in landscape on the emulator still came out upright; the live turn is the real test.) |
| App stopped mid-way | Opens again on Home, with no blank screen. 0 crashes. |
| Camera refused | Says the camera is not allowed and offers "Pick a photo" and "Type it". 0 crashes. |
| Airplane mode | The whole sample path works. The app needs no network. |
| Phone full (storage at 100%) | Shows "Could not save. The phone may be full…" and never shows "Saved" by mistake. 0 crashes. |
| Reading test on the emulator | 118 right, 0 wrong, 2 not read (out of 120 entries). |

Not tested by CI: a real camera, the torch, the gallery picker, spoken voice, TalkBack, and vibration. These need a real phone.

## Limits

- **It does not test gold.** It compares the lender's paper with what you recorded. If your record is wrong, the comparison is too.
- The reader reads **printed English (Latin) text**. Hindi labels and handwriting are not read; you can type any entry.
- The reading test uses made-up, computer-drawn papers. Real photos with glare, creases or unusual layouts will be read less well. Every entry is shown for you to confirm before anything is checked.
- The loan limit check uses the 22 carat price you type, and RBI's limits for **consumption** gold loans. Other loan types may have other limits.
- Only one record of your gold is kept. Uninstalling the app deletes it (backup is turned off on purpose).
- If Android closes the app in the background during a check, the check starts again from Home: what was read is not written to storage.
- Tested on an emulator and one phone. Text-to-speech depends on the voices installed on the phone.

## How it is built

- No Android Studio is needed. GitHub Actions runs the unit tests, builds the APK, and fails the build if the APK asks for `INTERNET` or `ACCESS_NETWORK_STATE` (checked with `aapt2 dump permissions`). ML Kit's network permissions are removed in the manifest with `tools:node="remove"`.
- Gradle is set up by `gradle/actions/setup-gradle` with a fixed Gradle version (see `.github/workflows/build.yml`).
- Pushing a tag like `v1.0` publishes a normal release with the APK.

### About the signing key

`keystore/gawah-test.p12` is a **debug-only test key made for this repo**. It is committed on purpose so that every build is signed the same way and new versions install over old ones. Its password is in `app/build.gradle.kts` and is not a secret. **This key must never be used for a store release.** `tools/make_test_key.py` shows how it was made.

## Privacy

- The APK has no network permission.
- `android:allowBackup="false"`. No analytics, ads or accounts.
- Photos and the record stay in the app's private storage on the phone.
- Every certificate in this repo is made up and marked "Sample, not a real document". No real lender, person or paper.

## Open-source libraries and licenses

| Library | License |
|---|---|
| AndroidX Core, Activity, Jetpack Compose (UI, Foundation, Material 3) | Apache 2.0 |
| AndroidX Navigation Compose, Lifecycle (ViewModel, Runtime Compose) | Apache 2.0 |
| AndroidX Room (record kept on the phone) | Apache 2.0 |
| AndroidX CameraX (core, camera2, lifecycle, view) | Apache 2.0 |
| AndroidX ExifInterface (photo rotation) | Apache 2.0 |
| Haze (glass blur), by Chris Banes | Apache 2.0 |
| Kotlin standard library and coroutines | Apache 2.0 |
| Google ML Kit Text Recognition (bundled model) | ML Kit Terms of Service |
| JUnit 4 (tests only) | Eclipse Public License 1.0 |
| Hind font | SIL Open Font License 1.1 (`licenses/hind_OFL.txt`) |
| Tiro Devanagari Hindi font | SIL Open Font License 1.1 (`licenses/tirodevanagarihindi_OFL.txt`) |

Build tools: `tools/make_sample_image.py` and `tools/make_test_certificates.py` use Pillow (MIT-CMU), and `tools/make_test_key.py` uses cryptography (Apache 2.0 / BSD).

The ring, stone and macro images are original 3D renders made for this project. The app icon is a vector drawn for this project.

## AI use

AI tools (Claude) were used to write the code, tests, test papers and documentation in this project. All code was written new for this project.
