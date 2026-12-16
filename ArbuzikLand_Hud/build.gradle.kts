plugins {
    java
}

group = "fun.arbuzikland"
version = "1.2.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.rosewooddev.io/repository/public/")
}

// -PlocalLibs=/путь/к/папке/с/jar — собрать без доступа к repo.papermc.io
// (берём API прямо из libraries/ тестового сервера).
val localLibs = providers.gradleProperty("localLibs").orNull

dependencies {
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("*.jar") })
    } else {
        compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
        compileOnly("org.black_ixx:playerpoints:3.3.5")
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
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveFileName.set("ArbuzikLand_Hud-${project.version}.jar")
}
