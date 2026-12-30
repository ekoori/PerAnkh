# Google Play listing

Everything the Play Console asks for, ready to paste. Graphics are in this folder.

## Going public, step by step

Per Ankh is published from LOVI Tech's organisation account and has been in open testing since
October 2026. An organisation account does not need the 12 testers for 14 days that new personal
accounts need before production. How the two tracks work together from here on is in RELEASING.md,
"Testing and public versions". Console menu names move between Play Console versions; the help
pages name the current ones.

### Now, without a new version

1. **See where the app stands.** *Test and release* → *Production*: is there a release already? If
   so, Per Ankh is public today, and what follows is an update.
2. **Data safety** (*Monitor and improve* → *Policy and programs* → *App content* → *Data safety* →
   *Manage*). Fill it in as in "Data safety form" below: the problem reports a learner chooses to
   send count as collected data.
3. **Target audience and content** (same page). The listing carried the badge "Committed to follow
   the Play Families Policy", which Play shows only to apps that count children among their
   audience and opt in. Choose 13–15, 16–17 and 18 and over, nothing younger, and turn the badge off.
4. **Texts and screenshots** (*Grow users* → *Store presence* → *Store listings* → the default
   listing). The description still said 14 units and 75 lessons. Paste the short and the full one from
   "App details", for now without the line about saving progress to a file, which 0.7.0 cannot do.
   Replace the phone screenshots with `screenshots/`, in the order of their numbers, each with its alt
   text from "Graphics".

### With 0.8.0, in open testing

5. **Privacy policy.** The page at https://perankh.hrana.app/privacy must be the new one (it tells of
   progress files) before the version is out: `server/deploy.sh`.
6. **Open testing** (*Test and release* → *Testing* → *Open testing* → *Create new release*): upload
   `app-play-release.aab`, paste "What's new", start the rollout.
7. **The description** (*Store listings*): add the line about saving progress to a file.

### With 1.0.0

8. **Open testing first**, as in 6., for a week or two. Meanwhile look at *Monitor and improve* →
   *Android vitals* (crashes and ANRs), and at the pre-launch report under *Test and release*.
9. **App access** (*App content*): "All functionality is available without special access", with the
   note from "Policy notes" about the testing tools.
10. **Countries** (*Production* → *Countries / regions*): add all, or the ones wanted. Production has
    its own list, and an empty one reaches nobody.
11. **Promote.** *Open testing* → the 1.0.0 release → *Promote release* → *Production*. Play offers no
    percentage for a first production release: it goes to everyone. *Publishing overview* → *Send
    for review*; with managed publishing on, it waits there until you publish it.
12. **Keep open testing open.** Do not end the test: the next version goes there first.
13. **Afterwards**, on the Console's home page, check that `app.hrana.perankh` shows as registered for
    Android developer verification with the certificate below. That keeps the GitHub APK installing
    where Android asks for verified developers (Brazil, Indonesia, Singapore and Thailand since
    30 September 2026; everywhere in 2027).

**Signing is settled:** Play App Signing holds the project's own release key, SHA-256
`F7:BA:04:DE:0F:40:EE:4A:C6:23:E0:C6:1E:CE:A7:CC:CB:F8:77:04:48:17:CB:13:43:94:45:AA:E9:D9:57:73`, the
same as the GitHub APKs. Never use *Upgrade key* (RELEASING.md, "Before the Play launch").

## App details

| Field | Value |
|---|---|
| App name (≤30) | Per Ankh: Read Hieroglyphs |
| Package | `app.hrana.perankh` |
| Default language | English (Australia) or English (United States) |
| App or game | App |
| Free or paid | Free |
| Category | Education |
| Tags | Education, Language learning, History |
| Contact email | support@hrana.app (required, shown publicly) |
| Website | https://github.com/ekoori/PerAnkh |
| Privacy policy | https://perankh.hrana.app/privacy |

**Short description (≤80):**
Learn to read real Egyptian hieroglyphs, from first signs to a whole papyrus.

**Full description (≤4000):**

> Open a papyrus written four thousand years ago, and read it.
>
> Per Ankh teaches you the hieroglyphs of ancient Egypt the way Egyptologists learn them: sign by
> sign, then words, grammar and real texts. A lesson takes a few minutes, and nothing is assumed.
>
> READ THE REAL THING
> • 42 units and 295 lessons, from the 25 alphabet signs to whole texts in the original.
> • The Shipwrecked Sailor from beginning to end: the storm, the island and the golden serpent.
> • Three stelae from Abydos, spells from the Book of the Dead, Ptahhotep’s last words, and a tale of
> magic from Papyrus Westcar.
> • The Codex shows how much of a real page you can read, counted against thousands of sentences of
> Middle Egyptian.
>
> SEE HOW IT WORKS
> • Every word is taken apart: which signs are sounds, which show the meaning, which are silent.
> • Hieroglyphs are coloured by what they do, if you like.
> • “Sound it out” gives you words you were never taught, and you work them out.
> • Grammar tables you can look at, listen to and search.
>
> HEAR IT
> • Every sign, word and line is spoken in the pronunciation Egyptologists use, with the sounds
> English lacks kept apart: ḥ, ʿayin, kh and q.
>
> REMEMBER IT
> • Each sign and word comes back when you are about to forget it, and not while you clearly know it.
> • No hearts, no streaks. Mistakes are explained, and near misses count as near misses.
> • Hard review tests you with the transliteration or the English left out.
> • Amulets for real abilities, each with a piece of Egyptian lore.
>
> YOURS TO KEEP
> • Works offline. No ads, no tracking, no account needed.
> • Save your progress to a file and carry on another device.
> • High contrast and larger text; made for phones and tablets.
> • Open source.
>
> The name, pr-ꜥnḫ, means “House of Life”: the temple school where scribes were trained.

