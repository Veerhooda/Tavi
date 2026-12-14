package dev.relay

import org.json.JSONObject
import java.time.*

object LocalGoals {
    data class Sleep(val score:Int,val restful:Double,val inBed:Double){
        fun distance()=if(score<80 || restful<7)2 else 4
    }
    val metrics=Sleep(78,6.5,7.2)
    val profile=linkedMapOf("Full name" to "Rachel Smith","Email" to "rachel@example.invalid","Age on race day" to "27","Phone" to "212-555-0173","Event" to "10K","Finish estimate" to "1:45")
    fun validate(fields:List<String>){
        require(fields.size==6 && fields.all{it.isNotBlank() && it.length<=64}){"Complete all six fields"}
        require(fields[1].endsWith("@example.invalid") && fields[2].toIntOrNull() in 18..99 && fields[3]==profile["Phone"]){"Use the fictional email domain and phone only"}
        require(fields[4] in listOf("5K","10K") && Regex("""\d:[0-5]\d""").matches(fields[5])){"Choose 5K or 10K and use H:MM"}
    }
    data class Flight(val route:String,val depart:LocalDateTime,val available:Boolean)
    val original=LocalDateTime.of(2027,9,17,14,15)
    val options=listOf(Flight("SFO → DEN",original.plusDays(1),false),Flight("SFO → DEN",original.plusDays(2),true),Flight("SFO → LAX",original.plusHours(4),true))
    fun alternate()=options.filter{it.available && it.route=="SFO → DEN" && it.depart>original.plusHours(2)}.minBy{it.depart}
    fun mutate(s:JSONObject,next:Page){
        when(next){
            Page.PLAN->s.put("miles",metrics.distance())
            Page.ENTERED->{
                val values=s.getJSONArray("fields")
                validate(List(values.length()){values.getString(it)})
                s.put("entry",values);s.remove("fields")
            }
            Page.STOPPED->s.remove("fields")
            Page.DELAY->{
                check(!s.has("revised")){"The local trip is already updated"}
                s.put("itinerary",original.toString()).put("calendar",original.toString())
            }
            Page.OPTIONS->s.put("candidate",alternate().depart.toString())
            Page.CALENDAR->s.put("approved",s.getString("candidate"))
            Page.UPDATED->{
                val target=s.getString("approved")
                check(target==alternate().depart.toString() && s.getString("candidate")==target)
                check(s.getString("itinerary")==original.toString() && s.getString("calendar")==original.toString())
                s.put("calendar",target).put("itinerary",target).put("revised",true)
            }
            Page.HOME,Page.KEPT->{s.remove("candidate");s.remove("approved");s.remove("fields")}
            else->Unit
        }
    }
}
