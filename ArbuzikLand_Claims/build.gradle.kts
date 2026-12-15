plugins {
    java
}

group = "fun.arbuzikland"
version = "1.1.0"

repositories {
    maven("https://repo1.maven.org/maven2/")
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        content {
            includeGroup("io.papermc.paper")
            includeGroup("com.mojang")
            includeGroup("net.md-5")
        }
    }
    maven("https://maven.enginehub.org/repo/") {
        content {
            includeGroupByRegex("com\\.sk89q\\..*")
            includeGroup("org.enginehub.lin-bus")
        }
    }
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
}

// -PlocalLibs=/путь/к/папке/с/jar — собрать без доступа к maven.enginehub.org и Modrinth
// (WorldGuard, WorldEdit и ProtectionStones берутся из plugins/ тестового сервера).
val localLibs = providers.gradleProperty("localLibs").orNull

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("fun.arbuzikland:arbuzikland-api")
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("worldguard*.jar", "worldedit*.jar", "ProtectionStones*.jar") })
    } else {
        compileOnly("com.sk89q.worldguard:worldguard-core:7.0.16") { isTransitive = false }
        compileOnly("com.sk89q.worldedit:worldedit-core:7.3.19") { isTransitive = false }
        compileOnly("com.sk89q.worldedit:worldedit-bukkit:7.3.19") { isTransitive = false }
        compileOnly("maven.modrinth:protectionstones:2.10.6") { isTransitive = false }
    }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}
