import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/** Rewrites 1.21+ datapack paths and recipe/advancement shape for Minecraft 1.20.1. */
abstract class Data120 : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input
    abstract val forge: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private val dirs = listOf(
        "recipe/" to "recipes/",
        "advancement/" to "advancements/",
        "tags/item/" to "tags/items/",
        "tags/block/" to "tags/blocks/",
        "loot_table/" to "loot_tables/",
    )

    @Suppress("UNCHECKED_CAST")
    private fun obj(o: Any?) = o as MutableMap<String, Any?>

    private val cToForge = mapOf(
        "ingots/iron" to "ingots/iron",
        "ingots/uranium" to "ingots/uranium",
        "nuggets/uranium" to "nuggets/uranium",
        "ores/uranium" to "ores/uranium",
        "raw_materials/uranium" to "raw_materials/uranium",
        "storage_blocks/uranium" to "storage_blocks/uranium",
        "dusts/salt" to "dusts/salt",
    )
    private val cToFabricOld = mapOf(
        "ingots/iron" to "iron_ingots",
        "ingots/uranium" to "uranium_ingots",
        "nuggets/uranium" to "uranium_nuggets",
        "ores/uranium" to "uranium_ores",
        "raw_materials/uranium" to "raw_uranium",
        "storage_blocks/uranium" to "uranium_blocks",
    )

    private fun mapTag(tag: String): String {
        if (!tag.startsWith("c:")) return tag
        val path = tag.substring(2)
        return if (forge.get()) {
            val mapped = cToForge[path] ?: return tag
            "forge:$mapped"
        } else {
            val mapped = cToFabricOld[path] ?: return tag
            "c:$mapped"
        }
    }

    private fun ingredient(v: Any?): Any? {
        when (v) {
            is String -> return if (v.startsWith("#")) {
                linkedMapOf("tag" to mapTag(v.substring(1)))
            } else {
                linkedMapOf("item" to v)
            }
            is Map<*, *> -> {
                val m = LinkedHashMap<String, Any?>()
                for ((k, dv) in v) {
                    val key = k as String
                    m[key] = if (key == "tag" && dv is String) mapTag(dv) else dv
                }
                return m
            }
            else -> return v
        }
    }

    private fun recipe(j: MutableMap<String, Any?>) {
        val r = j["result"] as? Map<*, *>
        if (r != null && "id" in r) {
            val n = LinkedHashMap<String, Any?>()
            n["item"] = r["id"]
            for ((k, v) in r) if (k != "id") n[k as String] = v
            j["result"] = n
        }
        @Suppress("UNCHECKED_CAST")
        val key = j["key"] as? MutableMap<String, Any?>
        if (key != null) {
            for (k in key.keys.toList()) key[k] = ingredient(key[k])
        }
        @Suppress("UNCHECKED_CAST")
        val ingredients = j["ingredients"] as? MutableList<Any?>
        if (ingredients != null) {
            for (i in ingredients.indices) ingredients[i] = ingredient(ingredients[i])
        }
        if (j.containsKey("keep")) j["keep"] = ingredient(j["keep"])
    }

    private fun advancement(j: MutableMap<String, Any?>) {
        val crit = j["criteria"] as? Map<*, *> ?: return
        for (c in crit.values) {
            val items = ((c as Map<*, *>)["conditions"] as? Map<*, *>)?.get("items") as? List<*> ?: continue
            for (p in items) {
                val m = obj(p)
                val v = m["items"] as? String
                if (v != null) {
                    if (v.startsWith("#")) {
                        m.remove("items")
                        m["tag"] = mapTag(v.substring(1))
                    } else {
                        m["items"] = listOf(v)
                    }
                }
                val tag = m["tag"] as? String
                if (tag != null) m["tag"] = mapTag(tag)
            }
        }
    }

    /** Alias copies must not list themselves; 1.20.1's DependencySorter stack-overflows on a self-cycle. */
    private fun withoutSelf(vals: List<Any?>, selfTag: String): ArrayList<Any?> {
        val hash = "#$selfTag"
        val out = ArrayList<Any?>()
        for (v in vals) {
            when {
                v is String && v == hash -> {}
                v is Map<*, *> && v["id"] == hash -> {}
                else -> out.add(v)
            }
        }
        return out
    }

    private fun write(f: File, j: Any?) {
        f.parentFile.mkdirs()
        f.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(j)) + "\n")
    }

    @TaskAction
    fun run() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        val data = File(out, "data")
        val done = HashSet<String>()
        val usedC = sortedSetOf<String>()
        val ref = Regex("\"#?c:([a-z0-9_/]+)\"")
        for (base in sources.files.map { File(it, "data") }.filter { it.isDirectory }) {
            base.walkTopDown().filter { it.isFile && it.name.endsWith(".json") }.sortedBy { it.path }.forEach { f ->
                val rel = f.relativeTo(base).invariantSeparatorsPath
                val ns = rel.substringBefore('/'); val rest = rel.substringAfter('/')
                val (a, b) = dirs.firstOrNull { rest.startsWith(it.first) } ?: return@forEach
                val new = "$ns/$b${rest.removePrefix(a)}"
                if (!done.add(new)) return@forEach
                val text = StripStonecutterResidue.strip(f.readText())
                var j = obj(JsonSlurper().parseText(text))
                val conds = j.remove("neoforge:conditions")
                if (forge.get()) j.remove("fabric:load_conditions")
                if (conds != null && forge.get()) {
                    j["conditions"] = conds
                }
                when (b) {
                    "recipes/" -> recipe(j)
                    "advancements/" -> advancement(j)
                }
                ref.findAll(JsonOutput.toJson(j)).forEach { usedC.add(it.groupValues[1]) }
                write(File(data, new), j)
            }
        }
        for (path in usedC) {
            val target = File(data, "c/tags/items/$path.json")
            val vals = ArrayList<Any?>()
            if (target.exists()) vals.addAll((JsonSlurper().parse(target) as Map<*, *>)["values"] as List<*>)
            if ((path == "ingots/iron" || path == "iron_ingots") && "minecraft:iron_ingot" !in vals) {
                vals.add("minecraft:iron_ingot")
            }
            val optionals = when (path) {
                "ingots/iron" -> listOf("#forge:ingots/iron", "#c:iron_ingots")
                "iron_ingots" -> listOf("#forge:ingots/iron", "#c:ingots/iron")
                "ingots/uranium" -> listOf("#forge:ingots/uranium", "#c:uranium_ingots")
                "uranium_ingots" -> listOf("#forge:ingots/uranium", "#c:ingots/uranium")
                "nuggets/uranium" -> listOf("#forge:nuggets/uranium", "#c:uranium_nuggets")
                "uranium_nuggets" -> listOf("#forge:nuggets/uranium", "#c:nuggets/uranium")
                "ores/uranium" -> listOf("#forge:ores/uranium", "#c:uranium_ores")
                "uranium_ores" -> listOf("#forge:ores/uranium", "#c:ores/uranium")
                "raw_materials/uranium" -> listOf("#forge:raw_materials/uranium", "#c:raw_uranium")
                "raw_uranium" -> listOf("#forge:raw_materials/uranium", "#c:raw_materials/uranium")
                "storage_blocks/uranium" -> listOf("#forge:storage_blocks/uranium", "#c:uranium_blocks")
                "uranium_blocks" -> listOf("#forge:storage_blocks/uranium", "#c:storage_blocks/uranium")
                "dusts/salt" -> listOf("#forge:dusts/salt", "#c:salt")
                "salt" -> listOf("#forge:dusts/salt", "#c:dusts/salt")
                "tools/screwdriver" -> listOf("#forge:tools/screwdriver")
                else -> emptyList()
            }
            for (alias in optionals) {
                if (alias !in vals && vals.none { it is Map<*, *> && it["id"] == alias }) {
                    vals.add(linkedMapOf("id" to alias, "required" to false))
                }
            }
            write(target, linkedMapOf("replace" to false, "values" to vals))
            if (forge.get()) {
                val forgePath = cToForge[path]
                if (forgePath != null) {
                    write(File(data, "forge/tags/items/$forgePath.json"), linkedMapOf("replace" to false, "values" to withoutSelf(vals, "forge:$forgePath")))
                }
            } else {
                val oldPath = cToFabricOld[path]
                if (oldPath != null && oldPath != path) {
                    write(File(data, "c/tags/items/$oldPath.json"), linkedMapOf("replace" to false, "values" to withoutSelf(vals, "c:$oldPath")))
                }
            }
        }
        File(data, "c/tags/items").takeIf { it.isDirectory }?.walkTopDown()?.filter { it.isFile }?.forEach { file ->
            val path = file.relativeTo(File(data, "c/tags/items")).invariantSeparatorsPath.removeSuffix(".json")
            if (path in usedC) return@forEach
            @Suppress("UNCHECKED_CAST")
            val parsed = (JsonSlurper().parse(file) as Map<*, *>)["values"] as List<*>
            if (forge.get()) {
                val forgePath = cToForge[path]
                if (forgePath != null) write(File(data, "forge/tags/items/$forgePath.json"), linkedMapOf("replace" to false, "values" to withoutSelf(parsed, "forge:$forgePath")))
            } else {
                val oldPath = cToFabricOld[path]
                if (oldPath != null && oldPath != path) write(File(data, "c/tags/items/$oldPath.json"), linkedMapOf("replace" to false, "values" to withoutSelf(parsed, "c:$oldPath")))
            }
        }
                logger.info("Data120: ${done.size} files, ${usedC.size} c tags")
    }
}
