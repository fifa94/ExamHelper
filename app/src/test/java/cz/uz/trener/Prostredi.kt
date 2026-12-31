package cz.uz.trener

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cz.uz.trener.data.Banka
import cz.uz.trener.data.Databaze
import cz.uz.trener.data.Repozitar
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Repozitář nad databází v paměti, s hodinami, které posouvá test. */
class Prostredi(json: () -> String = ::zkusebniJson, seminko: Int = 1) {
    @Volatile
    var ted = 1_800_000_000_000L

    val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), Databaze::class.java).build()
    private val rozsah = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    val repozitar = Repozitar(db, Banka(rozsah, json), rozsah, { ted }, Random(seminko))

    fun zavri() {
        rozsah.cancel()
        db.close()
    }
}
