package dev.relay

/** Promote explicit inline edits into the same source-checked path as attached text. */
internal object DraftInput {
    private val noSave=Regex("""(?i)\b(?:(?:no|without)\b[^.!?\n]{0,60}\b(?:saving|saved tasks)|(?:do not|don't|never) save|draft only|no (?:tools or )?actions)\b""")
    fun previewOnly(text:String)=noSave.containsMatchIn(text)
    private val inline=Regex("""(?is)(?:^|[.!?]\s+)(?:please\s+)?((?:rewrite|polish|rephrase)\b[^:\n]{0,120}):\s*(.+)""")
    private val change=Regex("""(?i)\b(?:make|rewrite|polish|rephrase)\s+(?:it|that|this|the (?:message|draft))\b""")
    private val total=Regex("""(?i)\s*(?:,?\s+and\s+|[.,]\s*)add (?:the )?total for (\d{1,8}) ([\p{L} -]{1,36}?) at ([₹$€£])([0-9]{1,9}(?:\.\d{1,2})?) each(?: (?:as|on) a separate line)?[.!]?$""")
    private val format=Regex("""(?i)\b(?:short|shorter|concise|warmer|friendly|formal|polite|professional|whatsapp|email|clearer|briefer)\b""")
    private fun target(s:String)=when{
        s.contains("WhatsApp",true)->Tool.whatsapp
        s.contains("email",true)->Tool.email
        else->Tool.rewrite
    }
    data class Edit(val request:Request,val line:String?=null)
    private const val CLOCK="""(?:1[0-2]|[1-9])(?::[0-5]\d)?\s*[ap]m"""
    private val move=Regex("""(?i)\b(?:move|shift|reschedule) (?:it|that) to ($CLOCK)\b""")
    private val time=Regex("""(?i)\b$CLOCK\b""")
    private val event=Regex("""(?i)^([\p{L} \d'-]{2,70}?)\s+[—–-]\s+(room [\w-]+),\s+(\d{1,2} [a-z]+) at ($CLOCK)$""")

    private val eventInRequest = Regex(
        """(?i)\b(?:for|schedule|plan) (?:a |an |the )?([\p{L} \d'-]{2,70}?) in (room [\w-]+) on (\d{1,2} [a-z]+) at ($CLOCK)\b"""
    )

    // A checklist may repeat the event details in a step instead of a title.
    // Require a single consistent event across both turns.
    fun eventDrafts(r:Request):Proposal?{
        val text=r.instruction
        if(r.forced!=null || r.source.isNotBlank() || !text.contains("calendar entry",true) ||
            !text.contains("draft",true) || !text.contains("email",true))return null
        val newTime=move.findAll(text).singleOrNull()?.groupValues?.get(1)?:return null
        if(Workflows.facts(text)!=Workflows.facts(newTime))return null
        val last=r.previous.substringAfterLast("\nTavi: ","").trim()
        val user=r.previous.substringBeforeLast("\nTavi: ").substringAfterLast("User: ")
        if(time.findAll(last).count()!=1 || time.findAll(user).count()!=1)return null
        val heading=last.lineSequence().first().trim('*',' ')
        val namedEvent = event.matchEntire(heading)
        val details = namedEvent ?: eventInRequest.findAll(user).singleOrNull() ?: return null
        val (name,room,date,oldTime) = details.destructured
        if (listOf(room, date, oldTime).any { !last.contains(it, true) }) return null
        val title=name.replace(Regex("""(?i)\s+checklist$"""),"").trim()
        if(listOf(title,room,date,oldTime).any{!user.contains(it,true)})return null
        if(runCatching{java.time.MonthDay.parse(date,java.time.format.DateTimeFormatterBuilder()
            .parseCaseInsensitive().appendPattern("d MMMM").toFormatter(java.util.Locale.ENGLISH))}.isFailure)return null
        val calendar="$title\n$date at $newTime · $room"
        val email="Hi everyone, $title has moved to $newTime on $date. We’ll meet in $room as planned."
        val content="Calendar entry\n$calendar\n\nEmail\n$email"
        return Proposal(Tool.answer,content,listOf("reschedule preview"),content)
    }

    fun sections(text:String):List<String>?{
        if(!text.startsWith("Calendar entry\n"))return null
        return text.removePrefix("Calendar entry\n").split("\n\nEmail\n")
            .takeIf{it.size==2 && it.none(String::isBlank)}
    }

    fun extract(r:Request):Edit?{
        if(r.source.isNotBlank() || r.forced!=null)return null
        val text=r.instruction.trim()
        inline.find(text)?.let{
            val (command,body)=it.destructured
            if(body.isBlank() || command.contains("translate",true))return null
            val language=if(command.contains("Hinglish",true))"" else " Use clear English unless another language was requested."
            return Edit(r.copy(instruction=command+". Return only the finished text.$language",
                source=body.trim(),forced=target(command),previous=""))
        }
        val start=change.find(text)?:return null
        val previous=r.previous.substringAfterLast("\nTavi: ","").trim()
        if(previous.isEmpty() || previous.startsWith("{"))return null
        val edit=text.substring(start.range.first)
        val prices=total.find(edit)
        val command=prices?.let{edit.substring(0,it.range.first)}?:edit
        if(!format.containsMatchIn(command) || command.any{it.isDigit()})return null
        val extra=prices?.let{
            val (quantity,items,currency,price)=it.destructured
            val sum=quantity.toBigDecimal().multiply(price.toBigDecimal()).stripTrailingZeros()
            val display=java.text.DecimalFormat(if(price.contains('.'))"#,##0.00" else "#,##0",java.text.DecimalFormatSymbols(java.util.Locale.US)).format(sum)
            "$quantity $items × $currency$price = $currency$display"
        }
        return Edit(r.copy(instruction="$command. Keep the same speaker, facts and dates. Return only the message.",
            source=previous,previous="",forced=target(command)),extra)
    }
}
