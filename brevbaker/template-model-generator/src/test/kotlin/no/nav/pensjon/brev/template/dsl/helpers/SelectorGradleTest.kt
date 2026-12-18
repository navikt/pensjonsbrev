package no.nav.pensjon.brev.template.dsl.helpers

import io.github.classgraph.ClassGraph
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.gradle.tooling.GradleConnectionException
import org.gradle.tooling.GradleConnector
import org.gradle.tooling.ResultHandler
import org.gradle.tooling.model.idea.IdeaModuleDependency
import org.gradle.tooling.model.idea.IdeaProject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

@Execution(ExecutionMode.SAME_THREAD)
class SelectorGradleTest {
    @TempDir
    lateinit var directory: File

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `regenerates selectors against local and published models`(incremental: Boolean) {
        val fixture = Fixture(directory, incremental)
        fixture.run(":alder:alder-api-model:publish", ":pensjon:pensjon-api-model:publish", ":ufoere:ufoere-api-model:publish")

        val published = fixture.compile()
        assertThat(published.task(":alder:alder-api-model:compileKotlin")).isNull()
        val originalSelectors = fixture.selectors()
        assertThat(originalSelectors.keys).contains("LetterDataSelectors.kt", "SharedSelectors.kt", "NamedSelectors.kt")
        val unchanged = fixture.compile()
        assertThat(unchanged.task(":alder:maler:kspKotlin")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)

        fixture.compile(localModels = true)
        assertThat(fixture.selectors()).isEqualTo(originalSelectors)
        val origins = fixture.run(":alder:maler:dependencies", "--configuration", "compileClasspath", "-PlocalTemplateModels=true").output
        assertThat(origins).contains("project ':alder:alder-api-model'", "project ':pensjon:pensjon-api-model'", "project ':ufoere:ufoere-api-model'")

        fixture.model("data class LetterData(val shared: Shared, val newField: Int)")
        fixture.template("First", "val newValue: Expression<Int> get() = data.newField")
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().getValue("LetterDataSelectors.kt")).contains("newFieldSelector", "kotlin.Int")

