package dev.relay

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import kotlin.math.*

const val taviBlue=0xff1267cf.toInt()
const val taviSoft=0xffedf1f7.toInt()
const val taviIce=0xffd4ebff.toInt()
const val taviGray=0xff515d70.toInt()
fun Context.sky()=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
    intArrayOf(Color.WHITE,0xfff5faff.toInt(),0xffc4e0ff.toInt()))
fun View.lift(amount:Int=3){
    elevation=context.dp(amount).toFloat()
    outlineSpotShadowColor=0xff6481a4.toInt()
}
fun View.appear(delay:Long=0){
    if(!android.animation.ValueAnimator.areAnimatorsEnabled())return
    alpha=0f;translationY=context.dp(14).toFloat();scaleX=.96f;scaleY=.96f
    animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
        .setInterpolator(android.view.animation.OvershootInterpolator(1.45f))
        .setStartDelay(delay).setDuration(300).start()
}
const val ink=0xff10141c.toInt()
const val panel=0xfc10121a.toInt()
const val mint=0xffaddaff.toInt()
const val muted=0xffb1bfd5.toInt()
fun Context.dp(n:Int)=(resources.displayMetrics.density*n).roundToInt()
fun Context.bg(color:Int,r:Int=20)=GradientDrawable().apply { setColor(color);cornerRadius=dp(r).toFloat() }
fun Context.col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
fun View.p(x:Int,y:Int=x)=setPadding(context.dp(x),context.dp(y),context.dp(x),context.dp(y))
fun LinearLayout.row()=LinearLayout(context).also{it.gravity=Gravity.CENTER_VERTICAL;addView(it,-1,-2)}
fun LinearLayout.label(s:String,size:Int=15,c:Int=Color.WHITE)=TextView(context).also{
    it.text=s;it.setTextColor(c);it.textSize=size.toFloat();it.p(6,6);it.setLineSpacing(0f,1.08f)
    it.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
    addView(it)
}
fun TextView.asHeading():TextView=apply{
    typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    if(android.os.Build.VERSION.SDK_INT>=28)isAccessibilityHeading=true
}
fun View.asAccessibleButton(description:String):View=apply{
    contentDescription=description
    isFocusable=true
    isClickable=true
    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
    if (this is ViewGroup) isScreenReaderFocusable = true
    accessibilityDelegate=object:View.AccessibilityDelegate(){
        override fun onInitializeAccessibilityNodeInfo(host:View,info:android.view.accessibility.AccessibilityNodeInfo){
            super.onInitializeAccessibilityNodeInfo(host,info)
            info.className=android.widget.Button::class.java.name
            info.isClickable=true
        }
    }
}
fun LinearLayout.field(h:String,s:String="")=EditText(context).also{
    it.hint=h;it.setText(s);it.textSize=16f;it.background=context.bg(0xff26272d.toInt(),16)
    it.p(14,12);it.setHintTextColor(muted);it.maxLines=5;it.setTextColor(Color.WHITE)
    it.setSelectAllOnFocus(false);it.importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
    addView(it,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,8,0,8)})
}
fun LinearLayout.action(s:String,primary:Boolean=false,fn:()->Unit)=TextView(context).also{
    it.text=s;it.textSize=16f;it.typeface=Typeface.create("sans-serif-medium",0);it.setTextColor(Color.WHITE)
    it.gravity=Gravity.CENTER;it.background=context.bg(if(primary)taviBlue else 0xff292e3b.toInt(),28)
    it.p(9,9);it.minHeight=context.dp(48);it.minWidth=context.dp(48)
    it.asAccessibleButton(s)
    it.setOnClickListener{fn()}
    addView(it,LinearLayout.LayoutParams(if(orientation==0)0 else -1,-2,if(orientation==0)1f else 0f).apply{
        val d=context.dp(3);setMargins(d,d,d,d)
    })
}
fun Context.msg(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
fun View.insets(){
    setOnApplyWindowInsetsListener { v,i ->
        if(android.os.Build.VERSION.SDK_INT>=30){
            val a=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
            v.setPadding(a.left,a.top,a.right,a.bottom)
        }
        i
    }
}

class Orb(c:Context):View(c){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bounds=RectF()
    private val faces=listOf(R.drawable.tavi0,R.drawable.tavi1,R.drawable.tavi2,R.drawable.tavi3,R.drawable.tavi4).map{BitmapFactory.decodeResource(resources,it,BitmapFactory.Options().apply{inScaled=false;inSampleSize=2})}
    var energy=0f
    init{contentDescription="Tavi assistant";isFocusable=true}
    override fun onDraw(c:Canvas){
        val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
        val t=if(motion)(android.os.SystemClock.uptimeMillis()%120000)*.001f else 0f
        val r=min(width,height)*(.484f+.032f*energy+.008f*sin(t*2))
        val x=width*.5f
        val y=height*(.495f+.025f*sin(t*3))
        bounds.set(x-r,y-r,x+r,y+r)
        val pose=when{
            !motion->0
            energy>.2f->4
            t%3.9f>3.77f->1
            t%12f in 3f..4.5f->2
            t%12f in 8f..9.5f->3
            else->0
        }
        c.save()
        c.rotate(3f*sin(t*1.65f),x,y)
        c.drawBitmap(faces[pose],null,bounds,pen)
        c.restore()
        if(motion&&isShown)postInvalidateDelayed(if(energy>0)32 else 65)
    }
}
