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

// -PlocalLibs=/путь/к/папке/с/jar — взять Vault и PlayerPoints из папки (например plugins/ сервера),
// если jitpack.io и repo.rosewooddev.io недоступны. Paper API всё равно берётся из repo.papermc.io.
val localLibs = providers.gradleProperty("localLibs").orNull

val api = project(":arbuzikland-api")

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    implementation(api)
    if (localLibs != null) {
        compileOnly(fileTree(localLibs) { include("Vault*.jar", "PlayerPoints*.jar") })
    } else {
        compileOnly("org.black_ixx:playerpoints:3.3.5")
        compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
            exclude(group = "org.bukkit")
        }
    }
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.xerial:sqlite-jdbc:3.47.1.0")
}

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
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

// Классы API кладём прямо в jar плагина: на сервере их отдаёт ArbuzikLand_Core.
tasks.jar {
    val apiJar = api.tasks.named<Jar>("jar")
    dependsOn(apiJar)
    from(apiJar.map { zipTree(it.archiveFile) }) {
        exclude("META-INF/MANIFEST.MF")
    }
    archiveFileName.set("ArbuzikLand_Core-${project.version}.jar")
}
