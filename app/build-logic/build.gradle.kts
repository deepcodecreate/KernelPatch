plugins {
    `kotlin-dsl`
}

repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    maven("https://maven-central-eu.storage-download.googleapis.com/maven2/")
    mavenCentral()
}

gradlePlugin {
    plugins {
        register("MagiskPlugin") {
            id = "MagiskPlugin"
            implementationClass = "MagiskPlugin"
        }
    }
}

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.android.build.sdk.common)
}
