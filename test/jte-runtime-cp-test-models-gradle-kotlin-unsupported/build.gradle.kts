// Unsupported Kotlin version: just below the minimum documented in docs/kotlin.md.
// The build must FAIL with "Module was compiled with an incompatible version of Kotlin"
// (asserted by GradleMatrixTest). Keep in sync with jte-runtime-cp-test-models-gradle-kotlin-versionmismatch.
plugins {
    id("org.jetbrains.kotlin.jvm") version "2.2.20"
    id("gg.jte.gradle") version("3.3.0-SNAPSHOT")
}

repositories {
    mavenCentral()
    mavenLocal()
}

group = "gg.jte.testgroup"

tasks.withType<Test> {
    useJUnitPlatform()
}

dependencies {
    implementation("gg.jte:jte-runtime:3.3.0-SNAPSHOT")
    implementation("gg.jte:jte-kotlin:3.3.0-SNAPSHOT")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.2.20")

    testImplementation("org.assertj:assertj-core:3.23.1")
    testImplementation("org.junit.jupiter:junit-jupiter:5.6.2")

    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.6.2")
    jteGenerate("gg.jte:jte-models:3.3.0-SNAPSHOT")
}

jte {
    generate()
    binaryStaticContent = true
    jteExtension("gg.jte.models.generator.ModelExtension") {
        property("language", "Kotlin")
        property("implementationAnnotation", "@test.Dummy")
        property("includePattern", ".*")
        property("excludePattern", ".*Excluded.*")
    }
}
