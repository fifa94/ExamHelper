package cz.uz.trener

import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.Rezim
import cz.uz.trener.domain.Sada
import cz.uz.trener.domain.VysledekKontroly
import cz.uz.trener.domain.zkontrolujSadu
import java.io.File

fun zkusebniJson(): String = File("src/test/resources/zkusebni_sada.json").readText()

fun zkusebniSada(): Sada = (zkontrolujSadu(zkusebniJson(), 0) as VysledekKontroly.Uspech).sada

fun otazka(id: String, okruh: Int = 1, spravna: Int? = 0) =
    Otazka(id = id, okruh = okruh, text = "Text $id", odpovedi = listOf("a", "b", "c"), spravna = spravna)

fun odpoved(
    id: String,
    zvolena: Int?,
    cas: Long = 0,
    jistota: Jistota? = Jistota.VIM,
    rezim: Rezim = Rezim.UCENI,
) = Odpoved(id, zvolena, cas, 1_000, jistota, rezim, 1)
