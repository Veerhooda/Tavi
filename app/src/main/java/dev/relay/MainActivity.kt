package dev.relay

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.*
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*

class MainActivity:Activity(){
    private var pinRequested=false
    private val blue=taviBlue
    private val soft=taviSoft
    private val gray=taviGray
    private val saved by lazy{getSharedPreferences("saved",0)}
    private val rules by lazy{getSharedPreferences("rules",0)}
    private val conversations by lazy{ConversationStore(this)}
    private var conversationId:String?=null
    private lateinit var draft:EditText
    private lateinit var feed:LinearLayout
    private var last=""
    private var query=""
    private var pending=false
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        val root=col().apply{
            insets()
            background=sky()
        }
        setContentView(root)
        val page=col().apply{p(20,12)}
        root.addView(page,-1,-1)
        with(page){
            row().apply{
                chip("☰","Menu"){menu()}
                val center=col().apply{
                    gravity=Gravity.CENTER
                    addView(Orb(context),dp(64),dp(64))
                    label("Tavi",17,ink).apply{gravity=Gravity.CENTER;p(2,0);typeface=Typeface.DEFAULT_BOLD}
                    contentDescription="Speak to Tavi";isFocusable=true;setOnClickListener{launch("voice")}
                }
                addView(center,LinearLayout.LayoutParams(0,-2,1f))
                chip("＋","New conversation"){conversationId=null;last="";draft.setText("");welcome()}
            }
            feed=col()
            addView(ScrollView(context).apply{isVerticalScrollBarEnabled=false;addView(feed)},LinearLayout.LayoutParams(-1,0,1f))
            val actions=col().apply{
                background=bg(Color.WHITE,25);p(10);visibility=View.GONE
                elevation=dp(4).toFloat()
                listOf("Scan with camera","Choose image","Paste or attach text","Sample tasks").forEachIndexed{i,title->
                    label(title,16,ink).apply{
                        p(15,12);minHeight=dp(48)
                        setOnClickListener{
                            (parent as View).visibility=View.GONE
                            when(i){
                                0->launch("scan")
                                1->launch("image")
                                2->launch("new")
                                else->startActivity(Intent(this@MainActivity,SandboxActivity::class.java))
                            }
                        }
                    }
                }
            }
            addView(actions,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
            val bar=row().apply{
                background=bg(Color.WHITE,33);lift(7);p(5,4)
                chip("＋","Attach"){
                    val show=actions.visibility!=View.VISIBLE
                    actions.visibility=if(show)View.VISIBLE else View.GONE
                    if(show && android.animation.ValueAnimator.areAnimatorsEnabled()){
                        actions.pivotX=dp(20).toFloat();actions.pivotY=dp(210).toFloat()
                        actions.scaleX=.4f;actions.scaleY=.15f;actions.alpha=0f
                        actions.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(235).start()
                    }
                }
            }
            draft=bar.field("Ask Tavi").apply{
                layoutParams=LinearLayout.LayoutParams(0,-2,1f);background=null;p(4)
                setTextColor(ink);setHintTextColor(gray);setSingleLine(false);setHorizontallyScrolling(false);maxLines=4
                imeOptions=EditorInfo.IME_ACTION_SEND
                setOnEditorActionListener{_,action,event->
                    if(action!=EditorInfo.IME_ACTION_SEND)return@setOnEditorActionListener false
                    if(event==null || (event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0))ask()
                    true
                }
            }
            val go=bar.chip("", "Speak"){ask()}
            go.p(11);go.setImageResource(R.drawable.ic_mic)
            go.setColorFilter(ink)
            draft.afterChange{
                val typed=draft.text.isNotBlank()
                go.setImageResource(if(typed)R.drawable.ic_up else R.drawable.ic_mic)
                go.setColorFilter(ink);go.background=bg(if(typed)taviIce else Color.WHITE,26)
                go.contentDescription=if(typed)"Send" else "Speak"
            }
            welcome()
        }
    }
    private fun LinearLayout.chip(symbol:String,desc:String,fn:()->Unit):ImageView{
        val v=ImageView(context)
        if(symbol.isNotEmpty()){
            val a=Bitmap.createBitmap(120,120,Bitmap.Config.ARGB_8888)
            Canvas(a).drawText(symbol,60f,81f,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;textSize=64f;textAlign=Paint.Align.CENTER})
            v.setImageBitmap(a)
        }
        if(desc=="Menu" || desc=="New conversation")v.lift()
        v.background=bg(Color.WHITE,32);v.asAccessibleButton(desc)
        v.setOnClickListener{fn()};v.p(5)
        addView(v,dp(48),dp(48));return v
    }
    private fun LinearLayout.bubble(s:String,mine:Boolean=false){
        label(s,17,ink).apply{
            background=bg(if(mine)taviIce else soft,21);p(16,13)
            appear();maxWidth=resources.displayMetrics.widthPixels-dp(80)
            layoutParams=LinearLayout.LayoutParams(-2,-2).apply{gravity=if(mine)Gravity.END else Gravity.START;topMargin=dp(10)}
        }
    }
    private fun welcome():Unit=with(feed){
        removeAllViews()
        addView(Space(context),1,dp(35))
        label("What can I help with?",27,ink).apply{
            asHeading();gravity=Gravity.CENTER;appear()
        }
        label("Start with a photo, a message or your voice.",16,gray).apply{gravity=Gravity.CENTER;p(10,8)}
        val card=col().apply{p(10,6);background=bg(Color.WHITE,26);lift();appear(60)}
        fun option(icon:Int,title:String,fn:()->Unit){
            if(card.childCount>0)card.addView(View(this@MainActivity).apply{setBackgroundColor(soft)},LinearLayout.LayoutParams(-1,dp(1)).apply{marginStart=dp(58)})
            card.row().apply{
                p(6,10);asAccessibleButton(title);setOnClickListener{fn()}
                addView(ImageView(context).apply{setImageResource(icon);background=bg(taviIce,14);p(9)},dp(40),dp(40))
                label(title,17,ink).apply{p(14,8);layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
                label("›",24,gray).importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }
        option(R.drawable.ic_pen,"Polish a reply"){launch("chat")}
        option(R.drawable.ic_scan,"Scan a note"){launch("scan")}
        option(R.drawable.ic_tasks,"Try sample tasks"){startActivity(Intent(this@MainActivity,SandboxActivity::class.java))}
        addView(card,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(4),dp(21),dp(4),dp(16))})
        action(if(OrbService.active==null)"Pin floating orb" else "Remove orb",true){
            if(OrbService.active!=null){stopService(Intent(context,OrbService::class.java));postDelayed({welcome()},300)}
            else{pinRequested=true;if(Settings.canDrawOverlays(context))pin() else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
        }.appear(100)
        label("Keep Tavi within reach in other apps.",14,gray).gravity=Gravity.CENTER
    }
    private fun ask(){
        query=draft.text.toString().trim()
        launch(if(query.isBlank())"voice" else "ask")
    }
    private fun menu(){
        val items=arrayOf("Insights","Conversation history","Task plans","Connectors","Saved drafts","Visit workflow","Practice conversation","Reset preferences","Sample tasks","Privacy centre","Reminders","Daily briefing")
        val dialog=Dialog(this)
        val body=col().apply{p(20,22);background=bg(Color.WHITE,30)}
        body.label("Tavi",25,ink).apply{typeface=Typeface.DEFAULT_BOLD;asHeading()}
        items.forEachIndexed{i,name->
            body.label(name,17,if(i==7)gray else ink).apply{
                p(12,15);minWidth=dp(270);minHeight=dp(48);asAccessibleButton(name)
                setOnClickListener{dialog.dismiss();when(i){
            0->insights()
            1->history()
            2->launch("plans")
            3->connectors()
            4->library()
            5->launch("visit")
            6->launch("chat","haan ₹15,700 final hai, revised copy 18 Dec tak bhej dunga")
            8->startActivity(Intent(this@MainActivity,SandboxActivity::class.java))
            10->startActivity(Intent(this@MainActivity,LocalRemindersActivity::class.java))
            11->startActivity(Intent(this@MainActivity,DailyBriefingActivity::class.java))
            9->startActivity(Intent(this@MainActivity,PrivacyCentreActivity::class.java))
            else->AlertDialog.Builder(this@MainActivity).setMessage("Remove saved styles and routines?").setPositiveButton("Remove"){_,_->rules.edit().clear().apply()}.setNegativeButton("Cancel",null).show()
                }}
            }
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(ScrollView(this).apply { addView(body) })
        dialog.show()
    }
    private fun insights()=brief(LabStore(this).read(),{library()},{launch("routines")})
    private fun history(){
        val entries=conversations.all()
        if(entries.isEmpty()){msg("No conversations saved yet");return}
        showHistoryResults(entries)
    }
    private fun showHistoryResults(all:List<ConversationStore.Conversation>, query:String=""){
        val entries=ConversationSearch.filter(all,query)
        val labels=entries.map{conversation->
            val count=conversation.messages.count{it.role=="user"}
            val date=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT)
                .format(java.util.Date(conversation.updatedAt))
            "${conversation.title}  ·  ${count} turns  ·  ${date}"
        }.toTypedArray()
        val builder=AlertDialog.Builder(this).setTitle(if(query.isBlank())"Conversation history" else "Search results")
        if(entries.isEmpty()){
            builder.setMessage("No conversations match “$query”.")
        }else{
            builder.setItems(labels){_,index->openConversation(entries[index])}
        }
        builder.setNeutralButton("Search"){_,_->promptHistorySearch(all)}
        builder.setPositiveButton("Clear all"){_,_->
            AlertDialog.Builder(this).setMessage("Delete all conversations stored on this device?")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Delete"){_,_->conversations.clear();conversationId=null;last="";welcome()}
                .show()
        }.setNegativeButton("Close",null).show()
    }
    private fun promptHistorySearch(all:List<ConversationStore.Conversation>){
        val field=EditText(this).apply{
            hint="Search titles and message text"
            setSingleLine(true)
            setPadding(dp(16),dp(12),dp(16),dp(12))
        }
        AlertDialog.Builder(this).setTitle("Search conversations")
            .setView(field)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Search"){_,_->showHistoryResults(all,field.text.toString())}
            .show()
    }
    private fun openConversation(conversation:ConversationStore.Conversation){
        conversationId=conversation.id
        feed.removeAllViews()
        conversation.messages.forEach{feed.bubble(it.text,it.role=="user")}
        last=conversation.messages.takeLast(12).joinToString("\n"){message->
            (if(message.role=="user")"User: " else "Tavi: ")+message.text
        }.takeLast(6000)
        draft.setText("")
        feed.post{(feed.parent as ScrollView).fullScroll(View.FOCUS_DOWN)}
    }
    private fun library(){
        val entries=saved.all.toSortedMap().entries.reversed()
        if(entries.isEmpty()){msg("Choose More → Save on device on a draft");return}
        AlertDialog.Builder(this).setTitle("Saved drafts").setItems(entries.map{it.value.toString().take(64)}.toTypedArray()){_,i->
            val entry=entries[i];val s=entry.value.toString()
            AlertDialog.Builder(this).setMessage(s).setPositiveButton("Use as source"){_,_->launch("new",s)}
                .setNegativeButton("Delete"){_,_->saved.edit().remove(entry.key).apply()}.show()
        }.show()
    }
    private fun connectors()=connections()
    private fun launch(mode:String,text:String=""){
        if(pending)return
        pending=true
        getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(draft.windowToken,0)
        startActivityForResult(Intent(this,Assistant::class.java).setAction(Intent.ACTION_PROCESS_TEXT)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,false).putExtra(Intent.EXTRA_PROCESS_TEXT,text)
            .putExtra("ask",if(mode=="ask")query else "").putExtra("previous",last).putExtra("mode",mode),31)
    }
    private fun pin(){pinRequested=false;startForegroundService(Intent(this,OrbService::class.java));feed.postDelayed({welcome()},500)}
    override fun onResume(){
        super.onResume()
        conversationId?.let { id ->
            if (conversations.get(id) == null) {
                conversationId = null
                last = ""
                welcome()
            }
        }
        if(pinRequested&&Settings.canDrawOverlays(this))pin()
    }
    override fun onActivityResult(code:Int,result:Int,data:Intent?){
        super.onActivityResult(code,result,data)
        if(code==31)pending=false
        if(result==RESULT_OK&&code==31)data?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.let{
            if(last.isEmpty())feed.removeAllViews()
            val q=data.getStringExtra("question").orEmpty()
            val answer=it.toString()
            if(q.isNotBlank())feed.bubble(q,true)
            feed.bubble(answer)
            if(q.isNotBlank()&&answer.isNotBlank()){
                val id=conversationId?:conversations.create().also{conversationId=it}
                conversations.appendTurn(id,q,answer)
                last=conversations.get(id)?.messages?.takeLast(12)?.joinToString("\n"){message->
                    (if(message.role=="user")"User: " else "Tavi: ")+message.text
                }?.takeLast(6000).orEmpty()
            }else last=answer
            draft.setText("")
            feed.post{(feed.parent as ScrollView).fullScroll(View.FOCUS_DOWN)}
        }
    }
}
