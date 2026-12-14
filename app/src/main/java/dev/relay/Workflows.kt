package dev.relay

object Workflows {
    private val quantities = Regex("""(?:[₹$€£]\s*)?\d+(?:[.,:/-]\d+)*(?:%|\b|(?=[aApP][mM]\b))|[₹$€£]|\b[A-Za-z]+-\d+\b""")
    private val nonMayMonths = Regex("""(?i)\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\b""")
    private val mayDate = Regex("""(?i)(?:\b\d{1,2}(?:st|nd|rd|th)?\s+may\b|\bmay\s+\d{1,4}\b|\b(?:in|on|by|from|until|since|before|after)\s+may\b)""")
    private val mayCap = Regex("""\bMay\b(?!\s+(?:I|we|you|he|she|they|it|be|have|not)\b)""")
    private val serial = Regex("""(?i)\b[A-Z]{2,8}-[0-9A-Z]{3,16}\b""")
    private val weekAndMeridiem = Regex("""(?i)\b(?:mon(?:day)?|tue(?:sday)?|wed(?:nesday)?|thu(?:rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?)\b|(?<=\d)\s*[ap]\.?m\b""")
    private val relativeDay = Regex("""(?i)\b(?:today|tomorrow|yesterday)\b""")

    private val hinglishCue = Regex("""(?i)\b(?:kal|aaj|parso|nahi|nahin|hai|hain|hoga|hogi|bhej|bhejunga|bhejungi|karunga|karungi|dunga|dungi|hoon|tak|mein|kripya|abhi|baaki|saaf|kiya)\b|[\u0900-\u097F]""")

    fun looksHinglish(s: String): Boolean = hinglishCue.containsMatchIn(s)

    private fun normalizeQuantity(raw: String): String {
        val compact = raw.replace(" ", "")
        // Normalize thousand separators like ₹15,700 -> ₹15700 while preserving decimals and ranges.
        val noComma = compact.replace(Regex("""(?<=\d),(?=\d{3}\b)"""), "")
        return noComma.replace(Regex("""^(\d+):00$"""), "$1")
    }

    private fun extractMonths(s: String): List<String> {
        val hits = mutableListOf<Pair<Int, String>>()
        nonMayMonths.findAll(s).forEach { hits += it.range.first to it.value.take(3).lowercase() }
        val mayPositions = mutableSetOf<Int>()
        mayDate.findAll(s).forEach { m ->
            Regex("""(?i)\bmay\b""").findAll(m.value).forEach { sub ->
                mayPositions += m.range.first + sub.range.first
            }
        }
        mayCap.findAll(s).forEach { mayPositions += it.range.first }
        mayPositions.forEach { pos -> hits += pos to "may" }
        return hits.sortedBy { it.first }.map { it.second }
    }

    fun facts(s: String, includeRelativeDays: Boolean = true): List<String> {
        val pre = s.replace(Regex("""(?i)\b(\d{1,2}):00(?=\s*[ap]\.?m\b)"""), "$1")
        val q = quantities.findAll(pre).map { normalizeQuantity(it.value) }.toList()
        val m = extractMonths(pre)
        val t = weekAndMeridiem.findAll(pre).map { it.value.trim().replace(".", "").take(3).lowercase() }.toList()
        val r = if (includeRelativeDays) relativeDay.findAll(pre).map { it.value.take(3).lowercase() }.toList() else emptyList()
        return q + m + t + r
    }

    fun check(src: String, out: String, crossLanguage: Boolean = false): Boolean {
        if (out.isBlank()) return false
        val includeRel = !crossLanguage && (looksHinglish(src) == looksHinglish(out))
        return facts(src, includeRel).sorted() == facts(out, includeRel).sorted() &&
            serials(src) == serials(out)
    }

    // Conservative polarity and speaker checks. Block for review rather than silently changing commitments.
    private val commitment = Regex("""(?i)\b(?:i(?:[’']ll|\s+will|\s+won['’]t)|we(?:[’']ll|\s+will|\s+won['’]t)|[a-z]+(?:unga|ungi|oonga|oongi))\b|(?:ूँगा|ूँगी)""")
    private val nonNegationNo = Regex("""(?i)\b(?:no\s+(?:problem|worries|issue|issues|doubt|wonder)|(?:room|order|serial|job|ticket|phone|ref|reference|account|invoice|bill|flat|house|door|gate|seat|plot|model|item|lot|id)\s+no\.?)\b""")
    private val negative = Regex("""(?i)\b(?:not|never|cannot|no|nahi|nahin|[a-z]+n['’]t)\b|नहीं""")

    private fun hasNegation(s: String) = negative.containsMatchIn(nonNegationNo.replace(s, " "))

    // For same-script rewrites flag total loss of lexical anchors, even if all numbers match.
    private val word = Regex("""\b[A-Za-z]{4,}\b""")
    private val functional = setOf("with", "from", "that", "then", "they", "this", "will", "your", "have", "been", "please", "shall", "must", "could", "would", "should", "there", "when", "about", "were", "into", "than", "them", "what", "only", "their", "which", "these", "those", "some", "also", "just", "very", "over")

    fun anchors(text: String) = word.findAll(text).map { it.value.lowercase() }.filterNot { it in functional || nonMayMonths.matches(it) }.toSet()

    fun lostTerms(src: String, out: String, crossLanguage: Boolean = false): Boolean {
        if (crossLanguage || looksHinglish(src) != looksHinglish(out)) return false
        val a = anchors(src)
        return a.size >= 2 && a.intersect(anchors(out)).isEmpty()
    }

    fun semantics(src: String, out: String): String? = when {
        commitment.containsMatchIn(src) && !commitment.containsMatchIn(out) ->
            "Keep the speaker's first-person future commitment. The speaker will perform the action. Do not turn it into a request."
        hasNegation(src) && !hasNegation(out) ->
            "Preserve the explicit negation."
        else -> null
    }

    fun serials(s: String) = serial.findAll(s).map { it.value.uppercase() }.distinct().toList()

    fun visitIssue(ticket: String, scan: String): String? {
        val expected = serials(ticket)
        val seen = serials(scan)
        return when {
            expected.size != 1 || seen.size != 1 -> "Provide exactly one serial per source, such as AC-2187."
            expected != seen -> "Mismatch • ${expected.first()} vs ${seen.first()}. Check the label."
            else -> null
        }
    }

    fun visit(ticket: String, done: String, pending: String, office: Boolean, pendingFirst: Boolean): String {
        val d = "Completed — ${done.trim()}"
        val p = "Pending — ${pending.trim()}"
        val lines = if (office && pendingFirst) listOf(p, d) else listOf(d, p)
        val job = Regex("""#\d+""").find(ticket)?.value.orEmpty()
        val prefix = if (job.isNotBlank()) "Visit $job" else "Visit"
        return (if (office) "$prefix · ${serials(ticket).single()}\n" else "Hi, here’s your service update.\n") + lines.joinToString("\n")
    }
}
