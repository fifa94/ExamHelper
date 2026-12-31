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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import cz.uz.trener.data.Vzhled
import cz.uz.trener.ui.Navigace
import cz.uz.trener.ui.TemaTrener
import kotlinx.coroutines.launch

class HlavniAktivita : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nastavListy(tmavy = false)
        val aplikace = application as Aplikace
        setContent {
            // null = nastavení se ještě čte. Nic se neukáže, aby neproblikla uvítací obrazovka.
            val nactene by aplikace.nastaveni.predvolby.collectAsStateWithLifecycle(initialValue = null)
            val predvolby = nactene ?: return@setContent
            val tmavy = when (predvolby.vzhled) {
                Vzhled.SYSTEM -> isSystemInDarkTheme()
                Vzhled.SVETLY -> false
                Vzhled.TMAVY -> true
            }
            LaunchedEffect(tmavy) { nastavListy(tmavy) }
            TemaTrener(tmavy) {
                Navigace(
                    repozitar = aplikace.repozitar,
                    predvolby = predvolby,
                    onUprav = { zmena -> lifecycleScope.launch { aplikace.nastaveni.uprav(zmena) } },
                    hlasky = aplikace.hlasky,
                    zvuk = aplikace.zvuky::prehraj,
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
