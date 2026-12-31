package cz.uz.trener.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.uz.trener.R
import cz.uz.trener.data.Denik
import cz.uz.trener.data.Predvolby
import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.StavBanky
import cz.uz.trener.data.sestavHlaseni
import cz.uz.trener.domain.Hlasky
import cz.uz.trener.domain.Zvuk
import cz.uz.trener.domain.den
import cz.uz.trener.domain.textProChat
import java.time.ZoneId
import kotlin.reflect.KClass
import kotlinx.serialization.Serializable

// Cíle nesmí být private, navigace si jejich serializátor hledá reflexí.
@Serializable
internal object Domu

@Serializable
internal object Testy

@Serializable
internal object Pokrok

@Serializable
internal object CilNastaveni

@Serializable
internal object Cvicny

@Serializable
internal object PredTestem

@Serializable
internal data class Uceni(val sezeniId: Long)

@Serializable
internal data class OstryTest(val sezeniId: Long)

@Serializable
internal data class Vysledek(val sezeniId: Long, val prave: Boolean = false)

@Serializable
internal object Odznaky

@Serializable
internal object CilKancelar

@Serializable
internal object Licence

@Serializable
internal object KontrolaOdpovedi

@Serializable
internal object CilHlaseni

private class Zalozka(val cil: Any, val trida: KClass<*>, val nazev: String, @DrawableRes val ikona: Int)

private val ZALOZKY = listOf(
    Zalozka(Domu, Domu::class, "Domů", R.drawable.ic_domu),
    Zalozka(Testy, Testy::class, "Testy", R.drawable.ic_testy),
    Zalozka(Pokrok, Pokrok::class, "Pokrok", R.drawable.ic_pokrok),
    Zalozka(CilNastaveni, CilNastaveni::class, "Nastavení", R.drawable.ic_nastaveni),
)

private fun NavDestination?.zalozka(): Zalozka? = ZALOZKY.find { this?.hasRoute(it.trida) == true }

@Composable
private inline fun <reified VM : ViewModel> model(crossinline vytvor: () -> VM): VM =
    viewModel(factory = viewModelFactory { initializer { vytvor() } })

private fun NavHostController.otevri(cil: Any) = navigate(cil) { launchSingleTop = true }

/** Nahradí současnou obrazovku, Zpět se na ni už nevrátí. */
private fun NavHostController.nahrad(cil: Any) {
    val nynejsi = currentBackStackEntry?.destination?.id
    navigate(cil) {
        if (nynejsi != null) popUpTo(nynejsi) { inclusive = true }
        launchSingleTop = true
    }
}

