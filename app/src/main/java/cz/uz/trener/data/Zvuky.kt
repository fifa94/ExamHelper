package cz.uz.trener.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import cz.uz.trener.domain.Zvuk
import cz.uz.trener.domain.doWav
import cz.uz.trener.domain.vzorky
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Zvuky se při startu dopočítají, v aplikaci proto nejsou žádné cizí nahrávky.
 * Hudbu, která zrovna hraje, nepřerušují a při ztlumeném telefonu mlčí.
 */
class Zvuky(context: Context, rozsah: CoroutineScope) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val nactene = ConcurrentHashMap<Zvuk, Int>()
    private val prehravac = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    init {
        val slozka = File(context.cacheDir, "zvuky")
        rozsah.launch(Dispatchers.Default) {
            slozka.mkdirs()
            Zvuk.entries.forEach { zvuk ->
                val soubor = File(slozka, "${zvuk.name}.wav")
                soubor.writeBytes(doWav(vzorky(zvuk)))
                nactene[zvuk] = prehravac.load(soubor.path, 1)
            }
        }
    }

    /** [vyska] násobí výšku tónu, povolený rozsah je 0,5 až 2. */
    fun prehraj(zvuk: Zvuk, vyska: Float = 1f) {
        val id = nactene[zvuk] ?: return
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        prehravac.play(id, zvuk.hlasitost, zvuk.hlasitost, 1, 0, vyska.coerceIn(0.5f, 2f))
    }
}
