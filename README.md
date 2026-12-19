# Gawah

**Demo video:** [DEMO VIDEO LINK] · **Pitch deck:** [DECK LINK] · **Install:** [`gawah-v1.3-phone.apk`](https://github.com/Sumit642-ai/gawah/releases/latest) from the latest release

**Gawah** means "witness" in Hindi. It is an Android app for people who pledge gold for a loan. You record your gold at home, read the lender's paper with the camera, and the app compares the two. Each of five checks gives one of three answers: **Match**, **Different** or **Can't tell**. When something differs, the app gives you one clear question to ask the lender, and can say it aloud.

It speaks eight languages: English, Hindi, Marathi, Bengali, Tamil, Telugu, Kannada and Malayalam. It reads lenders' papers written in English, Hindi or Marathi.

It works with no internet. The app has no internet permission, and nothing leaves the phone.

## The problem

When gold is pledged, the lender writes down its purity (carat), its weights and the loan amount. The borrower signs, often quickly, often without being able to check the paper. A lower carat or a lower net weight on paper means the gold counts for less, and so does the most the person can borrow against it. Gawah does not test gold and never says anyone is wrong. It only shows where the paper and the person's own record **differ**, and helps them ask about it before signing.

## Install

Open the [latest release](https://github.com/Sumit642-ai/gawah/releases/latest) on an Android phone (Android 8 or newer) and tap the file ending in **`-phone.apk`** (for v1.3: `gawah-v1.3-phone.apk`, about 33 MB). Android will ask to allow installs from the browser once. The other file (about 57 MB) is the same app with extra parts for PC emulators.

**Latest test build:** `https://github.com/Sumit642-ai/gawah/releases/download/dev-latest/gawah-phone.apk` (every push to `main` replaces it).

To try it without any paper: open the app and tap **Try a sample**. It reads a made-up certificate bundled in the app. With the app in Hindi or Marathi, the sample paper is in Hindi (same values), read by the on-phone Hindi reader.

## Screens

Taken on an Android emulator in CI with the bundled sample (`.github/workflows/screens.yml`). The sample paper is made up.

| Home | Record my gold | Read the paper |
|---|---|---|
| <img src="docs/screens/home.png" width="240"> | <img src="docs/screens/record.png" width="240"> | <img src="docs/screens/scan.png" width="240"> |
| **Check what was read** | **Result** | **What to do next** |
| <img src="docs/screens/confirm.png" width="240"> | <img src="docs/screens/result.png" width="240"> | <img src="docs/screens/next.png" width="240"> |
| **Result in Hindi** | **Reading test (hidden)** | **App icon** |
| <img src="docs/screens/result-hindi.png" width="240"> | <img src="docs/screens/readtest.png" width="240"> | <img src="docs/screens/icon.png" width="240"> |
| **A Hindi paper, read on the phone** | **Words on your paper** | **App lock** |
| <img src="docs/screens/scan-hindi.png" width="240"> | <img src="docs/screens/words.png" width="240"> | <img src="docs/screens/lock.png" width="240"> |

**Home in six more languages** (Marathi, Bengali, Tamil, Telugu, Kannada, Malayalam). The switch keeps English one tap away; **अA** opens the full list.

<img src="docs/screens/languages.png" width="900">

The path: **Home → Record my gold** (once, at home: carat, weight and stones on three wheels, an optional photo and hallmark photo) → **Check a loan paper** (photo of the lender's paper; each entry found lights up) → **Check what was read** (nothing is checked until you confirm every entry, or mark it "Can't read" / "Not on paper") → **Result** (one question to ask, or all five checks) → **What to do next** (ask, ask for it in writing, then complain in writing; RBI Ombudsman at cms.rbi.org.in).

## The five checks

All checks are pure Kotlin in [`core/Checks.kt`](app/src/main/java/com/gawah/app/core/Checks.kt). Weights are whole milligrams and money whole rupees, so there is no rounding from decimals. A missing or unreadable value always gives **Can't tell**, never Match.

| # | Check | Rule | Source |
|---|---|---|---|
| 1 | Every entry is there | Carat, gross weight, stone weight, net weight and a photo of the gold are on the paper. Not on the paper = Different; can't be read = Can't tell. | What a pledge paper needs for the other checks to be possible (this project's rule). |
| 2 | Weights add up | Gross − stones = net, within 0.05 g. Stones as heavy as the whole piece = Different. | Arithmetic. |
| 3 | Purity against your record | Paper carat = the carat you recorded (from your hallmark, if you typed it from a hallmark photo). No record or "Not sure" = Can't tell. | Hallmark fineness grades stamped on Indian jewellery (BIS hallmarking): 916 = 22K, 750 = 18K, 585 = 14K and so on. |
| 4 | Loan is within RBI's limit | Gold value = net g × today's 22 carat price × (paper carat / 22). Loan ≤ 85% of that up to ₹2.5 lakh, 80% above ₹2.5 lakh up to ₹5 lakh, 75% above ₹5 lakh. No price typed = Can't tell. | Para 19 of the [Reserve Bank of India (Lending Against Gold and Silver Collateral) Directions, 2025](https://www.rbi.org.in/Scripts/NotificationUser.aspx?Id=12859) (issued 6 June 2025): loan-to-value limits for consumption loans, by loan size. The limits live in one file, [`RbiLimits.kt`](app/src/main/java/com/gawah/app/core/RbiLimits.kt). |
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
    HindiWords.kt   Hindi and Marathi words into the reader's label words; which reader to trust
    Deskew.kt       Levels a tilted photo before pairing labels and values
    ReadTest.kt     Scores the reading test (correct / wrong / not read)
    OcrDump.kt      Saves what the text recogniser saw (debug builds), so the reader can be re-run on a computer
    Format.kt       Grams, Indian digit grouping (1,50,000), rupees
    LockTimer.kt    When the app lock closes again (after 30 s away)
  data/        Room database: the one home record, and its photos in app-private storage
  ui/
    GawahApp.kt     Navigation between the screens
    GawahModel.kt   Screen state: the record draft, what was read, the confirmed paper, the result
    Platform.kt     On-phone text recognition (ML Kit, bundled model), images, text-to-speech
    PhoneUnlock.kt  App lock: asks for the phone's own fingerprint, face or PIN
    screens/        Home, Record, Scan, Confirm, Result, Next, Lock, Words on your paper, the hidden reading test
    parts/          Glass surfaces, buttons, number wheel, language switch and list
    theme/          Colours, type (Hind, Tiro Devanagari Hindi), motion, the eight languages
app/src/main/res/values-*/strings.xml   The words of each language
```

- One activity, Jetpack Compose and Navigation Compose. CameraX for the camera.
- Text recognition runs on the phone with ML Kit's **bundled** Latin and Devanagari models: nothing is downloaded, nothing is sent.
- **Hindi and Marathi papers.** When the Latin reader finds fewer than 3 of the five entries, the Devanagari reader reads the photo again ([`HindiWords.kt`](app/src/main/java/com/gawah/app/core/HindiWords.kt)). Its words are turned into the label words the reader already knows, word by word with their boxes kept: सकल वजन → Gross wt, शुद्ध/निव्वळ वजन → Net wt, पत्थर/नग/खड्यांचे वजन, कटौती, घट → stones, शुद्धता/कैरेट/टंच → purity, ऋण राशि/कर्ज रक्कम/दी गई राशि → loan, ग्राम/ग्रा./ग्रॅम → g, रु./रुपये → Rs, and Devanagari digits → 0-9. Lines such as बाज़ार मूल्य (market value), पात्र राशि (eligible amount) and दर प्रति ग्राम (rate per gram) are never read as entries. The Hindi result is used only when the paper has Devanagari writing and it found at least as many entries, so English papers are read exactly as before.
- **Hindi digits are double-checked.** On papers written in Devanagari digits the recogniser can swap ९ and ६, or ८ and ५, and still look sure. There, the three weights are kept only if gross − stones = net holds exactly, and the loan amount, which nothing can confirm, is left for the person to enter. On any Hindi paper, stones or net heavier than the gross weight are dropped.
- **Words on your paper** (button on Home): 14 words found on gold loan papers (gross and net weight, deduction, purity and 916, hallmark and HUID, gold value, loan to value with RBI's 85 / 80 / 75 % limits, eligible amount, interest, processing fee, tenure, pledge receipt, auction notice), each explained in plain words in the chosen language and read aloud on request. Offline.
- The reader pairs each label (Purity / Karat / Fineness, Gross wt, Stone wt / Deduction / Less, Net wt, Loan amount / Sanctioned) with the value on its right, or below it in a table or a form box. It accepts `g`, `gm`, `gms`, `grams`, `Rs`, `Rs.`, `₹`, `INR`, `1,50,000`, `/-`, and purity as `22K`, `916` or `91.6%`. It fixes O/0, l/1 and S/5 only inside numbers. When two readings are possible it leaves the entry **not read**: a wrong value is worse than a missing one.
- App lock (off until you turn it on with the lock button at the top of the Record screen): Gawah opens only after the phone's own fingerprint, face, PIN, pattern or password. It uses Android's built-in prompt (`BiometricPrompt`, and the screen-lock page on Android 8), so Gawah never sees or stores a fingerprint or PIN, and there is no account or password to forget. It locks when Gawah is opened and after 30 seconds away. Turning it on needs one good unlock first; if the phone's screen lock is later removed, the app lock turns itself off so nobody is locked out of their own record. With the lock on, Android 13+ shows a blank card for Gawah in recent apps.
- **Gold price.** The loan-limit check needs today's 22 carat price, typed by the person (the app has no internet). It is remembered with its date ([`SavedPrice.kt`](app/src/main/java/com/gawah/app/core/SavedPrice.kt)): filled in again for another paper the same day, and on a later day only offered as "Use ₹9,850, which you typed on 15 Dec", so an old price is never used without the person choosing it. A line says where to find it (a newspaper, a jeweller or the lender).
- **The ₹ sign.** Under a loan amount read from the photo, a line asks the person to check it against the photo crop beside it, because the recogniser can read ₹ as a 7 or a 1.
- **On-device learning from user corrections** ([`CorrectionMemory.kt`](app/src/main/java/com/gawah/app/core/CorrectionMemory.kt)). A separate layer after the reader; the frozen parser is not changed.
  - When the person confirms a paper, the app compares what they confirmed with what was read. It notes words it did not know for an entry ("Cash Advanced" is the loan, "Gold Content" is the purity), or a digit that keeps being added (the ₹ sign read as a 7, the unit "g" read as an 8).
  - A rule is used only after it was seen on **at least 2 papers**. It is then offered on the Confirm screen as "Learned from your corrections: ₹6,70,000". It is **never filled in**: an entry the reader left as not read stays not read until the person taps it, and every value is still confirmed by the person.
  - How a suggestion is made: the learned words are replaced with words the reader knows (or the extra digit is taken off), and the same frozen parser reads the paper again.
  - Kept only on the phone, in its own small Room database, so the gold record's database is untouched. **"Forget what I taught"** is on the Words screen. Papers read in Hindi or Marathi are not learned from yet.
  - The hidden reading-test page and the CI reading tests do not use this layer, so their numbers above are the reader alone.
- **What this app can't do** (link on Home): no internet, no contacts, no location, no account, and photos stay on this phone. Each line is true of the build: the only permissions are the camera and the phone's own unlock ([`AndroidManifest.xml`](app/src/main/AndroidManifest.xml)), backups are off, and CI fails if a network permission appears.
- **How is this worked out?** (link under the amount on Result): the sum in three lines, with the person's own numbers: the gold's value at each carat, the RBI percentage, and the difference.
- **A value that could not be read** says "Couldn't read this. Tap to type it." and opens the number field, so it is not taken for a failed scan.
- Voice: Android text-to-speech in the chosen language (hi-IN, ta-IN and so on). The bars move only while it is really speaking. If the phone has no voice for the language, one line says so, and tapping it opens the phone's voice settings.

## Test results

### v1.3 at a glance

| What | Result |
|---|---|
| Papers never seen while tuning the reader (English 121–240, Hindi and Marathi 41–80) | **12 wrong values of 960**; English 646 of 720 correct, Hindi and Marathi 173 of 240 correct. The rest are "not read": shown as not read for the person to type, never guessed. |
| English papers used for tuning (1–120) | 701 correct, 1 wrong, 18 not read (of 720) |
| The 20 sample papers | 119 of 120 correct, 0 wrong |
| Learning from corrections, same 20 papers | Corrections by hand: 17 → 15 of 100, 2 taken from learning, 0 wrong suggestions |
| Reading time per paper (CI emulator, not a phone) | English 4.3 s, Hindi 8.9 s (medians) |
| Phone APK | 33.5 MB (`gawah-v1.3-phone.apk`) |
| Crashes in the robustness tests | 0 (font 1.3, rotation, app stopped mid-way, camera refused, airplane mode, full phone) |
| Unit tests | 123, all passing |

The reading numbers were measured on commit `4dd325e`. v1.3 changes only screens and wording after that, so they are the same for v1.3.

### People

These are small, informal checks, not a study.

- **Real-user test:** 5 people (family and friends, aged 21 to 55) tried the app. **5 of 5 finished**; 2 needed no help, 3 needed 1 or 2 hints. It took about 3 minutes. Two fixes came from it and are in v1.3: the "Couldn't read this. Tap to type it." line, and larger labels on the Confirm and Result screens.
- **Survey:** 10 families who have taken a gold loan. **6 had not fully checked their paper**, and **9 would use the app**.
- **Simulated users:** five AI agents playing users, run on three models ([`docs/persona-test.md`](docs/persona-test.md)). They are not real people: the agents were used only to find problems. They found 32 problems, 7 of which are fixed in v1.3.

**Unit tests:** 123, run by GitHub Actions on every push (`app/src/test`). They cover the five checks, each edge of the 85 / 80 / 75 % limits, missing and unreadable values, stones equal to gross, "Not sure", the brief's sample (limits ₹1,70,000 and ₹1,54,545, effect ₹15,455, only purity differs), the reader's label and value forms, tables, tilt, the reading-test scoring, every reader rule added after the big reading test below, the Hindi words and the Hindi-digit check, when the app lock closes, when a typed gold price is filled in again, and what the app learns from corrections.

### Reading test 1: 20 papers

`tools/make_test_certificates.py` draws 20 made-up certificates ([`app/src/main/assets/testset/`](app/src/main/assets/testset/), answers in `expected.json`). They use four layouts (two columns, "Label: value" lines, a table, form boxes), all the label, unit and money forms above, missing entries, and photo damage: tilt up to 6°, shadow, blur and JPEG noise. A hidden page (tap the Home title 7 times) reads all 20 with the same code the camera uses. 20 papers × 6 entries = 120.

| Run | Correct | Wrong | Not read |
|---|---|---|---|
| First run, before any fixes | 104 | 1 | 15 |
| After fixing what the first run showed | 118 | 0 | 2 |
| After the big reading test below | 119 | 0 | 1 |

The reader was fixed after seeing these same 20 papers, so these numbers are better than a new paper would get. Reading test 2 measures that honestly.

### Reading test 2: 240 harder papers, 120 kept hidden

**The papers.** An AI model (Claude Opus 5.5, through OpenRouter) wrote 180 different paper *designs*: the title, the layout, the label words ("Touch", "Nett Wt", "Principal", "Amt. Lent", "Wt. after deduction" and many more), the number formats, unrelated lines such as "Eligible Amount", "Market Value" or "Rate per gram", some bilingual labels, and one trap per paper. The **values and the answer key come from a script, never from the AI** ([`tools/ai/make_testset2.py`](tools/ai/make_testset2.py), fixed seed), so the answers are always right. The script draws each paper and damages it: tilt up to 7°, blur, shadow, JPEG quality 65 to 88. Names are "Sample Name", places are codes, and every paper says "Sample, not a real document". The papers are in [`app/src/debug/assets/testset2/`](app/src/debug/assets/testset2/) (debug builds only). A second set of 60 papers (big181 to big240) was designed later by a **different** model (GPT-6.3 Astra), after the reader was frozen, to see how it copes with wording no Claude model wrote.

**The method.** The emulator reads every paper with the app's own code, and also saves what the text recogniser saw ([`OcrDump.kt`](app/src/main/java/com/gawah/app/core/OcrDump.kt)). [`CorpusTest.kt`](app/src/test/java/com/gawah/app/core/CorpusTest.kt) re-runs the reader on that saved output in every CI build, so a reader change is scored in minutes. The reader was changed by looking **only at papers 1 to 120** (and the first 20). Papers 121 to 180 stayed hidden until the reader was frozen at commit `7a98b8d`, and were then scored once.

Each paper has 6 entries, so 60 papers = 360 entries. Final numbers are from the emulator run on commit `2685bdd`.

| Papers | Before the changes | After the changes |
|---|---|---|
| 1 to 120 (used to make the changes) | 519 correct, 12 wrong, 189 not read (72.1%) | 701 correct, 1 wrong, 18 not read (97.4%) |
| **121 to 180 (hidden until the end)** | 255 correct, 7 wrong, 98 not read (70.8%) | **331 correct, 2 wrong, 27 not read (91.9%)** |
| **181 to 240 (other designer, made after the freeze)** | not run | **315 correct, 7 wrong, 38 not read (87.5%)** |

The hidden rows are the fair numbers for new papers: **about 88 to 92% of entries read right, and about 1 in 80 entries wrong** (9 of 720). Every entry is still shown to the user to confirm before anything is checked. The emulator's text recogniser can differ by an entry from run to run (an earlier run gave 700 and 332 on the first two rows).

What changed in the reader ([`PaperParser.kt`](app/src/main/java/com/gawah/app/core/PaperParser.kt)): many more label words; long phrases first ("Wt. after deduction" is the net weight, not the deduction); a label line with "No.", "Date" or "A/c" is not the entry ("Loan A/c No.", "Sanction Date"); lines about what the gold *could* get, its market value, rates and fees are never read as the loan; the value is taken after the last colon; a row of values read as one line gives each label the words under it; a whole number counts as a weight only with its unit.

**The ₹ sign.** The on-phone recogniser does not know "₹" and reads it as a 7 or a 1 (₹6,70,000 becomes 76,70,000). With no "Rs" or "INR" on the line, a lakh amount that starts with 7, 1 or 2 is left **not read**, so most of the remaining misses are loans. Two hidden papers still gave a wrong loan this way when the amount was under a lakh (₹38,500 read as 7,38,500). Other wrong reads on the hidden papers: the unit "g" read as a last digit (10.1 g as 10.18), a value taken from a neighbouring column, and wording the reader had never seen ("Cash Advanced", "Actual Gold Wt"). All would be shown for the user to correct.

### Reading test 3: 80 Hindi and Marathi papers, 40 kept hidden

**The papers.** The same method as reading test 2, in Devanagari: Claude Opus 5.5 designed 40 papers (30 Hindi, 10 Marathi; a quarter written in Devanagari digits such as १२.५ ग्राम, some with an English word in brackets) with [`tools/ai/design_papers_hi.py`](tools/ai/design_papers_hi.py). Values and answers come from [`tools/ai/make_testset3.py`](tools/ai/make_testset3.py), never from the AI. Devanagari needs proper text shaping, so each paper is drawn as a web page by headless Chrome, then tilted, blurred, shadowed and saved as JPEG. Names are "नमूना नाम" (sample name), and every paper says "नमूना, असली दस्तावेज़ नहीं · Sample, not a real document". Papers in [`app/src/debug/assets/testset3/`](app/src/debug/assets/testset3/).

**The method.** The Hindi words were tuned only on papers 1 to 40. The Hindi reader was then frozen (commit `38933ad`), and only after that did a **different** model (GPT-6.3 Astra) design 40 more papers (41 to 80), scored once. The emulator reads every paper with both readers and saves both outputs, so [`CorpusTest.kt`](app/src/test/java/com/gawah/app/core/CorpusTest.kt) replays the choice between them in every build. 80 papers × 6 entries = 480.

| Papers | Latin reader only | Hindi reader, first try | Hindi reader, final |
|---|---|---|---|
| 1 to 40 (used to make the changes) | 37 correct (15.4%) | 184 correct, 14 wrong, 42 not read (76.7%) | 203 correct, 0 wrong, 37 not read (84.6%) |
| **41 to 80 (other designer, made after the freeze)** | 36 correct (15.0%) | not run | **173 correct, 3 wrong, 64 not read (72.1%)** |

The fair number for a new Hindi or Marathi paper is the last row: **about 72% of entries read right, about 1 in 80 wrong** (3 of 240), against 15% with the English reader alone. Most misses are on papers in Devanagari digits, where the double-check above leaves weights and the loan for the person to enter. The three wrong reads on the hidden papers: a decimal point the recogniser missed ("77.6 ग्रा." read as 776), an extra digit in an amount with no space after रु, and the unit "g" read as an 8 next to the wrong label. As always, every entry is shown for the person to confirm. Final numbers are from the emulator run on commit `2e3ff8c` (no crashes); English results in that run were the same as before.

### On-device learning from user corrections

[`LearningTest.kt`](app/src/test/java/com/gawah/app/core/LearningTest.kt) runs in every CI build on the saved recogniser output of papers 181–240. It simulates a person who corrects every entry to the true value:
- **Run 1:** 20 papers (181–200), nothing learned yet: the reader alone.
- **Run 2:** the same 20 papers again, with what run 1 taught.
- **Run 3:** 40 papers never seen while learning (201–240).

5 entries per paper (photo not counted).

| Run | Corrections by hand | Taken from learning (one tap) | Wrong suggestions |
|---|---|---|---|
| 1. 20 papers, nothing learned | 17 of 100 | 0 | 0 |
| 2. Same 20 papers, after learning | **15 of 100** | 2 | 0 |
| 3. 40 unseen papers, after learning | 26 of 200 | 2 | 0 |

The gain is small and honest. Each of these test papers was designed separately, so the same unknown wording rarely appears twice in 20 papers. Only "Gold Content" (purity) was seen on two papers, so only that rule was used; 6 other rules were seen once and wait for a second sighting. A person who keeps getting papers from the same lender would see the same wording every time. No suggestion was wrong in either run. This is plain rule learning on the phone, not a trained AI model.

### The phone reader against cloud AI models

To see what staying offline costs, the same 260 papers were also read by four cloud AI models through OpenRouter ([`tools/ai/cloud_read.py`](tools/ai/cloud_read.py), scored with the app's own rules). **The app does not use them**: it has no internet permission. This is a benchmark only.

| Reader | Hidden set 1 (121–180) | Hidden set 2 (181–240) | Wrong, both hidden sets | Time per paper | Cost per paper |
|---|---|---|---|---|---|
| **Gawah on the phone** (ML Kit + Gawah's reader, offline) | **91.9%** | **87.5%** | 9 of 720 | about 4 s (emulator) | ₹0 |
| Claude Fable 5.2 | 100% | 100% | 0 | 7.1 s | $0.030 |
| Gemini 3.8 Flash | 100% | 100% | 0 | 9.4 s | $0.0025 |
| GPT-6.3 Astra | 99.7% | 100% | 0 | 8.5 s | $0.032 |
| Claude Haiku 5.5 | 99.7% | 100% | 0 | 5.2 s | $0.0004 |

On all 260 papers (including the ones the reader was tuned on) the phone reads 1,466 of 1,560 entries right (94.0%). Cloud times are the median of 10 papers sent one at a time from a home connection in India; the phone time is the CI emulator.

The cloud models read about 8 to 12 points more entries, but they need the internet and would send a photo of the person's loan paper to a server. Gawah keeps it on the phone and asks the person to confirm each entry instead.

**Robustness** (emulator, debug build, run in CI by [`tools/screens.sh`](tools/screens.sh); screenshots in the `screens-latest` pre-release):

| Test | What happened |
|---|---|
| Font size 1.3× | Every screen fits or scrolls. Nothing cut off. 0 crashes. |
| Turning the phone | The Result stays when the phone is turned. Screens scroll in landscape. 0 crashes. (Screens opened fresh in landscape on the emulator still came out upright; the live turn is the real test.) |
| App stopped mid-way | Opens again on Home, with no blank screen. 0 crashes. |
| Camera refused | Says the camera is not allowed and offers "Pick a photo" and "Type it". 0 crashes. |
| Airplane mode | The whole sample path works. The app needs no network. |
| Phone full (storage at 100%) | Shows "Could not save. The phone may be full…" and never shows "Saved" by mistake. 0 crashes. |
| Reading test on the emulator | Test 1: 119 right, 0 wrong, 1 not read (of 120). Test 2: see above. |

**On a real phone:** [`docs/PHONE-TEST.md`](docs/PHONE-TEST.md) is the checklist, with [`docs/phone-test/gawah-print-test.pdf`](docs/phone-test/gawah-print-test.pdf): 13 made-up papers to print, fold and photograph (11 from the hidden sets), with an answer key ([`tools/make_print_pack.py`](tools/make_print_pack.py)). The hidden reading-test page also shows the phone's model, the slowest paper and the most memory used.

Not tested by CI: a real camera, the torch, the gallery picker, spoken voice, TalkBack, and vibration. These need a real phone.

## Limits

- **It does not test gold.** It compares the lender's paper with what you recorded. If your record is wrong, the comparison is too.
- The reader reads **printed English, Hindi and Marathi** papers. Other Indian scripts (Bengali, Tamil, Telugu, Kannada, Malayalam) and handwriting are not read; you can type any entry. On Hindi papers written in Devanagari digits, the loan is always left for you to enter (see Reading test 3).
- The on-phone recogniser has no ₹ sign. Amounts written as "₹" with no "Rs" or "INR" may be left not read (see Reading test 2).
- The six newest languages (Marathi, Bengali, Tamil, Telugu, Kannada, Malayalam) were machine translated and checked by a second AI model that translated them back to English; four lines it flagged were redone. **They still need a check by native speakers.** Spoken voice in these languages depends on the voices on the phone and was not tested.
- The reading test uses made-up, computer-drawn papers. Real photos with glare, creases or unusual layouts will be read less well. Every entry is shown for you to confirm before anything is checked.
- The loan limit check uses the 22 carat price you type, and RBI's limits for **consumption** gold loans. Other loan types may have other limits. RBI values the gold at the *lower* of the 30-day average and the previous day's price (para 17 of the directions); if you type today's price and it is higher than that, Gawah may miss a loan that is slightly over the limit, but it will not flag a loan that is within it.
- Only one record of your gold is kept. Uninstalling the app deletes it (backup is turned off on purpose).
- If Android closes the app in the background during a check, the check starts again from Home: what was read is not written to storage.
- Tested on an emulator and one phone. Text-to-speech depends on the voices installed on the phone.

## How it is built

- No Android Studio is needed. GitHub Actions runs the unit tests, builds the APK, and fails the build if the APK asks for `INTERNET` or `ACCESS_NETWORK_STATE` (checked with `aapt2 dump permissions`). ML Kit's network permissions are removed in the manifest with `tools:node="remove"`.
- Gradle is set up by `gradle/actions/setup-gradle` with a fixed Gradle version (see `.github/workflows/build.yml`).
- Pushing a tag like `v1.0` publishes a normal release with the APK.
- **Two APKs, one app.** The text recogniser's engine is bundled for four kinds of processor (41 MB of the 57). The build also makes `gawah-phone.apk` with only the two ARM ones that phones use: the same signed APK with the x86 copies removed, aligned and signed again with the same key, then checked (same certificate, no network permission, ARM parts present). About 33 MB.
- The **Big reading test** workflow (`.github/workflows/readtest2.yml`, [`tools/readtest2.sh`](tools/readtest2.sh)) runs both reading tests on an emulator and publishes the results, the recogniser output and a screenshot in the `readtest2-latest` pre-release. The **Build** workflow publishes the computer re-run of the reader (`corpus.txt`) in `dev-latest`.
- Build-time AI tools are in [`tools/ai/`](tools/ai/): `design_papers.py` (paper designs), `make_testset2.py` (draws the papers and the answer key), `cloud_read.py`, `timing.py` and `summarize.py` (the cloud benchmark), `translate.py` (translations and the back-translation check), `openrouter.py` (the shared client). They read the OpenRouter key from a local `.env` file, which git ignores. **No key is in the repo or the app.** Every call asks OpenRouter not to let providers keep or train on the data (`data_collection: deny`), and only made-up papers were sent.

### About the signing key

`keystore/gawah-test.p12` is a **debug-only test key made for this repo**. It is committed on purpose so that every build is signed the same way and new versions install over old ones. Its password is in `app/build.gradle.kts` and is not a secret. **This key must never be used for a store release.** `tools/make_test_key.py` shows how it was made.

## Privacy

- The APK has no network permission.
- `android:allowBackup="false"`. No analytics, ads or accounts.
- Photos and the record stay in the app's private storage on the phone.
- Optional app lock with the phone's own fingerprint, face or PIN. No login, no password stored by Gawah.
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
| Google ML Kit Text Recognition, Latin and Devanagari (bundled models) | ML Kit Terms of Service |
| JUnit 4 (tests only) | Eclipse Public License 1.0 |
| Hind font | SIL Open Font License 1.1 (`licenses/hind_OFL.txt`) |
| Tiro Devanagari Hindi font | SIL Open Font License 1.1 (`licenses/tirodevanagarihindi_OFL.txt`) |

Build tools: `tools/make_sample_image.py`, `tools/make_test_certificates.py`, `tools/ai/make_testset2.py` and `tools/ai/make_testset3.py` use Pillow (MIT-CMU); `make_testset3.py` also uses headless Chromium (BSD) to draw Devanagari, and `tools/make_test_key.py` uses cryptography (Apache 2.0 / BSD). The other `tools/ai` scripts use only the Python standard library. OpenRouter (a paid web service) was used at build time only, never by the app.

The ring, stone and macro images are original 3D renders made for this project. The app icon is a vector drawn for this project.

## AI use

AI tools (Claude) were used to write the code, tests, test papers and documentation in this project. All code was written new for this project.

AI models were also used **at build time** through OpenRouter, with the hackathon's AI credits (about $32 in all):

| Use | Model | What it made |
|---|---|---|
| Test paper designs | Claude Opus 5.5, GPT-6.3 Astra | 180 + 60 English and 40 + 40 Hindi/Marathi paper designs (wording and layout only; the values and answers come from a script) |
| Translation | Claude Fable 5.2 | Marathi, Bengali, Tamil, Telugu, Kannada and Malayalam strings, including the app lock and "Words on your paper" |
| Translation check | GPT-6.3 Astra | Back-translation to English and a meaning check of every line |
| Benchmark | Claude Fable 5.2, GPT-6.3 Astra, Gemini 3.8 Flash, Claude Haiku 5.5 | Read the 260 test papers to compare with the phone reader |

The app itself uses no AI service and no network. Its text recognition is Google ML Kit's on-device models.
