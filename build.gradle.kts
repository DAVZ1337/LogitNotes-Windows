import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

group = "com.logitnotes"
version = "1.0.0"

// Lets the build output live outside synced folders such as OneDrive
providers.gradleProperty("externalBuildDir").orNull?.let { layout.buildDirectory.set(file(it)) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.13.0")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.compose.ui:ui-test:1.13.0")
}

kotlin { jvmToolchain(17) }

tasks.test {
    useJUnitPlatform()
    systemProperty("screenshots", layout.buildDirectory.dir("screenshots").get().asFile.path)
}

compose.desktop {
    application {
        mainClass = "com.logitnotes.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe)
            packageName = "LogitNotes"
            packageVersion = project.version.toString()
            description = "Private, encrypted, offline notes"
            vendor = "LogitNotes"
            copyright = "Copyright (C) 2026 DAVZ1337. GPL-3.0"
            modules("jdk.localedata") // dates in languages other than English
            licenseFile.set(project.file("LICENSE"))
            windows {
                iconFile.set(project.file("packaging/icon.ico"))
                menuGroup = "LogitNotes"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Identifies the app so that new installers upgrade it. Never change it.
                upgradeUuid = "6b1f0c1e-6f0e-4b57-9a35-2f7e4f3c9d18"
            }
        }
    }
}
