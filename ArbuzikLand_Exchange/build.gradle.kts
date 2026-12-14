plugins {
    java
}

group = "fun.arbuzikland"
version = "1.0.0"

repositories {
    maven("https://repo1.maven.org/maven2/")
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.rosewooddev.io/repository/public/")
}

// -Pstubs=/папка/с/jar — собрать без jitpack/rosewooddev (Vault.jar и PlayerPoints.jar из plugins сервера).
val stubs = providers.gradleProperty("stubs").orNull

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    if (stubs != null) {
        compileOnly(fileTree(stubs) { include("*.jar") })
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
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveFileName.set("ArbuzikLand_Exchange-${project.version}.jar")
}
