package dev.relay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*

/** Reveal a real editable preset. No search until the arrow is activated. */
internal class InboxComposer(c:Context,private val submit:(String)->Unit):LinearLayout(c){
    private val unit=c.dp(52)
    private var progress=0f
    private var sending=false
    private var reveal:ValueAnimator?=null
    private fun button(glyph:String,spoken:String)=TextView(context).apply{
        text=glyph;contentDescription=spoken;isFocusable=true;gravity=Gravity.CENTER
        textSize=26f;setTextColor(ink);includeFontPadding=false
        addView(this,LayoutParams(unit,unit))
    }
    private val toggle=button("+","Review school emails")
    private val query=field("Search sample messages").apply{
        p(0,6);background=null;setTextColor(ink);setHintTextColor(0xff576171.toInt())
        textSize=14f;maxLines=4;filters=arrayOf(android.text.InputFilter.LengthFilter(160))
        contentDescription="Local sample inbox prompt"
        layoutParams=LayoutParams(0,-2,1f)
        visibility=INVISIBLE
    }
    private val arrow=button("↑","Search local inbox").apply{
        visibility=INVISIBLE
        background=android.graphics.drawable.InsetDrawable(context.bg(taviIce,26),context.dp(7))
    }
    init{
        gravity=Gravity.CENTER_VERTICAL;minimumHeight=unit;background=c.bg(Color.WHITE,26)
        cameraDistance=c.dp(12000).toFloat()
        elevation=c.dp(7).toFloat();clipToOutline=true
        outlineProvider=object:ViewOutlineProvider(){
            override fun getOutline(view:View,o:Outline){
                val w=unit+((width-unit)*progress).toInt()
                o.setRoundRect((width-w)/2,0,(width+w)/2,height,unit*.5f)
            }
        }
        toggle.setOnClickListener{
            if(sending)return@setOnClickListener
            if(query.visibility==VISIBLE){
                reveal?.cancel();query.clearFocus();hideInput();paintState(0f)
            }else{
                if(query.text.isBlank())query.setText(School.prompt)
                query.setSelection(query.length())
                if(!ValueAnimator.areAnimatorsEnabled())paintState(1f)
                else reveal=ValueAnimator.ofFloat(0f,1f).apply{
                    duration=1583;interpolator=android.view.animation.LinearInterpolator()
                    addUpdateListener{paintState(it.animatedFraction)}
                    start()
                }
            }
        }
        query.setOnFocusChangeListener{_,focus->if(focus){reveal?.cancel();paintState(1f)}}
        query.afterChange{arrow.isEnabled=query.text.isNotBlank();arrow.alpha=if(arrow.isEnabled)1f else .3f}
        query.imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        query.inputType=android.text.InputType.TYPE_CLASS_TEXT
        query.maxLines=4
        query.setHorizontallyScrolling(false)
        query.setOnEditorActionListener{_,id,event->
            val enter=event?.keyCode==KeyEvent.KEYCODE_ENTER
            if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH || enter){
                if((event==null || event.action==KeyEvent.ACTION_UP) && arrow.isEnabled && arrow.isShown)arrow.performClick()
                true
            }else false
        }
        arrow.setOnClickListener{
            val request=query.text.toString().trim()
            if(sending || request.isEmpty())return@setOnClickListener
            sending=true;reveal?.cancel();query.isEnabled=false;hideInput()
            if(!ValueAnimator.areAnimatorsEnabled())submit(request)
            else animate().rotationY(-89f).setDuration(440).setInterpolator(android.view.animation.AccelerateInterpolator(.8f))
                .withEndAction{if(isAttachedToWindow)submit(request)}.start()
        }
    }
    private fun hideInput(){context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(windowToken,0)}
    private fun paintState(f:Float){
        val frame=f*38
        progress=(frame/9).coerceIn(0f,1f).let{it*it*it}
        toggle.translationX=(width-unit)*.5f*(1-progress)
        toggle.contentDescription=if(f==0f)"Review school emails" else "Collapse inbox prompt"
        toggle.alpha=1f
        query.visibility=if(frame>=8)VISIBLE else INVISIBLE
        val laid=query.layout
        val count=((frame-8)/30*query.length()).toInt().coerceIn(0,query.length())
        query.clipBounds=if(f==1f || laid==null || laid.lineCount>1)null
            else Rect(0,0,laid.getPrimaryHorizontal(count).toInt(),query.height)
        arrow.visibility=if(frame>=32)VISIBLE else INVISIBLE
        invalidateOutline()
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        super.onSizeChanged(w,h,oldw,oldh)
        toggle.translationX=(w-unit)*.5f*(1-progress)
        invalidateOutline()
    }
    override fun onDetachedFromWindow(){reveal?.cancel();animate().cancel();super.onDetachedFromWindow()}
}
