import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.io.FilterReader
import java.io.Reader
import java.io.StringReader

/** Turns 26.x string ingredients ("#tag", "id") into the object form Minecraft 1.21.1 needs. */
class Recipes121(input: Reader) : FilterReader(StringReader(rewrite(input.readText()))) {
    companion object {
        private fun ingredient(v: Any?): Any? = when (v) {
            is String -> if (v.startsWith("#")) linkedMapOf("tag" to v.substring(1)) else linkedMapOf("item" to v)
            is List<*> -> v.map { ingredient(it) }
            else -> v
        }

        @Suppress("UNCHECKED_CAST")
        fun rewrite(text: String): String {
            val j = JsonSlurper().parseText(StripStonecutterResidue.strip(text)) as? MutableMap<String, Any?> ?: return text
            val key = j["key"] as? MutableMap<String, Any?>
            key?.keys?.toList()?.forEach { key[it] = ingredient(key[it]) }
            val ings = j["ingredients"] as? MutableList<Any?>
            ings?.indices?.forEach { ings[it] = ingredient(ings[it]) }
            for (k in listOf("ingredient", "keep")) if (j.containsKey(k)) j[k] = ingredient(j[k])
            return JsonOutput.prettyPrint(JsonOutput.toJson(j)) + "\n"
        }
    }
}
