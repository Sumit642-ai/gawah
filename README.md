# Gawah

**Gawah** means "witness" in Hindi. It helps people who pledge gold for a loan check what the lender writes about their gold. You record your gold at home, read the lender's paper with the camera, and compare the two. Each check gives one of three answers: **Match**, **Different** or **Can't tell**. It works with no internet, and nothing leaves the phone.

> Status: **Phase 2**. All six screens work: Home, Record my gold, Read the paper, Check what was read, Result, and What to do next. "Try a sample" runs the whole path on a made-up certificate.

## Install the latest test build

Open this link on the Android phone and install the APK:

`https://github.com/Sumit642-ai/gawah/releases/download/dev-latest/gawah.apk`

Every push to `main` builds a new APK with GitHub Actions and replaces the `dev-latest` pre-release.

## How it is built

- No Android Studio is needed. GitHub Actions runs the unit tests, builds the APK, and fails the build if the APK asks for `INTERNET` or `ACCESS_NETWORK_STATE` (checked with `aapt2 dump permissions`).
- Gradle is set up by `gradle/actions/setup-gradle` with a fixed Gradle version (see `.github/workflows/build.yml`).

### About the signing key

`keystore/gawah-test.p12` is a **debug-only test key made for this repo**. It is committed on purpose so that every build is signed the same way and new versions install over old ones. Its password is in `app/build.gradle.kts` and is not a secret. **This key must never be used for a store release.** `tools/make_test_key.py` shows how it was made.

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
