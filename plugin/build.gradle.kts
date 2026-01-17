@file:Suppress("UnstableApiUsage")
plugins {
    `java-gradle-plugin`
    `maven-publish`
    signing
    id("com.gradle.plugin-publish") version "2.0.0"
    alias(libs.plugins.kotlin.jvm)
}

repositories {
    maven("https://maven.neoforged.net/releases")
    gradlePluginPortal()
    mavenCentral()
}

dependencies {
    implementation("com.google.code.gson:gson:2.13.2")
    compileOnly("net.neoforged.moddev:net.neoforged.moddev.gradle.plugin:2.0.123")
    testImplementation("org.junit.jupiter:junit-jupiter")
}

testing {
    suites {
        val test by getting(JvmTestSuite::class) {
            useKotlinTest("2.2.20")
        }

        val functionalTest by registering(JvmTestSuite::class) {
            useKotlinTest("2.2.20")

            dependencies {
                implementation(project())
            }

            targets {
                all {
                    testTask.configure { shouldRunAfter(test) }
                }
            }
        }
    }
}

gradlePlugin {
    website.set("https://github.com/MindScrath/librarian")
    vcsUrl.set("https://github.com/MindScrath/librarian")

    val librarian by plugins.creating {
        id = "top.wmsnp.librarian"
        implementationClass = "top.wmsnp.librarian.LibrarianPlugin"
        displayName = "Librarian - Minecraft Mod Dependency Manager"
        description = "A Gradle plugin for Minecraft Mod development that automates dependency resolution and management, supporting NeoForge, Modrinth and more Maven Repos."
        tags.set(listOf("minecraft", "mod", "java", "neoforge", "modrinth", "maven"))
    }
}

gradlePlugin.testSourceSets.add(sourceSets["functionalTest"])

tasks.named<Task>("check") {
    dependsOn(testing.suites.named("functionalTest"))
}

group = "top.wmsnp"
version = "0.1.0"