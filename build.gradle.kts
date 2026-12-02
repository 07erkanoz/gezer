plugins {
    id("com.android.application") version "9.1.1" apply false
    // AGP 9 Kotlin'i kendisi derler; bu satır yalnız Kotlin sürümünü sabitler.
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
}
