plugins {
    java
}

group = "fun.arbuzikland"
version = "1.1.1"

repositories {
    // Fallback mirror for Maven Central in case the primary endpoint is temporarily unavailable.
    maven("https://repo1.maven.org/maven2/")
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
}

// -PlocalLibs=/путь/к/папке/с/jar — собрать без доступа к repo.papermc.io
// (берём API прямо из libraries/ тестового сервера).
val localLibs = providers.gradleProperty("localLibs").orNull

dependencies {
    compileOnly("fun.arbuzikland:arbuzikland-api")
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("*.jar") })
    } else {
        compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
        compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
            exclude(group = "org.bukkit")
        }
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

tasks.jar {
    archiveFileName.set("ArbuzikLand_Fishing-${project.version}.jar")
}
