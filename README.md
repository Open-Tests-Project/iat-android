# IAT for Android

The Implicit Association Test for Android, written again in Kotlin. It is the
Android side of the [iOS app](https://github.com/Open-Tests-Project/iat-ios)
and is held to the same shared files, so that a score from one can be set
beside a score from the other.

**This branch has the core only.** There is no app to install yet: no
screens, nothing that saves or exports a session.

The app of 2013 (version 1.0.1, an Eclipse project) is on the `main` branch.
Its scores should not be compared with those of the iOS app from version 2.0
or of this core: it did not count the time spent correcting a mistake, and it
read the result in the same direction whichever pairing came first.

## What is here

`iatcore/` is plain Kotlin with no Android in it, so its tests run on a
computer, with no device and no emulator.

| File | What it does |
|---|---|
| `TestDefinition.kt` | Reads a test file (`open-tests/iat-definition`, version 1), with two targets or one, and lists what is wrong with it |
| `SessionPlan.kt` | Decides everything a session will show: which side each category starts on, the blocks, the shuffled trials |
| `Session.kt` | Runs a session: takes the time each word appeared and each answer was given, records every trial |
| `DScore.kt` | The D-score of Greenwald, Nosek & Banaji (2003) and its band |

`iatcore/SPEC.md` describes the formats and the scoring. It is the shared
description, written beside the Swift core, so its code examples are in
Swift; the rules are the same here.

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

What the tests hold the core to:

- **The shared scoring vectors** (`dscore-vectors.json`): nine sessions with
  the score each must give and sixteen scores with their bands, computed by
  an independent Python implementation. The iOS tests use the same file.
- **The three bundled tests and the three shared examples** are read and
  found valid.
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

## Not here yet

- **The app**: screens, timing on a real display, languages of the device.
- **Saved sessions and the two tables** (`open-tests/iat-session`). They wait
  for the shared format to have examples every platform must reproduce, as
  trail making has.
- **Reading a file a researcher wrote**, with every problem reported at once
  in words for that person, and study files. The core reads a test file and
  lists its problems; a file that is not a test file at all is refused with
  the reader's own message.
- **The test editor.**
- **The same plan from the same seed on both platforms.** A seed gives the
  same plan again here, but not the plan the iOS app builds from it.

## Differences from the Swift core

- Times are given in nanoseconds as whole numbers, not in seconds: that is
  what Android's frame and touch times are.
- The list of bundled tests is written in the code, and a test checks it
  against the folder.
- `continue`, a text of the test file, is `continueText` in Kotlin.

## Licence

The code is under the MIT License (`LICENSE`). The test files carry their own
licence; `THIRD_PARTY_NOTICES.md` says where their content comes from.
