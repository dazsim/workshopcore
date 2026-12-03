plugins {
    id("net.neoforged.moddev.legacyforge")
    id("neoforge-mutex")
    id("maven-publish")
}

val modVersion = providers.gradleProperty("version").orNull ?: sc.properties.get<String>("mod.version")
val mc = sc.current.version
version = modVersion
group = property("mod.group") as String
base.archivesName = "${property("mod.id")}-forge-$mc"

val packFormat = property("mod.pack_format") as String
val packMeta = tasks.register("packMeta") {
    val out = layout.buildDirectory.dir("generated/packmeta")
    val format = packFormat
    inputs.property("format", format)
    outputs.dir(out)
    doLast {
        out.get().file("pack.mcmeta").asFile.writeText(
            "{\n  \"pack\": {\n    \"description\": \"Workshop Core resources\",\n    \"pack_format\": $format\n  }\n}\n")
    }
}

sourceSets.main {
    resources.srcDir(files(layout.buildDirectory.dir("generated/packmeta")).builtBy(packMeta))
    java.exclude("com/workshopcraft/workshopcore/fabric/**", "com/workshopcraft/workshopcore/neoforge/**")
    applyOverlays(rootProject.file("."), overlayChain(mc, "forge"))
    resources.srcDir(tasks.register<Data120>("data120") {
        dependsOn("stonecutterGenerate")
        sources.from(layout.buildDirectory.dir("generated/stonecutter/main/resources"))
        forge = true
        outputDir = layout.buildDirectory.dir("generated/data120")
    }.map { it.outputDir })
}

mixin {
    add(sourceSets.main.get(), "workshopcore.refmap.json")
    config("workshopcore.mixins.json")
}

dependencies {
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
}

legacyForge {
    version = property("deps.forge") as String
    accessTransformers.files.setFrom()
    mods {
        register(property("mod.id") as String) {
            sourceSet(sourceSets.main.get())
        }
    }
    runs {
        register("client") {
            gameDirectory = rootProject.file("runs/${sc.current.project}")
            client()
        }
        register("server") {
            gameDirectory = rootProject.file("runs/${sc.current.project}-server")
            server()
        }
    }
}

java {
    withSourcesJar()
    targetCompatibility = JavaVersion.VERSION_17
    sourceCompatibility = JavaVersion.VERSION_17
    toolchain.languageVersion = JavaLanguageVersion.of(17)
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
            "java" to "17",
        )
        inputs.properties(props)
        filesMatching("META-INF/mods.toml") { expand(props) }
        exclude("fabric.mod.json", "META-INF/neoforge.mods.toml", "workshopcore.accesswidener", "resourcepacks/**",
            "assets/workshopcore/items/**", "data/*/recipe/**", "data/*/advancement/**",
            "data/*/tags/item/**", "data/*/tags/block/**", "data/*/loot_table/**")
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }


    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
    }

    jar {
        manifest.attributes(
            "MixinConfigs" to "workshopcore.mixins.json",
        )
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
