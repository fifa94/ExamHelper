package cz.uz.trener.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.Navrh
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Rezim
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

@Entity(tableName = "odpoved", indices = [Index("sezeniId"), Index("otazkaId")])
data class OdpovedRadek(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val otazkaId: String,
    /** Možnost v původním pořadí ze sady, null = bez odpovědi. */
    val zvolena: Int?,
    val cas: Long,
    val trvaniMs: Long,
    val jistota: Jistota?,
    val rezim: Rezim,
    val sezeniId: Long,
) {
    fun doDomeny() = Odpoved(otazkaId, zvolena, cas, trvaniMs, jistota, rezim, sezeniId)
}

fun Odpoved.doRadku() = OdpovedRadek(
    otazkaId = otazkaId,
    zvolena = zvolena,
    cas = cas,
    trvaniMs = trvaniMs,
    jistota = jistota,
    rezim = rezim,
    sezeniId = sezeniId,
)

/** Odkud učení vzniklo. U ostrého testu nemá význam. */
enum class DruhUceni { BEZNE, POSTA, RESTY }

@Entity(tableName = "sezeni")
data class Sezeni(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rezim: Rezim,
    val zacatek: Long,
    /** null = rozdělané sezení. */
    val konec: Long? = null,
    /** Čas, kdy ostrému testu vyprší limit. Neukládají se zbývající sekundy. */
    val limitDo: Long? = null,
    /** ID vylosovaných otázek. V učení je to fronta včetně vrácených chyb. */
    val otazky: List<String>,
    /** Otázka, na které ostrý test skončil naposledy. */
    val pozice: Int = 0,
    /** Otázky označené v ostrém testu k pozdější kontrole. */
    val oznacene: List<String> = emptyList(),
    val spravne: Int? = null,
    val celkem: Int? = null,
    val slozeno: Boolean? = null,
    @ColumnInfo(defaultValue = "BEZNE") val druh: DruhUceni = DruhUceni.BEZNE,
)

enum class StavNavrhuVDb { NESCHVALENY, EXPORTOVANY }

/** Odpověď z ChatGPT, ke každé otázce nejvýš jedna. */
@Entity(tableName = "navrh", indices = [Index("otazkaId")])
data class NavrhRadek(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val otazkaId: String,
    val stara: Int?,
    /** null = odpověď přišla v jiném formátu a uložila se jen jako poznámka. */
    val nova: Int?,
    val zdroj: String?,
    val duvod: String?,
    val poznamka: String? = null,
    val jistotaVysoka: Boolean?,
    val stav: StavNavrhuVDb = StavNavrhuVDb.NESCHVALENY,
    val datum: Long,
    val odkaz: String? = null,
) {
    fun doDomeny() = Navrh(otazkaId, nova, zdroj, duvod, odkaz, jistotaVysoka == true, poznamka)
}

class Prevodniky {
    @TypeConverter
    fun zeSeznamu(seznam: List<String>): String = Json.encodeToString(seznam)

    @TypeConverter
    fun naSeznam(json: String): List<String> = Json.decodeFromString(json)
}

@Dao
interface OdpovedDao {
    @Insert
    suspend fun vloz(odpoved: OdpovedRadek): Long

    @Insert
    suspend fun vloz(odpovedi: List<OdpovedRadek>)

    @Query("DELETE FROM odpoved WHERE sezeniId = :sezeniId AND otazkaId = :otazkaId")
    suspend fun smaz(sezeniId: Long, otazkaId: String)

    @Query("SELECT * FROM odpoved WHERE sezeniId = :sezeniId ORDER BY id")
    suspend fun zeSezeni(sezeniId: Long): List<OdpovedRadek>

    /** Odpovědi z neodevzdaného testu se do historie ještě nepočítají, dají se měnit. */
    @Query(
        """SELECT o.* FROM odpoved o JOIN sezeni s ON s.id = o.sezeniId
           WHERE o.rezim = 'UCENI' OR s.konec IS NOT NULL
           ORDER BY o.cas, o.id""",
    )
    fun historie(): Flow<List<OdpovedRadek>>
}

@Dao
interface SezeniDao {
    @Insert
    suspend fun vloz(sezeni: Sezeni): Long

    @Query("SELECT * FROM sezeni WHERE id = :id")
    suspend fun podleId(id: Long): Sezeni?

    @Query("SELECT * FROM sezeni WHERE rezim = 'TEST' AND konec IS NULL ORDER BY id DESC LIMIT 1")
    fun rozdelanyTest(): Flow<Sezeni?>

    @Query("SELECT * FROM sezeni WHERE rezim = 'UCENI' AND konec IS NULL ORDER BY id DESC")
    fun rozdelanaUceni(): Flow<List<Sezeni>>

    @Query("SELECT * FROM sezeni WHERE rezim = 'UCENI' AND druh = 'POSTA' ORDER BY id")
    fun posty(): Flow<List<Sezeni>>

    @Query("SELECT * FROM sezeni WHERE rezim = 'TEST' AND konec IS NOT NULL ORDER BY zacatek DESC")
    fun hotoveTesty(): Flow<List<Sezeni>>

    @Query("UPDATE sezeni SET otazky = :otazky WHERE id = :id")
    suspend fun zmenFrontu(id: Long, otazky: List<String>)

    @Query("UPDATE sezeni SET pozice = :pozice, oznacene = :oznacene WHERE id = :id")
    suspend fun zmenMisto(id: Long, pozice: Int, oznacene: List<String>)

    @Query("UPDATE sezeni SET konec = :konec WHERE id = :id AND konec IS NULL")
    suspend fun ukonci(id: Long, konec: Long)

    @Query("UPDATE sezeni SET konec = :konec WHERE rezim = 'UCENI' AND druh = :druh AND konec IS NULL")
    suspend fun ukonciUceni(druh: DruhUceni, konec: Long)

    @Query(
        """UPDATE sezeni SET konec = :konec, spravne = :spravne, celkem = :celkem, slozeno = :slozeno
           WHERE id = :id""",
    )
    suspend fun ulozVysledek(id: Long, konec: Long, spravne: Int, celkem: Int, slozeno: Boolean)
}

@Dao
interface NavrhDao {
    @Insert
    suspend fun vloz(navrh: NavrhRadek): Long

    @Query("DELETE FROM navrh WHERE otazkaId = :otazkaId")
    suspend fun smaz(otazkaId: String)

    @Query("SELECT * FROM navrh ORDER BY datum DESC, id DESC")
    fun vsechny(): Flow<List<NavrhRadek>>
}

@Database(
    entities = [OdpovedRadek::class, Sezeni::class, NavrhRadek::class],
    version = 3,
    // 2: sezeni.druh, 3: navrh.odkaz
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Prevodniky::class)
abstract class Databaze : RoomDatabase() {
    abstract fun odpovedi(): OdpovedDao
    abstract fun sezeni(): SezeniDao
    abstract fun navrhy(): NavrhDao

    companion object {
        // Žádná destruktivní migrace: při chybějící migraci ať aplikace radši spadne,
        // než aby smazala pokrok.
        fun otevri(context: Context, soubor: String = "trener.db"): Databaze =
            Room.databaseBuilder(context, Databaze::class.java, soubor).build()
    }
}
