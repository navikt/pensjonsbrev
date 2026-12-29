import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val apiModelJavaTarget: String by System.getProperties()

plugins {
    kotlin("jvm")
    id("java-library")
    id("java-test-fixtures")
}

dependencyLocking {
    lockAllConfigurations()
    ignoredDependencies.add("no.nav.brev.brevbaker:brevbaker-api")
    ignoredDependencies.add("no.nav.brev.brevbaker:brevdata")
    ignoredDependencies.add("no.nav.brev.brevbaker:markup-model")
    ignoredDependencies.add("no.nav.brev.brevbaker:skjema-model")
}

group = "no.nav.brev.brevbaker"
version = "0.0.1-SNAPSHOT"

java {
    withSourcesJar()
    withJavadocJar()
}

repositories {
    mavenCentral()
    mavenLocal()
}

dependencies {
    api(publishedLibs.brevbaker.api)
    api(publishedLibs.skjema.model)
    implementation(platform(libs.log4j.bom))
    implementation(libs.bundles.logging)

    testImplementation(libs.bundles.junit)
    testImplementation(kotlin("reflect"))
    testImplementation(testFixtures(project(":brevbaker:dsl")))

    testFixturesImplementation(publishedLibs.brevbaker.api)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(apiModelJavaTarget))
    }
}

java {
    targetCompatibility = JavaVersion.toVersion(apiModelJavaTarget)
}

val brevbakerInternAnnoteringer = listOf(
    "no.nav.brev.InternKonstruktoer",
    "no.nav.brev.InterneDataklasser",
    "no.nav.pensjon.brev.template.BrevbakerDSLInternal",
)

tasks {
    test {
        useJUnitPlatform()
    }
    compileKotlin {
        compilerOptions.optIn.addAll(brevbakerInternAnnoteringer)
    }
    compileTestKotlin {
        compilerOptions.optIn.addAll(brevbakerInternAnnoteringer)
    }
}

@OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
kotlin {
    abiValidation {
        filters {
            exclude {
                brevbakerInternAnnoteringer.forEach { annotatedWith.add(it) }
            }
        }
    }
}