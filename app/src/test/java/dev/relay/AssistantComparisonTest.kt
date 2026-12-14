package dev.relay

import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Local replay only. No accounts, chat clients or saved conversation data. */
class AssistantComparisonTest {
    private fun replay(vararg cases:Int):List<Proposal>{
        val lib=System.getenv("RELAY_JNI")
        assumeTrue(!lib.isNullOrBlank())
        System.load(requireNotNull(lib))
        val path=File("../models", Models.CHAT_FILE).canonicalPath
        val agent=Agent({prompt,grammar->Models.hostTurn(path,prompt,grammar)})
        val inputs=javaClass.getResourceAsStream("/assistant-prompts.txt")!!.bufferedReader().use{it.readLines()}
        var history=""
        return cases.map{n->
            val prompt=inputs[n-1]
            val result=agent.run(Request(prompt,previous=history,preferences="Messages: Professional; email: Professional"))
            println("Case $n · ${result.tool}\n${result.text}")
            history+="User: $prompt\nTavi: ${result.text}\n"
            result
        }
    }

    @Test fun invoiceAndFollowUp(){
        val (draft,message)=replay(1,2)
        assertEquals(Tool.rewrite,draft.tool)
        assertEquals(Tool.whatsapp,message.tool)
        for(result in listOf(draft,message)){
            assertNotNull(result.protectedSource)
            assertNull(result.error(result.text))
            assertTrue(result.text,Regex("""(?i)\bsend\b.*\bon 23 March""").containsMatchIn(result.text))
        }
        assertTrue(message.text,message.text.endsWith("\n37 prints × ₹83 = ₹3,071"))
    }

    @Test fun studySession(){
        val (checklist,updated)=replay(3,4)
        assertEquals(Tool.answer,checklist.tool)
        assertEquals(1,checklist.text.count{it=='☑'})
        assertEquals(2,checklist.text.count{it=='☐'})
        assertEquals(Tool.answer,updated.tool)
        for(field in listOf("317","24 February","7 pm","email","calendar"))
            assertTrue(updated.text,updated.text.contains(field,true))
    }

    @Test fun pooledRate(){
        val report=replay(5).single()
        assertEquals(Tool.answer,report.tool)
        assertTrue(report.text,Regex("""\b30\b""").containsMatchIn(report.text))
        assertTrue(report.text,Regex("""\b10(?:\.0+)?\s*%""").containsMatchIn(report.text))
    }
}
