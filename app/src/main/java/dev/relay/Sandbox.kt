package dev.relay

import android.content.Context
import org.json.JSONObject

data class Mail(val sender:String,val title:String,val body:String,val school:Boolean)
data class Product(val title:String,val cents:Int,val icon:String)
object School {
    val catalog=listOf(Product("Explorer backpack",3995,"🎒"),Product("Crayons, 24 count",635,"🖍"),Product("Washable glue",150,"🧴"),Product("Lunch box",875,"🍱"))
    val mail=listOf(
        Mail("Emiko Sato","Fall fundraiser starts Monday","Bring a friend to the school fair.",true),
        Mail("Joan Fernandez","1st Grade Supply List Updated","Dear families,\nPlease bring these supplies on the first day.\n• Explorer backpack\n• Crayons, 24 count\n• Washable glue\nLabel each item with your child’s name.\n\nJoan Fernandez  ·  Room 12",true),
        Mail("Ocean Wears","The September collection","See the latest styles.",false))
    fun triage(inbox:List<Mail>)=inbox.filter{it.school}.sortedByDescending{items(it).size}
    const val prompt="Help me stay on top of school emails"
    fun matches(query:String):List<Mail>{
        val terms=Regex("[a-z0-9]+").findAll(query.lowercase()).map{it.value.removeSuffix("s")}.filter{it.length>=3}.toSet()
        return triage(mail).filter{message->
            val words=Regex("[a-z0-9]+").findAll((message.sender+" "+message.title+" "+message.body).lowercase()).map{it.value.removeSuffix("s")}.toSet()
            "school" in terms || terms.intersect(words).isNotEmpty()
        }
    }
    fun items(m:Mail)=m.body.lines().filter{it.startsWith("• ")}.map{line->catalog.single{it.title==line.drop(2)}}
    fun total(items:List<Product>)=items.sumOf{it.cents}
    fun money(cents:Int)=String.format(java.util.Locale.US,"$%.2f",cents/100.0)
}
enum class Page { HOME, INBOX, LETTER, LIST, REVIEW, DENIED, RECEIPT,
    METRICS, PLAN, RACE, FORM, MANUAL, STOPPED, ENTERED,
    DELAY, OPTIONS, CALENDAR, UPDATED, KEPT }
class LabStore(context:Context,name:String="tavi.sandbox.v1"){
    private val prefs=context.getSharedPreferences(name,0)
    fun read()=JSONObject(prefs.getString("state","{}")!!)
    companion object {private val lock=Any()}
    fun change(revision:Int,next:Page,extra:(JSONObject)->Unit={}):JSONObject=synchronized(lock){
        val s=read()
        check(s.optInt("rev")==revision){"This view has changed. Review it again."}
        val current=page(s)
        if(next!=Page.HOME)when(current){
            Page.HOME->require(next in listOf(Page.INBOX,Page.METRICS,Page.DELAY))
            Page.INBOX->require(next==Page.LETTER)
            Page.LETTER->require(next==Page.LIST)
            Page.LIST->require(next==Page.REVIEW)
            Page.REVIEW->require(next==Page.DENIED || next==Page.RECEIPT)
            Page.DENIED->require(next==Page.REVIEW)
            Page.METRICS->require(next==Page.PLAN)
            Page.PLAN->require(next==Page.RACE)
            Page.RACE,Page.STOPPED->require(next==Page.FORM)
            Page.FORM->require(next in listOf(Page.MANUAL,Page.STOPPED,Page.ENTERED))
            Page.MANUAL->require(next==Page.ENTERED || next==Page.STOPPED)
            Page.DELAY->require(next in listOf(Page.OPTIONS,Page.KEPT))
            Page.OPTIONS->require(next in listOf(Page.CALENDAR,Page.KEPT))
            Page.CALENDAR->require(next in listOf(Page.UPDATED,Page.KEPT))
            else->error("Return to goals first")
        }
        extra(s)
        LocalGoals.mutate(s,next)
        when(next){
            Page.INBOX->{
                val ids=School.matches(s.optString("prompt",School.prompt)).map{School.mail.indexOf(it)}
                s.put("matches",org.json.JSONArray(ids)).put("focus",ids.firstOrNull()?:-1)
            }
            Page.LIST->s.put("cart",School.items(School.mail[s.getInt("focus")]).joinToString("|"){it.title})
            Page.REVIEW->{
                val items=cart(s)
                require(items.isNotEmpty())
                s.put("quote",quote(items))
            }
            Page.RECEIPT->{
                check(current==Page.REVIEW)
                val items=cart(s)
                check(items.isNotEmpty() && s.getString("quote")==quote(items))
                val amount=School.total(items)
                check(balance(s)>=amount){"Test wallet has insufficient funds."}
                s.put("balance",balance(s)-amount)
                val mail=School.mail[s.getInt("focus")]
                check(School.items(mail)==items)
                val source=JSONObject().put("sender",mail.sender).put("title",mail.title).put("body",mail.body)
                s.append("orders",JSONObject().put("source",source).put("merchant","Home Store").put("items",s.getString("cart")).put("cents",amount))
                s.remove("quote");s.remove("cart")
            }
            Page.DENIED->s.remove("quote")
            Page.HOME->{s.remove("quote");s.remove("cart");s.remove("prompt");s.remove("matches")}
            else->Unit
        }
        s.put("page",next.name).put("rev",revision+1)
        s.append("events",next.name)
        check(prefs.edit().putString("state",s.toString()).commit()){"Could not save sandbox"}
        s
    }
    fun page(s:JSONObject)=Page.valueOf(s.optString("page","HOME"))
    fun balance(s:JSONObject)=s.optInt("balance",10000)
    fun cart(s:JSONObject)=s.getString("cart").split("|").map{name->School.catalog.single{it.title==name}}
    private fun quote(items:List<Product>)="Home Store|"+items.joinToString("|"){it.title+":"+it.cents}
}
