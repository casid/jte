// Lowest supported Kotlin version: one minor version below the Kotlin compiler used by jte-kotlin.
// The build must succeed. Keep in sync with jte-runtime-cp-test-models-gradle-kotlin-unsupported
// and the minimum Kotlin version in docs/kotlin.md.
plugins {
    id("org.jetbrains.kotlin.jvm") version "2.3.21"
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
    implementation("gg.jte:jte-models-runtime:3.3.0-SNAPSHOT")
    implementation("gg.jte:jte-kotlin:3.3.0-SNAPSHOT")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.3.21")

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
