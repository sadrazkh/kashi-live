package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class RemindersTest {
    @Test fun earlyReminderIsDeliveredOnlyOnce() {
        val service=Reminders(RuntimeEnvironment.getApplication())
        val c=Channel("test","Test","","","","")
        val p=Programme("Football",600000,900000)
        service.toggle(c,p,1000,early=true)
        assertTrue(service.due(299999).isEmpty())
        assertTrue(service.due(300000).single().contains("Football"))
        assertTrue(service.due(600000).isEmpty())
    }

    @Test fun canCancelAndDeliverOnlyOnceWhileFresh() {
        val app = RuntimeEnvironment.getApplication()
        val service = Reminders(app)
        val c = Channel("test","Test","شبکه","","","")
        val p = Programme("برنامه",100000L,500000L)
        service.toggle(c,p,1000)
        service.toggle(c,p,1001)
        assertTrue(service.due(100000).isEmpty())
        service.toggle(c,p,1002)
        assertTrue(service.due(90000).isEmpty())
        assertTrue(Reminders(app).due(105000).single().contains(p.title))
        assertTrue(service.due(105001).isEmpty())
        service.toggle(c,p,2000)
        assertTrue(service.due(225000).isEmpty())
        assertTrue(app.getSharedPreferences("reminders",0).all.isEmpty())
    }
}
