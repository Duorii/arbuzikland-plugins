plugins {
    java
}

group = "fun.arbuzikland"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// -PlocalLibs=/путь/к/папке/с/jar — взять API сервера (например purpur-api, adventure из libraries/ сервера),
// если repo.papermc.io недоступен.
val localLibs = providers.gradleProperty("localLibs").orNull

dependencies {
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("**/*.jar") })
    } else {
        compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    }
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// тестам нужен тот же API сервера, что и коду (только для компиляции и запуска тестов)
configurations.testImplementation { extendsFrom(configurations.compileOnly.get()) }

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveFileName.set("ArbuzikLand_Moderation-${project.version}.jar")
}
