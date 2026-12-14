package dev.relay

import android.content.Context
import android.graphics.*
import android.view.View
import android.widget.*
import kotlin.math.sin

/** Static illustration. The event title and date are native, scalable text. */
private class TrailLandscape(context:Context):View(context){
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        c.save()
        c.scale(width/360f,height/112f)
        brush.shader=LinearGradient(210f,0f,360f,110f,0xff4b88ac.toInt(),0xffffca89.toInt(),Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,112f,brush)
        brush.shader=null
        brush.color=0xffffe7ae.toInt()
        c.drawCircle(287f,35f,20f,brush)
        fun layer(col:Int,draw:Path.()->Unit){
            brush.color=col
            c.drawPath(Path().apply{draw();lineTo(362f,114f);lineTo(-2f,114f);close()},brush)
        }
        layer(0xff74839c.toInt()){moveTo(-2f,75f);lineTo(193f,49f);lineTo(228f,19f);lineTo(266f,56f);lineTo(314f,32f);lineTo(362f,71f)}
        layer(0xff425e76.toInt()){moveTo(-2f,64f);lineTo(177f,29f);lineTo(289f,79f);lineTo(362f,43f)}
        layer(0xff215d62.toInt()){moveTo(-2f,82f);quadTo(187f,25f,268f,74f);quadTo(315f,52f,362f,60f)}
        layer(0xff123e46.toInt()){moveTo(-2f,70f);quadTo(135f,49f,250f,90f);quadTo(295f,86f,362f,66f)}
        for(i in 0..16){
            val x=194f+i*10.5f
            val h=(20f+12f*sin(i*2.5f))*(if(i in 6..9).28f else 1f)
            val y=78f+10f*sin((x-198f)/42f)
            brush.color=0xff123e46.toInt()
            for(j in 0..2)c.drawPath(Path().apply{moveTo(x,y-h+j*h*.21f);lineTo(x-h*.23f,y-h*.34f+j*h*.21f);lineTo(x+h*.23f,y-h*.34f+j*h*.21f);close()},brush)
        }
        layer(0xfff4bd7d.toInt()){
            moveTo(175f,113f);cubicTo(180f,92f,330f,94f,252f,75f)
            cubicTo(339f,91f,211f,100f,216f,113f)
        }
        brush.shader=LinearGradient(0f,0f,258f,0f,intArrayOf(0xff102e42.toInt(),0xf2143549.toInt(),0x00143549),floatArrayOf(0f,.54f,1f),Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,112f,brush)
        c.restore()
    }
}
internal fun LinearLayout.trailBanner(){
    val art=FrameLayout(context).apply{
        background=context.bg(ink,20);clipToOutline=true
        addView(TrailLandscape(context),-1,-1)
        addView(context.col().apply{
            p(12,14)
            label("27 NOVEMBER",13,0xffffdfad.toInt()).apply{letterSpacing=.09f;p(4,2)}
            label("Autumn Trail",24).apply{typeface=Typeface.DEFAULT_BOLD;p(4,1);isAccessibilityHeading=true}
            label("5 km  /  10 km",15).p(4,2)
            if(resources.configuration.fontScale>1.15f||resources.configuration.screenWidthDp<360)setBackgroundColor(0xaa102e42.toInt())
        },-1,-2)
    }
    addView(art,LinearLayout.LayoutParams(-1,-2).apply{setMargins(context.dp(3),context.dp(4),context.dp(3),context.dp(4))})
}
