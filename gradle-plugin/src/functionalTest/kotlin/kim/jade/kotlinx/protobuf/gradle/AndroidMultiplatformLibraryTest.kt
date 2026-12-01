package kim.jade.kotlinx.protobuf.gradle

import io.kotest.core.spec.style.StringSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.string.shouldNotContain

/**
 * The `com.android.kotlin.multiplatform.library` plugin, which reads more out of Kotlin source sets than
 * just their sources. Needs an SDK, so it only runs where ANDROID_HOME points at one.
 */
class AndroidMultiplatformLibraryTest : StringSpec({

    "keeps generated source directories out of AGP's baseline profile inputs".config(
        enabled = TestProject.ANDROID_SDK != null,
    ) {
        // AGP treats the parent of every Kotlin source directory as a source-set root and reads
        // `<parent>/baselineProfiles` from it. For a generated directory that parent used to be the
        // generating task's whole output, so prepareAndroidMainArtProfile read inside it without depending
        // on it, and Gradle failed the build once the generating task ran after it.
        val project = TestProject(tempdir()).apply {
            withAndroidSdk()
            write(
                "build.gradle.kts",
                """
                import kim.jade.kotlinx.protobuf.gradle.proto

                plugins {
                    kotlin("multiplatform") version "2.4.10"
                    id("com.android.kotlin.multiplatform.library") version "9.3.1"
                    id("kim.jade.kotlinx-protobuf") version "$pluginVersion"
                }
                kotlinxProtobuf {
                    generatorVersion = "$pluginVersion"
                }
                kotlin {
                    jvmToolchain(17)
                    android {
                        namespace = "demo"
                        compileSdk = 35
                        minSdk = 24
                    }

                    sourceSets {
                        commonMain {
                            proto {
                                kotlin()            // a kotlinx-protobuf generator, run by generateCommonMainProto
                                builtin("kotlin")   // a protoc builtin, wired to the Kotlin sources by default
                            }
                        }
                    }
                }
                """.trimIndent(),
            )
            write("src/commonMain/proto/demo/v1/greeter.proto", TestProject.GREETER_PROTO)
        }

        // The art profile task first and the generating tasks after: the order in which an undeclared
        // dependency shows. Nothing orders them otherwise, so Gradle runs them as listed.
        val result = project.build(
            "prepareAndroidMainArtProfile",
            "generateCommonMainProtoDescriptorSet",
            "generateCommonMainProto",
        )

        result.output shouldNotContain "without declaring an explicit or implicit dependency"
    }
})
