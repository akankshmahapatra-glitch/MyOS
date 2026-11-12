package se.myos.app.logic

import java.text.Normalizer
import kotlin.math.ceil
import kotlin.math.min

/**
 * Loose, typo-tolerant search for food names.
 * - Ignores case, accents and punctuation ("kycklingfile" finds "Kycklingfilé").
 * - Matches word starts while you type ("chick bre" finds "Chicken, breast").
 * - Forgives typos: 1 wrong letter in words of 4-6 letters, 2 in longer ones ("chiken", "brocoli", "yoghrt").
 * - Doesn't need every word to match; results with more matching words rank higher.
 */
object Fuzzy {

    private val marks = Regex("\\p{M}+")
    private val nonWord = Regex("[^a-z0-9]+")

    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(marks, "").replace(nonWord, " ").trim()

    fun tokens(s: String): List<String> = norm(s).split(' ').filter { it.isNotEmpty() }

    class Entry<T>(val item: T, val tokens: List<String>)

    fun <T> index(items: List<T>, text: (T) -> String): List<Entry<T>> = items.map { Entry(it, tokens(text(it))) }

    private fun allowed(len: Int) = when { len <= 3 -> 0; len <= 6 -> 1; else -> 2 }

    /** Optimal string alignment distance (adjacent swaps count as one), stopping early past [max]. */
    fun dist(a: String, b: String, max: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > max) return max + 1
        val n = a.length; val m = b.length
        var prev2 = IntArray(m + 1); var prev = IntArray(m + 1) { it }; var cur = IntArray(m + 1)
        for (i in 1..n) {
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = min(min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = min(v, prev2[j - 2] + 1)
                cur[j] = v
                if (v < rowMin) rowMin = v
            }
            if (rowMin > max) return max + 1
            val t = prev2; prev2 = prev; prev = cur; cur = t
        }
        return prev[m]
    }

    /** How well one typed word matches one word of a name, 0 = not at all. */
    private fun tokenScore(q: String, t: String): Double {
        if (q == t) return 3.0
        if (q.length >= 2 && t.startsWith(q)) return 2.5
        if (q.length >= 4 && t.contains(q)) return 1.7
        val a = allowed(q.length)
        if (a == 0) return 0.0
        val d = dist(q, t, a)
        if (d <= a) return 2.1 - 0.6 * d
        // typo in a word that's still being typed: compare with the start of the longer word
        if (t.length > q.length) {
            val d2 = dist(q, t.substring(0, q.length), a)
            if (d2 <= a) return 1.8 - 0.6 * d2
        }
        // Swedish compounds: "kyckling" inside "kycklingfilé" with a typo
        if (q.length >= 6 && t.length > q.length + 2) {
            for (start in 1..(t.length - q.length)) {
                if (dist(q, t.substring(start, start + q.length), 1) <= 1) return 1.2
            }
        }
        return 0.0
    }

    fun <T> score(e: Entry<T>, q: List<String>): Double {
        if (q.isEmpty() || e.tokens.isEmpty()) return 0.0
        var sum = 0.0
        var matched = 0
        q.forEach { qt ->
            var best = 0.0
            for (t in e.tokens) { val s = tokenScore(qt, t); if (s > best) best = s; if (best >= 3.0) break }
            if (best > 0) { matched++; sum += best }
        }
        val need = maxOf(1, ceil(q.size * 0.5).toInt())
        if (matched < need) return 0.0
        var s = sum
        if (matched == q.size) s += 2.0
        if (tokenScore(q.first(), e.tokens.first()) > 0) s += 1.0   // name starts with what you typed
        s -= 0.06 * e.tokens.size + 0.004 * e.tokens.sumOf { it.length }   // shorter, more basic names first
        return s
    }

    fun <T> search(entries: List<Entry<T>>, query: String, limit: Int = 25): List<Pair<T, Double>> {
        val q = tokens(query)
        if (q.isEmpty()) return emptyList()
        return entries.asSequence().map { it.item to score(it, q) }.filter { it.second > 0 }
            .sortedByDescending { it.second }.take(limit).toList()
    }

    /** Swaps misspelled words for the closest known word, e.g. "chiken brest" → "chicken breast". */
    fun correct(query: String, vocab: Set<String>): String {
        if (vocab.isEmpty()) return norm(query)
        return tokens(query).joinToString(" ") { w ->
            if (w.length < 4 || w in vocab) w
            else {
                val a = allowed(w.length)
                var best: String? = null; var bd = a + 1
                for (v in vocab) {
                    if (kotlin.math.abs(v.length - w.length) > a) continue
                    val d = dist(w, v, a)
                    if (d < bd || (d == bd && best != null && v.length < best.length)) { bd = d; best = v }
                }
                best ?: w
            }
        }
    }
}
