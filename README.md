# IAT for Android

[![Tests](https://github.com/Open-Tests-Project/iat-android/actions/workflows/tests.yml/badge.svg)](https://github.com/Open-Tests-Project/iat-android/actions/workflows/tests.yml)
[![Quality gate status](https://sonarcloud.io/api/project_badges/measure?project=Open-Tests-Project_iat-android&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Open-Tests-Project_iat-android)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=Open-Tests-Project_iat-android&metric=coverage)](https://sonarcloud.io/summary/new_code?id=Open-Tests-Project_iat-android)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

The Implicit Association Test for Android, written again in Kotlin. It is the
Android side of the [iOS app](https://github.com/Open-Tests-Project/iat-ios)
and is held to the same shared files, so that a score from one can be set
beside a score from the other.

**There is a core and, since 24 December 2026, a first app around it.**
The app gives the three tests that come with it, has a research mode that
saves every session on the device, and hands the saved sessions, all or a
choice of them, over as one zip through Android's share sheet. A researcher
can also bring in a test from a file or write one in the app
([Your own tests](#your-own-tests)), from version 2.1.0, which is not yet
on Google Play. Version 2.0.0
has been on [Google Play](https://play.google.com/store/apps/details?id=your.zsimolabs.iat)
since 26 December 2026, after a trial on a real phone.

What each version brings, and the commit it was built from, is on the
[Releases](https://github.com/Open-Tests-Project/iat-android/releases) page, made from the files in
[`releases/`](releases/).

The app of 2013 (version 1.0.1, an Eclipse project) is in this repository's
history, at the commit `1bb793c`: `git checkout 1bb793c` shows it.
Its scores should not be compared with those of the iOS app from version 2.0
or of this core: it did not count the time spent correcting a mistake, and it
read the result in the same direction whichever pairing came first.

## What is here

`iatcore/` is plain Kotlin with no Android in it, so its tests run on a
computer, with no device and no emulator.

| File | What it does |
|---|---|
| `TestDefinition.kt` | A test file (`open-tests/iat-definition`, versions 1 and 2), with two targets or one, with words or pictures to sort, and everything that can be wrong with it |
| `TestFile.kt` | Reads a file a researcher wrote, a test or a study (`open-tests/iat-study`), and reports every problem at once |
| `Problem.kt` | A problem: its code and values, the same on every platform, and a sentence in English |
| `SessionPlan.kt` | Decides everything a session will show: which side each category starts on, the blocks, the shuffled trials; and which pairing comes first, also when that is taken from the participant code |
| `Measurement.kt` | The app's measurement version, the number every saved session carries ([below](#the-measurement-version)) |
| `Session.kt` | Runs a session: takes the time each word appeared and each answer was given, records every trial |
| `DScore.kt` | The D-score of Greenwald, Nosek & Banaji (2003) and its band |
| `TestDraft.kt` | A test being written in an editor, from a blank test, a copy or a test that exists: the id follows the name, a category's id its label, the result texts the labels; pictures added from a file, removed, renamed and described; what is still to put right; the file to save |
| `SessionArchive.kt` | Keeps saved sessions in a folder, one file each, and reads them back newest first |
| `SessionExport.kt` | What a researcher takes away: which saved sessions a selection holds, and the one zip of their tables, with a first file that says what the export is. The zip is written here byte by byte |
| `ImportedTestStore.kt` | Keeps the test files a researcher brought in, one file each, with exactly the bytes that came |
| `Folder.kt` | Writes a file so that it is never left half written |
| `SessionRecord.kt` | A session as research data (`open-tests/iat-session`, version 1): the JSON file, the trials table, the sessions table with its quality figures, the codebook, and the split-half reliability of a sample |

`iatcore/SPEC.md` describes the test file, the session, the scoring and
what is saved. It is the shared description, the same for every platform.

```kotlin
val definition = TestDefinition.bundled("gender-career")
val language = definition.language(listOf("it-IT", "en"))      // "it"
val session = Session(definition, SessionPlan.create(definition, language))

// For each block: show session.currentBlock?.instructions, then
session.startBlock()
// For each trial: draw session.currentTrial?.stimulus, then report when it
// reached the screen and when the participant answered, in nanoseconds on
// one clock: the frame time of a Choreographer and the time of the touch.
session.stimulusShown(frameTimeNanos)
when (session.respond(Side.LEFT, touchTimeNanos)) {
    is Session.ResponseOutcome.Correct -> {}     // next trial after definition.interTrialIntervalMs
    Session.ResponseOutcome.Incorrect -> {}      // show the red X; the trial waits for the other side
    Session.ResponseOutcome.Ignored -> {}
}

// When session.isFinished:
val result = session.score()                     // valid?, D, band
val sentence = session.interpretation(result)
```

## The app

`app/` is the Android app: Jetpack Compose, with Material's own controls.
It holds no colour and no instrument size of its own. They come from the
project's tokens file, `app/src/main/assets/design/open-tests.tokens.json`,
a shared file like the test files: the IAT's teal for what can be pressed,
and the colours and sizes of the trial screen. The colours of the wallpaper
(Material's dynamic colour) are not used, so that two phones look alike.

| File | What it does |
|---|---|
| `MainActivity.kt` | Starts the app and holds its screens, one on top of the other |
| `Tokens.kt`, `Theme.kt` | Read the tokens file and turn it into Material's colours |
| `Strings.kt` | The app's own texts in English and Italian, written by a script from the Markdown files in `texts/` ([below](#the-apps-texts)). A test's texts are in its file |
| `Models.kt` | Which test is chosen; research mode, its settings, the saved sessions and their export |
| `TestLibrary.kt` | The researcher's own tests on this device, and what there is to say after a file was picked |
| `Files.kt` | Reads a file someone picked, and hands a file to the share sheet |
| `Pictures.kt` | Decodes the pictures of a test, and makes a picked photo fit a test file |
| `EditorSession.kt` | The test being written, held in one place for all the editor's pages, and what the editor calls its parts |
| `TestRunner.kt`, `Device.kt` | Run a session on screen and take its times from the system |
| `StartScreen.kt`, `InfoScreen.kt` | The first screen and the page about the test, which says what the chosen test measures and ends with where to report a problem and the app's version |
| `ProjectLine.kt` | The line "Part of the Open Tests Project" with the project's small picture and a link to the project, at the end of the page about the test and nowhere else: the same words in the same place in every app of the project |
| `TestScreen.kt` | Instructions, the trial screen, and the way out of a session |
| `ResultScreen.kt` | The score on its scale and what it suggests, or a thank-you |
| `SettingsScreen.kt`, `SessionsScreen.kt` | The researcher's screens: settings, saved sessions, one session |
| `ExportScreen.kt` | The export page: which tests, which time points, which days; then the share sheet |
| `ImportedTestScreen.kt` | The page of one of the researcher's own tests: what it holds, and the way to change, share or remove it |
| `EditorScreens.kt`, `EditorParts.kt` | The editor's pages, and the fields and rows they are made of |

**How the times are taken.** Both are on the clock of `System.nanoTime()`,
and every saved session says in words which of these its device used.

- The onset of a word is the time of the frame in which it was first drawn.
  From Android 13 that is the time the system expects the frame to reach
  the screen at (`Choreographer.FrameData`); before, the system does not
  say, and it is the start of the frame, which reaches the screen one or
  two frames later.
- A response is the time of the touch event when the finger comes down on
  an answer area: in nanoseconds from Android 14, in whole milliseconds
  before.

While a block runs the screen is kept on and at its highest refresh rate,
the status bar is hidden, and the system's back does nothing, so that a
thumb that slips cannot end the test; a session is left from the
instructions. From the first instructions to the last trial the screen is
light on every device. The trial screen follows the system's text size up
to 1.3 times; the instructions and every other screen follow it all the
way.

**What it keeps to itself.** The app asks the system for no permission, so
it cannot use the network. (The one permission in the built app's manifest
is its own, `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`: a library puts it
there so that no other app can send it messages.) Saved sessions are in the part of its storage that Android
leaves out of every backup, and nothing of the app goes to a backup or to
another device. An export or a test to share is written to the app's cache and handed to the app
the researcher picks, and only that file.

**The end of the about page** is the same in every app of the project, in
this order: where the source code is, where to report a problem or offer a
change (an issue or a pull request on GitHub), an address to write to for
someone who does not use GitHub, the line "Part of the Open Tests Project"
with a link to the project, and the app's version. The app opens none of
these itself: a link asks the system for a browser, and the address for the
device's own mail app, which writes and sends the message.

**Building it** needs the Android SDK with the platform the app compiles
against (37.2 today; the app is built for Android 16, `targetSdk` 36, and
runs from Android 8). `scripts/test.sh` finds an SDK in Android Studio's
usual place.

```sh
scripts/test.sh                 # the shared files, every test, and a debug build
./gradlew :app:installDebug     # onto a connected phone or a running emulator
```

A debug build is `your.zsimolabs.iat.debug`, so it lives beside the app
from the store; the app itself is `your.zsimolabs.iat`, the id of the app
of 2013, whose record on Google Play it updates. Its version is 2.1.0. Its
code goes up by one with every file uploaded to Google Play: the app of 2013
ended at code 6, the first upload of this one was 7, 2.0.0 was 9 and
2.0.1 is 10, and it is 11 now. The icon is the iOS app's, drawn again for Android's
shapes, so that the app has one icon on both stores.

The release build is optimised (R8): what is not used is left out and names
are shortened, which Google Play asks for from February 2027. The code goes
from 26 MB to under 3, the package from 9.6 MB to 1.8. The unit tests run on
the code before that step, so the release has to be tried by hand: on
27 December 2026, on an emulator, two whole sessions (Gender – Career in
English, Flowers – Insects in Italian) and their export, and three sessions
saved by the app before it was optimised, opened and exported again
unchanged. The shared repository's `scripts/check_zip.py` accepts both
exports. Each build writes `app/build/outputs/mapping/release/mapping.txt`,
which turns the short names of a crash report back into the real ones: it is
uploaded to Google Play with the build it belongs to.

**The first pairing**, in research mode, is left to chance, fixed to one
of the two, or taken from the participant code. With the last, a
participant has the same order in every session, and codes that end in a
number take turns (an odd last digit: the reference pairing first); a code
that ends in anything else is decided by a hash of the code, the same on
every device, and a session without a code is drawn. The rule is the shared
one, and a study file can ask for it (`"pairingOrder": "byParticipant"`).

**The export page** is the iOS app's, with the same words. A researcher
switches off the tests and the time points that are not wanted (each is
offered only when the saved sessions have more than one) and can keep to
some days, from the first to the last day a session was saved. A day is a
day of the device's calendar: the two days become two instants, the start
of the first and the start of the day after the last. The page says how
many of the saved sessions the choices hold, and exports nothing when they
hold none. Left untouched, it exports every session, and the zip's first
file records an empty selection.

**Not here**, and on iOS: answering with a hardware keyboard.

### Your own tests

In the settings, under "Your tests", a researcher brings in a test from a
file or writes one. It then stands beside the three that come with the app,
on the first screen too. It does the same as the iOS app, with the same
words.

- **Import a test…** takes a definition file or a study file (JSON) through
  the system's file picker. The whole file is checked first: with a mistake
  in it nothing changes, and the app lists everything that is wrong (these
  sentences are in English only, as on iOS). A file with the id of a test
  already brought in takes its place; the ids of the three tests that come
  with the app cannot be used. A study file also carries research settings,
  and the app asks before it applies them.
- **New test…** opens the editor on a blank test, standard or single-target,
  or on a copy of any test the app has. Name, categories, words, pictures,
  texts and languages are written there. The page ends with what is still
  to put right; saving is refused until nothing is, with the same list.
  **Try it** runs the test with each category once in every block and saves
  nothing. The blocks and the scoring are not changed here.
- **The page of a test** shows what it holds and the fingerprint (SHA-256)
  of its file, and from it the test is changed, shared as a test file or as
  a study file with this device's research settings, or removed. Saved
  sessions stay when a test is removed.

A test is kept as the file it came from, byte for byte, in the part of the
app's storage that Android leaves out of every backup. Every session saved
with it holds the file's fingerprint, so that data can be traced to the
exact file.

**Pictures.** A picture the device cannot draw refuses the file. The
pictures of a session are decoded before its first block, to no more than
the size they are shown at, and put in the graphics memory: the first
instructions cannot be left before they are ready, so no trial waits for
one. Each is shown whole, with its proportions, in a square of one size; a
test with pictures keeps that room for its words too, so that nothing
moves. A picture picked in the editor is made to fit: upright, at most 720
pixels on its longer side, in sRGB, and without the place, the device and
the time a camera writes into a photo. A drawing stays a PNG and a photo
becomes a JPEG. Pictures come from the system's photo picker or from files;
neither needs a permission.

A name in another script than the Latin one gets its identifier through the
system's own rules for writing it in Latin letters, from Android 10; before,
the identifier is `new-test` until someone types one.

## The page on Google Play

`store/` holds what the app's page on Google Play shows: `listing.md`, the
name and the two descriptions in English and Italian; `icon-512.png`; the
wide picture at the top of the page; and the phone pictures, taken on an
emulator from a debug build. They are put into the Play Console by hand.

## Running the tests

```sh
scripts/test.sh
```

It checks the shared files and the file of texts, runs the tests of the core
and of the app, and builds the app. Gradle needs a Java; when none is set up, the script uses
the one inside Android Studio.

`.github/workflows/tests.yml` asks GitHub to run the same script at every
push to the main branch and at every pull request, with the shared
repository fetched next to this one, so that the copies are compared with
the commit `shared.json` records.

The app's own tests run on a computer too, with no device: every name the
app reads is in the tokens file it carries; the app's texts; a whole
session through the runner with a clock moved by hand, where the onset is
the frame that drew the word and a wrong answer does not end the trial;
research mode's settings, the saved sessions, and the export as one zip;
the export page's choices, with a session late in the evening in Rome that
is on another day in UTC; tests brought in from a file, refused and
removed; the editor's sentences and what it saves; how a picture is made to
fit.
What a test on a computer cannot see was tried by hand on an emulator
(Android 15): two whole sessions played through the screens by a script,
the saved file read back, and two zips the app shared, one of every session
and one of the days picked in the calendar, held to the shared repository's
`scripts/check_zip.py`. The screens were looked at in English and Italian.
On 28 December 2026, in the same way: a file with mistakes, a study file and
a test with pictures brought in through the system's file picker; a session
with pictures, whose saved file holds the fingerprint of the test's file; a
test written in the editor with a photo in it, tried, saved, shared, changed
and removed; the new pages in both languages, on a dark screen, at twice the
text size, and a trial with the phone on its side.
The build for the store, 2.1.0, was then tried by itself: a copy of a test
with a photo from the gallery, kept after a restart; a test with pictures
brought in from a file; a trial run of it to the result.

What the tests hold the core to:

- **The shared scoring vectors** (`dscore-vectors.json`): nine sessions with
  the score each must give and sixteen scores with their bands, computed by
  an independent Python implementation. The iOS tests use the same file.
- **The three bundled tests and the four shared examples** are read and
  found valid.
- **The shared cases** (`definition-cases.json`): 153 test and study files,
  116 to refuse and 37 to accept, 57 of them about pictures. For each one the core has to find exactly
  the listed problems, by code and by place, and no other. The Swift core
  finds the same ones.
- **The shared saved sessions** (`export/sessions.json`): five sessions and
  the three tables they must give, `trials.csv`, `sessions.csv` and
  `codebook.csv`. The core has to write each of them byte for byte, and to
  get every saved score again from the trials. The Swift core and a
  reference in Python, written apart from any app, write the same files.
  One session was answered with a hardware keyboard, and one does not say
  what it was answered with, which the tables give as touch. Three say how
  large the app's window and the system's text were, one of them in dp
  that are not whole. Two say their app's measurement version, a 1 from
  Android and a 2 from an iPad; for the other three the column is empty.
  The five sessions are made by a script in `ExportExamplesTest`, which has
  to give exactly the saved ones;

  ```sh
  IAT_WRITE_EXAMPLES=/some/folder scripts/test.sh
  ```

  writes them and their tables to a folder, for the shared repository.
- **The shared selections** (`export/selection-cases.json`): 21 selections
  of those five sessions, by test, by time point and by the instants a
  session started between, each with the sessions it holds. The export
  itself is one zip; `SessionExportTest` reads it back with Java's own
  reader, and the zip it writes with `IAT_WRITE_EXAMPLES` set is the
  example in the shared repository, where a check written in Python reads
  it and holds its tables to the reference.
- **The shared cases of a saved session being read**
  (`session-cases.json`): 58 files made from those five sessions. The core
  has to refuse 20 of them, naming the format and the version of a file
  that is not of this one, and to read 38; to give, for 19, the score or
  the reason the case says when the trials are scored again; and to write,
  for 25, the values the case says into the tables. The first 51 cases
  were taken from the Swift core; the seven about the size of the window
  and of the text were written with this one.
- **The shared pairing orders** (`pairing-order-cases.json`): participant
  codes with the order each gives when the first pairing is taken from the
  code, 22 today: codes that end in a digit, in a digit of another script,
  in a digit with an accent after it, in a letter, with spaces around,
  written with a letter and a separate accent, one that is an emoji, and
  empty. The test reads every case the file has. A session started that way has the order of
  its code, in a test that leaves the targets to chance and in one that
  leaves the attributes.
- **How a number is written in a table.** iOS rounds from the shortest
  decimal text of a number and half to the even digit (864.55 is `864.6`,
  498.85 is `498.8`); Java's `String.format` and C each round some of these
  the other way. The core has its own rounding for this, tested on numbers
  the iOS core was given.
- **The checks of the Swift core's own tests** for the same four files,
  written again in Kotlin: the plan, the session, the single-target test.
- **The iOS scoring check**, when its data is at hand. That check compares
  the iOS core with two R packages written by other researchers on 88 real
  and 300 simulated sessions. Run here, the Kotlin core gives the scores of
  the Swift core in all 388 (largest difference 5 × 10⁻¹¹, the rounding of
  the printed numbers). The data is not kept in this repository:

  ```sh
  IAT_SCORING_CHECK=../iat-ios/validation/scoring-check scripts/test.sh
  ```

## The measurement version

Every session this app saves carries the app's measurement version
(`environment.measurementVersion`, and the column `measurement_version` of
the sessions table): a whole number that is raised only when a change
touches what is measured, which the app's version does not say. It is this
app's number, and says nothing about the same number on iOS. The shared
repository's README has the rule.

`measurement.json` records the number, the files of the app that measure,
each with its SHA-256, and a log with one entry for each number. The files
are the session and its plan in the core, the runner, the clocks and the
trial screen in the app, the pictures, and the colours and sizes the trial
screen is drawn with. The scoring is not among them (a session carries its
rules and can be scored again), nor is the reading of a test file (a test
has a version of its own), nor the Gradle files.

```sh
python3 scripts/measurement.py check                              # the measuring files are the recorded ones
python3 scripts/measurement.py update                             # one changed, and what is measured did not
python3 scripts/measurement.py update --raise "What changed."     # it did: the next number, in the code and in the log
```

`scripts/test.sh` runs the check, and fails when a measuring file is not
the one recorded: whoever changed it then says which of the two it was. The
script is a shared file.

## Shared files

The test files, the vectors, the examples and the description are not
written here. They are copies taken from one commit of
[`open-tests-spec`](https://github.com/Open-Tests-Project/open-tests-spec),
the repository both platforms take them from, and `shared.json` records the
commit and the hash of each file.

```sh
python3 scripts/shared_files.py check     # the copies are the recorded ones
python3 scripts/shared_files.py update    # take them again from the shared repository
```

A change to one of them is made in the shared repository first.

## The app's texts

No sentence of the app is written in the code. They are in three files, each
over the one before it:

| File | What it holds |
|---|---|
| `texts/common.md` | What every app of the project says alike. A shared file |
| `texts/iat.md` | What the IAT's apps say on every platform. A shared file |
| `texts/android.md` | What only this app says, and any shared text it has to say in its own way, with the reason |

```sh
python3 scripts/texts.py app            # write Strings.kt from them
python3 scripts/texts.py app --check    # is Strings.kt what they give?
```

A shared text is changed in the shared repository and taken with
`shared_files.py update`; then the script is run. The form of the files is
described at the top of `scripts/texts.py`.

## Privacy page

`docs/privacy.html` is the app's privacy policy, in English and Italian,
for GitHub Pages. It says what the app will do: keep everything on the
device, ask for no network permission, and keep saved sessions out of
Android's backup. The app has to be built that way.

## Not here yet

- **More real devices.** The app has been tried on one phone. Its times on
  a real display have not been read from an export, and a screen of 90 or
  120 Hz, a screen reader and a tablet have not been tried.
- **Tests that drive the screens**, kept in the repository. The script
  that played the sessions on the emulator is not here.
- **The words for each problem in Italian**: the sentences are in English
  only, as on iOS.
- **The same plan from the same seed on both platforms.** A seed gives the
  same plan again here, but not the plan the iOS app builds from it.

## Differences from the Swift core

- Times are given in nanoseconds as whole numbers, not in seconds: that is
  what Android's frame and touch times are.
- The list of bundled tests is written in the code, and a test checks it
  against the folder.
- `continue`, a text of the test file, is `continueText` in Kotlin.
- A problem has a code and values beside its sentence. The Swift core gives
  the sentence only.
- A value that is missing or of the wrong kind is described in the words of
  the Kotlin JSON reader, not in those of the iOS app.
- A saved session is written as JSON with its fields in the order of the
  code and not in that of the alphabet. The content is the same, and each
  app reads the other's file.
- A saved session that cannot be read gives one error with the reader's
  words; the Swift core passes on the error of its own JSON reader.
- A test file written by the editor has its fields in the order of the
  alphabet, as on iOS, but not the same bytes: the two write spaces and
  some numbers in their own way. Read back, the values are the same.
- Deleting all saved sessions removes every session the archive lists,
  whatever its file is called. The Swift core removes the files named by
  the ids of those sessions, so a session kept under another name would
  stay. Neither app writes such a file itself.
- A test file kept in the store is not read at all when it is larger than
  a test file may be.

## Licence

The code is under the MIT License (`LICENSE`). The test files carry their own
licence; `THIRD_PARTY_NOTICES.md` says where their content comes from.
