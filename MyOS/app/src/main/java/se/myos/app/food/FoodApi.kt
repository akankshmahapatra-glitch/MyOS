package se.myos.app.food

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import se.myos.app.data.Food
import se.myos.app.data.FoodSource
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipInputStream

/**
 * The food databases:
 *  - USDA FoodData Central (SR Legacy): ~7,800 generic foods in English, downloaded once (6.7 MB) and searched on the phone.
 *  - Livsmedelsverket: ~2,500 basic foods with Swedish and English names. Names are downloaded once and searched on the phone;
 *    nutrition for one food is fetched when you pick it.
 *  - Open Food Facts: millions of packaged products worldwide, by barcode or name (online).
 */
object FoodApi {
    private const val UA = "MyOS-Android/1.1 (personal food log)"
    private const val OFF_FIELDS = "code,product_name,product_name_sv,product_name_en,generic_name,brands,nutriments,serving_quantity,serving_size"
    private const val LIVS = "https://dataportal.livsmedelsverket.se/livsmedel/api/v1"
    private const val USDA_ZIP = "https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_csv_2018-04.zip"

    private fun open(url: String, readTimeout: Int = 20000): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = readTimeout
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/json")
        return c
    }

    private fun get(url: String): String {
        val c = open(url)
        try {
            if (c.responseCode == 429 || c.responseCode == 503) throw Busy()
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** The server asked us to slow down. */
    class Busy : java.io.IOException("busy")

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // =========================================================================================
    // Open Food Facts
    // =========================================================================================

    /** The product for a barcode, or null if Open Food Facts doesn't know it (or it has no nutrition). */
    suspend fun barcode(code: String): Food? = withContext(Dispatchers.IO) {
        val clean = code.filter { it.isDigit() }
        val o = retry { JSONObject(get("https://world.openfoodfacts.org/api/v2/product/$clean?fields=$OFF_FIELDS")) }
        if (o.optInt("status") != 1) {
            // UPC-A codes are sometimes stored as 13-digit EAN with a leading 0, and the other way round.
            val alt = when { clean.length == 12 -> "0$clean"; clean.length == 13 && clean.startsWith("0") -> clean.drop(1); else -> null }
                ?: return@withContext null
            val o2 = runCatching { JSONObject(get("https://world.openfoodfacts.org/api/v2/product/$alt?fields=$OFF_FIELDS")) }.getOrNull()
            return@withContext o2?.takeIf { it.optInt("status") == 1 }?.optJSONObject("product")?.let { offFood(it, alt) }
        }
        o.optJSONObject("product")?.let { offFood(it, clean) }
    }

    private suspend fun <T> retry(block: () -> T): T = try { block() } catch (e: java.io.IOException) { delay(1500); block() }

    private val offCache = object : LinkedHashMap<String, List<Food>>(32, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, List<Food>>?) = size > 40
    }

    /**
     * Name search. Tries the newer search service first (fast, forgiving), then the classic one,
     * with products sold in Sweden mixed in first. Results are cached per query.
     */
    suspend fun searchOff(q: String): List<Food> = withContext(Dispatchers.IO) {
        val key = q.trim().lowercase()
        synchronized(offCache) { offCache[key] }?.let { return@withContext it }
        coroutineScope {
            val modern = async { runCatching { searchALicious(q) }.getOrNull() }
            val sweden = async { runCatching { classic("se.openfoodfacts.org", q, 20) }.getOrNull() }
            val m = modern.await()
            val s = sweden.await()
            var all = (s.orEmpty() + m.orEmpty())
            if (all.size < 8) all = all + (runCatching { classic("world.openfoodfacts.org", q, 30) }.getOrNull()
                ?: (if (m == null && s == null) throw java.io.IOException("Open Food Facts unreachable") else emptyList()))
            val out = all.distinctBy { it.barcode ?: (it.name + it.brand).lowercase() }
            if (out.isNotEmpty()) synchronized(offCache) { offCache[key] = out }
            out
        }
    }

    private fun searchALicious(q: String): List<Food> {
        val url = "https://search.openfoodfacts.org/search?q=${enc(q)}&page_size=30&langs=en,sv&fields=$OFF_FIELDS"
        val arr = JSONObject(get(url)).optJSONArray("hits") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { offFood(it, it.optString("code")) } }
    }

    private fun classic(host: String, q: String, n: Int): List<Food> {
        val url = "https://$host/cgi/search.pl?search_terms=${enc(q)}&search_simple=1&action=process&json=1&page_size=$n&sort_by=unique_scans_n&fields=$OFF_FIELDS"
        val arr = JSONObject(get(url)).optJSONArray("products") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { offFood(it, it.optString("code")) } }
    }

    private fun JSONObject.d(k: String): Double? =
        (if (has(k) && !isNull(k)) optDouble(k).takeUnless { it.isNaN() } else null)
            ?: optString(k, "").replace(',', '.').trim().toDoubleOrNull()

    private fun JSONObject.text(k: String): String = when (val v = opt(k)) {
        is JSONArray -> (0 until v.length()).map { v.optString(it) }.firstOrNull { it.isNotBlank() } ?: ""
        is String -> v
        else -> ""
    }

    private fun offFood(p: JSONObject, code: String): Food? {
        val n = p.optJSONObject("nutriments") ?: return null
        val kcal = n.d("energy-kcal_100g") ?: n.d("energy-kj_100g")?.div(4.184) ?: n.d("energy_100g")?.div(4.184) ?: return null
        val name = listOf("product_name_sv", "product_name", "product_name_en", "generic_name")
            .map { p.text(it).trim() }.firstOrNull { it.isNotEmpty() } ?: return null
        val serving = p.d("serving_quantity")?.takeIf { it in 1.0..2000.0 }
        return Food(
            name = name, brand = p.text("brands").split(',').first().trim(),
            barcode = code.ifBlank { null },
            kcal = kcal, protein = n.d("proteins_100g") ?: 0.0, carbs = n.d("carbohydrates_100g") ?: 0.0,
            fat = n.d("fat_100g") ?: 0.0, fiber = n.d("fiber_100g"),
            servingG = serving, servingName = p.text("serving_size").takeIf { serving != null && it.isNotBlank() },
            source = FoodSource.OFF, sourceId = code.ifBlank { null },
        )
    }

    // =========================================================================================
    // Livsmedelsverket (Swedish and English names)
    // =========================================================================================

    data class LivsItem(val nummer: Int, val namn: String, val en: String? = null)

    @Volatile private var livs: List<LivsItem>? = null

    private fun livsFile(context: Context) = File(context.filesDir, "livsmedel_index_v2.json")

    private fun livsNames(sprak: Int): Map<Int, String> {
        val out = HashMap<Int, String>()
        var offset = 0
        while (true) {
            val page = JSONObject(get("$LIVS/livsmedel?offset=$offset&limit=500&sprak=$sprak"))
            val arr = page.optJSONArray("livsmedel") ?: break
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out[it.optInt("nummer")] = it.optString("namn") }
            val total = page.optJSONObject("_meta")?.optInt("totalRecords") ?: 0
            offset += arr.length()
            if (arr.length() == 0 || offset >= total || offset > 10000) break
        }
        return out
    }

    /** All names, from the phone if downloaded in the last 60 days. */
    suspend fun livsIndex(context: Context): List<LivsItem> = withContext(Dispatchers.IO) {
        livs?.let { return@withContext it }
        val f = livsFile(context)
        val cached = if (f.exists()) runCatching { parseLivs(JSONArray(f.readText())) }.getOrNull().orEmpty() else emptyList()
        if (cached.isNotEmpty()) livs = cached
        val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < 60L * 24 * 3600 * 1000
        if (cached.isNotEmpty() && fresh) return@withContext cached
        try {
            val sv = livsNames(1)
            val en = runCatching { livsNames(2) }.getOrDefault(emptyMap())
            val items = sv.map { (n, t) -> LivsItem(n, t, en[n]?.takeIf { it.isNotBlank() && !it.equals(t, true) }) }
            if (items.isNotEmpty()) {
                f.writeText(JSONArray().apply { items.forEach { put(JSONObject().put("n", it.nummer).put("t", it.namn).put("e", it.en ?: "")) } }.toString())
                livs = items
            }
            items.ifEmpty { cached }
        } catch (e: Exception) {
            if (cached.isNotEmpty()) cached else throw e
        }
    }

    private fun parseLivs(a: JSONArray) = (0 until a.length()).mapNotNull { i ->
        a.optJSONObject(i)?.let { LivsItem(it.optInt("n"), it.optString("t"), it.optString("e").ifBlank { null }) }
    }

    /** Nutrition per 100 g for one Livsmedelsverket food. */
    suspend fun livsFood(item: LivsItem, english: Boolean): Food = withContext(Dispatchers.IO) {
        val arr = retry { JSONArray(get("$LIVS/livsmedel/${item.nummer}/naringsvarden?sprak=1")) }
        val rows = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        fun find(codes: List<String>, names: List<String>, unit: String? = null): Double? =
            rows.firstOrNull { r ->
                (r.optString("euroFIRkod") in codes || names.any { n -> r.optString("namn").startsWith(n, ignoreCase = true) }) &&
                    (unit == null || r.optString("enhet").equals(unit, ignoreCase = true))
            }?.d("varde")
        Food(
            name = if (english && item.en != null) item.en else item.namn,
            kcal = find(listOf("ENERC"), listOf("Energi (kcal)", "Energi"), "kcal") ?: (find(listOf("ENERC"), listOf("Energi (kJ)"), "kJ")?.div(4.184)) ?: 0.0,
            protein = find(listOf("PROT"), listOf("Protein")) ?: 0.0,
            carbs = find(listOf("CHO", "CHOAVL"), listOf("Kolhydrater")) ?: 0.0,
            fat = find(listOf("FAT"), listOf("Fett")) ?: 0.0,
            fiber = find(listOf("FIBT"), listOf("Fiber")),
            source = FoodSource.LIVS, sourceId = item.nummer.toString(),
        )
    }

    // =========================================================================================
    // USDA FoodData Central, SR Legacy (English, generic foods)
    // =========================================================================================

    @Volatile private var usda: List<Food>? = null

    private fun usdaFile(context: Context) = File(context.filesDir, "usda_sr_legacy.json")

    fun usdaReady(context: Context) = usda != null || usdaFile(context).exists()

    /** Loads the foods from the phone, downloading and converting them the first time (about 6.7 MB). */
    suspend fun usdaIndex(context: Context, progress: (String) -> Unit = {}): List<Food> = withContext(Dispatchers.IO) {
        usda?.let { return@withContext it }
        val f = usdaFile(context)
        if (f.exists()) runCatching { parseUsda(JSONArray(f.readText())) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { usda = it; return@withContext it }
        progress("Downloading 7,800 generic foods (USDA, 6.7 MB, once)…")
        val names = HashMap<String, String>()
        val nut = HashMap<String, DoubleArray>()           // kcal, protein, carbs, fat, fiber
        val portion = HashMap<String, Pair<Double, String>>()
        val c = open(USDA_ZIP, readTimeout = 60000)
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            ZipInputStream(c.inputStream.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val file = e.name.substringAfterLast('/')
                    val r = zip.bufferedReader()
                    when (file) {
                        "food.csv" -> { progress("Reading food names…"); csv(r) { row, h -> names[row[h.getValue("fdc_id")]] = row[h.getValue("description")] } }
                        "food_nutrient.csv" -> {
                            progress("Reading nutrition…")
                            csv(r) { row, h ->
                                val slot = when (row[h.getValue("nutrient_id")]) { "1008" -> 0; "1003" -> 1; "1005" -> 2; "1004" -> 3; "1079" -> 4; else -> -1 }
                                if (slot >= 0) row[h.getValue("amount")].toDoubleOrNull()?.let { v -> nut.getOrPut(row[h.getValue("fdc_id")]) { DoubleArray(5) { Double.NaN } }[slot] = v }
                            }
                        }
                        "food_portion.csv" -> csv(r) { row, h ->
                            val id = row[h.getValue("fdc_id")]
                            if (id !in portion) {
                                val g = row.getOrNull(h["gram_weight"] ?: -1)?.toDoubleOrNull()
                                val amount = row.getOrNull(h["amount"] ?: -1)?.toDoubleOrNull()
                                val label = listOfNotNull(amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() },
                                    row.getOrNull(h["modifier"] ?: -1)?.takeIf { it.isNotBlank() } ?: row.getOrNull(h["portion_description"] ?: -1)).joinToString(" ")
                                if (g != null && g > 0) portion[id] = g to label
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
        } finally { c.disconnect() }
        val foods = names.mapNotNull { (id, name) ->
            val v = nut[id] ?: return@mapNotNull null
            if (v[0].isNaN()) return@mapNotNull null
            val p = portion[id]
            Food(
                id = "usda-$id", name = name, kcal = v[0], protein = v[1].orZero(), carbs = v[2].orZero(), fat = v[3].orZero(),
                fiber = v[4].takeUnless { it.isNaN() }, servingG = p?.first, servingName = p?.second,
                source = FoodSource.USDA, sourceId = id,
            )
        }
        if (foods.isEmpty()) throw java.io.IOException("USDA file was empty")
        f.writeText(JSONArray().apply {
            foods.forEach { x ->
                put(JSONArray().put(x.sourceId).put(x.name).put(r1(x.kcal)).put(r1(x.protein)).put(r1(x.carbs)).put(r1(x.fat))
                    .put(x.fiber?.let { r1(it) } ?: JSONObject.NULL).put(x.servingG ?: JSONObject.NULL).put(x.servingName ?: ""))
            }
        }.toString())
        usda = foods
        progress("")
        foods
    }

    private fun Double.orZero() = if (isNaN()) 0.0 else this
    private fun r1(v: Double) = Math.round(v * 10) / 10.0

    private fun parseUsda(a: JSONArray): List<Food> = (0 until a.length()).mapNotNull { i ->
        val r = a.optJSONArray(i) ?: return@mapNotNull null
        val id = r.optString(0)
        Food(
            id = "usda-$id", name = r.optString(1), kcal = r.optDouble(2), protein = r.optDouble(3), carbs = r.optDouble(4), fat = r.optDouble(5),
            fiber = if (r.isNull(6)) null else r.optDouble(6), servingG = if (r.isNull(7)) null else r.optDouble(7),
            servingName = r.optString(8).ifBlank { null }, source = FoodSource.USDA, sourceId = id,
        )
    }

    /** Minimal CSV reader: quoted fields, commas inside quotes, doubled quotes. */
    private fun csv(r: java.io.BufferedReader, row: (List<String>, Map<String, Int>) -> Unit) {
        val header = r.readLine()?.let { parseLine(it) } ?: return
        val h = header.withIndex().associate { (i, n) -> n.trim() to i }
        if (!h.containsKey("fdc_id")) return
        while (true) {
            val line = r.readLine() ?: break
            if (line.isEmpty()) continue
            val f = parseLine(line)
            if (f.size >= h.size - 1) runCatching { row(f, h) }
        }
    }

    private fun parseLine(line: String): List<String> {
        val out = ArrayList<String>(10)
        val sb = StringBuilder()
        var q = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                q && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> q = !q
                ch == ',' && !q -> { out += sb.toString(); sb.setLength(0) }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString()
        return out
    }
}
