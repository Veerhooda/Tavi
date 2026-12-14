package dev.relay

import android.graphics.*
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DeviceTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun localGeneration(){
        val output=Models.smoke(app)
        assertFalse(output.isNullOrBlank())
    }
    @Test fun localAgentFollowUp(){
        val agent = Agent({ prompt, grammar -> Models.complete(app, prompt, grammar) })
        val reply = agent.run(Request("Which room is it in? Reply only with the room number.",
            previous="User: When is rehearsal?\nTavi: Rehearsal is at 5 pm in room 317."))
        assertEquals(Tool.answer, reply.tool)
        assertTrue(reply.text, reply.text.contains("317"))
    }

    @Test fun scanLabel(){
        val f=File(app.cacheDir,"shots/test.png")
        f.parentFile!!.mkdirs()
        val b=Bitmap.createBitmap(720,320,Bitmap.Config.ARGB_8888)
        Canvas(b).apply{
            drawColor(Color.WHITE)
            drawText("AC-2187",60f,200f,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=100f})
        }
        f.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
        val r=Models.scan(app,FileProvider.getUriForFile(app,"dev.relay.camera",f))
        assertTrue(r.text,r.text.contains("2187"))
        assertFalse(r.objects,r.objects.contains("unavailable"))
        f.delete()
    }
}