/** Záložky si pamatují svůj stav a Zpět z nich vede na Domů. */
private fun NavHostController.prepni(cil: Any) = navigate(cil) {
    popUpTo<Domu> { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun Navigace(
    repozitar: Repozitar,
    predvolby: Predvolby = Predvolby(uvitana = true),
    onUprav: ((Predvolby) -> Predvolby) -> Unit = {},
    hlasky: Hlasky = Hlasky(),
    zvuk: (Zvuk, Float) -> Unit = { _, _ -> },
    denik: Denik? = null,
) {
    val prehraj: (Zvuk, Float) -> Unit = if (predvolby.zvuky) zvuk else ({ _, _ -> })
    val context = LocalContext.current
    CompositionLocalProvider(
        LokalniKopirovani provides { otazky ->
            context.zkopiruj(textProChat(otazky))
            onUprav { p -> p.copy(kopirovane = otazky.map { it.id }.toSet()) }
        },
        LokalniEfekty provides predvolby.efekty,
        LokalniZvuk provides prehraj,
        LokalniHlasky provides hlasky,
        LokalniBarvaSovy provides predvolby.barvaSovy,
    ) {
        val dnes = den(repozitar.hodiny(), ZoneId.systemDefault())
        if (predvolby.uvitana) Cile(repozitar, predvolby, dnes, onUprav, denik) else UvitaniObrazovka(dnes, onUprav)
    }
}

@Composable
private fun Cile(
    repozitar: Repozitar,
    predvolby: Predvolby,
    dnes: Long,
    onUprav: ((Predvolby) -> Predvolby) -> Unit,
    denik: Denik?,
) {
    val nav = rememberNavController()
    val zpet: () -> Unit = { nav.popBackStack() }
    val naUceni: (Long) -> Unit = { nav.otevri(Uceni(it)) }
    val naTest: (Long) -> Unit = { nav.otevri(OstryTest(it)) }
    val zaznamNyni by nav.currentBackStackEntryAsState()
    LaunchedEffect(zaznamNyni?.id) {
        zaznamNyni?.destination?.route?.let { denik?.zapis("Obrazovka ${it.substringAfterLast(".")}") }
    }

    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        Box(Modifier.weight(1f)) {
            NavHost(
                nav,
                startDestination = Domu,
                // Mezi záložkami se jen prolíná, hlubší obrazovka přijede zprava.
                enterTransition = {
                    if (targetState.destination.zalozka() != null) fadeIn(tween(180))
                    else slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(240))
                },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(180)) },
                popExitTransition = {
                    if (initialState.destination.zalozka() != null) fadeOut(tween(160))
                    else slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(220))
                },
            ) {
                composable<Domu> {
                    val spadla = denik?.novyPad?.collectAsStateWithLifecycle()?.value == true
                    val vm = model { UvodViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    DomuObrazovka(
                        stav,
                        predvolby,
                        dnes,
                        AkceDomu(
                            uceni = { vm.zacniUceni(naUceni) },
                            posta = { vm.zacniPostu(naUceni) },
                            resty = { vm.zacniResty(naUceni) },
                            pokracujUceni = naUceni,
                            pokracujTest = naTest,
                            odznaky = { nav.otevri(Odznaky) },
                            kancelar = { nav.otevri(CilKancelar) },
                            nahlasit = { nav.otevri(CilHlaseni) },
                            zahoditPad = { denik?.vyrizeno() },
                        ),
                        spadla,
                    )
                }
                composable<Testy> {
                    val vm = model { UvodViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    TestyObrazovka(stav, { nav.otevri(Cvicny) }, { nav.otevri(PredTestem) }, naTest)
                }
                composable<Pokrok> {
                    val vm = model { PrehledViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    PokrokObrazovka(
                        stav,
                        onTest = { nav.otevri(Vysledek(it)) },
                        onOdznaky = { nav.otevri(Odznaky) },
                        onKancelar = { nav.otevri(CilKancelar) },
                    )
                }
                composable<CilNastaveni> {
                    val banka by repozitar.banka.stav.collectAsStateWithLifecycle()
                    NastaveniObrazovka(
                        predvolby,
                        (banka as? StavBanky.Pripravena)?.sada,
                        dnes,
                        onUprav,
                        onHlaseni = { nav.otevri(CilHlaseni) },
                        onKontrola = { nav.otevri(KontrolaOdpovedi) },
                        onLicence = { nav.otevri(Licence) },
                    )
                }
                composable<Cvicny> {
                    val vm = model { UvodViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    CvicnyObrazovka(
                        stav,
                        onZacni = { okruhy, zamereni, pocet ->
                            vm.zacniCvicny(okruhy, zamereni, pocet) { nav.nahrad(Uceni(it)) }
                        },
                        onZpet = zpet,
                    )
                }
                composable<PredTestem> {
                    val vm = model { UvodViewModel(repozitar) }
                    PredTestemObrazovka({ vm.zacniTest { nav.nahrad(OstryTest(it)) } }, zpet)
                }
                composable<Uceni> { zaznam ->
                    val vm = model { UceniViewModel(zaznam.toRoute<Uceni>().sezeniId, repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    UceniObrazovka(
                        stav = stav,
                        onVyber = vm::vyber,
                        onPotvrd = vm::potvrd,
                        onDalsi = vm::dalsi,
                        onProcvicChyby = { vm.procvicChyby { nav.nahrad(Uceni(it)) } },
                        onZpet = zpet,
                    )
                }
                composable<OstryTest> { zaznam ->
                    val sezeniId = zaznam.toRoute<OstryTest>().sezeniId
                    val vm = model { TestViewModel(sezeniId, repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    LaunchedEffect(stav is StavTestu.Odevzdano) {
                        if (stav is StavTestu.Odevzdano) nav.nahrad(Vysledek(sezeniId, prave = true))
                    }
                    TestObrazovka(
                        stav = stav,
                        onVyber = vm::vyber,
                        onJdiNa = vm::jdiNa,
                        onOznac = vm::prepniOznaceni,
                        onOdevzdej = vm::odevzdej,
                        onZpet = zpet,
                    )
                }
                composable<Vysledek> { zaznam ->
                    val cil = zaznam.toRoute<Vysledek>()
                    val vm = model { VysledekViewModel(cil.sezeniId, repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    VysledekObrazovka(
                        stav = stav,
                        prave = cil.prave,
                        onProcvicChyby = { vm.procvicChyby { nav.nahrad(Uceni(it)) } },
                        onZpet = zpet,
                    )
                }
                composable<Odznaky> {
                    val vm = model { PostupViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    OdznakyObrazovka(stav?.kariera, zpet)
                }
                composable<CilKancelar> {
                    val vm = model { PostupViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    KancelarObrazovka(
                        kancelar = stav?.kancelar,
                        jmeno = predvolby.jmenoSovy,
                        onJmeno = { nove -> onUprav { it.copy(jmenoSovy = nove) } },
                        onZpet = zpet,
                    )
                }
                composable<KontrolaOdpovedi> {
                    val vm = model { NavrhyViewModel(repozitar) }
                    val stav by vm.stav.collectAsStateWithLifecycle()
                    val zprava by vm.zprava.collectAsStateWithLifecycle()
                    val context = LocalContext.current
                    NavrhyObrazovka(
                        stav,
                        zprava,
                        AkceNavrhu(
                            vloz = { vm.vloz(context.zeSchranky(), predvolby.kopirovane) },
                            otevriChat = context::otevriChat,
                            odkaz = context::otevriAdresu,
                            smaz = vm::smaz,
                            sdilej = { vm.exportuj(context::sdilejNavrhy) },
                        ),
                        zpet,
                    )
                }
                composable<CilHlaseni> {
                    val context = LocalContext.current
                    HlaseniObrazovka(
                        sestav = { denik?.let { sestavHlaseni(context, it, repozitar, predvolby) }.orEmpty() },
                        onPoslat = {
                            context.sdilejHlaseni(it)
                            denik?.vyrizeno()
                        },
                        onZpet = zpet,
                    )
                }
                composable<Licence> { LicenceObrazovka(zpet) }
            }
        }
        val zalozka = zaznamNyni?.destination.zalozka()
        if (zalozka != null) SpodniNavigace(zalozka) { nav.prepni(it.cil) }
    }
}

@Composable
private fun SpodniNavigace(vybrana: Zalozka, onZalozka: (Zalozka) -> Unit) {
    HorizontalDivider(color = barvy.line)
    NavigationBar(containerColor = barvy.bg) {
        ZALOZKY.forEach { zalozka ->
            NavigationBarItem(
                selected = zalozka === vybrana,
                onClick = { onZalozka(zalozka) },
                icon = { Ikona(zalozka.ikona, if (zalozka === vybrana) barvy.naTop else barvy.mute) },
                label = { Text(zalozka.nazev, style = Pisma.male, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = barvy.top,
                    selectedTextColor = barvy.ink,
                    unselectedTextColor = barvy.mute,
                ),
            )
        }
    }
}
