# Persona test: five simulated users

> **These are AI agents playing users, not real people. Used to find problems, not as user research.**

Run on 19 Dec 2026. Each agent got only the screenshots and one prompt, with no access to the code or to the other agents' answers. The task was to check whether the lender's gold loan paper matches what you know about your gold, and to know what to ask.

## How it was run

- **Screens:** the v1.2 screenshots from the CI emulator, made from the made-up sample paper (commit b848000). They are listed below.
- **Prompt:** the same for every agent. For each screen the agent said what it thinks the screen is for, what it would tap next, and anything confusing, too small, scary or untrustworthy. At the end it gave whether it finished, how long it took, its top 3 problems with severity, and whether it would use the app at the lender's counter.
- **Models:** three in all. Sunita, Ramesh and Priya ran on Claude Opus 5.5, Anil on Claude Sonnet 5.5 and Lakshmi on Claude Haiku 5.5. The model was read from each agent's own record.

| Persona | Screens shown |
|---|---|
| Sunita | 8 Hindi screens: Home, Record my gold, Scan, Confirm (purity), Confirm (loan), Confirm (gold price), Result, Next |
| Ramesh | The same 8 in English at font size 1.3. The loan Confirm screen was at normal size. |
| Priya | The same 8 in English |
| Anil | The same 8 in English |
| Lakshmi | 4 Tamil screens: Home, Record my gold, Confirm (gold price), Result. CI takes no Tamil screenshots of Scan, the other Confirm cards or Next. |

**Limits**

- **Record my gold was not shown to Priya and Anil.** In the English set at normal font that screenshot showed Home: the emulator had just started and opened the wrong screen. Since fixed in the screenshot script.
- **Lakshmi saw only 4 screens.** She did not see the photo step or the steps that check each value.

## Results

| Persona | Model used | Finished the task? | Time (their estimate) | Would use it? | Top problem |
|---|---|---|---|---|---|
| Sunita, 46, reads Hindi slowly, small town in UP | Opus 5.5 | With difficulty | 10–12 min | Only at home the night before | Gold price card contradicts itself and asks "the paper says this" for a price she types (High) |
| Ramesh, 58, shop owner near Pune, weak eyesight, large font | Opus 5.5 | With difficulty | 8–10 min the first time; 4–5 min if he records his gold at home | Yes, for the result and question screens | Gold price card: the button says "paper says this", and − / + are no use for a price (High) |
| Priya, 24, student holding the phone for her mother | Opus 5.5 | With difficulty | 3–4 min, plus recording the gold | Yes, but she would stop trusting it if the ₹ figure doesn't match the price she chose | Gold price card: the wrong button label and a confusing price (High) |
| Anil, 38, English, worried about privacy | Sonnet 5.5 | With difficulty | 4–5 min, plus recording the gold | Probably, after confirming the app has no network or contacts permission | Privacy is one small grey line, with no list of permissions (High) |
| Lakshmi, 50, reads only Tamil, first app like this | Haiku 5.5 | With difficulty | 12–15 min, with her son's help | Only with her son beside her | ₹15,455 rests on a price in small print, and she can't see what to do next (High) |

## Totals (counted from the five reports)

- **Finished the task (Yes or With difficulty): 5 of 5.** All five said "With difficulty" and none said "Yes".
- **Unique problems found, after merging duplicates: 32.** The full list is below. Points that turned out to come from the test, or that the agents got wrong, are listed separately and not counted.
- **High-severity problems: 12.** Severity is the highest any persona gave it in their top 3. Problems nobody put in a top 3 are marked "not rated".
- **Fixed in v1.3: 7** (F1–F7), 6 of them High.
- **Not fixed: 25** (N1–N25), each with the reason. 6 of them are High.

### Fixed in v1.3 (7)

| # | Problem | Raised by | Severity | What changed |
|---|---|---|---|---|
| F1 | The gold price card's main button said "Yes, the paper says this", but the price is typed by the person, not read from the paper | all 5 | High | The button on the price card now says "Yes, use this price", in all 8 languages |
| F2 | "Use ₹9,850 from 18 Dec" didn't say where that price came from (it looked as if the app went online) | Sunita, Ramesh, Priya, Anil | High | Now "Use ₹9,850, which you typed on 18 Dec" |
| F3 | The strip of the real paper on each Confirm card was too small to compare, even at large font | Ramesh, Priya, Sunita | High | The strip now has the card's full width on its own line, about 2–3 times larger |
| F4 | − and + looked like the only way to change a value; nobody saw that the number can be tapped to type | Ramesh, Priya, Sunita, Lakshmi | High | A "Type a number" link under the value opens the keyboard |
| F5 | The result's ₹15,455 doesn't show how it was worked out; the price it uses is only in small print | Priya, Lakshmi, Anil | High | A "How is this worked out?" link under it shows the sum in 3 lines, using the person's own numbers: the gold's value at each carat, the RBI percentage, and the difference |
| F6 | Privacy is one small grey line on Home; there is no list of what the app can and can't do | Anil, Priya | High | A "What this app can't do" link under that line lists: no internet, no contacts, no location, no account, and photos stay on this phone. Each line was checked against the app's permission settings (AndroidManifest.xml). |
| F7 | Record (Tamil): the "Save on phone" button runs off the bottom of the screen | Lakshmi | Medium | The Save and Hallmark photo buttons now stay whole at the bottom and the content above them scrolls; checked in Tamil, Malayalam and Telugu at font 1.3 |

### Not fixed (25)

