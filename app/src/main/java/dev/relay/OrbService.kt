package dev.relay

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.*
import kotlin.math.abs

class OrbService:Service(){
    private val wm by lazy{getSystemService(WindowManager::class.java)}
    private var orb:Orb?=null
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,id:Int):Int{
        if(intent?.action=="stop" || !Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY}
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("orb","Pinned orb",NotificationManager.IMPORTANCE_LOW))
        val stop=PendingIntent.getService(this,1,Intent(this,javaClass).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(41,Notification.Builder(this,"orb").setSmallIcon(R.drawable.orb)
            .setContentTitle("Tavi orb is pinned").setContentText("Drag to move. Tap this notification to remove.")
            .setOngoing(true).setContentIntent(stop).build())
        if(orb!=null)return START_NOT_STICKY
        val params=WindowManager.LayoutParams(dp(68),dp(68),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply{
            gravity=Gravity.TOP or Gravity.LEFT;x=resources.displayMetrics.widthPixels-width;y=dp(280)
        }
        var x=0;var y=0;var moved=false
        val o=Orb(this)
        o.setOnClickListener{
            startActivity(Intent(this,Assistant::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
        }
        o.setOnTouchListener{v,e->
            when(e.action){
                MotionEvent.ACTION_DOWN->{x=e.rawX.toInt()-params.x;y=e.rawY.toInt()-params.y;moved=false}
                MotionEvent.ACTION_MOVE->{
                    val nx=e.rawX.toInt()-x;val ny=e.rawY.toInt()-y
                    if(abs(nx-params.x)+abs(ny-params.y)>dp(5))moved=true
                    if(moved){params.x=nx;params.y=ny;wm.updateViewLayout(v,params)}
                }
                MotionEvent.ACTION_UP->if(!moved)v.performClick() else{
                    val w=resources.displayMetrics.widthPixels
                    params.x=if(params.x<w/2)0 else w-params.width
                    params.y=params.y.coerceIn(0,(resources.displayMetrics.heightPixels-dp(140)).coerceAtLeast(0))
                    wm.updateViewLayout(v,params)
                }
            };true
        }
        try{wm.addView(o,params);orb=o;active=o}catch(e:SecurityException){stopSelf()}
        return START_NOT_STICKY
    }
    override fun onDestroy(){orb?.let{wm.removeView(it)};active=null;super.onDestroy()}
    companion object{var active:Orb?=null}
}
