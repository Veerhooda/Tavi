package dev.relay

import java.time.*
import java.time.temporal.TemporalAdjusters

/** Prefill only explicit local times. Ask the user to set ambiguous dates in Calendar. */
object Schedule {
    private val day=Regex("""(?i)\b(today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday|\d{4}-\d\d-\d\d)\b""")
    private val time=Regex("""(?i)\b(1[0-2]|[1-9])(?::([0-5]\d))?\s*([ap])\.?m\b""")
    private val ambiguous=Regex("""(?i)\b(next|last|until|every|from|instead|cancel\w*|not|utc|gmt|[a-z]{1,2}[ds]t|jan\w*|feb\w*|mar(?:ch)?|apr\w*|may|jun\w*|jul\w*|aug\w*|sep\w*|oct\w*|nov\w*|dec\w*)\b|\d/\d|\d\s*[-–]\s*\d\s*[ap]m""")
    fun start(text:String,now:ZonedDateTime=ZonedDateTime.now()):Long?{
        if(ambiguous.containsMatchIn(text))return null
        val d=day.findAll(text).singleOrNull()?.value?.lowercase()?:return null
        val (h,m,period)=time.findAll(text).singleOrNull()?.destructured?:return null
        val today=now.toLocalDate()
        val date=when(d){
            "today"->today
            "tomorrow"->today.plusDays(1)
            else->if(d.first().isDigit())runCatching{LocalDate.parse(d)}.getOrNull()?:return null
                else today.with(TemporalAdjusters.nextOrSame(DayOfWeek.valueOf(d.uppercase())))
        }
        val hour=h.toInt()%12+if(period.equals("p",true))12 else 0
        val local=date.atTime(hour,m.toIntOrNull()?:0)
        val offset=now.zone.rules.getValidOffsets(local).singleOrNull()?:return null
        return local.toInstant(offset).takeIf{it.isAfter(now.toInstant())}?.toEpochMilli()
    }
}