## Data safety form

Answers for the Play build from 0.3.2 (the GitHub build's check for a newer version is not in it).
"Collected" means sent off the device to us, even when the user chooses to, so problem reports
count. A progress file does not: the user saves it where they like, and we never get it. Update the
answers before any version that adds accounts or sync.

- Does your app collect or share any of the required user data types? **Yes** (problem reports
  only).
- Is all user data collected by your app encrypted in transit? **Yes**.
- Which ways of creating an account does your app support? **My app does not allow users to create an
  account.**
- Do you provide a way for users to request that their data be deleted? **Yes** (privacy policy:
  contact us; reports are anonymous).
- Data types collected (both **optional**: sent only when the user taps Send in the report form;
  **not shared**; not processed ephemerally; purpose **Analytics**, which is where Play files
  information used to find and fix problems):
  - **App activity → Other user-generated content**: the tester's note.
  - **App info and performance → Diagnostics**: what was on screen, the app version and the
    Android version.
- Not collected: location, personal info (name, email, ids), financial info, health, messages,
  photos or videos, audio, files, calendar, contacts, web browsing, device or other ids.
- Shared with third parties: **none**.

## Content rating (IARC questionnaire)

Category: **Reference, News or Educational**. Violence, sexuality, language, controlled
substances, gambling: **No** to all. User interaction: users cannot interact or share content with
each other; no location sharing; no purchases. Expected rating: Everyone / PEGI 3.

## Target audience and content

- Target age groups: **13–15, 16–17, 18 and over**. Not under 13, so the app stays outside the
  Designed for Families programme (it would qualify, but that adds review obligations without
  changing anything for learners). So no Families badge either.
- Appeals to children: **No** (a general-audience learning app).
- Ads: **No**. In-app purchases: **No**.
- News app: No. Government app: No. Financial features: None. Health: No.
- Data deletion URL: not needed (no accounts).

## Graphics

| Asset | Requirement | File |
|---|---|---|
| App icon | 512×512 PNG, 32-bit | `icon-512.png` |
| Feature graphic | 1024×500 PNG (no alpha) or JPG | `feature-graphic.png` |
| Phone screenshots | 2–8, PNG (no alpha) or JPG, 320–3840 px; for Play's recommendations at least 4 at 9:16 and 1080×1920 or more | `screenshots/*.png` (1080×1920) |
| Tablet screenshots (7-inch and 10-inch) | 4–8 for each size, PNG (no alpha) or JPG, 16:9 or 9:16, 1,080–7,680 px a side | `screenshots-tablet/*.png` (1350×2400), the same set for both sizes |

The tablet set is still October's, taken on a Galaxy Tab S7 FE held upright at its default screen
zoom, then cut to 9:16 by removing the status and navigation bars and trimming the papyrus margins,
without scaling. It should be taken again with the moments of the new phone set, and stay without
captions: Google wants no added text on tablet screenshots.

### Alt text for the phone screenshots (≤140 characters)

| File | Alt text |
|---|---|
| `1-reader.png` | Lines of the Shipwrecked Sailor in hieroglyphs, each with its sounds and its English translation. |
| `2-word.png` | A new word in coloured hieroglyphs, with a list of what each sign in it does. |
| `3-listen.png` | A listening question: the right hieroglyph is chosen, and the app explains the sound. |
| `4-mistake.png` | A wrong answer, with the right one and an explanation of why. |
| `5-sound-it-out.png` | A word the learner was never taught, with four possible readings to choose from. |
| `6-path.png` | The learning path: a finished test, then the next unit of the Shipwrecked Sailor and its lessons. |
| `7-library.png` | The Library: how many words of each chapter of the Shipwrecked Sailor the learner can read. |
| `8-treasury.png` | The Treasury: amulets earned for skills such as reading a whole text. |

They were made on 30 December 2026 by `tools/store_shots.py` from captures of the app with sample
progress (a Galaxy S26 Ultra, `--bars 112,140 --sides 14 --start 1-reader:205 3-listen:262
4-mistake:262 6-path:320`). Google asks for captions on no more than a fifth of the picture, without
"free", rankings or anything soon out of date.

## Policy notes

- Target API: 36, as required for new apps and updates since 31 August 2026.
- Permissions: INTERNET only, for sending problem reports the user chooses to send. Progress files go
  through Android's file picker, which needs none.
- No external payment links in the Play build (see RELEASING.md, "Donations").
- No updates from outside Play: in the GitHub build the About page links to new releases on
  GitHub, which a Play build must not do (Device and Network Abuse policy). The `play` flavour
  never looks for them and links to the Play listing instead (DEVELOPING.md, "The newest
  release").
- App access for review: everything is reachable without an account. The report flag is on every
  lesson page. Say in the App access note, so that nothing in the app is hidden from the reviewer:
  "Tools for people who test the course: tap the hieroglyphs at the top of Settings → About ten
  times, then turn on Tester mode on the Testing page. They unlock lessons and show the answers."
