package dev.relay

import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class LiveModelTest {
    @Test fun localSpeech(){
        val lib=System.getenv("RELAY_JNI")
        assumeTrue(!lib.isNullOrBlank())
        System.load(lib)
        val bytes=File("../vendor/whisper.cpp-v1.9.6/samples/jfk.wav").readBytes()
        val buf=java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        buf.position(44)
        val pcm=FloatArray(buf.remaining()/2){buf.short/32768f}
        val text=Models.hostSpeech(File("../models/whisper-small.bin").canonicalPath,pcm)
        assertTrue(text,text.contains("country",true))
    }
    @Test fun localHarness(){
        val lib=System.getenv("RELAY_JNI")
        assumeTrue(!lib.isNullOrBlank())
        System.load(lib)
        val model=File("../models", Models.CHAT_FILE).canonicalPath
        val agent=Agent({p,g->Models.hostTurn(model,p,g).also{println("Call: $it")}})
        val result=agent.run(Request("Calculate 37 * 83 using the calculator, then answer with the result."))
        assertTrue(result.trace.contains("calculate"))
        assertTrue(result.text.contains("3071")||result.text.contains("3,071"))
        val draft=agent.run(Request("Prepare a short polite Gmail email in English with no subject.",
            "Reschedule the music rehearsal to 24 February at 6 pm. Bring the blue folder."))
        assertEquals(Tool.email,draft.tool)
        assertFalse(draft.text,draft.text.contains("Tavi",true))
        assertTrue(draft.text.contains("blue",true))
        val third=agent.run(Request("Rewrite this Hinglish note as a concise professional English message.",
            "₹8,350 final hai. Invoice 23 March ko bhejunga.",Tool.rewrite))
        assertEquals(Tool.rewrite,third.tool)
        assertTrue(third.text.contains("8,350"))
        assertTrue(third.text,third.text.contains("invoice",true))
        assertTrue(third.text,Regex("""(?i)I(?:[’']ll| will)""").containsMatchIn(third.text))
    }
    @Test fun planAndFollowUp(){
        val lib=System.getenv("RELAY_JNI")
        assumeTrue(!lib.isNullOrBlank())
        System.load(lib)
        val model=File("../models", Models.CHAT_FILE).canonicalPath
        val agent=Agent({p,g->Models.hostTurn(model,p,g).also{println("Call: $it")}})
        val plan=agent.run(Request("Make a step-by-step task plan to prepare for a maths exam. Give me four steps."))
        assertEquals(Tool.plan,plan.tool)
        val data=org.json.JSONObject(plan.text)
        assertTrue(data.getString("title").isNotBlank())
        assertTrue(data.getJSONArray("steps").length() in 3..8)
        val follow=agent.run(Request("Which room is it in? Reply only with the room number.",
            previous="User: When is rehearsal?\nTavi: Rehearsal is at 5 pm in room 317."))
        assertEquals(Tool.answer,follow.tool)
        assertTrue(follow.text,follow.text.contains("317"))
    }
}
