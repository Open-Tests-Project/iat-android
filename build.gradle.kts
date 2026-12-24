// The versions of the build plugins, in one place. Each module applies the
// ones it needs: the core is plain Kotlin, the app is Android.
plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
    kotlin("plugin.compose") version "2.5.0" apply false
    id("com.android.application") version "9.5.3" apply false
}
