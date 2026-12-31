package cz.uz.trener

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import cz.uz.trener.data.Predvolby
import cz.uz.trener.ui.Navigace
import cz.uz.trener.ui.TemaTrener
import kotlinx.coroutines.launch

class HlavniAktivita : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Nahoře je vždy petrolejová plocha, ikony ve stavové liště proto musí být světlé.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val aplikace = application as Aplikace
        setContent {
            val predvolby by aplikace.nastaveni.predvolby.collectAsStateWithLifecycle(initialValue = Predvolby())
            TemaTrener {
                Navigace(
                    repozitar = aplikace.repozitar,
                    predvolby = predvolby,
                    onPredvolby = { lifecycleScope.launch { aplikace.nastaveni.uloz(it) } },
                    hlasky = aplikace.hlasky,
                    zvuk = aplikace.zvuky::prehraj,
                )
            }
        }
    }
}
