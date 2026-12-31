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
import cz.uz.trener.data.Repozitar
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

@Composable
private inline fun <reified VM : ViewModel> model(crossinline vytvor: () -> VM): VM =
    viewModel(factory = viewModelFactory { initializer { vytvor() } })

/** Otevře cíl přímo nad úvodem, takže Zpět vede vždy na úvod. */
private fun NavHostController.zUvoduNa(cil: Any) = navigate(cil) {
    popUpTo<Uvod>()
    launchSingleTop = true
}

@Composable
fun Navigace(repozitar: Repozitar, efekty: Boolean = true, onEfekty: (Boolean) -> Unit = {}) =
    CompositionLocalProvider(LokalniEfekty provides efekty) { Cile(repozitar, onEfekty) }

@Composable
private fun Cile(repozitar: Repozitar, onEfekty: (Boolean) -> Unit) {
    val nav = rememberNavController()
    val naUvod: () -> Unit = { nav.popBackStack<Uvod>(inclusive = false) }

    NavHost(nav, startDestination = Uvod) {
        composable<Uvod> {
            val vm = model { UvodViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            UvodObrazovka(
                stav = stav,
                onUceni = { vm.zacniUceni { nav.zUvoduNa(Uceni(it)) } },
                onTest = { vm.zacniTest { nav.zUvoduNa(OstryTest(it)) } },
                onPokracujUceni = { nav.zUvoduNa(Uceni(it)) },
                onPokracujTest = { nav.zUvoduNa(OstryTest(it)) },
                onPrehled = { nav.zUvoduNa(Prehled) },
                onOdznaky = { nav.zUvoduNa(Odznaky) },
                onEfekty = onEfekty,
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
            val vm = model { OdznakyViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            OdznakyObrazovka(stav, naUvod)
        }
        composable<Prehled> {
            val vm = model { PrehledViewModel(repozitar) }
            val stav by vm.stav.collectAsStateWithLifecycle()
            PrehledObrazovka(stav, onTest = { nav.navigate(Vysledek(it)) }, onZpet = naUvod)
        }
    }
}
