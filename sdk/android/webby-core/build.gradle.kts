import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
}

val fixturesFile = rootProject.file("../../packages/test-fixtures/fixtures.json")

tasks.test {
    useJUnit()
    inputs.file(fixturesFile)
    systemProperty("webby.fixtures", fixturesFile.absolutePath)
}
