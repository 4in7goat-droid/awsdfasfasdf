plugins {
    java
}

group = "dev.divinerealm"
version = "1.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://maven.maxhenkel.de/repository/public")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    // Simple Voice Chat API (the mod/plugin itself provides it at runtime)
    compileOnly("de.maxhenkel.voicechat:voicechat-api:2.5.0")
    // Offline speech recognition. Paper downloads these at startup (see "libraries" in plugin.yml).
    compileOnly("com.alphacephei:vosk:0.3.45")
    compileOnly("net.java.dev.jna:jna:5.13.0")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}
