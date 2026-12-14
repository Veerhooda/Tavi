package dev.relay

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.view.*
import android.widget.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun monthGrid(month:YearMonth):List<LocalDate?> {
    val blanks=month.atDay(1).dayOfWeek.value-1
    return List(((blanks+month.lengthOfMonth()+6)/7)*7){i->
        (i+1-blanks).takeIf{it in 1..month.lengthOfMonth()}?.let{month.atDay(it)}
    }
}

/** A date selection inspects a day. Only the separate approval can write the proposed change. */
internal class TravelMonth(c:Context,private val saved:LocalDateTime,private val proposal:LocalDateTime?):LinearLayout(c) {
    private val original=LocalGoals.original.toLocalDate()
    private val active=saved.toLocalDate()
    private val target=proposal?.toLocalDate()
    private val accent=taviBlue
    private val gray=0xff485266.toInt()
    private val pale=0xffeef4ff.toInt()
    private val monthFormat=DateTimeFormatter.ofPattern("MMMM uuuu",Locale.ENGLISH)
    private val full=DateTimeFormatter.ofPattern("EEEE, MMMM d, uuuu",Locale.ENGLISH)
    private val short=DateTimeFormatter.ofPattern("MMM d",Locale.ENGLISH)
    private val home=YearMonth.from(target?:active)
    private var month=home
    private fun describe(day:LocalDate)=when(day){
        active->"Scheduled in local calendar"
        target->"Proposed date only"
        original->"Previous date · no longer scheduled"
        else->"No local flight"
    }
    private fun LinearLayout.cell(title:String,size:Int,shade:Int,spoken:String,height:Int,fn:(()->Unit)?=null)=label(title,size,shade).apply{
        p(0);gravity=Gravity.CENTER;minHeight=context.dp(height)
        layoutParams=LayoutParams(0,-2,1f)
        contentDescription=spoken
        if(fn!=null){isFocusable=true;setOnClickListener{fn()}}
    }
    init{orientation=VERTICAL;render()}
    private fun step(delta:Long){
        month=month.plusMonths(delta)
        render()
        if(android.os.Build.VERSION.SDK_INT<36){
            @Suppress("DEPRECATION")
            announceForAccessibility(month.format(monthFormat))
        }
    }
    private fun render(){
        removeAllViews()
        row().apply{
            cell("‹",24,accent,"Previous month",48){step(-1)}.layoutParams=LayoutParams(context.dp(48),-2)
            cell(month.format(monthFormat),19,ink,month.format(monthFormat),48).apply{
                typeface=android.graphics.Typeface.DEFAULT_BOLD;isAccessibilityHeading=true
            }
            cell("›",24,accent,"Next month",48){step(1)}.layoutParams=LayoutParams(context.dp(48),-2)
        }
        val narrow=resources.configuration.screenWidthDp<370
        val weekWidth=if(narrow)context.dp(336) else -1
        val grid=context.col()
        if(narrow)addView(HorizontalScrollView(context).apply{addView(grid,weekWidth,-2)},-1,-2)
        else addView(grid,-1,-2)
        grid.row().apply{DayOfWeek.values().forEach{cell(it.name.take(1),13,gray,it.name,28)}}
        for(week in monthGrid(month).chunked(7)){
            grid.row().apply{
                week.forEach{day->
                    if(day==null)addView(Space(context),LayoutParams(0,-2,1f))
                    else{
                        val focus=day==target||(target==null && day==active)
                        val old=day==original && (target!=null || active!=original)
                        val status=describe(day)
                        cell(day.dayOfMonth.toString(),16,if(focus)Color.WHITE else ink,day.format(full)+", "+status,48){
                            AlertDialog.Builder(context).setTitle(day.format(full))
                                .setMessage(status+if(day==active || day==target)"\nSFO → DEN   ·   2:15 PM\nSample tasks" else "")
                                .setPositiveButton("Close",null).show()
                        }.apply{
                            background=context.bg(if(focus)accent else if(old)pale else Color.WHITE,15).apply{
                                if(old)setStroke(context.dp(2),accent)
                            }
                        }
                    }
                }
            }
        }
        if(month!=home)action("Return to "+home.format(monthFormat)){month=home;render()}.apply{
            setTextColor(accent);background=context.bg(pale)
        }
        val summary=when{
            target!=null->"Current   ${active.format(short)}      →      Proposed   ${target.format(short)}"
            active!=original->"Previous   ${original.format(short)}      →      Saved   ${active.format(short)}"
            else->"Unchanged   ·   ${active.format(short)}"
        }
        val legend=if(narrow || resources.configuration.fontScale>1.05f)
            summary.replace("      →      ","\n").replace("Sep ","Sep\u00a0") else summary
        label(legend,15,ink).apply{gravity=Gravity.CENTER;p(6,12);background=context.bg(pale,16)}
    }
}
