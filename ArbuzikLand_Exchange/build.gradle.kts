plugins {
    java
}

group = "fun.arbuzikland"
version = "1.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.rosewooddev.io/repository/public/")
}

// -PlocalLibs=/путь/к/папке/с/jar — взять Vault и PlayerPoints из папки (например plugins/ сервера),
// если jitpack.io и repo.rosewooddev.io недоступны. Paper API всё равно берётся из repo.papermc.io.
val localLibs = providers.gradleProperty("localLibs").orNull

dependencies {
    compileOnly("fun.arbuzikland:arbuzikland-api")
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("*.jar") })
    } else {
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
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveFileName.set("ArbuzikLand_Exchange-${project.version}.jar")
}
