package dev.relay

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.*
import android.widget.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import org.json.JSONObject
class LabDeviceTest {
    private val driver=InstrumentationRegistry.getInstrumentation()
    private val context=driver.targetContext
    private val store=LabStore(context,"lab.test")
    private lateinit var a:SandboxActivity
    private fun tree(v:View):List<View> =listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{tree(v.getChildAt(it))} else emptyList()
    private fun start(){
        context.getSharedPreferences("lab.test",0).edit().clear().commit()
        a=driver.startActivitySync(Intent(context,SandboxActivity::class.java).putExtra("isTest",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as SandboxActivity
        snap("home")
    }
    private fun snap(name:String){
        SystemClock.sleep(510)
        val image=driver.uiAutomation.takeScreenshot()
        File(context.filesDir,"lab-$name.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
        image.recycle()
        val state=store.read()
        println("LAB "+SystemClock.elapsedRealtime()+" "+name+" "+state)
        android.util.Log.i("TaviEvidence",name+" "+state)
        SystemClock.sleep(690)
    }
    private fun tap(label:String,name:String){
        driver.runOnMainSync{
            val target=tree(a.window.decorView).filterIsInstance<TextView>().first{(it.text.toString()==label || it.contentDescription==label) && it.isShown}
            target.requestRectangleOnScreen(android.graphics.Rect(0,0,target.width,target.height),true)
            val xy=IntArray(2)
            target.getLocationOnScreen(xy)
            android.util.Log.i("TaviAction",label+" @ "+(xy[0]+target.width/2)+","+(xy[1]+target.height/2))
            check(target.performClick())
        }
        if(label=="Review school emails" && android.animation.ValueAnimator.areAnimatorsEnabled())SystemClock.sleep(1500)
        if(label=="Search local inbox" && android.animation.ValueAnimator.areAnimatorsEnabled())SystemClock.sleep(600)
        snap(name)
    }
    @Test fun visitPreview(){
        val home=driver.startActivitySync(Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val monitor=driver.addMonitor(Assistant::class.java.name,null,false)
        driver.runOnMainSync{
            assertTrue(tree(home.window.decorView).single{it.contentDescription=="Menu"}.performClick())
        }
        SystemClock.sleep(500)
        val item=generateSequence(0){it+1}.take(40).mapNotNull{
            SystemClock.sleep(100)
            driver.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("Visit workflow")?.firstOrNull{it.isClickable}
        }.first()
        assertTrue(item.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        val visit=driver.waitForMonitorWithTimeout(monitor,5000) as Assistant
        driver.removeMonitor(monitor)
        node("Customer",true)
        driver.runOnMainSync{
            val views=tree(visit.window.decorView)
            val fields=views.filterIsInstance<EditText>()
            fields.single{it.hint=="Scanned serial"}.setText("AC-2187")
            fields.single{it.hint=="Completed"}.setText("Filter cleaning")
            fields.single{it.hint=="Pending"}.setText("Cooling check")
            assertTrue(views.filterIsInstance<TextView>().first{it.text=="Customer"}.performClick())
        }
        SystemClock.sleep(600)
        snap("customer")
        driver.runOnMainSync{
            val views=tree(visit.window.decorView).filterIsInstance<TextView>()
            val draft=views.filterIsInstance<EditText>().single{it.hint=="Draft"}.text.toString()
            assertFalse(draft.contains("AC-2187"))
            assertTrue(draft.contains("Cooling check"))
            assertTrue(views.any{it.text=="WhatsApp" && it.isShown})
            assertFalse(views.single{it.hint=="Scanned serial"}.isShown)
            assertTrue(views.single{it.text=="Edit visit details"}.performClick())
            assertTrue(views.single{it.hint=="Scanned serial"}.isShown)
            assertTrue(views.single{it.text=="Office email"}.performClick())
            val office=tree(visit.window.decorView).filterIsInstance<EditText>().single{it.hint=="Draft"}
            assertTrue(office.text.toString().contains("AC-2187"))
        }
    }
    private fun node(text:String,clickable:Boolean=false):android.view.accessibility.AccessibilityNodeInfo{
        repeat(60){
            val found=driver.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText(text)
                ?.firstOrNull{it.isVisibleToUser && (!clickable || it.isClickable)}
            if(found!=null)return found
            SystemClock.sleep(100)
        }
        error("Missing visible control: $text")
    }
    private fun clickNode(text:String){
        assertTrue(node(text,true).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        // The companion keeps drawing. Wait for the click to dispatch, then
        // let node() poll for the next control instead of waiting for global idle.
        driver.runOnMainSync{}
        SystemClock.sleep(350)
    }
    private fun openMenu(home:android.app.Activity){
        driver.runOnMainSync{
            assertTrue(tree(home.window.decorView).single{it.contentDescription=="Menu"}.performClick())
        }
    }
    @Test fun savedPlanLifecycle(){
        val prefs=context.getSharedPreferences("task_plans",0)
        val key=java.util.UUID.randomUUID().toString()
        val title="Study "+key.take(6)
        val plan=JSONObject().put("title",title).put("updatedAt",System.currentTimeMillis())
            .put("steps",org.json.JSONArray(listOf("Read notes","Solve examples","Review answers")))
        prefs.edit().putString(key,plan.toString()).commit()
        try{
            val home=driver.startActivitySync(Intent(context,MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            openMenu(home)
            clickNode("Task plans");clickNode(title)
            clickNode("Read notes");clickNode("Pause")
            assertFalse(node("Solve examples").isEnabled)
            snap("paused")
            clickNode("Resume");clickNode("Solve examples");clickNode("Review answers")
            node("3 of 3 steps completed")
            snap("completed")
            assertEquals(3,JSONObject(prefs.getString(key,null)!!).getJSONArray("completed").length())
            clickNode("Cancel plan");clickNode("Delete")
            assertFalse(prefs.contains(key))
        }finally{prefs.edit().remove(key).commit()}
    }
    @Test fun calculatorFromHome(){
        val home=driver.startActivitySync(Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        snap("start")
        driver.runOnMainSync{
            val input=tree(home.window.decorView).filterIsInstance<EditText>().single()
            input.setText("37 × 83")
            input.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEND)
        }
        node("Keep in chat",true)
        snap("calculator")
        val root=driver.uiAutomation.rootInActiveWindow
        assertTrue(root.findAccessibilityNodeInfosByText("37 × 83 = 3071").isNotEmpty())
        val keep=root.findAccessibilityNodeInfosByText("Keep in chat").first{it.isClickable}
        assertTrue(keep.isVisibleToUser)
        assertFalse(driver.uiAutomation.windows.any{
            it.type==android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD
        })
        clickNode("View activity")
        node("calculate")
        snap("activity")
        clickNode("Close")
        clickNode("Keep in chat")
        node("37 × 83 = 3071")
        snap("chat")
        assertTrue(driver.uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText("37 × 83 = 3071").isNotEmpty())
        driver.runOnMainSync{
            assertTrue(tree(home.window.decorView).single{it.contentDescription=="New conversation"}.performClick())
        }
        openMenu(home)
        clickNode("Conversation history")
        clickNode("37 × 83")
        node("37 × 83 = 3071")
        snap("reopened")
    }
    @Test fun editPrompt(){
        start()
        tap("Review school emails","expanded")
        driver.runOnMainSync{
            val q=tree(a.window.decorView).filterIsInstance<EditText>().single()
            assertEquals(School.prompt,q.text.toString())
            assertNull(q.clipBounds)
            q.setText("fundraiser")
        }
        tap("Collapse inbox prompt","collapsed")
        tap("Review school emails","restored")
        tap("Search local inbox","filtered")
        assertEquals("fundraiser",store.read().getString("prompt"))
        assertEquals(1,store.read().getJSONArray("matches").length())
    }
    @Test fun keyboardSearch(){
        start()
        tap("Review school emails","expanded")
        driver.runOnMainSync{
            val q=tree(a.window.decorView).filterIsInstance<EditText>().single()
            assertTrue(q.requestFocus())
            a.getSystemService(android.view.inputmethod.InputMethodManager::class.java).showSoftInput(q,0)
        }
        snap("keyboard")
        driver.runOnMainSync{
            val q=tree(a.window.decorView).filterIsInstance<EditText>().single()
            val arrow=tree(a.window.decorView).single{it.contentDescription=="Search local inbox"}
            for(v in listOf(q,arrow)){
                val rect=android.graphics.Rect()
                assertTrue(v.getGlobalVisibleRect(rect))
                assertEquals(v.height,rect.height())
            }
            val info=android.view.inputmethod.EditorInfo()
            val input=q.onCreateInputConnection(info)!!
            assertTrue(input.finishComposingText())
            assertTrue(input.setSelection(0,q.length()))
            assertTrue(input.commitText("fundraiser",1))
            assertEquals("fundraiser",q.text.toString())
            assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH,info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION)
            q.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)
        }
        SystemClock.sleep(1050)
        assertEquals(Page.INBOX,store.page(store.read()))
        assertEquals(1,store.read().getJSONArray("matches").length())
    }
    private fun checkChoices(){
        driver.runOnMainSync{
            val controls=tree(a.window.decorView).filterIsInstance<TextView>().filter{it.text.toString() in listOf("Cancel","Save order")}.toList()
            assertEquals(2,controls.size)
            for(button in controls){
                assertTrue(button.isFocusable && button.isClickable && button.isEnabled)
                assertTrue(button.height>=a.dp(48))
                assertTrue(button.textSize>=16*button.resources.displayMetrics.scaledDensity-.5f)
                for(i in 0 until button.lineCount)assertEquals(0,button.layout.getEllipsisCount(i))
            }
            assertTrue(kotlin.math.abs(controls[0].width-controls[1].width)<=1)
        }
    }
    @Test fun directApproval(){
        start()
        tap("Review school emails","prompt")
        tap("Search local inbox","inbox")
        tap("Open supply list","letter")
        tap("Find matching items","items")
        tap("Review order","checkout")
        checkChoices()
        assertFalse(store.read().has("orders"))
        tap("Save order","receipt")
        assertEquals(5220,store.balance(store.read()))
        assertEquals(1,store.read().getJSONArray("orders").length())
        val before=store.read()
        val mail=before.getJSONArray("orders").getJSONObject(0).getJSONObject("source")
        assertEquals(School.mail[before.getInt("focus")].body,mail.getString("body"))
        tap("Open Insights","insights")
        val tile=driver.uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText("Order #1, $47.80, view source").first{it.isClickable}
        val bounds=android.graphics.Rect()
        tile.getBoundsInScreen(bounds)
        android.util.Log.i("TaviAction","Order source @ "+bounds.centerX()+","+bounds.centerY())
        assertTrue(tile.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        snap("source")
        val root=driver.uiAutomation.rootInActiveWindow
        for(k in listOf("sender","title","body"))assertTrue(k,root.findAccessibilityNodeInfosByText(mail.getString(k)).isNotEmpty())
        assertTrue(root.findAccessibilityNodeInfosByText("Order #1   ·   Home Store   ·   $47.80").isNotEmpty())
        assertEquals(before.toString(),store.read().toString())
        assertTrue(root.findAccessibilityNodeInfosByText("Insights").first{it.isClickable}.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        SystemClock.sleep(480)
        assertTrue(driver.uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText("Close").first{it.isClickable}.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
    }
    @Test fun shop(){
        start()
        tap("Review school emails","prompt")
        assertEquals(Page.HOME,store.page(store.read()))
        tap("Search local inbox","inbox")
        assertEquals(2,store.read().getJSONArray("matches").length())
        tap("Open supply list","letter")
        tap("Find matching items","items");tap("Review order","checkout")
        val rev=store.read().getInt("rev")
        tap("Cancel","denied")
        assertEquals(Page.DENIED,store.page(store.read()))
        assertEquals(10000,store.balance(store.read()))
        assertFalse(store.read().has("orders"))
        assertTrue(runCatching{store.change(rev,Page.RECEIPT)}.isFailure)
        tap("Review again","again")
        val approval=store.read().getInt("rev")
        tap("Save order","receipt")
        assertEquals(5220,store.balance(store.read()))
        assertTrue(runCatching{store.change(approval,Page.RECEIPT)}.isFailure)
        assertEquals(1,store.read().getJSONArray("orders").length())
        tap("View activity","audit")
    }
    private fun race(){
        start();tap("Review training","metrics")
        tap("Adjust local plan","plan")
        assertEquals(2,store.read().getInt("miles"))
        tap("Explore race","race");tap("Fill in the form","form")
    }
    @Test fun training(){
        race()
        SystemClock.sleep(1150);snap("filled")
        tap("Save entry","entered")
        assertEquals("10K",store.read().getJSONArray("entry").getString(4))
    }
    @Test fun control(){
        race()
        tap("Stop","stopped")
        assertEquals(Page.STOPPED,store.page(store.read()))
        assertFalse(store.read().has("entry"))
        assertFalse(store.read().has("fields"))
        SystemClock.sleep(800)
        assertFalse(store.read().has("entry"))
        tap("Restart","restarted")
        SystemClock.sleep(1200)
        tap("Take control","manual")
        assertEquals(Page.MANUAL,store.page(store.read()))
        driver.runOnMainSync{
            val options=tree(a.window.decorView).filterIsInstance<TextView>()
            assertTrue(options.first{it.contentDescription=="10 kilometres"}.isSelected)
        }
        tap("5 kilometres","edited")
        driver.runOnMainSync{
            val options=tree(a.window.decorView).filterIsInstance<TextView>()
            assertTrue(options.first{it.contentDescription=="5 kilometres"}.isSelected)
            assertFalse(options.first{it.contentDescription=="10 kilometres"}.isSelected)
        }
        assertFalse(store.read().has("entry"))
        tap("Save entry","changed")
        assertEquals("5K",store.read().getJSONArray("entry").getString(4))
    }
    @Test fun trip(){
        start();tap("View delay","delay");tap("Check alternate routes","options")
        tap("Yes, please","calendar")
        assertEquals(LocalGoals.original.toString(),store.read().getString("calendar"))
        assertDay(17,"Scheduled")
        assertDay(19,"Proposed")
        tap("Update both","updated")
        assertDay(19,"Scheduled")
        assertDay(17,"Previous")
        val s=store.read()
        assertEquals("2027-09-19T14:15",s.getString("calendar"))
        assertEquals(s.getString("calendar"),s.getString("itinerary"))
        assertTrue(runCatching{store.change(s.getInt("rev"),Page.UPDATED)}.isFailure)
    }
    private fun assertDay(day:Int,status:String){
        driver.runOnMainSync{
            val cell=tree(a.window.decorView).filterIsInstance<TextView>().single{it.text.toString()==day.toString()}
            assertTrue(cell.contentDescription.toString(),cell.contentDescription.contains(status))
            assertEquals(0,cell.layout.getEllipsisCount(0))
            assertEquals(1,cell.lineCount)
        }
    }
    @Test fun cancelTrip(){
        start();tap("View delay","delay");tap("Check alternate routes","options")
        tap("Yes, please","calendar")
        val before=store.read().toString()
        tap("19","dayDetail")
        val root=driver.uiAutomation.rootInActiveWindow
        assertTrue(root.findAccessibilityNodeInfosByText("Proposed date only").isNotEmpty())
        assertTrue(root.findAccessibilityNodeInfosByText("Close").first().performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        SystemClock.sleep(400)
        assertEquals(before,store.read().toString())
        tap("Next month","october")
        tap("Previous month","september")
        assertDay(19,"Proposed")
        tap("Previous month","august")
        tap("Return to September 2027","returned")
        tap("Cancel","kept")
        assertDay(17,"Scheduled")
        assertDay(19,"No local flight")
        for(key in listOf("itinerary","calendar"))assertEquals(LocalGoals.original.toString(),store.read().getString(key))
    }
}
