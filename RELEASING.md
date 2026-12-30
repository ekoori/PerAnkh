# Versions and releases

## Version numbers

Semantic versions, `MAJOR.MINOR.PATCH`, set in one place: `appVersion` in
`app/build.gradle.kts`. The Android version code is derived from it, `MAJOR*10000 + MINOR*100 +
PATCH` (0.2.0 is 200, 1.0.0 is 10000), so it always rises and never needs editing by hand.

- **PATCH**: fixes and content corrections (a wrong spelling, a re-recorded clip).
- **MINOR**: new lessons, exercises or features, compatible with existing progress.
- **MAJOR**: 1.0 marks the public launch. After that, a major version only for a change that
  needs migrating saved progress.

Each release is a tag `vX.Y.Z` on `main`, with an entry in [CHANGELOG.md](CHANGELOG.md).

## Testing and public versions

From 1.0.0 on, Google Play has two tracks open at all times: **open testing**, which anyone can
join from the listing, and **production**, which is what everyone else gets. They are tracks, not
branches: a tester gets whichever of the two has the higher version code.

- **Every build that leaves this machine has its own number**, test versions too: 1.1.0, then
  1.1.1, 1.1.2. The version code has no room for "beta 2", and Play never takes a code twice. The
  public then goes from 1.0.0 to, say, 1.1.2; skipped numbers do no harm.
- **A version goes to open testing first.** When it has been there for a week or two without new
  trouble, the *same bundle* is promoted to production: what the public gets is what was tested.
- **On GitHub**, a test version is a release marked "pre-release", and it becomes a full release
  the day its bundle goes to production. `releases/latest`, and so the About page and the
  new-version notices, only know full releases; someone who has a test version is told of newer
  test versions (DEVELOPING.md, "The newest release").
- **An urgent fix to the public version** while a test version is out starts from the public
  version's tag: 1.0.1 from `v1.0.0`. Testers keep 1.1.x, whose code is higher, so the fix must
  also go into the next 1.1.x.
- **Testers cannot write public reviews.** Someone who wants to can leave the test on the app's
  Play page first.

Before 1.0.0 every release was for testers, and each was a full release on GitHub.

## Where builds go

| Channel | Who | Build | When |
|---|---|---|---|
| Debug on the test phone | Igor | `gradlew :app:installGithubDebug`, tester mode on | Every change |
| Play **open testing** | Anyone who joins the test | AAB, `gradlew :app:bundlePlayRelease` | Every version |
| GitHub **pre-release** | Anyone, labelled not ready | Signed APK, `gradlew :app:assembleGithubRelease` | Test versions, from 1.1.0 |
| Play **production** | Everyone | The AAB from open testing, promoted | From 1.0.0 |
| GitHub **release** | Everyone | Signed APK | With production; before 1.0.0, every release |
| F-Droid | Everyone, from source | Built by F-Droid | After 1.0, if wanted |

