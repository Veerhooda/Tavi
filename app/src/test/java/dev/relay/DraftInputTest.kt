package dev.relay

import org.junit.Assert.*
import org.junit.Test

class DraftInputTest {
    @Test fun inlineRewriteAuditsTheBodyAndRejectsChangedFacts(){
        val calls=ArrayDeque(listOf(
            """{"tool":"rewrite","text":"We will send the invoice on 13 April."}""",
            """{"tool":"rewrite","text":"I will send the invoice dated 13 April."}""",
            """{"tool":"rewrite","text":"I will send the invoice on 13 April."}""",
            """{"tool":"verify","text":"OK"}"""
        ))
        val source="Invoice 13 April ko bhejunga."
        val result=Agent({_,_->calls.removeFirst()}).run(Request("Please rewrite professionally: $source"))
        assertEquals(source,result.protectedSource)
        assertEquals(2,result.trace.count{it=="Rejected rewrite"})
        assertNull(result.error(result.text))
        assertNotNull(result.error(result.text.replace("13","16")))
    }

    @Test fun followUpUsesLatestDraftAndAddsExactSeparateAmount(){
        val previous="User: First\nTavi: Old\nUser: Second\nTavi: Meet on 9 May."
        val calls=ArrayDeque(listOf(
            """{"tool":"whatsapp","text":"See you on 9 May!\nWarm regards,\nTavi ✨"}""",
            """{"tool":"verify","text":"OK"}"""
        ))
        val result=Agent({_,_->calls.removeFirst()}).run(Request(
            "Make it warmer for WhatsApp and add the total for 12 tickets at £3.45 each on a separate line.",
            previous=previous))
        assertEquals("See you on 9 May!\n12 tickets × £3.45 = £41.40",result.text)
        assertNull(result.error(result.text))
        assertNotNull(result.error(result.text.replace("41.4","42")))
    }

    @Test fun timeChangeKeepsTheLatestEventAndAvoidsAmbiguousTimes(){
        val r=Request("Move it to 11 am. Draft a calendar entry and email.",
            previous="User: Workshop in room 41 on 2 June at 9 am\nTavi: Workshop — Room 41, 2 June at 9 am")
        val preview=Agent({_,_->error("No inference needed")}).run(r)
        assertTrue(preview.text.contains("2 June at 11 am · Room 41"))
        assertFalse(preview.text.contains("9 am"))
        assertNotNull(preview.error(preview.text.replace("41","14")))
        assertNull(DraftInput.eventDrafts(r.copy(previous=r.previous+" or 3 pm")))
        assertNull(DraftInput.eventDrafts(r.copy(previous=r.previous.replace("Room 41","Room 20"))))
    }

    @Test fun checklistWithoutHeadingKeepsSeparateEventAndEmailControls(){
        val request = Request("Move it to 4 pm. Draft a calendar entry and email.",
            previous="User: Make a checklist for a workshop in Room 42 on 6 June at 3 pm.\nTavi: ☑ Set up Room 42 at 3 pm on 6 June.")
        val result = DraftInput.eventDrafts(request)!!
        val sections = DraftInput.sections(result.text)!!
        assertTrue(sections.all { it.contains("4 pm") && it.contains("Room 42") })
        assertNull(DraftInput.eventDrafts(request.copy(previous=request.previous.replace("Set up Room 42","Set up Room 41"))))
    }

    @Test fun attachedTextAndUnrelatedCommandsRemainIntact(){
        assertNull(DraftInput.extract(Request("Rewrite: other","attached")))
        assertNull(DraftInput.extract(Request("Make that shorter")))
        assertNull(DraftInput.extract(Request("Move it to 7 pm",previous="User: time\nTavi: 6 pm")))
    }

    @Test fun previewDoesNotOfferPersistentPlan(){
        for(text in listOf("No saved tasks. Show a checklist.","Draft only. Give a calendar entry and email.",
            "No tools, reminders, or saved tasks. Show a checklist.","Do not save this plan.")){
            val answer=Agent({_,grammar->
                assertFalse(grammar.contains("plan"))
                """{"tool":"answer","text":"Preview"}"""
            }).run(Request(text))
            assertEquals(Tool.answer,answer.tool)
        }
        assertFalse(DraftInput.previewOnly("Save the plan"))
    }
}
