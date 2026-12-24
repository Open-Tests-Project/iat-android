# IAT for Android

The Implicit Association Test for Android, written again in Kotlin. It is the
Android side of the [iOS app](https://github.com/Open-Tests-Project/iat-ios)
and is held to the same shared files, so that a score from one can be set
beside a score from the other.

**So far there is the core only.** There is no app to install yet: no
screens. The core can turn a session into saved research data and write the
tables a researcher exports; nothing keeps them on a device yet.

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
| `SessionPlan.kt` | Decides everything a session will show: which side each category starts on, the blocks, the shuffled trials |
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

## Running the tests

```sh
scripts/test.sh
```

It checks the shared files and then runs `./gradlew test`. Gradle needs a
Java; when none is set up, the script uses the one inside Android Studio.

`.github/workflows/tests.yml` asks GitHub to run the same script at every
push to the main branch and at every pull request, with the shared
repository fetched next to this one, so that the copies are compared with
the commit `shared.json` records.

What the tests hold the core to:

- **The shared scoring vectors** (`dscore-vectors.json`): nine sessions with
  the score each must give and sixteen scores with their bands, computed by
  an independent Python implementation. The iOS tests use the same file.
- **The three bundled tests and the four shared examples** are read and
  found valid.
- **The shared cases** (`definition-cases.json`): 152 test and study files,
  116 to refuse and 36 to accept, 57 of them about pictures. For each one the core has to find exactly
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
  that are not whole.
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

## Privacy page

`docs/privacy.html` is the app's privacy policy, in English and Italian,
for GitHub Pages. It says what the app will do: keep everything on the
device, ask for no network permission, and keep saved sessions out of
Android's backup. The app has to be built that way.

## Not here yet

- **The app**: screens, timing on a real display, languages of the device.
- **Reading the size of the window and of the text from the device.** A
  saved session can hold both (`windowWidth`, `windowHeight`, `textScale`
  in its `environment`); the core stores what it is given. The app has to
  give the size of its window in dp when the session starts, and the
  system's font scale to two decimals.
- **Where the saved sessions and the imported files are kept**, and
  sharing what is exported: the core keeps both in the folders it is
  given, and writes nowhere else. The app has to give it folders inside
  its own storage, keep them out of Android's backup, and hand the zip of
  `SessionExport` to the system's share sheet: turn the days a researcher
  picks into the two instants of a selection, in the device's time zone,
  write the zip to its cache, and share it through a `FileProvider`. The
  core sends nothing.
- **The words for each problem in Italian**: the sentences are in English
  only, as on iOS.
- **The editor's screens.** The core has the editor's rules, and the 77
  shared cases of `draft-cases.json` hold it to what the iOS editor does.
- **Drawing a picture.** The core checks the bytes of a test's pictures
  and gives a session their names; it cannot draw. The app has to pass its
  decoder to `TestFile.read` and `ImportedTestStore.add` as `canShow`, so
  that a picture the device cannot draw refuses the file
  (`unreadablePicture`); decode a session's pictures before its first
  block, never during a trial, to no more than the size they are shown at;
  and show each one whole, with its proportions, in a frame of one size.
  The editor's core takes a picture's file as it is, if it begins as a PNG
  or a JPEG and is within the limits; an app that lets a researcher pick a
  photo has to make it fit first: turn it upright, make it smaller, write
  it without what the camera added.
- **A test's name in another script than the Latin one.** The iOS app turns
  it into Latin letters, with the system's rules, to make the id. Plain
  Kotlin has no such rules, so here such a name gives `new-test`; an app on
  Android can use the system's transliteration before it sets the id.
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
