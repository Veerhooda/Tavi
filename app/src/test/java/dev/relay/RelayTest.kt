package dev.relay

import android.app.Activity
import android.content.Intent
import android.view.*
import android.widget.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

class WorkflowTest{
    @Test fun amounts(){
        val text="₹15,700 by 18 Dec"
        assertTrue(Workflows.check(text,"Confirmed ₹15,700 by 18 December."))
        assertFalse(Workflows.check(text,"₹17,500 by 18 December"))
        assertFalse(Workflows.check(text,"₹15,700 by 18 November"))
        assertFalse(Workflows.check(text,"₹15,700 by 19 December"))
    }
    @Test fun identity(){
        assertNotNull(Workflows.visitIssue("AC-2187","AC-2178"))
        assertNotNull(Workflows.visitIssue("AC-2187","AC-2187 AC-2178"))
        assertNotNull(Workflows.visitIssue("AC-0000","AC-OOO0"))
        assertNotNull(Workflows.visitIssue("",""))
        assertNull(Workflows.visitIssue("#482 AC-2187","ac-2187"))
    }
    @Test fun audience(){
        val s=Workflows.visit("#482 AC-2187","filter","cooling",false,true)
        assertFalse(s.contains("482")||s.contains("2187"))
        val next=Workflows.visit("#519 AC-6042","drain","noise",true,true)
        assertTrue(next.indexOf("Pending")<next.indexOf("Completed"))
        assertTrue(next.contains("6042")&&!next.contains("2187"))
        val noJob=Workflows.visit("AC-6042","drain","noise",true,false)
        assertTrue(noJob.startsWith("Visit · AC-6042\n"))
    }
}
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class RelayTest{
    private fun View.tree():List<View> = listOf(this)+if(this is ViewGroup)(0 until childCount).flatMap{getChildAt(it).tree()} else emptyList()
    private fun Activity.views()=window.decorView.tree().filterIsInstance<TextView>()
    private fun Activity.tap(s:String){val v=views().last{it.text.toString()==s}
        assertTrue((if(v.isClickable)v else v.parent as View).performClick())}
    private fun Activity.menu(s:String){
        tap("More")
        val d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog() as android.app.AlertDialog
        val list=d.listView
        val i=(0 until list.count).first{list.getItemAtPosition(it)==s}
        list.performItemClick(null,i,i.toLong())
    }
    private fun launch(readOnly:Boolean=false,mode:String="chat"):Assistant{
        val i=Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT,"Quote ₹15,700")
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,readOnly).putExtra("mode",mode)
        return Robolectric.buildActivity(Assistant::class.java,i).setup().get()
    }
    @Test fun singleLaunch(){
        val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.tap("Polish a reply");a.tap("Polish a reply")
        val shadow=Shadows.shadowOf(a)
        assertNotNull(shadow.nextStartedActivity)
        assertNull(shadow.nextStartedActivity)
    }
    @Test fun home(){
        val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.tap("Polish a reply")
        assertEquals(Intent.ACTION_PROCESS_TEXT,Shadows.shadowOf(a).nextStartedActivity.action)
    }
    @Test fun readonly(){
        val a=launch(true);a.menu("Review original text")
        assertFalse(a.views().any{it.text=="Replace"})
        assertFalse(a.views().any{it.text=="WhatsApp"})
        assertFalse(a.views().any{it.text=="Gmail"})
    }
    @Test fun replace(){
        val a=launch();a.menu("Review original text");a.tap("Replace")
        assertEquals("Quote ₹15,700",Shadows.shadowOf(a).resultIntent.getStringExtra(Intent.EXTRA_PROCESS_TEXT))
    }
    @Test fun noSendWithoutReview(){
        val a=launch();a.menu("Review original text")
        a.menu("Gmail")
        val d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog() as android.app.AlertDialog
        d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        android.os.Looper.getMainLooper().let{Shadows.shadowOf(it).idle()}
        val email=Shadows.shadowOf(a).nextStartedActivity
        assertEquals("com.google.android.gm",email.getPackage())
        assertEquals(Intent.ACTION_SEND,email.action)
        assertEquals("Quote ₹15,700",email.getStringExtra(Intent.EXTRA_TEXT))
    }
    @Test fun whatsapp(){
        val a=launch()
        val i=Intent(Intent.ACTION_SEND).setType("text/plain").setPackage("com.whatsapp").putExtra(Intent.EXTRA_TEXT,"Quote ₹15,700")
        val info=android.content.pm.ResolveInfo()
        info.activityInfo=android.content.pm.ActivityInfo().apply{
            packageName="com.whatsapp";name="Receiver";applicationInfo=android.content.pm.ApplicationInfo()
        }
        Shadows.shadowOf(a.packageManager).addResolveInfoForIntent(i,info)
        a.menu("Review original text");a.menu("WhatsApp")
        val share=Shadows.shadowOf(a).nextStartedActivity
        assertEquals("com.whatsapp",share.getPackage())
        assertEquals("Quote ₹15,700",share.getStringExtra(Intent.EXTRA_TEXT))
    }
    @Test fun mismatch(){
        val a=launch(mode="visit");a.views().filterIsInstance<EditText>()[1].setText("AC-2178");a.tap("Customer")
        assertTrue(a.views().any{it.text.startsWith("Mismatch")})
        a.views().filterIsInstance<EditText>()[1].setText("AC-2187")
        val fields=a.views().filterIsInstance<EditText>()
        fields[3].setText("filter cleaning");fields[4].setText("cooling")
        a.tap("Office email");assertTrue(a.views().any{it.text.contains("Visit #482")})
        fields[1].setText("AC-2178");assertFalse(a.views().any{it.text=="Gmail"})
    }
    @Test fun practiceClearsPreviousAndMoreHasCameraScan(){
        val a=launch()
        a.tap("More")
        val d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog() as android.app.AlertDialog
        val labels=(0 until d.listView.count).map{d.listView.getItemAtPosition(it).toString()}
        assertTrue(labels.contains("Scan with camera"))
        assertTrue(labels.contains("Choose another image"))
        d.dismiss()

        val home=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        home.window.decorView.tree().first{it.contentDescription=="Menu"}.performClick()
        val menuDialog=org.robolectric.shadows.ShadowDialog.getLatestDialog()
        menuDialog.window!!.decorView.tree().filterIsInstance<TextView>().first{it.text=="Practice conversation"}.performClick()
        val launched=Shadows.shadowOf(home).nextStartedActivity
        assertEquals("",launched.getStringExtra("previous"))
    }
    @Test fun sandboxBackReturnsHome(){
        val s=Robolectric.buildActivity(SandboxActivity::class.java,Intent().putExtra("isTest",true)).setup().get()
        s.tap("Review training")
        assertTrue(s.views().any{it.text=="Adjust local plan"})
        @Suppress("DEPRECATION")
        s.onBackPressed()
        assertFalse(s.isFinishing)
        assertTrue(s.views().any{it.text=="Review training"})
    }
    @Test fun nfcPayloadAndTelemetry(){
        val text="Job #482 AC-2187"
        val rec=android.nfc.NdefRecord.createTextRecord("en",text)
        val msg=android.nfc.NdefMessage(arrayOf(rec))
        val i=Intent(android.nfc.NfcAdapter.ACTION_NDEF_DISCOVERED).putExtra(android.nfc.NfcAdapter.EXTRA_NDEF_MESSAGES,arrayOf(msg))
        assertEquals(text,Hardware.parseNfcIntent(i))
        val home=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertTrue(Hardware.telemetrySummary(home).contains("net"))
    }
    @Test fun scannerLiveTextAndOfflineModelImport(){
        val a=launch(mode="visit")
        Shadows.shadowOf(a).grantPermissions(android.Manifest.permission.CAMERA)
        Shadows.shadowOf(a.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY,true)
        a.tap("Scan label")
        val started=Shadows.shadowOf(a).nextStartedActivityForResult
        assertEquals(ScannerActivity::class.java.name,started.intent.component?.className)
        val shotIntent=Intent().putExtra("live_text","Ticket #901 AC-7741")
        Shadows.shadowOf(a).receiveResult(started.intent,Activity.RESULT_OK,shotIntent)
        val fields=a.views().filterIsInstance<EditText>()
        assertEquals("AC-7741",fields[1].text.toString())

        val srcFile=java.io.File(a.cacheDir,"dummy.gguf").apply{writeText("gguf")}
        val uri=android.net.Uri.fromFile(srcFile)
        val imported=Models.importModel(a,"dummy.gguf",uri)
        assertTrue(imported.isFile)
        assertEquals(imported.absolutePath,Models.find(a,"dummy.gguf")?.absolutePath)
        imported.delete()
        srcFile.delete()
    }
}
