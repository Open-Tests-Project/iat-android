package com.zsimolabs.iat.core

/**
 * The app's measurement version: a whole number, saved in every session,
 * that is raised only when a change touches what is measured: the timing,
 * what is shown during a trial and where, the procedure, how an answer is
 * taken. Sessions of this app with one number were measured in the same
 * way, whatever the app's version. The number is this app's: it says
 * nothing about the same number on iOS.
 *
 * It is not changed by hand. `measurement.json` in the top folder records
 * the files that measure, and `python3 scripts/measurement.py update --raise
 * "what changed"` writes the next number here and in its log.
 */
const val measurementVersion = 1
