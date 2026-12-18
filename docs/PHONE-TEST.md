# Real-phone test

Everything in CI runs on an emulator. This page is for the tests that need a real phone, with the results filled in.

**Phone:** Vivo Y200 5G · Android ___ · App version: `gawah-v1.1-phone.apk` (shown on the hidden reading-test page)
**Date:** ___

## 1. Reading speed and memory on the phone

On Home, tap the title 7 times. Tap **Run**. The page reads the 20 papers in the app with the same code the camera uses, then shows the score, the average seconds per paper, the slowest paper and the most memory the app used. Take a screenshot.

| | Emulator (CI) | Vivo Y200 5G |
|---|---|---|
| Correct / wrong / not read (of 120) | 119 / 0 / 1 | ___ |
| Average seconds per paper | about 4.4 | ___ |
| Slowest paper, seconds | ___ | ___ |
| Most memory used | ___ | ___ |

## 2. Printed papers, photographed with the camera

Print [`phone-test/gawah-print-test.pdf`](phone-test/gawah-print-test.pdf). Its first page says how. Papers 1–11 are from the hidden test sets (the reader was never tuned on them). Papers 12–13 are the app's samples. Every paper is made up. Fold some pages and crumple one. Photograph each page in airplane mode, under normal room light. On **Check what was read**, count each of the 6 entries as right, wrong or not read **before** changing anything.

| Paper | Folded / crumpled? | Right | Wrong | Not read | Seconds to read |
|---|---|---|---|---|---|
| 1 | | | | | |
| 2 | | | | | |
| 3 | | | | | |
| 4 | | | | | |
| 5 | | | | | |
| 6 | | | | | |
| 7 | | | | | |
| 8 (Hindi) | | | | | |
| 9 (Hindi) | | | | | |
| 10 (Hindi) | | | | | |
| 11 (Marathi) | | | | | |
| 12 sample | | | | | |
| 13 sample (Hindi) | | | | | |
| **Total (of 78)** | | | | | |

## 3. Features that need real hardware

| Test | How | Result |
|---|---|---|
| App lock with fingerprint | Record screen → lock button → fingerprint. Leave the app 30 s, come back. | |
| App lock with PIN | At the fingerprint prompt, choose PIN instead. | |
| Lock hides the record in recent apps | With the lock on, open recent apps. | |
| Camera and torch | Check a loan paper → torch on → photo. | |
| Pick a photo | Check a loan paper → Pick a photo from the gallery. | |
| Airplane mode | Turn on airplane mode, run Try a sample to the end. | |
| Voice: English | Result → Listen. | |
| Voice: Hindi | Language Hindi → Result → Listen. | |
| Voice: Marathi, Bengali, Tamil, Telugu, Kannada, Malayalam | Each one: Result → Listen. If the phone has no voice, the app should say so and offer the voice settings. | |
| TalkBack | Settings → Accessibility → TalkBack on. Go Home → Try a sample → Result by swiping. | |
| Turning the phone | Open a Result, turn the phone. The Result must stay. | |
| Gold price remembered | Check a paper, type today's price. Check another paper the same day: the price is filled in. | |

## 4. What was found

- 
