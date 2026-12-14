package dev.relay

import android.app.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import org.json.JSONObject
import dev.relay.Page.*

class SandboxActivity:Activity(){
    private val db by lazy{LabStore(this,if(intent.getBooleanExtra("isTest",false))"lab.test" else "tavi.sandbox.v1")}
    private val blue=taviBlue
    private val gray=taviGray
    private val fog=taviSoft
    private val ice=taviIce
    private lateinit var surface:LinearLayout
    private lateinit var feed:LinearLayout
    private lateinit var scroll:ScrollView
    private lateinit var state:JSONObject
    private var generation=0
    private var backCallback:Any?=null
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        surface=col().apply{insets();background=sky()}
        setContentView(surface)
        draw(db.read())
        if(Build.VERSION.SDK_INT>=33){
            val cb=android.window.OnBackInvokedCallback{
                if(db.page(state)!=HOME)go(HOME) else finish()
            }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,cb)
            backCallback=cb
        }
    }
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed(){
        if(db.page(state)!=HOME)go(HOME) else super.onBackPressed()
    }
    private fun go(next:Page,extra:(JSONObject)->Unit={}){
        runCatching{db.change(state.optInt("rev"),next,extra)}.fold({draw(it)},{msg(it.message?:"Try again");draw(db.read())})
    }
    private fun LinearLayout.line(s:String,n:Int=16,color:Int=ink,bold:Boolean=false)=label(s,n,color).apply{
        if(bold)typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        p(6,5)
    }
    private fun LinearLayout.key(s:String,main:Boolean=false,fn:()->Unit):TextView{
        val token=generation
        return action(s,main){if(generation==token)fn()}.apply{
            background=bg(if(main)blue else fog,26)
            typeface=Typeface.create("sans-serif-medium",0)
            setTextColor(if(main)Color.WHITE else ink);textSize=16f
        }
    }
    private fun LinearLayout.card(color:Int=Color.WHITE,build:LinearLayout.()->Unit):LinearLayout{
        val v=col().apply{p(12);background=bg(color,23);if(color==Color.WHITE){lift()};build()}
        addView(v,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(3),dp(7),dp(3),dp(7))})
        return v
    }
    private fun LinearLayout.chat(s:String,user:Boolean=false){
        line(s,17).apply{
            p(14,11);background=bg(if(user)ice else fog,20)
            maxWidth=resources.displayMetrics.widthPixels-dp(91)
            layoutParams=LinearLayout.LayoutParams(-2,-2).apply{gravity=if(user)Gravity.END else Gravity.START;setMargins(dp(3),dp(7),dp(3),dp(7))}
        }
    }
    private fun LinearLayout.badge(text:String,tint:Int,diameter:Int=40,sz:Int=19){
        line(text,sz,blue,true).apply{
            gravity=Gravity.CENTER;p(0)
            background=bg(tint,diameter/3)
            layoutParams=LinearLayout.LayoutParams(dp(diameter),dp(diameter)).apply{setMargins(0,dp(4),dp(7),dp(4))}
        }
    }
    private fun LinearLayout.products(items:List<Product>){
        items.forEachIndexed{i,item->row().apply{
            badge(item.icon,intArrayOf(0xffffeee5.toInt(),0xffe6f0ff.toInt(),0xffe4f7ef.toInt())[i%3],38,20)
            line(item.title,15,ink,true).layoutParams=LinearLayout.LayoutParams(0,-2,1f)
            line(School.money(item.cents),15,ink,true)
        }}
    }
    private val roomyText get()=resources.configuration.fontScale>1.12f || resources.configuration.screenWidthDp<370
    private fun LinearLayout.ticket(){
        card{
            row().apply{
                line("Flight to Denver",17,ink,true).layoutParams=LinearLayout.LayoutParams(0,-2,1f)
                line("2 h delay",14,0xffa12746.toInt(),true).apply{background=bg(0xffffe5eb.toInt(),18);p(12,6)}
            }
            row().apply{
                line("SFO",29,ink,true)
                line("·····   ✈   ·····",18,blue).apply{gravity=Gravity.CENTER;layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
                line("DEN",29,ink,true)
            }
            line(if(roomyText)"17 Sep   ·   2:15 PM → 5:45 PM" else "17 Sep     ·     2:15 PM  →  5:45 PM",16)
            line("Sample airline alert",14,gray)
        }
    }
    private fun activity(){
        val s=db.read()
        val history=s.optJSONArray("events")
        val log=col().apply{
            p(18);background=bg(ink,24);label("Activity",24)
            label("Sample wallet   "+School.money(db.balance(s)),16,mint)
            val orders=s.optJSONArray("orders")
            repeat(orders?.length()?:0){i->
                val o=orders!!.getJSONObject(i)
                label("Order #"+(i+1)+"   ·   "+School.money(o.getInt("cents"))+"\n"+o.getString("items").replace("|",", "),15)
            }
            repeat(history?.length()?:0){i->label("✓   "+history!!.getString(i).lowercase().replace('_',' '),15,muted)}
        }
        AlertDialog.Builder(this).setView(ScrollView(this).apply{addView(log)}).setPositiveButton("Close",null).show()
    }
    private fun draw(s:JSONObject){
        generation++;clearWeb();state=s
        formBar?.let{surface.removeView(it)}
        formBar=null
        val page=db.page(s)
        if(surface.childCount>0){
            surface.removeView(scroll)
            val back=(surface.getChildAt(0) as LinearLayout).getChildAt(0) as TextView
            back.text=if(page==HOME)"Back" else "Goals"
        }else{
        val bar=surface.row().apply{p(12,6)}
        bar.action(if(page==HOME)"Back" else "Goals"){if(db.page(state)==HOME)finish() else go(HOME)}.apply{background=bg(fog,26);setTextColor(ink);textSize=16f}
        val center=col().apply{
            gravity=Gravity.CENTER
            addView(Orb(context),dp(62),dp(62))
            line("Tavi",16,ink,true).apply{gravity=Gravity.CENTER;p(1)}
            setOnClickListener{activity()}
        }
        bar.addView(center,LinearLayout.LayoutParams(0,-2,1.25f))
        bar.action("Activity"){activity()}.apply{background=bg(fog,26);setTextColor(ink);textSize=16f}
        surface.line("Sample tasks   ·   On this device",12,gray,true).gravity=Gravity.CENTER
        }
        feed=col().apply{p(15,8)}
        scroll=ScrollView(this).apply{isVerticalScrollBarEnabled=false;addView(feed)}
        surface.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        with(feed){
            when(page){
                HOME->{
                    addView(Space(context),1,dp(22))
                    line("School inbox",20,ink,true).gravity=Gravity.CENTER
                    line("Tap + to start a search.",15,gray).gravity=Gravity.CENTER
                    val owner=generation
                    addView(InboxComposer(context){request->
                        if(owner==generation)go(INBOX){it.put("prompt",request)}
                    },LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(3),dp(17),dp(3),dp(24))})
                    card{row().apply{badge("☾",ice);line("Training plan",20,ink,true)};key("Review training"){go(METRICS)}}
                    card{row().apply{badge("✈",ice);line("Denver trip",20,ink,true)}
                        if(s.optBoolean("revised"))key("View local calendar"){
                            val calendar=TravelMonth(context,java.time.LocalDateTime.parse(s.getString("calendar")),null)
                            AlertDialog.Builder(context,android.R.style.Theme_Material_Light_Dialog_Alert).setView(ScrollView(context).apply{addView(calendar)}).setPositiveButton("Close",null).show()
                        }
                        else key("View delay"){go(DELAY)}}
                }
                INBOX->{
                    chat(s.optString("prompt",School.prompt),true)
                    line("School inbox",24,ink,true)
                    val focused=School.matches(s.optString("prompt",School.prompt))
                    line("${focused.size} ${if(focused.size==1)"match" else "matches"}   ·   Fictional messages",15,gray)
                    focused.forEach{mail->
                        card{
                            row().apply{
                                badge(mail.sender.split(" ").joinToString(""){it.take(1)},if(mail==focused.first())ice else 0xffeeebff.toInt(),40,14)
                                val details=col().apply{line(mail.sender,14,gray);line(mail.title,16,ink,true)}
                                addView(details,LinearLayout.LayoutParams(0,-2,1f))
                            }
                            if(mail==focused.first() && School.items(mail).isNotEmpty())key("Open supply list",true){go(LETTER)}
                            else key("Read message"){AlertDialog.Builder(context).setTitle(mail.title).setMessage(mail.body).setPositiveButton("Close",null).show()}
                        }
                    }
                    key("Search again"){go(HOME)}
                }
                LETTER->{
                    val m=School.mail[s.getInt("focus")]
                    card(Color.WHITE){
                        line(m.sender+"   ·   2:18 PM",14,gray)
                        line(m.title,21,ink,true)
                        line(m.body,17).setLineSpacing(dp(4).toFloat(),1f)
                    }
                    key("Find matching items",true){go(LIST)}
                }
                LIST->{
                    val items=db.cart(s)
                    chat("Joan listed ${items.size} supplies. I found all three at Home Store.")
                    card{
                        line("Home Store",21,ink,true)
                        products(items)
                        line("Source   ·   1st Grade Supply List",14,blue).setOnClickListener{source()}
                    }
                    key("Review order",true){go(REVIEW)}
                }
                REVIEW->{
                    val items=db.cart(s)
                    val funded=db.balance(s)>=School.total(items)
                    chat(if(funded)"Save this order?" else "Not enough test funds for this order.")
                    card{
                        line("Home Store",22,ink,true)
                        line("Saved on this device. No payment.",16,gray)
                        products(items)
                        if(funded)line((if(roomyText)"Sample wallet\n" else "Sample wallet   ·   ")+School.money(db.balance(s))+" → "+School.money(db.balance(s)-School.total(items)),16,ink,true)
                        row().apply{
                            line("Total",17).layoutParams=LinearLayout.LayoutParams(0,-2,1f)
                            line(School.money(School.total(items)),21,ink,true)
                        }
                        row().apply{key("Cancel"){go(DENIED)};if(funded)key("Save order",true){go(RECEIPT)}}
                    }
                    key("View source email"){source()}
                }
                DENIED,RECEIPT->{
                    val ok=page==RECEIPT
                    val orders=s.optJSONArray("orders")
                    line(if(ok)"✓  Order saved" else "Order cancelled",30,if(ok)blue else ink,true)
                    chat(if(ok)"Order #${orders!!.length()}   ·   No purchase made." else "No order was created. Your test wallet is unchanged.")
                    card{
                        if(ok){
                            val order=orders!!.getJSONObject(orders.length()-1)
                            line(order.getString("merchant")+"   ·   "+School.money(order.getInt("cents")),19,ink,true)
                            line(order.getString("items").replace("|","\n"))
                        }
                        line("Wallet balance   "+School.money(db.balance(s)),17,blue)
                        line("Local orders   ·   ${orders?.length()?:0}",15,gray)
                    }
                    if(!ok)key("Review again",true){go(REVIEW)}
                    else key("Open Insights",true){brief(db.read())}
                    key("View activity"){activity()}
                }
                METRICS,PLAN->{
                    val m=LocalGoals.metrics
                    line("Last night’s sleep",22,ink,true)
                    card{
                        line("☾    Sleep log",15,gray,true)

                        row().apply{
                            listOf("Sleep score" to "${m.score}/100","Restful" to "${m.restful} h","In bed" to "${m.inBed} h").forEach{(k,v)->
                                val tile=col().apply{line(k,14,gray);line(v,21,ink,true)}
                                addView(tile,LinearLayout.LayoutParams(0,-2,1f))
                            }
                        }
                    }
                    line("Today’s run",20,ink,true)
                    card{
                        if(page==PLAN)line("✓   Plan updated",15,ink,true).apply{background=bg(0xffffed99.toInt(),9);p(8)}
                        line(if(page==PLAN)"🏃    Easy ${s.getInt("miles")}-mile recovery run" else "🏃    4-mile tempo run",18,ink,true)
                        line(if(page==PLAN)"A shorter run after less sleep." else "Under 7 hours of restful sleep. Try an easier run.",15,gray)
                    }
                    line("Upcoming events",19,ink,true)
                    card{row().apply{badge("27",ice);line(if(roomyText)"Nov   ·   Autumn Trail" else "November   ·   Autumn Trail",16,ink,true)}}
                    if(page==METRICS)key("Adjust local plan",true){go(PLAN)}
                    else key("Explore race",true){go(RACE)}
                }
                RACE->{
                    trailBanner()
                    card{
                        line("Choose your distance",21,ink,true)
                        line("The short course is 5 km. The long course is 10 km.",16)
                        line("I can start with 10 km from the runner profile. You can change it before saving.",16,gray)
                        key("Fill in the form",true){go(FORM)}
                    }
                }
                FORM,MANUAL->browser(page==MANUAL)
                STOPPED->{
                    line("Task stopped",26,ink,true)
                    chat("Form discarded. No new entry saved.")
                    key("Restart",true){go(FORM)}
                }
                ENTERED->{
                    val fields=s.getJSONArray("entry")
                    trailBanner()
                    card{
                        line("✓  Entry saved",22,blue,true)
                        line(fields.getString(0)+"   ·   "+fields.getString(4).removeSuffix("K")+" km",20,ink,true)
                        line("Estimated time   "+fields.getString(5)+"  (h:mm)",16)
                        line("On this device only. No registration sent.",15,gray)
                    }
                }
                DELAY,OPTIONS->{
                    chat("Storms in Denver have delayed your flight by two hours.")
                    ticket()
                    if(page==DELAY)key("Check alternate routes",true){go(OPTIONS)}
                    else{
                        val alt=LocalGoals.alternate()
                        chat("September 18 is full. Move the trip to September ${alt.depart.dayOfMonth}?")
                        row().apply{key("Keep original"){go(KEPT)};key("Yes, please",true){go(CALENDAR)}}
                    }
                }
                CALENDAR,UPDATED,KEPT->{
                    val saved=java.time.LocalDateTime.parse(s.getString("calendar"))
                    val preview=page==CALENDAR
                    val proposed=if(preview)java.time.LocalDateTime.parse(s.getString("approved")) else null
                    line(when(page){
                        CALENDAR->"Move your trip?"
                        UPDATED->"✓  Calendar updated"
                        else->"Original trip kept"
                    },22,if(preview)ink else blue,true)
                    addView(TravelMonth(context,saved,proposed),-1,-2)
                    card{
                        val whenText=(proposed?:saved).format(java.time.format.DateTimeFormatter.ofPattern("MMM d",java.util.Locale.ENGLISH))
                        line("SFO → DEN   ·   $whenText",20,ink,true)
                        line("2:15 PM   →   5:45 PM")
                        line(if(preview)"Update local itinerary and calendar only?" else if(page==UPDATED)"Both records updated locally." else "No calendar changes.",16,gray)
                    }
                    if(preview)row().apply{key("Cancel"){go(KEPT)};key("Update both",true){go(UPDATED)}}
                    else key("View activity"){activity()}
                }

            }
        }
        feed.appear()
    }
    private var formBar:LinearLayout?=null
    private var web:android.webkit.WebView?=null
    private var pendingFields:List<String>?=null
    private fun LinearLayout.browser(manual:Boolean){
        val token=generation
        val form=android.webkit.WebView(context)
        web=form
        val fields=LocalGoals.profile.keys
        val values=pendingFields?:List(fields.size){""}
        pendingFields=null
        val names=listOf("Full name","Email","Age on race day","Phone","Distance","Estimated time (h:mm)")
        val html=fields.mapIndexed{i,_->
            val value=android.text.TextUtils.htmlEncode(values[i])
            val type=listOf("text","email","number","tel","hidden","text")[i]
            val input="""<input type="$type" maxlength="64" id="f$i" value="$value" ${if(manual)"" else "readonly"}>"""
            if(i==4)input else """<label class="row r$i"><span>${names[i]}</span>$input</label>"""
        }.joinToString("")
        trailBanner()
        val heading=line(if(manual)"Edit your entry" else "Filling runner details…",18,blue,true)
        heading.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        lateinit var choice:LinearLayout
        card{
            line("Race distance",16,ink,true)
            choice=row()
            addView(form,LinearLayout.LayoutParams(-1,-2))
        }
        val controls=surface.row().apply{p(14,8);background=bg(Color.WHITE,18)}
        formBar=controls
        val buttons=mutableListOf<TextView>()
        fun mark(value:String){
            buttons.forEachIndexed{i,button->
                val km=if(i==0)"5" else "10"
                val on=value==km+"K"
                button.isSelected=on
                button.text=(if(on)"✓   " else "")+km+" km"
                button.contentDescription="$km kilometres"
                button.setTextColor(if(on)Color.WHITE else ink)
                button.background=bg(if(on)blue else fog,15)
            }
        }
        for(value in listOf("5K","10K")){
            buttons+=choice.key(value){
                if(manual)form.evaluateJavascript("document.getElementById('f4').value="+JSONObject.quote(value)){updated->
                    if(token==generation && updated==JSONObject.quote(value))mark(value)
                }
            }.apply{isEnabled=false}
        }
        mark(values[4])
        val discard=controls.key("Stop"){go(STOPPED)}
        var takeover:TextView?=null
        val save=controls.key("Save entry",true){
            form.evaluateJavascript("JSON.stringify(Array.from(document.querySelectorAll('input'), e => e.value))"){raw->
                if(token==generation){
                    runCatching{
                        val data=org.json.JSONArray(org.json.JSONTokener(raw).nextValue() as String)
                        LocalGoals.validate(List(data.length()){data.getString(it)})
                        go(ENTERED){it.put("fields",data)}
                    }.onFailure{msg(it.message?:"Check fields")}
                }
            }
        }
        save.visibility=View.GONE
        controls.apply{
            if(!manual)takeover=key("Take control",true){
                form.evaluateJavascript("JSON.stringify(Array.from(document.querySelectorAll('input'), e => e.value))"){raw->
                    if(token==generation){
                        val arr=runCatching{org.json.JSONArray(org.json.JSONTokener(raw).nextValue() as String)}.getOrNull()
                        pendingFields=List(fields.size){arr?.optString(it).orEmpty()}
                        go(MANUAL)
                    }
                }
            }

        }
        form.setBackgroundColor(Color.WHITE)
        form.isVerticalScrollBarEnabled=false
        form.settings.apply{textZoom=(resources.configuration.fontScale*100).toInt();blockNetworkLoads=true;allowFileAccess=false;allowContentAccess=false;javaScriptEnabled=true;domStorageEnabled=false}
        form.webViewClient=object:android.webkit.WebViewClient(){
            override fun shouldOverrideUrlLoading(view:android.webkit.WebView?,request:android.webkit.WebResourceRequest?)=true
            override fun onPageFinished(v:android.webkit.WebView,url:String){
                if(token!=generation)return
                if(manual){
                    buttons.forEach{it.isEnabled=true}
                    save.visibility=View.VISIBLE
                    if(roomyText){
                        discard.text="Stop"
                        discard.contentDescription="Stop"
                        save.text="Save entry"
                        save.contentDescription="Save entry"
                        (save.layoutParams as LinearLayout.LayoutParams).weight=1.65f
                    }
                    return
                }
                fun fill(i:Int){
                    if(token!=generation || isDestroyed || isFinishing)return
                    if(i>=fields.size){
                        heading.text="Ready for review"
                        discard.text="Stop"
                        discard.contentDescription="Stop"
                        takeover?.apply{
                            text="Edit"
                            contentDescription="Take control"
                            background=bg(fog,26);setTextColor(ink)
                        }
                        save.text="Save entry"
                        save.contentDescription="Save entry"
                        (save.layoutParams as LinearLayout.LayoutParams).weight=1.7f
                        save.visibility=View.VISIBLE
                        return
                    }
                    val quoted=JSONObject.quote(LocalGoals.profile.values.elementAt(i))
                    v.evaluateJavascript("document.getElementById('f$i').value=$quoted"){if(token==generation){
                            if(i==4)mark(LocalGoals.profile.values.elementAt(i))
                            v.postDelayed({fill(i+1)},300)
                        }}
                }
                fill(0)
            }
        }
        val pageHtml="""<!doctype html><html lang="en"><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; form-action 'none'">
        <style>
        *{box-sizing:border-box} body{margin:0;padding:0 7px;color:#152337;font:16px sans-serif}
        .row{display:flex;align-items:center;justify-content:space-between;gap:6px;padding:4px 0;min-height:50px;border-bottom:1px solid #e3e9f1}
        span{font-size:14px;color:#475975;flex-shrink:0}
        input{background:white;text-align:right;min-width:0;flex:1;border:0;padding:8px 0;color:#13243c;font:500 16px sans-serif}
        input:focus{outline:2px solid #2864c9;outline-offset:1px;border-radius:5px;background:#eff5ff}
        input:not([readonly]){color:#124ba6}
        .r5{border:0}
        @media(max-width:330px){.r1{display:block}.r1 input{width:100%;text-align:left}}
        ${if(roomyText)".row{display:block;padding:8px 0}input{display:block;width:100%;text-align:left}" else ""}
        </style></head><body>$html</body></html>"""
        form.loadDataWithBaseURL(null,pageHtml,"text/html","utf-8",null)
    }
    private fun clearWeb(){
        web?.let{(it.parent as? ViewGroup)?.removeView(it);it.stopLoading();it.destroy()};web=null
    }
    override fun onDestroy(){
        if(Build.VERSION.SDK_INT>=33){
            (backCallback as? android.window.OnBackInvokedCallback)?.let{
                onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)
            }
            backCallback=null
        }
        generation++;clearWeb();super.onDestroy()
    }
    private fun source(){val m=School.mail[state.getInt("focus")];AlertDialog.Builder(this).setTitle(m.title).setMessage(m.body).setPositiveButton("Close",null).show()}
}