        fixture.model("data class LetterData(val shared: Shared, val renamedField: String?)")
        fixture.template("First", "val newValue: Expression<String?> get() = data.renamedField")
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().getValue("LetterDataSelectors.kt"))
            .contains("renamedFieldSelector", "kotlin.String?")
            .doesNotContain("newFieldSelector")

        fixture.template("First")
        fixture.compile()
        assertThat(fixture.selectors()).isEqualTo(originalSelectors)
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().getValue("LetterDataSelectors.kt")).contains("renamedFieldSelector")

        fixture.shared("data class Shared(override val name: String, val children: List<Child?>) : Named\ndata class Child(val age: Int)")
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().keys).contains("ChildSelectors.kt")
        fixture.shared("data class Shared(override val name: String) : Named")
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().keys).doesNotContain("ChildSelectors.kt")

        fixture.delete("alder/maler/src/main/kotlin/First.kt")
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().keys).contains("LetterDataSelectors.kt", "SharedSelectors.kt")
        fixture.template("Third")
        fixture.compile(localModels = true)

        fixture.model()
        fixture.compile(localModels = true)
        assertThat(fixture.selectors()).isEqualTo(originalSelectors)
        fixture.compile()
        assertThat(fixture.selectors()).isEqualTo(originalSelectors)
        val publishedOrigins = fixture.run(":alder:maler:dependencies", "--configuration", "compileClasspath", "-PlocalTemplateModels=false").output
        assertThat(publishedOrigins).doesNotContain("project ':alder:alder-api-model'", "project ':pensjon:pensjon-api-model'", "project ':ufoere:ufoere-api-model'")

        fixture.delete("alder/maler/src/main/kotlin/Second.kt")
        fixture.delete("alder/maler/src/main/kotlin/Third.kt")
        fixture.compile(localModels = true)
        assertThat(fixture.selectors().keys).containsExactly("NamedSelectors.kt")
    }

    @Test
    fun `generating selectors does not compile the template module`() {
        val fixture = Fixture(directory, incremental = true)
        val generated = fixture.run(":alder:maler:kspKotlin", "-PlocalTemplateModels=true")
        assertThat(generated.task(":alder:alder-api-model:compileKotlin")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(generated.task(":alder:maler:compileKotlin")).isNull()
        assertThat(generated.tasks.map { it.path }).noneMatch { it.endsWith(":test") || it.contains("publish") }
        assertThat(fixture.selectors().keys).contains("LetterDataSelectors.kt", "SharedSelectors.kt")
        connect().use { connection ->
            val ideaProject = connection.model(IdeaProject::class.java)
                .withArguments("-Dorg.gradle.project.localTemplateModels=true")
                .get()
            val templates = ideaProject.modules.single { it.gradleProject.path == ":alder:maler" }
            assertThat(templates.contentRoots.flatMap { it.sourceDirectories }.map { it.directory.canonicalFile })
                .contains(directory.resolve("alder/maler/build/generated/ksp/main/kotlin").canonicalFile)
            assertThat(templates.dependencies.filterIsInstance<IdeaModuleDependency>().map { it.targetModuleName })
                .anyMatch { it.contains("alder-api-model") }
        }
    }

    @Test
    fun `continuous generation watches local models and recovers after compilation errors`() {
        val fixture = Fixture(directory, incremental = true)
        val output = ByteArrayOutputStream()
        val finished = CompletableFuture<Unit>()
        val cancellation = GradleConnector.newCancellationTokenSource()
        connect().use { connection ->
            connection.newBuild()
                .forTasks(":alder:maler:kspKotlin")
                .withArguments("-PlocalTemplateModels=true", "--continuous", "--console=plain")
                .setStandardOutput(output)
                .setStandardError(output)
                .withCancellationToken(cancellation.token())
                .run(object : ResultHandler<Void> {
                    override fun onComplete(result: Void?) {
                        finished.complete(Unit)
                    }

                    override fun onFailure(failure: GradleConnectionException) {
                        finished.completeExceptionally(failure)
                    }
                })

            fun awaitBuilds(expected: Int) {
                val deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(3)
                while (output.toString().split("Waiting for changes to input files").size - 1 < expected) {
                    assertThat(finished.isDone).withFailMessage(output.toString()).isFalse()
                    assertThat(System.nanoTime()).withFailMessage(output.toString()).isLessThan(deadline)
                    Thread.sleep(100)
                }
            }

            try {
                awaitBuilds(1)
                fixture.model("data class LetterData(val shared: Shared, val newField: Int)")
                fixture.template("First", "val newValue: Expression<Int> get() = data.newField")
                awaitBuilds(2)
                assertThat(fixture.selectors().getValue("LetterDataSelectors.kt")).contains("newFieldSelector")

                fixture.model("data class LetterData(")
                awaitBuilds(3)
                assertThat(output.toString()).contains("BUILD FAILED")
                fixture.model("data class LetterData(val shared: Shared, val newField: Int)")
                awaitBuilds(4)
                assertThat(fixture.selectors().getValue("LetterDataSelectors.kt")).contains("newFieldSelector")
                fixture.template("Third")
                awaitBuilds(5)
                Thread.sleep(1000)
                assertThat(output.toString().split("Waiting for changes to input files")).hasSize(6)
            } finally {
                cancellation.cancel()
                finished.handle { _, _ -> Unit }.get(30, TimeUnit.SECONDS)
            }
        }
    }

    private fun connect() =
        GradleConnector.newConnector()
            .useInstallation(File(System.getProperty("selectorTest.gradleHome")))
            .useGradleUserHomeDir(File(System.getProperty("selectorTest.testKitDir")))
            .forProjectDirectory(directory)
            .connect()

    private class Fixture(private val directory: File, incremental: Boolean) {
        init {
            val kotlinVersion = System.getProperty("selectorTest.kotlinVersion")
            val kspVersion = System.getProperty("selectorTest.kspVersion")
            val classpath = ClassGraph().enableClasspath().classpathFiles.joinToString(", ") { "\"${it.invariantSeparatorsPath}\"" }
            write(
                "settings.gradle.kts",
                """
                pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
                rootProject.name = "selector-fixture"
                include("alder:maler", "alder:alder-api-model", "pensjon:pensjon-api-model", "ufoere:ufoere-api-model")
                """.trimIndent(),
            )
            write(
                "gradle.properties",
                """
                org.gradle.workers.max=2
                org.gradle.parallel=false
                org.gradle.jvmargs=-Xmx768m
                kotlin.compiler.execution.strategy=in-process
                ksp.incremental=$incremental
                """.trimIndent(),
            )
            write(
                "build.gradle.kts",
                """
                plugins {
                    kotlin("jvm") version "$kotlinVersion" apply false
                    id("com.google.devtools.ksp") version "$kspVersion" apply false
                }
                apply(from = "local-template-models.gradle.kts")
                subprojects {
                    apply(plugin = "org.jetbrains.kotlin.jvm")
                    repositories { maven { url = uri(rootProject.file("repository")) }; mavenCentral() }
                    dependencies { add("implementation", files($classpath)) }
                }
                """.trimIndent(),
            )
            File(System.getProperty("selectorTest.localModelsScript")).copyTo(directory.resolve("local-template-models.gradle.kts"))
            listOf(
                "alder" to "no.nav.pensjon.alder.brev",
                "pensjon" to "no.nav.pensjon.brev",
                "ufoere" to "no.nav.pensjon.ufoere.brev",
            ).forEach { (domain, group) ->
                write(
                    "$domain/$domain-api-model/build.gradle.kts",
                    """
                    plugins { `maven-publish` }
                    group = "$group"
                    version = "1.0"
                    publishing {
                        repositories { maven { url = uri(rootProject.file("repository")) } }
                        publications { create<MavenPublication>("model") { from(components["java"]) } }
                    }
                    """.trimIndent(),
                )
            }
            write(
                "alder/maler/build.gradle.kts",
                """
                plugins { id("com.google.devtools.ksp") }
                dependencies {
                    implementation("no.nav.pensjon.alder.brev:alder-api-model:1.0")
                    implementation("no.nav.pensjon.brev:pensjon-api-model:1.0")
                    implementation("no.nav.pensjon.ufoere.brev:ufoere-api-model:1.0")
                    ksp(files($classpath))
                }
                kotlin.sourceSets.main { kotlin.srcDir("build/generated/ksp/main/kotlin") }
                """.trimIndent(),
            )
            listOf("pensjon", "ufoere").forEach { domain ->
                write("$domain/$domain-api-model/src/main/kotlin/Marker.kt", "package fixture.$domain\nclass Marker")
            }
            model()
            shared("data class Shared(override val name: String) : Named")
            write("alder/alder-api-model/src/main/kotlin/Named.kt", "package fixture\ninterface Named { val name: String }")
            template("First")
            template("Second")
            write(
                "alder/maler/src/main/kotlin/Additional.kt",
                """
                package fixture
                import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
                @TemplateModelHelpers(additionalModels = [Named::class])
                interface Additional
                """.trimIndent(),
            )
        }

        fun run(vararg arguments: String): BuildResult =
            GradleRunner.create()
                .withProjectDir(directory)
                .withTestKitDir(File(System.getProperty("selectorTest.testKitDir")))
                .withArguments(*arguments, "--stacktrace", "--console=plain")
                .build()

        fun compile(localModels: Boolean = false): BuildResult =
            run(":alder:maler:compileKotlin", "-PlocalTemplateModels=$localModels")

        fun model(declaration: String = "data class LetterData(val shared: Shared)") =
            write("alder/alder-api-model/src/main/kotlin/LetterData.kt", "package fixture\n$declaration")

        fun shared(declaration: String) =
            write("alder/alder-api-model/src/main/kotlin/Shared.kt", "package fixture\n$declaration")

        fun template(name: String, extra: String = "") =
            write(
                "alder/maler/src/main/kotlin/$name.kt",
                """
                package fixture
                import no.nav.pensjon.brev.template.Expression
                import no.nav.pensjon.brev.template.HasModel
                import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
                import fixture.selectors.letterData.*
                import fixture.selectors.shared.*
                @TemplateModelHelpers
                object $name : HasModel<LetterData> {
                    val data: Expression<LetterData> get() = TODO()
                    val value: Expression<String> get() = data.shared.name
                    $extra
                }
                """.trimIndent(),
            )

        fun selectors(): Map<String, String> =
            directory.resolve("alder/maler/build/generated/ksp/main/kotlin").walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .associate { it.name to it.readText() }

        fun delete(path: String) {
            check(directory.resolve(path).delete())
        }

        private fun write(path: String, content: String) {
            directory.resolve(path).apply { parentFile.mkdirs() }.writeText(content)
        }
    }
}
