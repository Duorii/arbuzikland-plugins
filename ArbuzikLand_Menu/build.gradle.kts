plugins {
    java
}

group = "fun.arbuzikland"
version = "1.0.0"

repositories {
    maven("https://repo1.maven.org/maven2/")
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// Монеты (Vault) и ломтики (PlayerPoints) читаются через отражение — других зависимостей нет.
// -PlocalLibs=/папка/с/jar — взять paper-api (или purpur-api) из папки, если repo.papermc.io недоступен.
val localLibs = providers.gradleProperty("localLibs").orNull

dependencies {
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("*.jar") })
    } else {
        compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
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
    archiveFileName.set("ArbuzikLand_Menu-${project.version}.jar")
}
