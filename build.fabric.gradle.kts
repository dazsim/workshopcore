plugins {
    id("dev.kikugie.loom-back-compat")
    id("maven-publish")
}

val modVersion = providers.gradleProperty("version").orNull ?: sc.properties.get<String>("mod.version")
val mc = sc.current.version
val modern = sc.current.parsed >= "26.1"
version = modVersion
group = property("mod.group") as String
base.archivesName = "${property("mod.id")}-fabric-$mc"

val requiredJava = when {
    modern -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    else -> JavaVersion.VERSION_17
}

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    loomx.applyMojangMappings()
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    val energy = "teamreborn:energy:${property("deps.tr_energy")}"
    modImplementation(energy) { isTransitive = false }
    include(energy)
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")
    if (modern) accessWidenerPath = rootProject.file("src/main/resources/workshopcore.accesswidener")
    runConfigs.all {
        runDirectory = rootProject.file("runs/${sc.current.project}")
    }
}

sourceSets.main {
    java.exclude("com/workshopcraft/workshopcore/neoforge/**", "com/workshopcraft/workshopcore/forge/**")
    if (!modern) {
        applyOverlays(rootProject.file("."), overlayChain(mc, "fabric"))
    }
    if (sc.current.parsed < "1.21") {
        resources.srcDir(tasks.register<Data120>("data120") {
            dependsOn("stonecutterGenerate")
            sources.from(layout.buildDirectory.dir("generated/stonecutter/main/resources"))
            forge = false
            outputDir = layout.buildDirectory.dir("generated/data120")
        }.map { it.outputDir })
    }
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava
    toolchain.languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
}

tasks {
    processResources {
        val props = mapOf(
            "id" to sc.properties.get<String>("mod.id"),
            "name" to sc.properties.get<String>("mod.name"),
            "version" to modVersion,
            "author" to sc.properties.get<String>("mod.author"),
            "description" to sc.properties.get<String>("mod.description"),
            "minecraft" to sc.properties.get<String>("mod.mc_compat"),
            "loader" to Regex("\\d+\\.\\d+\\.\\d+").find(sc.properties.get<String>("deps.fabric_loader"))!!.value,
            "java" to requiredJava.majorVersion,
            "tr_energy" to sc.properties.get<String>("deps.tr_energy"),
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") { expand(props) }
        if (!modern) {
            filesMatching("fabric.mod.json") { filter(StripLegacyFabricJson::class.java) }
            exclude("workshopcore.accesswidener")
        } else {
            exclude("resourcepacks/**")
        }
        if (sc.current.parsed < "1.21") {
            exclude("assets/workshopcore/items/**", "data/*/recipe/**", "data/*/advancement/**",
                "data/*/tags/item/**", "data/*/tags/block/**", "data/*/loot_table/**")
        }
        exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml")
        if (!modern && sc.current.parsed >= "1.21") {
            filesMatching("data/*/recipe/**") { filter(Recipes121::class.java) }
        }
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }


    withType<Jar> {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        val name = project.property("mod.name")
        inputs.property("mod_name", name)
        from(rootProject.file("LICENSE")) { rename { "${it}_$name" } }
    }
}

preferProcessedStonecutterResources(sc.current.isActive)

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = base.archivesName.get()
        }
    }
    repositories {
        maven {
            name = "WorkshopCoreLocal"
            url = uri(rootProject.file("../workshopcore-maven"))
        }
    }
}
