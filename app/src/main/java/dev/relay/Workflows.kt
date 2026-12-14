package dev.relay

object Workflows {
    private val quantities=Regex("""(?:[₹$€£]\s*)?\d+(?:[.,:/-]\d+)*(?:%|\b|(?=[aApP][mM]\b))|[₹$€£]|\b[A-Za-z]+-\d+\b""")
    private val months=Regex("""(?i)\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\b""")
    private val serial=Regex("""(?i)\b[A-Z]{2,8}-[0-9A-Z]{3,16}\b""")
    private val times=Regex("""(?i)\b(?:mon(?:day)?|tue(?:sday)?|wed(?:nesday)?|thu(?:rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?|today|tomorrow|yesterday)\b|(?<=\d)\s*[ap]\.?m\b""")
    fun facts(s:String)=quantities.findAll(s).map{it.value.replace(" ","")}.toList()+
        months.findAll(s).map{it.value.take(3).lowercase()}.toList()+
        times.findAll(s).map{it.value.trim().replace(".","").take(3).lowercase()}.toList()
    fun check(src:String,out:String)=out.isNotBlank() && facts(src)==facts(out) && serials(src)==serials(out)
    // Conservative polarity and speaker checks. Block for review rather than silently changing commitments.
    private val commitment=Regex("""(?i)\b(?:i(?:[’']ll| will)|we(?:[’']ll| will)|[a-z]+(?:unga|ungi|oonga|oongi))\b|(?:ूँगा|ूँगी)""")
    private val plural=Regex("""(?i)\bwe(?:[’']ll| will)\b""")
    private val dated=Regex("""(?i)\bdated\s+\d""")
    private val negative=Regex("""(?i)\b(?:not|never|cannot|no|nahi|nahin|[a-z]+n['’]t)\b|नहीं""")
    // For same-script rewrites flag total loss of lexical anchors, even if all numbers match.
    // Translations with no shared terms need clarification rather than an unchecked handoff.
    private val word=Regex("""\b[A-Za-z]{4,}\b""")
    private val functional=setOf("with","from","that","then","they","this","will","your","have","been","please","shall","must","could","would","should","there","when","about","were","into","than","them","what","only","their","which","these","those","some","also","just","very","over")
    fun anchors(text:String)=word.findAll(text).map{it.value.lowercase()}.filterNot{it in functional || months.matches(it)}.toSet()
    fun lostTerms(src:String,out:String)=anchors(src).size>=2 && anchors(src).intersect(anchors(out)).isEmpty()
    fun semantics(src:String,out:String):String?=when{
        commitment.containsMatchIn(src)&&!commitment.containsMatchIn(out)->"Keep the speaker's first-person future commitment. The speaker will perform the action. Do not turn it into a request."
        commitment.containsMatchIn(src)&&!plural.containsMatchIn(src)&&plural.containsMatchIn(out)->"Keep the original singular speaker."
        commitment.containsMatchIn(src)&&months.containsMatchIn(src)&&!dated.containsMatchIn(src)&&dated.containsMatchIn(out)->"Preserve the date of the action. Do not introduce a document date."
        negative.containsMatchIn(src)&&!negative.containsMatchIn(out)->"Preserve the explicit negation."
        else->null
    }
    fun serials(s:String)=serial.findAll(s).map{it.value.uppercase()}.distinct().toList()
    fun visitIssue(ticket:String,scan:String):String? {
        val expected=serials(ticket);val seen=serials(scan)
        return when{
            expected.size!=1||seen.size!=1 -> "Provide exactly one serial per source, such as AC-2187."
            expected!=seen -> "Mismatch • ${expected.first()} vs ${seen.first()}. Check the label."
            else -> null
        }
    }
    fun visit(ticket:String,done:String,pending:String,office:Boolean,pendingFirst:Boolean):String {
        val d="Completed — ${done.trim()}";val p="Pending — ${pending.trim()}"
        val lines=if(office&&pendingFirst)listOf(p,d) else listOf(d,p)
        val job=Regex("""#\d+""").find(ticket)?.value.orEmpty()
        return (if(office)"Visit $job · ${serials(ticket).single()}\n" else "Hi, here’s your service update.\n")+lines.joinToString("\n")
    }
}