Play gets the `play` flavour and GitHub the `github` one (DEVELOPING.md). They share the app id and
the release key (Play's copy through Play App Signing), so a Play install and a GitHub install can
update each other and keep progress.

## Plan

- **0.2.0, the first public GitHub release (2026-10-22).** New app id `app.hrana.perankh`, the
  project's release key, Android 16 target (API 36, which Play requires since 31 August 2026),
  report upload to perankh.hrana.app, privacy policy, MIT licence, units 10–12. Play internal
  testing to follow. v0.1.0 stays a GitHub pre-release; its 17 installs need one reinstall
  (different key and id), which deletes their progress.
- **0.3.0, GitHub release (2026-10-22).** Sections, units 13–14, the fixes from the first problem
  reports, and Settings → About, which from now on tells people when a newer release is out.
- **0.3.2, the first Google Play build (2026-10-24).** The `play` flavour, for open testing under
  LOVI Tech's Play developer account (created October 2026). Its `github` build behaves exactly
  as 0.3.0 does, so GitHub stayed on 0.3.0 and v0.3.2 is a tag without a GitHub release. There is
  no 0.3.1: its version code went to a Play upload that was deleted, and Play never takes a code
  twice.
- **0.4.0, GitHub release and Play open testing (2026-11-03).** Sections 3–7 (units 15–42: the
  Abydos stelae, the Book of the Dead, the whole Shipwrecked Sailor, Ptahhotep's epilogue, Papyrus
  Westcar), tablets, and the fixes from testers' reports. The course content becomes CC BY-SA 4.0
  (its texts come from AES), and reports name their app now that BushLines shares the server.
- **0.4.1, GitHub release and Play open testing (2026-11-05).** One fix: with 0.4.0's 629 words,
  choosing the wrong answers for a word question froze lessons for seconds on a phone.
- **0.5.0, GitHub release and Play open testing (2026-11-16).** Grammar tables, a codex with
  search and categories, hieroglyphs coloured by what each sign does, twelve culture cards, words
  said as written when tapped, recordings checked by ear, high contrast and text size, and
  new-version notices for the GitHub build.
- **0.6.0, GitHub release, and the bundle for Play open testing (2026-11-22).** Release builds
  optimised with R8 (Play's "DEX code optimisation" finding), a Path that remembers its place, the
  back button through the tabs, a report flag on the Path, the hieroglyph colours applied
  everywhere, cards with tables that can be heard, the whole codex for testers, and fixes from the
  November reports.
- **0.7.0, GitHub release, and the bundle for Play open testing (2026-12-23).** The fix for the
  GitHub build's new-version notices, which stopped the app on Android 14 and later; a hard review,
  with the transliteration or the English left out; a line's lesson card from the Library; every
  recording that needed a listener approved by ear, 97 of them new; and fixes from the November and
  December reports.
- **0.8.0, GitHub release (2026-12-30).** Progress saved to a file and restored on another device, an
  About page that suits each build, the testing tools out of learners' way, and the December fixes.
- **0.8.1, a fix, and the bundle for Play open testing (built 2026-12-30).** Large text no longer
  pushes Continue, Start or the other buttons off the screen. Play gets this version, not 0.8.0.
- **1.0.0, public.** First to open testing for a week or two, then the same bundle to Play
  production, and a full GitHub release. New store screenshots and texts (`docs/play`). Play offers
  no staged rollout for an app's first production release: it goes to everyone at once. From the
  second one on, start at 10%, then 50%, then 100%.
- **1.1.x, open testing, then public.** Optional accounts and progress sync (`server/README.md`),
  with a privacy policy update first.

## Before the Play launch

1. **Play developer account for LOVI Tech.** Created in October 2026, as an organisation
   account: it needs LOVI Tech's D-U-N-S number, and must finish verification before it can
   publish.
2. **Android developer verification.** Since 30 September 2026, Android in Brazil, Indonesia,
   Singapore and Thailand installs apps only from verified developers, even outside Play, and this
   goes worldwide in 2027. Creating the app in Play Console registers `app.hrana.perankh` to LOVI
   Tech's account, and Play App Signing with the release key (3.) proves the key. Then check on the
   Play Console home page that the package is registered with the release key's certificate, which
   is what keeps GitHub APKs installing for those users; Play Console also registers apps
   distributed outside Play.
3. **Signing.** Decided: the project's own release key, the same signature everywhere. New apps
   get a Google-generated key by default, so before the first upload open Play app signing ("Test
   and release" or "Protected with Play", depending on the Console's layout), choose *Change the
   app signing key* and *Provide a copy of your app signing key*, and follow the PEPK steps shown
   there with `~/.android/per-ankh-release.jks`, alias `per-ankh`. The bundle is signed with the
   same key, which then also serves as the upload key. Never use *Upgrade key*: Android 13 and
   later would then refuse GitHub APKs as updates of Play installs.
   The release key's certificate reads `CN=Igor Krbavcic`. It was kept for the first public
   release, 0.2.0, so it is now fixed: every later release, on GitHub and, through Play App
   Signing, on Play, must be signed with it, or installs cannot update.
4. **Store listing** from `docs/play/`: texts, Data safety answers, content rating, graphics.

## Donations

Support goes through GitHub Sponsors, https://github.com/sponsors/ekoori. Google Play allows
payment links outside Play Billing only for validated tax-exempt charities; a donation to a person
or a company must go through Play Billing. In 2025 Google made AnkiDroid remove its donation links
from its Play build for exactly this. So:

- **GitHub / F-Droid build**: Settings → About has "Support Per Ankh", linking to GitHub Sponsors
  (`BuildConfig.SPONSOR_URL`). The repository's `.github/FUNDING.yml` puts a Sponsor button on its
  GitHub page, and README.md links there too.
- **Play build**: no external donation link (`SPONSOR_URL` is null there). Either nothing, or
  "tips" as Play Billing in-app products (Google keeps 15%).

The two product flavours exist since 0.3.2, for the About page's check for a newer version: Play
does not allow an app to offer updates from elsewhere, so the `play` flavour links to the Play
listing instead. The donation link goes into the `github` flavour only.

## Release checklist

1. `gradlew :core-model:test :core-script:test :core-engine:test :content:test :data:testDebugUnitTest :app:testGithubDebugUnitTest` and `cd server && python -m unittest discover -s tests` pass.
2. Set `appVersion`; add the CHANGELOG entry.
3. Build: `gradlew :app:bundlePlayRelease :app:assembleGithubRelease`. The bundle is
   `app/build/outputs/bundle/playRelease/app-play-release.aab`, the APK
   `app/build/outputs/apk/github/release/app-github-release.apk`.
4. Check them: `apksigner verify --print-certs` on the APK and `keytool -printcert -jarfile` on the
   bundle show the release certificate, never `CN=Android Debug`; `aapt2 dump badging` shows
   `targetSdkVersion:'36'` and the version. Both went through R8 (DEVELOPING.md, "Release builds
   and R8"): `unzip -p app/build/outputs/bundle/playRelease/app-play-release.aab
   BUNDLE-METADATA/com.android.tools/r8.json` gives the scores Google Play reads, and each
   `no…Percentage` must stay far under 75 (the first R8 build: 1.7, 2.8 and 2.2).
5. Install on the test phone over the previous release (progress must survive); play a lesson,
   send a test report, then resolve it with `tools/reports.sh`.
6. Upload the AAB to the Play track (Play never accepts a version code twice, even once its upload
   is deleted: replacing a bundle takes a new patch version); tag `vX.Y.Z`; create the GitHub
   release with the APK and its SHA-256 (from 1.0.0 on, a pre-release while the version is only in
   open testing; see "Testing and public versions").
   Attach `app/build/outputs/mapping/githubRelease/mapping.txt` too, as
   `PerAnkh-X.Y.Z-mapping.txt`: it reads that version's stack traces back. Google Play keeps the
   bundle's own mapping.
7. Resolve the reports fixed in this version: `tools/reports.sh resolve ID --in X.Y.Z` (find them
   with `tools/reports.sh list --app perankh`; BushLines reports to the same server). Reports
   closed as `fixed` before the release have no version yet, and are no longer in that list:
   `tools/reports.sh export --app perankh --status fixed` has them, with `"resolved_in": null`.
   `resolve` keeps the note they were closed with unless given a new one.
8. On a phone with the previous release, Settings → About offers the new version, and within half
   an hour so does `https://perankh.hrana.app/v1/latest`, the copy for phones that cannot reach
   GitHub.
