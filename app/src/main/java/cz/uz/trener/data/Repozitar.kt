package cz.uz.trener.data

import androidx.room.withTransaction
import cz.uz.trener.domain.LIMIT_TESTU_MS
import cz.uz.trener.domain.Navrh
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Rezim
import cz.uz.trener.domain.StavUceni
import cz.uz.trener.domain.losujTest
import cz.uz.trener.domain.vyberOtazky
import cz.uz.trener.domain.vyberPostu
import cz.uz.trener.domain.vyhodnotTest
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [rozsah] žije stejně dlouho jako aplikace a spouští úlohy v pořadí zadání.
 * [hodiny] a [random] jdou zvenku, aby šlo všechno testovat.
 */
class Repozitar(
    private val db: Databaze,
    val banka: Banka,
    private val rozsah: CoroutineScope,
    val hodiny: () -> Long,
    val random: Random,
) {
    private val zamek = Mutex()

    val rozdelanaUceni: Flow<List<Sezeni>> = db.sezeni().rozdelanaUceni()
    val rozdelanyTest: Flow<Sezeni?> = db.sezeni().rozdelanyTest()
    val posty: Flow<List<Sezeni>> = db.sezeni().posty()
    val hotoveTesty: Flow<List<Sezeni>> = db.sezeni().hotoveTesty()
    val historie: Flow<List<Odpoved>> = db.odpovedi().historie().map { r -> r.map { it.doDomeny() } }

    val navrhy: Flow<List<Navrh>> = db.navrhy().vsechny().map { r -> r.map { it.doDomeny() } }

    val stavUceni: Flow<StavUceni> =
        combine(banka.stav.filterIsInstance<StavBanky.Pripravena>(), historie) { stav, historie ->
            StavUceni(stav.sada.otazky, historie)
        }

    /** Zápis doběhne, i když se obrazovka mezitím zavře. Zápisy jdou jeden po druhém. */
    fun zapis(blok: suspend Repozitar.() -> Unit): Job =
        rozsah.launch { zamek.withLock { blok() } }

    /** Před obnovou sezení: počká na odpovědi, které se ještě ukládají. */
    suspend fun pockejNaZapisy() = zapis {}.join()

    suspend fun sezeni(id: Long): Sezeni? = db.sezeni().podleId(id)

    suspend fun odpovediSezeni(id: Long): List<Odpoved> =
        db.odpovedi().zeSezeni(id).map { it.doDomeny() }

    /** Vybere otázky a založí učení. Vrátí null, když není z čeho vybírat. */
    suspend fun zacniUceni(stav: StavUceni, pocet: Int): Long? =
        zacniUceni(vyberOtazky(stav, pocet, hodiny(), random).map { it.id })

    suspend fun zacniPostu(stav: StavUceni): Long? =
        zacniUceni(vyberPostu(stav, hodiny(), random).map { it.id }, DruhUceni.POSTA)

    /** Rozdělané učení jiného druhu zůstane, stejného druhu se uzavře. */
    suspend fun zacniUceni(otazky: List<String>, druh: DruhUceni = DruhUceni.BEZNE): Long? {
        if (otazky.isEmpty()) return null
        return db.withTransaction {
            val ted = hodiny()
            db.sezeni().ukonciUceni(druh, ted)
            db.sezeni().vloz(Sezeni(rezim = Rezim.UCENI, zacatek = ted, otazky = otazky, druh = druh))
        }
    }

    suspend fun zacniTest(): Long {
        val vylosovane = losujTest(banka.sada().otazky, random = random).map { it.id }
        val ted = hodiny()
        return db.sezeni().vloz(
            Sezeni(
                rezim = Rezim.TEST,
                zacatek = ted,
                limitDo = ted + LIMIT_TESTU_MS,
                otazky = vylosovane,
            ),
        )
    }

    suspend fun ulozOdpovedUceni(odpoved: Odpoved, fronta: List<String>) = db.withTransaction {
        db.odpovedi().vloz(odpoved.doRadku())
        db.sezeni().zmenFrontu(odpoved.sezeniId, fronta)
    }

    /** Novější odpověď k téže otázce nahradí starší. */
    suspend fun ulozNavrhy(navrhy: List<Navrh>) {
        val klic = banka.sada().klic
        db.withTransaction {
            navrhy.forEach {
                db.navrhy().smaz(it.otazkaId)
                db.navrhy().vloz(
                    NavrhRadek(
                        otazkaId = it.otazkaId,
                        stara = klic[it.otazkaId],
                        nova = it.nova,
                        zdroj = it.zdroj,
                        duvod = it.duvod,
                        poznamka = it.poznamka,
                        jistotaVysoka = it.jistotaVysoka,
                        datum = hodiny(),
                        odkaz = it.odkaz,
                    ),
                )
            }
        }
    }

    suspend fun smazNavrh(otazkaId: String) = db.navrhy().smaz(otazkaId)

    suspend fun dokonciUceni(id: Long) = db.sezeni().ukonci(id, hodiny())

    /** Nová odpověď nahradí předchozí. Po odevzdání nebo po limitu se nic nezmění. */
    suspend fun ulozOdpovedTestu(odpoved: Odpoved) = db.withTransaction {
        val sezeni = db.sezeni().podleId(odpoved.sezeniId)
        val limit = sezeni?.limitDo
        if (limit != null && sezeni.konec == null && odpoved.cas < limit) {
            db.odpovedi().smaz(odpoved.sezeniId, odpoved.otazkaId)
            db.odpovedi().vloz(odpoved.doRadku())
        }
    }

    suspend fun ulozMistoTestu(id: Long, pozice: Int, oznacene: Set<String>) =
        db.sezeni().zmenMisto(id, pozice, oznacene.toList())

    /** Uzavře test a doplní prázdné odpovědi. Druhé odevzdání téhož testu nic neudělá. */
    suspend fun odevzdejTest(id: Long) {
        val klic = banka.sada().klic
        db.withTransaction {
            val sezeni = db.sezeni().podleId(id) ?: return@withTransaction
            val limit = sezeni.limitDo
            if (sezeni.konec != null || limit == null) return@withTransaction

            val konec = minOf(hodiny(), limit)
            val zodpovezene = db.odpovedi().zeSezeni(id).map { it.otazkaId }.toSet()
            db.odpovedi().vloz(
                sezeni.otazky.filter { it !in zodpovezene }.map {
                    OdpovedRadek(
                        otazkaId = it,
                        zvolena = null,
                        cas = konec,
                        trvaniMs = 0,
                        jistota = null,
                        rezim = Rezim.TEST,
                        sezeniId = id,
                    )
                },
            )
            val vysledek = vyhodnotTest(odpovediSezeni(id), klic)
            db.sezeni().ulozVysledek(id, konec, vysledek.spravne, vysledek.celkem, vysledek.slozeno)
        }
    }
}
