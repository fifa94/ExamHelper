package cz.uz.trener.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

const val VZORKU_ZA_SEKUNDU = 44_100

enum class Zvuk(val delkaMs: Int, val hlasitost: Float) {
    CINKNUTI(450, 0.6f),
    CHYBA(260, 0.4f),
    VYBUCH(900, 0.5f),
    RAZITKO(180, 0.8f),
    SKARTOVACKA(700, 0.3f),
    FANFARA(1_100, 0.6f),
}

// Pentatonika zní libě v každém pořadí.
private val STUPNE = listOf(0, 2, 4, 7, 9, 12)

/** Se sérií správných odpovědí cinknutí stoupá, od šesté zůstane na oktávě. */
fun vyskaZaSerii(serie: Int): Float =
    2f.pow(STUPNE[(serie - 1).coerceIn(STUPNE.indices)] / 12f)

private fun ton(t: Double, hz: Double) = sin(2 * PI * hz * t)

/** Zvonek: základní tón a dvě rychleji doznívající složky. */
private fun zvonek(t: Double, hz: Double): Double =
    if (t < 0) 0.0
    else 0.6 * ton(t, hz) * exp(-7 * t) + 0.25 * ton(t, hz * 2) * exp(-10 * t) + 0.15 * ton(t, hz * 3.01) * exp(-16 * t)

/** Mono vzorky v rozsahu 16 bitů, všechny zvuky mají stejnou špičku a nejsou přebuzené. */
fun vzorky(zvuk: Zvuk): ShortArray {
    val sum = Random(1)
    var tlumeny = 0.0
    val pocet = VZORKU_ZA_SEKUNDU * zvuk.delkaMs / 1_000
    val prubeh = DoubleArray(pocet) { i ->
        val t = i.toDouble() / VZORKU_ZA_SEKUNDU
        val signal = when (zvuk) {
            Zvuk.CINKNUTI -> zvonek(t, 784.0)
            Zvuk.CHYBA -> 0.7 * ton(t, 196.0 - 120 * t) * exp(-12 * t)
            Zvuk.VYBUCH -> {
                // Šum přes dolní propust, která se postupně zavírá.
                val propust = 0.35 * exp(-5 * t) + 0.02
                tlumeny += propust * (sum.nextDouble(-1.0, 1.0) - tlumeny)
                (1.6 * tlumeny + 0.5 * ton(t, 70.0) * exp(-14 * t)) * exp(-4.5 * t)
            }
            Zvuk.RAZITKO -> {
                tlumeny += 0.2 * (sum.nextDouble(-1.0, 1.0) - tlumeny)
                0.8 * ton(t, 110.0 - 200 * t) * exp(-28 * t) + 0.8 * tlumeny * exp(-60 * t)
            }
            Zvuk.SKARTOVACKA -> {
                tlumeny += 0.3 * (sum.nextDouble(-1.0, 1.0) - tlumeny)
                (0.6 * tlumeny + 0.25 * ton(t, 120.0)) * (0.6 + 0.4 * ton(t, 28.0))
            }
            Zvuk.FANFARA -> listOf(523.25, 659.25, 783.99, 1046.5)
                .mapIndexed { k, hz -> zvonek(t - k * 0.13, hz) }.sum() * 0.6
        }
        // Krátký náběh a doběh, aby zvuk nelupnul.
        val okraj = minOf(1.0, i / 90.0, (pocet - 1 - i) / 900.0)
        signal * okraj
    }
    val zesileni = 0.85 * Short.MAX_VALUE / prubeh.maxOf { abs(it) }
    return ShortArray(pocet) { (prubeh[it] * zesileni).toInt().toShort() }
}

/** Zabalí vzorky do formátu WAV, mono 16 bitů. */
fun doWav(vzorky: ShortArray): ByteArray {
    val dat = vzorky.size * 2
    val b = ByteBuffer.allocate(44 + dat).order(ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(36 + dat).put("WAVEfmt ".toByteArray())
    b.putInt(16).putShort(1).putShort(1).putInt(VZORKU_ZA_SEKUNDU).putInt(VZORKU_ZA_SEKUNDU * 2)
    b.putShort(2).putShort(16).put("data".toByteArray()).putInt(dat)
    vzorky.forEach(b::putShort)
    return b.array()
}
