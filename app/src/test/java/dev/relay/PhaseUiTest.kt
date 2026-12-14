package dev.relay

import android.app.AlertDialog
import android.content.*
import android.graphics.Color
import android.view.*
import android.widget.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PhaseUiTest {
    private fun View.tree():List<View> = listOf(this) + if(this is ViewGroup)
        (0 until childCount).flatMap{getChildAt(it).tree()} else emptyList()
    private fun Assistant.fields()=window.decorView.tree().filterIsInstance<TextView>()
    private fun Assistant.tap(s:String){
        val view=fields().first{it.text==s}
        assertTrue(view.isEnabled)
        view.performClick()
    }
    private fun dialog()=ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
    private fun pick(index:Int){
        val list=dialog().listView
        list.performItemClick(null,index,list.getItemIdAtPosition(index))
    }
    private fun confirm(){
        dialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    private fun launch(mode:String):Assistant{
        val intent=Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT,"Original")
            .putExtra("mode",mode)
        val controller=Robolectric.buildActivity(Assistant::class.java,intent)
        val a=controller.get()
        Shadows.shadowOf(a).setCallingActivity(ComponentName(a,MainActivity::class.java))
        return controller.setup().get()
    }
    @Test fun separateCopyActionsUseCurrentReviewedText(){
        val a=launch("chat")
        val clipboard=a.getSystemService(ClipboardManager::class.java)
        val text="Calendar entry\nWorkshop 11 am\n\nEmail\nHi team, see you at 11 am."
        a.review(text,text,tool=Tool.answer)
        a.tap("Copy event")
        assertEquals("Workshop 11 am",clipboard.primaryClip!!.getItemAt(0).text.toString())
        val draft=a.fields().filterIsInstance<EditText>().single{it.hint=="Draft"}
        draft.setText(text.replace("Hi team","Hello"))
        a.tap("Copy email")
        assertEquals("Hello, see you at 11 am.",clipboard.primaryClip!!.getItemAt(0).text.toString())
        draft.setText(text.replace("11 am","10 am"))
        a.tap("Copy email")
        assertEquals("Hello, see you at 11 am.",clipboard.primaryClip!!.getItemAt(0).text.toString())
    }

    @Test fun clipboardPasteIsExplicitAndCopyUsesEditedDraft(){
        val a=launch("chat")
        val clipboard=a.getSystemService(ClipboardManager::class.java)
        val input=a.fields().filterIsInstance<EditText>().single{it.hint.toString().startsWith("Paste")}
        clipboard.setPrimaryClip(ClipData.newPlainText("Test","Workshop tomorrow"))
        input.setText("")
        assertEquals("",input.text.toString())
        a.tap("Paste")
        assertEquals("Workshop tomorrow",input.text.toString())
        a.tap("More");pick(0)
        a.fields().filterIsInstance<EditText>().single{it.hint=="Draft"}.setText("Workshop tomorrow at noon")
        a.tap("Copy")
        assertEquals("Workshop tomorrow at noon",clipboard.primaryClip!!.getItemAt(0).text.toString())
    }

    @Test fun connectorSearchFiltersLocalHandoffs(){
        val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.connections()
        val root=org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        val search=root.tree().filterIsInstance<EditText>().single()
        search.setText("mail")
        val fields=root.tree().filterIsInstance<TextView>()
        assertTrue(fields.any{it.text=="Gmail"})
        assertFalse(fields.any{it.text=="WhatsApp"})
        search.setText("unknown")
        assertTrue(root.tree().filterIsInstance<TextView>().any{it.text=="No matching connectors"})
    }

    @Test fun insightsOpensSourceOfTheSelectedRecord(){
        val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.brief(JSONObject())
        fun latest()=org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView.tree()
        latest().single{it.contentDescription?.startsWith("Sleep score,")==true}.performClick()
        val fields=latest().filterIsInstance<TextView>()
        assertTrue(fields.any{it.text=="Sample sleep log"})
        assertTrue(fields.any{it.text.contains("Restful sleep")})
    }

    @Test fun composerPreservesMultipleLinesAndSwitchesToSend(){
        val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val views=a.window.decorView.tree()
        val input=views.filterIsInstance<EditText>().single{it.hint=="Ask Tavi"}
        val send=views.single{it.contentDescription=="Speak"}
        input.setText("First line\nSecond line")
        assertEquals(4,input.maxLines)
        assertEquals("First line\nSecond line",input.text.toString())
        assertEquals("Send",send.contentDescription)
        input.setText("")
        assertEquals("Speak",send.contentDescription)
    }

    @Test fun noSaveReviewKeepsVersionsEmpty(){
        val a=launch("chat")
        a.fields().filterIsInstance<EditText>().single{it.hint=="What should I do?"}.setText("Do not save")
        a.tap("More")
        val list=dialog().listView
        pick((0 until list.count).first{list.getItemAtPosition(it)=="Review original text"})
        assertTrue(a.fields().any{it.hint=="Draft"})
        assertTrue(a.getSharedPreferences("draft_versions",0).all.isEmpty())
        assertTrue(a.getSharedPreferences("task_plans",0).all.isEmpty())
    }

    @Test fun restoreRetainsUnsavedChangesAndSkipsDuplicates(){
        val a=launch("chat")
        a.tap("More")
        val list=dialog().listView
        pick((0 until list.count).first{list.getItemAtPosition(it)=="Review original text"})
        val draft=a.fields().filterIsInstance<EditText>().single{it.hint=="Draft"}
        draft.setText("Edited")
        a.tap("Save version")
        a.tap("Save version")
        draft.setText("Unsaved")
        a.tap("Version history")
        assertEquals(2,dialog().listView.count)
        pick(0);pick(1);confirm()
        assertEquals("Original",draft.text.toString())
        a.tap("Version history")
        assertEquals(3,dialog().listView.count)
        pick(2);pick(1);confirm()
        assertEquals("Unsaved",draft.text.toString())
    }
    @Test fun savedPlanCanPauseResumeCompleteAndDelete(){
        val app=RuntimeEnvironment.getApplication()
        val prefs=app.getSharedPreferences("task_plans",0)
        prefs.edit().putString("p","""{"title":"Exam","steps":["Read","Revise","Practise"]}""").apply()
        val a=launch("plans")
        pick(0)
        a.tap("Read")
        a.tap("Pause")
        assertTrue(a.fields().filterIsInstance<CheckBox>().all{!it.isEnabled})
        assertTrue(JSONObject(prefs.getString("p",null)!!).getBoolean("paused"))
        a.tap("Resume")
        a.tap("Revise");a.tap("Practise")
        assertTrue(a.fields().any{it.text.startsWith("3 of 3") && !it.text.contains("In progress")})
        assertTrue(a.fields().filterIsInstance<CheckBox>().all{it.isChecked && it.currentTextColor==Color.WHITE})
        a.tap("Cancel plan");confirm()
        assertFalse(prefs.contains("p"))
    }
}
