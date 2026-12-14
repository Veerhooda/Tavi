package dev.relay
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class MonthTest{
    @Test fun weeks(){
        for(y in 2024..2030)for(m in 1..12){
            val month=YearMonth.of(y,m)
            val dates=monthGrid(month)
            assertEquals(0,dates.size%7)
            assertEquals((1..month.lengthOfMonth()).map{month.atDay(it)},dates.filterNotNull())
            dates.forEachIndexed{i,d->if(d!=null)assertEquals(i%7+1,d.dayOfWeek.value)}
        }
    }
    @Test fun prompt(){
        assertEquals(2,School.matches(School.prompt).size)
        assertEquals("Joan Fernandez",School.matches("Find school supplies").first().sender)
        assertEquals("Emiko Sato",School.matches("fundraiser").single().sender)
        assertTrue(School.matches("ocean").isEmpty())
    }
}
