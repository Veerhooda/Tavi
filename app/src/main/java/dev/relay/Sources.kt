package dev.relay

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.provider.CalendarContract
import android.view.*
import android.widget.*
import org.json.JSONObject

private data class Record(val title:String,val value:String,val origin:String,val detail:String,val tint:Int)
private fun Activity.present(content:LinearLayout,dark:Boolean):Dialog{
    val d=Dialog(this,if(dark)android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
    val c=if(dark)0xff08090c.toInt() else 0xfff4f5f8.toInt()
    d.setContentView(ScrollView(this).apply{setBackgroundColor(c);insets();addView(content)})
    d.show()
    return d
}
fun Activity.brief(state:JSONObject, drafts:(()->Unit)?=null, routines:(()->Unit)?=null){
    val root=col().apply{p(18,16)}
    val sheet=present(root,true)
    val orders=state.optJSONArray("orders")
    val count=orders?.length()?:0
    val orderText=(0 until count).joinToString("\n\n"){i->
        val o=orders!!.getJSONObject(i)
        "Order #${i+1}    ·    "+o.getString("merchant")+"\n"+o.getString("items").replace("|","\n")+"\n"+School.money(o.getInt("cents"))
    }.ifBlank{"No orders approved."}
    val m=LocalGoals.metrics
    val trip=state.optString("itinerary","")
    val entry=state.optJSONArray("entry")
    val latest=orders?.optJSONObject(count-1)
    val mail=latest?.optJSONObject("source")
    val linked=if(mail!=null)Record("Order #$count",School.money(latest.getInt("cents")),mail.getString("sender"),mail.getString("body"),0xff214a9b.toInt()) else null
    val inbox=School.triage(School.mail).first()
    val records=listOf(
        linked?:Record("School inbox","Supply list",inbox.sender,inbox.body,0xff193b79.toInt()),
        Record("Sample wallet",School.money(LabStore(this).balance(state)),"Order history",orderText,0xff16493e.toInt()),
        Record("Sleep score","${m.score} / 100","Sample sleep log","Restful sleep   ${m.restful} hours\nIn bed   ${m.inBed} hours\n\n"+if(state.has("miles"))"Local plan   ${state.getInt("miles")} miles" else "No adjustment saved.",0xff412d79.toInt()),
        Record("Denver trip",if(trip.isEmpty())"2 h delay" else "Sep "+trip.takeLast(8).take(2),"Sample itinerary","SFO → DEN\nStorm delay   ·   2 hours\nOriginal   ${LocalGoals.original}\nLocal itinerary   ${trip.ifEmpty{"Not opened"}}\nCalendar   ${state.optString("calendar","Not opened")}",0xff71314b.toInt()))
    fun source(r:Record){
        val page=col().apply{p(20)}
        val detail=present(page,true)
        with(page){
            row().apply{action("‹   Insights"){detail.dismiss()}}
            if(linked!=null && r===linked && mail!=null){
                label("Order source",27).isAccessibilityHeading=true
                label(r.title+"   ·   "+latest.getString("merchant")+"   ·   "+r.value,17,mint)
                label("School inbox   /   "+r.origin,16,muted).p(6,14)
                label(mail.getString("title"),21).isAccessibilityHeading=true
            }else{
                label(r.title,28);label("Sample tasks",15,mint)
            }
            label(r.detail,18).apply{background=bg(panel);p(18);setTextIsSelectable(true)}
            if(r!==linked){label("Source",20);label(r.origin,17,mint)}
        }
    }
    with(root){
        row().apply{
            label("Insights",29).apply{isAccessibilityHeading=true}.layoutParams=LinearLayout.LayoutParams(0,-2,2.2f)
            action("Close"){sheet.dismiss()}
        }
        label("Sample tasks   ·   Fictional records",15,muted)
        records.chunked(if(resources.configuration.fontScale>1.25f)1 else 2).forEach{pair->
            row().apply{
                pair.forEach{r->
                    val tile=col().apply{
                        p(9,12)
                        background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xff15171e.toInt(),r.tint)).apply{cornerRadius=dp(19).toFloat()}
                        label(r.title,15);label(r.value,21)
                        label("View source   ›",14,0xffe8f4ff.toInt())
                        contentDescription=r.title+", "+r.value+", view source"
                        isFocusable=true;setOnClickListener{source(r)}
                    }
                    addView(tile,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(4),dp(5),dp(4),dp(5))})
                }
            }
        }
        label("Sources",21)
        records.forEach{r->action(r.origin+"    ›"){source(r)}.apply{background=bg(panel,15);gravity=Gravity.CENTER_VERTICAL;p(16,10)}}
        if(entry!=null)label("Local race list   ·   "+entry.getString(4),16,mint)
        if(drafts==null || routines==null)return@with
        label("On this device",21)
        row().apply{
            action("Saved drafts · "+getSharedPreferences("saved",0).all.size){sheet.dismiss();drafts()}
            action("Routines · "+getSharedPreferences("rules",0).getStringSet("routines",emptySet()).orEmpty().size){sheet.dismiss();routines()}
        }
        for((model,file) in listOf("Nanbeige 4.3 · 3B" to "nanbeige.gguf","Whisper Small" to "whisper-small.bin"))
            label(model+if(Models.find(context,file)!=null)"   ·   Installed" else "   ·   Missing (check /sdcard/Download/Tavi/)",15,muted)
        label("Engine · "+Hardware.telemetrySummary(context),14,mint)
        label("Hardware · "+Hardware.capabilitySummary(context),14,muted)
        for(k in listOf("chat","email"))label(k.replaceFirstChar{it.uppercase()}+" style   ·   "+getSharedPreferences("rules",0).getString(k,"Professional"),15,muted)
    }
}
fun Activity.connections(){
    val root=col().apply{p(16)}
    val d=present(root,false)
    val gray=0xff505a69.toInt()
    root.row().apply{
        label("Connectors",24,ink).layoutParams=LinearLayout.LayoutParams(0,-2,2.5f)
        action("Close"){d.dismiss()}.apply{setTextColor(0xff104dbb.toInt());background=bg(Color.WHITE)}
    }
    val search=root.field("Search connectors").apply{background=bg(Color.WHITE,26);setTextColor(ink);setHintTextColor(gray)}
    val list=col();root.addView(list)
    fun render(){
        list.removeAllViews()
        fun group(title:String,names:List<String>,status:String){
            val matches=names.filter{it.contains(search.text,true)}
            if(matches.isEmpty()&&search.text.isNotEmpty())return
            list.label(title,15,gray)
            val rows=col().apply{background=bg(Color.WHITE);p(10,5)}
            if(matches.isEmpty())rows.label("None",16,gray)
            matches.forEach{name->
                rows.row().apply{
                    label(name.take(1),16,Color.WHITE).apply{
                        background=bg(when(name){"WhatsApp"->0xff107447.toInt();"Gmail"->0xffb1302b.toInt();else->0xff164fbc.toInt()},12)
                        gravity=Gravity.CENTER;layoutParams=LinearLayout.LayoutParams(dp(34),dp(34))
                    }
                    val info=col().apply{label(name,17,ink);label(status,14,gray).apply{p(6,1)}}
                    addView(info,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(7),dp(5),0,dp(8))})
                }
            }
            list.addView(rows,-1,-2)
        }
        val (ready,missing)=listOf("Gmail","WhatsApp","Calendar").partition{name->
            if(name=="Calendar")Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).resolveActivity(packageManager)!=null
            else (if(name=="Gmail")listOf("com.google.android.gm") else listOf("com.whatsapp","com.whatsapp.w4b")).any{pkg->
                Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(pkg).resolveActivity(packageManager)!=null
            }
        }
        group("Connected accounts",emptyList(),"")
        group("Available on this device",listOf("Sample tasks"),"Fictional records only")
        if(ready.isNotEmpty())group("Available for draft handoff",ready,"Opens for your review")
        if(missing.isNotEmpty())group("Unavailable",missing,"No compatible app found")
        if(list.childCount==0)list.label("No matching connectors",16,gray)
    }
    render();search.afterChange{render()}
    root.label("A draft handoff doesn’t give Tavi access to account history.",15,gray)
}
