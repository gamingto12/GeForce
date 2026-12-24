plugins {
    id("java-library")
    id("com.gradleup.shadow") version "9.3.1"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://gamingto12.me/maven")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    implementation("me.gamingto12:hexalon-minecraft-api:1.5.6-dev.20261223.1")
    compileOnly("me.gamingto12:hexalon-api:1.5.6-dev.20261223.1")
    implementation("org.projectlombok:lombok:1.18.46")
    annotationProcessor("org.projectlombok:lombok:1.18.46")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks {
    jar {
        enabled = false
    }

    assemble {
        dependsOn(shadowJar)
    }

    processResources {
        val props = mapOf("version" to project.version.toString())
        inputs.properties(props)
        filesMatching("paper-plugin.yml") {
            expand(props)
        }
    }

    shadowJar {
        archiveFileName.set("GeForce.jar")
        relocate("me.gamingto12.api.minecraft", "me.gamingto12.geforce.libs.hexalon")
        exclude("META-INF/maven/**", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }

    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }
}
