import net.ornithemc.ploceus.api.PloceusGradleExtensionApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("net.fabricmc.fabric-loom-remap") version "1.19-SNAPSHOT"
    id("ploceus") version "1.17.4"
    id("org.jetbrains.kotlin.jvm") version "2.4.20"
    // Compose compiler: needed if the mod draws its own OneConfig HUD element (Hud.Content() is @Composable).
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20"
}

fun prop(name: String) = property(name).toString()

val modId = prop("mod.id")
val mcVersion = prop("minecraft_version")

group = prop("mod.group")
version = "${prop("mod.version")}+$mcVersion"
base.archivesName = modId

// LWJGL comes from the launcher (OneClient runs 1.8.9 on LWJGL 3), same as EvergreenHUD's build.
configurations.configureEach { exclude(group = "org.lwjgl.lwjgl") }

val ploceus = extensions.getByType<PloceusGradleExtensionApi>().apply {
    setIntermediaryGeneration(2)
}

repositories {
    mavenCentral()
    google()
    maven("https://maven.ornithemc.net/releases") { name = "OrnitheMC" }
    maven("https://maven.fabricmc.net/") { name = "FabricMC" }
    maven("https://repo.polyfrost.org/releases") { name = "Polyfrost Releases" }
    maven("https://repo.polyfrost.org/snapshots") { name = "Polyfrost Snapshots" }
    // Pylon, a transitive dependency of OneConfig / PolyCompose
    maven("https://maven.cloverclient.com/releases") { content { includeGroup("pl.tomgirl") } }
    maven("https://central.sonatype.com/repository/maven-snapshots") { content { includeGroup("net.kyori") } }
    maven("https://redirector.kotlinlang.org/maven/compose-dev") { name = "Compose Dev" }
    // libs/ holds the EvergreenHUD jar copied from your OneClient instance.
    flatDir { dirs("libs") }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    // Feather gen2, plus WeTweaks's own renames (mappings/wetweaks-names.tiny) for the handful of
    // classes and members its code uses, given Mojang-style names for readability.
    mappings(ploceus.layeredMappings {
        mappings("net.ornithemc:feather-gen2:$mcVersion+build.${prop("feather_build")}:v2") {
            containsUnpick()
        }
        mappings(file("mappings/wetweaks-names.tiny"))
    })
    ploceus.dependOsl(prop("osl_version"))

    modImplementation("net.fabricmc:fabric-loader:${prop("fabric_loader_version")}")
    modImplementation("net.fabricmc:fabric-language-kotlin:${prop("fabric_language_kotlin_version")}")
    modImplementation("org.polyfrost.oneconfig:$mcVersion-ornithe:${prop("oneconfig_version")}")
    modImplementation("org.polyfrost:polycompose-$mcVersion-ornithe:${prop("polycompose_version")}")

    // Compile against EvergreenHUD but never bundle it: it's a separate mod in the mods folder.
    // Loom remaps it from intermediary to the named mappings above.
    modCompileOnly(":evergreenhud:${prop("evergreenhud_version")}")
    modLocalRuntime(":evergreenhud:${prop("evergreenhud_version")}")
}

loom {
    runConfigs.all {
        runDirectory = file("run")
        jvmArguments.add("-Dmixin.debug.export=true")
    }
    runConfigs.remove(runConfigs["server"])
}

// EvergreenHUD 3.10.x for 1.8.9 is compiled to Java 25 bytecode, so this mod must target 25 too
// (javac cannot read class files newer than its --release level).
val javaVersion = 25

java {
    toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = javaVersion
    options.encoding = "UTF-8"
}

kotlin {
    compilerOptions.jvmTarget = JvmTarget.fromTarget(javaVersion.toString())
}

tasks.processResources {
    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to prop("mod.name"),
        "mod_version" to prop("mod.version"),
        "minecraft_version" to mcVersion,
        "loader_version" to prop("fabric_loader_version"),
        "oneconfig_version" to prop("oneconfig_version"),
        "polycompose_version" to prop("polycompose_version"),
        "flk_version" to prop("fabric_language_kotlin_version").substringBefore("+"),
        "evergreenhud_range" to prop("evergreenhud_range"),
        "evergreenhud_label" to prop("evergreenhud_label"),
        "java" to "JAVA_$javaVersion",
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "$modId.mixins.json", "$modId.evergreenhud.mixins.json")) { expand(props) }
}

// `gradlew installToInstance` builds and copies the remapped jar into the OneClient cluster.
val instanceMods = file("${System.getenv("APPDATA")}/Polyfrost/OneClient/clusters/1.8.9 Fabric/mods")
tasks.register<Copy>("installToInstance") {
    group = "build"
    description = "Copies the built jar into the OneClient '1.8.9 Fabric' mods folder."
    from(tasks.remapJar.flatMap { it.archiveFile })
    into(instanceMods)
    doFirst {
        // Remove older builds of this mod so two versions never load together. Windows can't
        // delete a jar the running game has open, so stop instead of leaving two copies behind.
        instanceMods.listFiles { f -> f.name.startsWith("$modId-") && f.name.endsWith(".jar") }?.forEach {
            if (!it.delete()) throw GradleException("Couldn't remove ${it.name} from the mods folder. Close Minecraft and run installToInstance again.")
        }
    }
}

// Ship the license inside the jar (MIT asks for the notice to travel with copies).
tasks.jar {
    from(file("LICENSE")) { rename { "LICENSE_${base.archivesName.get()}" } }
}