| # | Problem | Raised by | Severity | Why not fixed |
|---|---|---|---|---|
| N1 | Record my gold has one set of wheels for several pieces (bangles and a mangalsutra) | Sunita | High | Needs a redesign of the Record screen; too big for this round |
| N2 | Record: the weight wheel moves in 0.1 g steps (slow for 40 g), can't be typed, and its faded numbers are hard to see | Sunita, Ramesh, Lakshmi | High | Same Record redesign |
| N3 | Record: two photo buttons ("Take photo" and "Hallmark photo") and a lock icon that nobody explains | Sunita, Ramesh, Lakshmi | High | Same Record redesign |
| N4 | Record: people don't know what "stones" means for their piece, and the "Not sure" choice on the wheel reads like a value | Sunita, Ramesh, Lakshmi | High | Same Record redesign |
| N5 | The confirm screens don't flag a mismatch she already knows (22 vs 20), so she feared tapping "Yes" | Lakshmi | High | By design: nothing is compared until the person has confirmed what the paper says (brief rule 3); the mismatch is shown on Result |
| N6 | Text continues below the screen with no hint (the sentence behind the Confirm card; Result's question and next steps, cut off in Tamil) | Lakshmi, Priya, Ramesh, Anil | High | Both scroll; no scroll hint added before the deadline |
| N7 | The full language list is behind an unlabelled "अA" button on Home, so people thought only English and Hindi exist; a Tamil-only reader sees a button that says "English" | Priya, Ramesh, Lakshmi, Anil | Medium | The list exists ("अA"); the button was not given a label this round |
| N8 | Confirm: faint hints ("Tap anything I read wrong"), underlined words that don't look tappable, and an Undo that looks switched off | Priya, Sunita, Ramesh, Anil | Medium | Undo is dimmed because there is nothing to undo yet; the contrast was not changed |
| N9 | Confirm: no "2 of 5" count of what is left | Priya | Medium | Not done before the deadline |
| N10 | The stock ring and hallmark photo on Home and Result looks like the person's own gold | Ramesh, Priya, Anil, Lakshmi | Medium | Artwork not changed this round |
| N11 | Result shows only the entry that differs; the weight check is under "All 5 checks" | Ramesh | Medium | By design (the difference first), but a "weight matches" line was not added |
| N12 | The tone of Result can feel accusing or alarming: the red "differs", the question wording, and "Say it aloud" at a counter | Sunita, Priya, Ramesh | Medium | Wording not changed this round; "Say it aloud" is optional |
| N13 | "Loan limit" (the most you can borrow) isn't explained on Result | Sunita | Medium | Not done before the deadline |
| N14 | Home doesn't say whether to record your gold before checking the paper | Priya, Ramesh, Sunita, Anil | Low | Not done before the deadline |
| N15 | "Start over" sits right beside the main button on Next | Priya, Ramesh, Anil | Low | Not changed this round |
| N16 | The carat is changed with − / + instead of picking 18 / 20 / 22 / 24 | Anil | Low | The typing link (F4) helps; a picker was not added |
| N17 | Home: "Keep a witness", "Words on the paper" and "Try a sample" aren't clear | Ramesh, Priya, Anil, Lakshmi | not rated | Wording not changed this round |
| N18 | Confirm: "Can't read" and "Not on paper" are hard to tell apart | Ramesh, Sunita | not rated | Wording not changed this round |
| N19 | The note that ₹ can be read as 7 or 1 makes people trust the other numbers less | Priya, Ramesh, Sunita, Anil | not rated | Kept on purpose: honest about the reader's known mistake |
| N20 | Scan: "All five read": five what? | Priya, Sunita | not rated | Wording not changed this round |
| N21 | Photographing the lender's paper at the counter feels like showing distrust | Sunita | not rated | Part of the product's use; it can be done at home before signing |
| N22 | Next: "Still not settled" is a strange name for the next step | Ramesh, Sunita | not rated | Wording not changed this round |
| N23 | No way to save or share the result with family | Priya, Lakshmi | not rated | Nothing leaves the phone by design; a share button the person taps was not added |
| N24 | Big pictures and empty space where instructions could be (Home ring, the big "5" on Scan, Next) | Lakshmi, Anil, Sunita, Priya | not rated | Design not changed this round |
| N25 | Home says "before you sign it", so someone who already signed isn't sure the app is for them | Sunita | not rated | Wording not changed this round |

### Not counted: from the test itself, or wrong

- **The Record screenshot showed Home** (English, normal font). This is a test problem: the emulator opened the wrong screen. It was fixed in tools/screens.sh by starting the app once before the screenshots. Priya and Anil could not judge Record because of it.
- **₹10,000 in one screen, "not typed" in another.** The price card screenshot comes from a different sample setup (no price typed yet) than the other Confirm screenshots (sample price ₹10,000). In real use the sentence shows the price the person typed.
- **"शुरू is misspelt"** (Sunita). It isn't. The app says "फिर से शुरू".
- **"The 18 carat chip"** (Lakshmi). The text is "18 டிச.", 18 December, the date of the older price.
- **"No voice read-out"** (Lakshmi). "Say it aloud" is on Result, below what her screenshot shows.

## Two quotes (simulated, not real users)

> "Yes, but only for the result and question screens, because 'Why does this say 20 carat?' in big letters gives me courage."
> (Ramesh, simulated user, Claude Opus 5.5)

> "Only quietly at home the night before, because photographing their paper and playing questions aloud at the counter would make me look like I don't trust them, which is exactly what I'm afraid of."
> (Sunita, simulated user, Claude Opus 5.5)
