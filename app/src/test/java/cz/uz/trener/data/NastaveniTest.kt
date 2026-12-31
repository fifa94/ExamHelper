package cz.uz.trener.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NastaveniTest {
    @Test
    fun `ulozi se vsechno a datum jde smazat`() = runBlocking {
        val nastaveni = Nastaveni(ApplicationProvider.getApplicationContext())
        assertEquals(Predvolby(), nastaveni.predvolby.first())
        val nove = Predvolby(true, "Jano", 20_900, "Berta", BarvaSovy.SEDA, Vzhled.TMAVY, efekty = false, zvuky = false, setOf("ob-001"))
        nastaveni.uprav { nove }
        assertEquals(nove, nastaveni.predvolby.first())
        nastaveni.uprav { it.copy(denZkousky = null) }
        assertEquals(nove.copy(denZkousky = null), nastaveni.predvolby.first())
    }
}
