package cz.uz.trener

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import cz.uz.trener.data.Vzhled
import cz.uz.trener.data.sestavHlaseni
import cz.uz.trener.ui.HlaseniObrazovka
import cz.uz.trener.ui.Navigace
import cz.uz.trener.ui.TemaTrener
import cz.uz.trener.ui.sdilejHlaseni
import kotlinx.coroutines.launch

class HlavniAktivita : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nastavListy(tmavy = false)
        val aplikace = application as Aplikace
        setContent {
            var sluzbyNeboNic by remember { mutableStateOf(aplikace.sluzby) }
            val sluzby = sluzbyNeboNic
            if (sluzby == null) {
                TemaTrener(isSystemInDarkTheme()) {
                    HlaseniObrazovka(
                        sestav = { sestavHlaseni(this, aplikace.denik, repozitar = null, nastaveni = null) },
                        onPoslat = {
                            sdilejHlaseni(it)
                            aplikace.denik.vyrizeno()
                        },
                        onZnovu = {
                            aplikace.zkusitZnovu()
                            sluzbyNeboNic = aplikace.sluzby
                        },
                    )
                }
                return@setContent
            }
            // null = nastavení se ještě čte. Nic se neukáže, aby neproblikla uvítací obrazovka.
            val nactene by sluzby.nastaveni.predvolby.collectAsStateWithLifecycle(initialValue = null)
            val predvolby = nactene ?: return@setContent
            val tmavy = when (predvolby.vzhled) {
                Vzhled.SYSTEM -> isSystemInDarkTheme()
                Vzhled.SVETLY -> false
                Vzhled.TMAVY -> true
            }
            LaunchedEffect(tmavy) { nastavListy(tmavy) }
            TemaTrener(tmavy) {
                Navigace(
                    repozitar = sluzby.repozitar,
                    predvolby = predvolby,
                    onUprav = { zmena -> lifecycleScope.launch { sluzby.nastaveni.uprav(zmena) } },
                    hlasky = sluzby.hlasky,
                    zvuk = sluzby.zvuky::prehraj,
                    denik = aplikace.denik,
                )
            }
        }
    }

    /** Nahoře je vždy petrolejová plocha se světlými ikonami, dole se ikony řídí vzhledem aplikace. */
    private fun nastavListy(tmavy: Boolean) = enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { tmavy },
    )
}
