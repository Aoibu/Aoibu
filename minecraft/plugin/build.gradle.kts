plugins {
    java
}

group = "net.aoibu"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// The plugin only uses stable Bukkit/Paper API, so it is compiled against 1.21.11
// and runs on newer servers (26.x) too. Override with -PpaperApi=<version> to test.
val paperApi: String = (findProperty("paperApi") as String?) ?: "1.21.11-R0.1-SNAPSHOT"

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApi")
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
    archiveFileName.set("AoibuCore.jar")
}
