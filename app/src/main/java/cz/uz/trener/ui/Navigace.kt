package cz.uz.trener.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.uz.trener.data.Predvolby
import cz.uz.trener.data.Repozitar
import cz.uz.trener.domain.Hlasky
import cz.uz.trener.domain.Zvuk
import kotlinx.serialization.Serializable

// Cíle nesmí být private, navigace si jejich serializátor hledá reflexí.
@Serializable
internal object Uvod

@Serializable
internal data class Uceni(val sezeniId: Long)

@Serializable
internal data class OstryTest(val sezeniId: Long)

@Serializable
internal data class Vysledek(val sezeniId: Long, val prave: Boolean = false)

@Serializable
internal object Prehled

@Serializable
internal object Odznaky

@Serializable
internal object CilKancelar

@Composable
private inline fun <reified VM : ViewModel> model(crossinline vytvor: () -> VM): VM =
    viewModel(factory = viewModelFactory { initializer { vytvor() } })

/** Otevře cíl přímo nad úvodem, takže Zpět vede vždy na úvod. */
private fun NavHostController.zUvoduNa(cil: Any) = navigate(cil) {
    popUpTo<Uvod>()
    launchSingleTop = true
}

@Composable
fun Navigace(
    repozitar: Repozitar,
    predvolby: Predvolby = Predvolby(),
    onPredvolby: (Predvolby) -> Unit = {},
    hlasky: Hlasky = Hlasky(),
    zvuk: (Zvuk, Float) -> Unit = { _, _ -> },
) {
    val prehraj: (Zvuk, Float) -> Unit = if (predvolby.zvuky) zvuk else ({ _, _ -> })
    CompositionLocalProvider(
        LokalniEfekty provides predvolby.efekty,
        LokalniZvuk provides prehraj,
        LokalniHlasky provides hlasky,
    ) { Cile(repozitar, predvolby, onPredvolby) }
}

@Composable
private fun Cile(repozitar: Repozitar, predvolby: Predvolby, onPredvolby: (Predvolby) -> Unit) {
    val nav = rememberNavController()
    val naUvod: () -> Unit = { nav.popBackStack<Uvod>(inclusive = false) }

    NavHost(nav, startDestination = Uvod) {
        composable<Uvod> {
            val vm = model { UvodViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            val naUceni: (Long) -> Unit = { nav.zUvoduNa(Uceni(it)) }
            UvodObrazovka(
                stav = stav,
                predvolby = predvolby,
                akce = AkceUvodu(
                    uceni = { vm.zacniUceni(naUceni) },
                    posta = { vm.zacniPostu(naUceni) },
                    resty = { vm.zacniResty(naUceni) },
                    test = { vm.zacniTest { nav.zUvoduNa(OstryTest(it)) } },
                    pokracujUceni = naUceni,
                    pokracujTest = { nav.zUvoduNa(OstryTest(it)) },
                    prehled = { nav.zUvoduNa(Prehled) },
                    odznaky = { nav.zUvoduNa(Odznaky) },
                    kancelar = { nav.zUvoduNa(CilKancelar) },
                    predvolby = onPredvolby,
                ),
            )
        }
        composable<Uceni> { zaznam ->
            val vm = model { UceniViewModel(zaznam.toRoute<Uceni>().sezeniId, repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            UceniObrazovka(
                stav = stav,
                onVyber = vm::vyber,
                onPotvrd = vm::potvrd,
                onDalsi = vm::dalsi,
                onProcvicChyby = { vm.procvicChyby { nav.zUvoduNa(Uceni(it)) } },
                onZpet = naUvod,
            )
        }
        composable<OstryTest> { zaznam ->
            val sezeniId = zaznam.toRoute<OstryTest>().sezeniId
            val vm = model { TestViewModel(sezeniId, repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            LaunchedEffect(stav is StavTestu.Odevzdano) {
                if (stav is StavTestu.Odevzdano) nav.zUvoduNa(Vysledek(sezeniId, prave = true))
            }
            TestObrazovka(
                stav = stav,
                onVyber = vm::vyber,
                onJdiNa = vm::jdiNa,
                onOznac = vm::prepniOznaceni,
                onOdevzdej = vm::odevzdej,
                onZpet = naUvod,
            )
        }
        composable<Vysledek> { zaznam ->
            val cil = zaznam.toRoute<Vysledek>()
            val vm = model { VysledekViewModel(cil.sezeniId, repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            VysledekObrazovka(
                stav = stav,
                prave = cil.prave,
                onProcvicChyby = { vm.procvicChyby { nav.zUvoduNa(Uceni(it)) } },
                onZpet = { nav.popBackStack() },
            )
        }
        composable<Odznaky> {
            val vm = model { PostupViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            OdznakyObrazovka(stav?.kariera, naUvod)
        }
        composable<CilKancelar> {
            val vm = model { PostupViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            KancelarObrazovka(
                kancelar = stav?.kancelar,
                jmeno = predvolby.jmenoSovy,
                onJmeno = { onPredvolby(predvolby.copy(jmenoSovy = it)) },
                onZpet = naUvod,
            )
        }
        composable<Prehled> {
            val vm = model { PrehledViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            PrehledObrazovka(stav, onTest = { nav.navigate(Vysledek(it)) }, onZpet = naUvod)
        }
    }
}
