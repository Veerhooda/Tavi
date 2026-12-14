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
