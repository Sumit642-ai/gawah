# Gawah

**Gawah** means "witness" in Hindi. It helps people who pledge gold for a loan check what the lender writes about their gold. You record your gold at home, read the lender's paper with the camera, and compare the two. Each check gives one of three answers: **Match**, **Different** or **Can't tell**. It works with no internet, and nothing leaves the phone.

> Status: **Phase 4**. All six screens work, the five checks have unit tests, and the paper reader is measured on 20 made-up certificates (below).

## Install the latest test build

Open this link on the Android phone and install the APK:

`https://github.com/Sumit642-ai/gawah/releases/download/dev-latest/gawah.apk`

Every push to `main` builds a new APK with GitHub Actions and replaces the `dev-latest` pre-release.

## How it is built

- No Android Studio is needed. GitHub Actions runs the unit tests, builds the APK, and fails the build if the APK asks for `INTERNET` or `ACCESS_NETWORK_STATE` (checked with `aapt2 dump permissions`).
- Gradle is set up by `gradle/actions/setup-gradle` with a fixed Gradle version (see `.github/workflows/build.yml`).

### About the signing key

`keystore/gawah-test.p12` is a **debug-only test key made for this repo**. It is committed on purpose so that every build is signed the same way and new versions install over old ones. Its password is in `app/build.gradle.kts` and is not a secret. **This key must never be used for a store release.** `tools/make_test_key.py` shows how it was made.

## How well it reads papers

`tools/make_test_certificates.py` draws 20 made-up certificates (`app/src/main/assets/testset/`) with the right answers in `expected.json`. They use four layouts (two columns, "Label: value" lines, a table, form boxes), different label words (Purity / Karat / Fineness, Gross wt, Stone wt / Deduction / Less, Net wt, Loan amount / Sanctioned), units (g, gm, gms, grams), money (Rs, Rs., ₹, INR, /-, .00), purity as 22K, 916 or 91.6%, missing entries, and photo damage: tilt up to 6°, shadow, blur and JPEG noise.

A hidden page (tap the Home title 7 times) reads all 20 with the same code the camera uses and counts each entry as **correct**, **wrong** (a different value, or a value that is not on the paper) or **not read**. 20 papers × 6 entries = 120.

| Run | Correct | Wrong | Not read |
|---|---|---|---|
| First run, before any fixes | 104 | 1 | 15 |
| After fixing what the first run showed | 118 | 0 | 2 |

Read these numbers with care:
- The reader was fixed after seeing the first run **on these same 20 papers**, so the second row is better than what a new paper would get.
- The papers are clean digital drawings with clear fonts, not photos of real printed paper. Real photos (glare, creases, handwriting, Hindi text) will do worse.
- Measured on an Android emulator in CI (about 4 seconds a paper). The model is the same on a phone.

A wrong value is worse than a missing one, so when two readings are possible the reader leaves the entry "not read" and the person types it.

## Privacy

- The final APK has no network permission.
- `android:allowBackup="false"`. No analytics, ads or accounts.
- Every certificate in this repo is made up and marked "Sample, not a real document".

## Open-source libraries and licenses

| Library | License |
|---|---|
| AndroidX Core, Activity, Jetpack Compose (UI, Foundation, Material 3) | Apache 2.0 |
| AndroidX Navigation Compose, Lifecycle (ViewModel, Runtime Compose) | Apache 2.0 |
| AndroidX Room (record kept on the phone) | Apache 2.0 |
| AndroidX CameraX (core, camera2, lifecycle, view) | Apache 2.0 |
| AndroidX ExifInterface (photo rotation) | Apache 2.0 |
| Haze (glass blur), by Chris Banes | Apache 2.0 |
| Kotlin standard library | Apache 2.0 |
| Google ML Kit Text Recognition (bundled model) | ML Kit Terms of Service |
| JUnit 4 (tests only) | Eclipse Public License 1.0 |
| Hind font | SIL Open Font License 1.1 (`licenses/hind_OFL.txt`) |
| Tiro Devanagari Hindi font | SIL Open Font License 1.1 (`licenses/tirodevanagarihindi_OFL.txt`) |

Build tools: `tools/make_sample_image.py` uses Pillow (MIT-CMU), and `tools/make_test_key.py` uses cryptography (Apache 2.0 / BSD).

## AI use

AI tools (Claude) were used to write code and documentation in this project. All code was written new for this project.
