import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val javaTarget: String by System.getProperties()

plugins {
    kotlin("jvm")
    alias(libs.plugins.ksp) apply true
}

group = "no.nav.brev.brevbaker"
version = "0.0.1-SNAPSHOT"

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(javaTarget))
    }
}

tasks {
    compileJava {
        targetCompatibility = javaTarget
    }
    compileTestJava {
        targetCompatibility = javaTarget
    }
}

tasks {
    test {
        useJUnitPlatform()
        systemProperty("selectorTest.kotlinVersion", libs.versions.kotlinVersion.get())
        systemProperty("selectorTest.kspVersion", libs.versions.kotlinKspVersion.get())
        systemProperty("selectorTest.gradleHome", gradle.gradleHomeDir!!.absolutePath)
        systemProperty("selectorTest.testKitDir", layout.buildDirectory.dir("test-kit").get().asFile.absolutePath)
        val localModelsScript = rootProject.file("gradle/local-template-models.gradle.kts")
        inputs.file(localModelsScript)
        systemProperty("selectorTest.localModelsScript", localModelsScript.absolutePath)
    }
}

dependencies {
    implementation(libs.ksp.symbol.processing.api)
    implementation(project(":brevbaker:dsl"))
    implementation(publishedLibs.brevbaker.api)

    testImplementation(kotlin("reflect"))
    testImplementation(libs.bundles.junit)
    testImplementation(libs.ksp.symbol.processing.aa)
    testImplementation(libs.ksp.symbol.processing.common)
    testImplementation(libs.io.github.classgraph)
    testImplementation(gradleTestKit())
    kspTest(project)
}
