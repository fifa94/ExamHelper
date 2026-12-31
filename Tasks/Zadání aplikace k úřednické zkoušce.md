# Zadání: aplikace k úřednické zkoušce

Dec 31, 2026 · @Filip Sramek

Offline aplikace pro Android, která ségru připraví na obě části úřednické zkoušky. Procvičuje hlavně to, co jí zrovna nejde, a ukazuje šanci na složení. Vznikne v Kotlinu a Jetpack Compose a do telefonu se nahraje z Android Studia.

## Rozsah

První verze musí stačit na skutečné učení. Chytřejší výběr a podrobné statistiky na ni navážou bez ztráty pokroku.

| Oblast | První verze | Později |
| --- | --- | --- |
| Procvičování | Učení, ostrý test, návrat chyb v sezení | FSRS, denní dávka, podobné otázky po sobě, odpověď bez možností |
| Sběr dat | Každá odpověď včetně jistoty, štítky u otázek | – |
| Statistiky | Výsledky testů, úspěšnost okruhů | Šance na složení, mapa 300 otázek, zisk bodů |
| Opravy klíče | Kopírovat pro chat, vložit návrh, export, import | – |
| Odznaky | Hodnosti, 23 odznaků, graf výsledků testů | Další odznaky |
| Sova | Jméno a tři nálady | Doplňky, odemykání, další nálady |
| Animace | Odpověď, přechod karet, konec testu | Mapa otázek, denní kruh |
| Upozornění | Jedno denně | Text podle slabin, režim před zkouškou |

Zvláštní (ústní) část pro obor 08 Zahraniční vztahy a služba přijde jako samostatná etapa 5.

**Mimo rozsah:** MCP server, přihlašování, synchronizace, žebříčky, vydání na Google Play a verze pro iOS.

## Obrazovky a chování

### První spuštění

Zadá, jak jí má aplikace říkat, pojmenuje sovu, vybere její barvu a případně datum zkoušky. Všechno jde přeskočit a později změnit v nastavení.

Dole jsou čtyři záložky: **Domů**, **Testy**, **Pokrok** a **Nastavení**. Zpět z hlubší obrazovky vede na záložku, odkud se otevřela.

### Domů

Pozdrav, odpočet dnů do zkoušky, sova a hlavní tlačítko **Učit se**. Pod ním běžící test, ranní pošta, resty a kariéra. Rozdělané sezení jde dokončit.

### Testy

- **Cvičný test**: vybere okruhy, zaměření (mix, chyby, nové) a 10, 20 nebo 30 otázek. Chová se jako učení, správnou odpověď tedy vidí hned a čas neběží.
- **Ostrý test**: nejdřív ukáže pravidla, čas začne běžet až tlačítkem **Spustit test**.

### Učení

1. Zobrazí se otázka a tři možnosti v náhodném pořadí.
2. Vybere odpověď a potvrdí ji tlačítkem **Vím** nebo **Nejsem si jistá**.
3. Hned vidí správnou odpověď, důvod a zdroj, pokud je u otázky vyplněný.
4. Chybná otázka se v témže sezení vrátí po 5 až 10 dalších.
5. Na konci je souhrn a nabídka procvičit chyby.

### Ostrý test

- 30 náhodných otázek z 300, limit 30 minut, složeno od 23 správných.
- Mezi otázkami se dá vracet a odpovědi měnit. Otázku jde označit k pozdější kontrole.
- Do odevzdání nic nenapovídá, co je správně. Sova se neukazuje.
- Po vypršení času se test odevzdá sám. Nezodpovězená otázka se počítá jako chybná.
- Čas běží i po přepnutí do jiné aplikace a test přežije její ukončení systémem.
- Výsledek ukáže body, ztráty podle okruhů a všechny chyby.

### Pokrok

Statistiky, historie testů a seznam otázek s hledáním a filtrem podle okruhu, štítku a stavu.

### Nastavení

Oslovení, datum zkoušky, jméno a barva sovy, světlý a tmavý režim, efekty a vibrace, zvuky, údaje o sadě a licence písem. Čas upozornění, export a import a záloha pokroku přibudou s úkoly 2.9, 2.3, 2.4 a 2.11.

## Výběr otázek

Aplikace dává přednost otázkám, které ségra nejspíš zapomněla nebo v nich chybuje. V první verzi stačí jednoduché pravidlo: nejdřív chyby, potom nejisté odpovědi, potom neviděné otázky.

Později převezme plánování FSRS, algoritmus používaný v Anki. Každá odpověď se mu předá takto:

| Odpověď | Hodnocení pro FSRS |
| --- | --- |
| Špatně, „Vím“ | Again, navíc nejvyšší priorita |
| Špatně, „Nejsem si jistá“ | Again |
| Správně, „Nejsem si jistá“ | Hard |
| Správně, „Vím“ | Good |
| Ostrý test (jistota se neptá) | Good nebo Again |

Pořadí otázek určuje priorita, všechny složky jsou v rozsahu 0 až 1:

```
priorita = 0,5 × riziko zapomenutí (1 − odhad vybavení z FSRS)
         + 0,3 × chybovost otázky (novější pokusy váží víc)
         + 0,2 × slabost okruhu
```

- Váhy jsou výchozí odhad a budou na jednom místě v kódu.
- Asi každá pátá otázka je neviděná nebo náhodná.
- Je-li zadané datum zkoušky, naplánuje se každá otázka aspoň jednou před ním.
- Z data zkoušky se odvodí denní dávka. Bez něj je výchozí dávka 20 otázek.
- Štítky popisují typ znalosti: lhůta, počet, příslušnost, definice, výjimka. Otázka jich může mít víc.

## Statistiky

Hlavní číslo je šance na složení. Cílem je úspěšnost 90 % na otázku, ne hraničních 77 %.

| Úspěšnost na otázku | Šance na aspoň 23 z 30 |
| --- | --- |
| 75 % | 51 % |
| 80 % | 76 % |
| 85 % | 93 % |
| 90 % | 99 % |

**Výpočet šance:** aplikace mnohokrát nalosuje 30 otázek z 300 a sečte odhad úspěchu u každé z nich. U neviděných otázek použije úspěšnost, jakou ségra mívá při prvním setkání s otázkou. Číslo se ukáže až po 100 různých zodpovězených otázkách, dřív by klamalo.

**Co zobrazit**

- Úspěšnost podle okruhů a štítků a její vývoj v čase.
- Zisk bodů: „lhůty: +2 body v testu“ místo samotných procent.
- Mapa 300 otázek ve čtyřech stavech: neviděno, slabé, nejisté, umím.
- Dvacet nejhorších otázek a nejčastější záměny odpovědí.
- Jistota proti skutečnosti: jak často je správně odpověď označená „Vím“.
- Kolik otázek čeká dnes a v dalších dnech.

Úspěšnost se počítá jen z prvního pokusu dne a z ostrých testů. Opakování po pár minutách by ji uměle zvedalo.

## Odznaky a kariéra

Mají ségru motivovat, aby si pouštěla ostré testy a viděla, že se zlepšuje.

- Za odznaky postupuje v kariéře: čekatelka, referentka, odborná referentka, vrchní referentka, vedoucí oddělení, ředitelka odboru, státní tajemnice.
- Odznaky jsou za dokončené a složené testy, série složených testů, dny v řadě a zvládnuté okruhy. První dostane i za nesložený test.
- Nepovedený test ani vynechaný den žádný odznak nevezme.
- Neukládají se, počítají se z historie odpovědí. Změnit je může jen oprava klíče.
- Nové odznaky se ukážou na výsledku testu a v souhrnu učení. Během ostrého testu nikdy.
- Test se do odznaků a známek počítá, až když má aspoň 15 odpovědí.
- Definice jsou v `domain/Odznaky.kt`.

### Resty

- Rest je otázka, kterou ségra zkazila aspoň dvakrát. Prázdná odpověď v testu se nepočítá.
- Za správnou odpověď dostane rest razítko, nejvýš jedno denně a nejdřív den po poslední chybě. Nová chyba razítka vynuluje.
- Po třech razítkách jde rest do skartovačky.

### Ranní pošta

- Jednou denně 5 otázek: dvě, co zlobí, dvě nové a jedna, kterou už umí.
- Nestihnutá pošta nic nestojí, další den přijde nová.

### Kancelář

- Známky jsou za ranní poštu (1), vyřízený rest (1) a ostrý test (2).
- Za známky se odemyká vybavení: hrnek 1, lampa 3, kytka 6, diplom 10, polička 15, křeslo 22, okno 30, zlaté razítko 40.
- Sova má tři nálady: klid, radost a povzbuzení. Pojmenovat ji jde v kanceláři.

### Zvuky

- Cinknutí stoupá se sérií správných odpovědí, dál chyba, razítko, skartovačka, ohňostroj a fanfára.
- Aplikace si je dopočítá sama. Mají vlastní vypínač a při ztlumeném telefonu mlčí. Při odpovídání v ostrém testu nehraje nic.

## Opravy odpovědí přes ChatGPT

ChatGPT opravu navrhne, Filip ji ověří a schválí. Nepotřebuje to server ani připojení aplikace k internetu.

1. Ségra u vyhodnocené otázky klepne na **Ověřit v ChatGPT**, nebo v **Nastavení, Kontrola odpovědí** zkopíruje dalších 10 otázek.
2. Text vloží do ChatGPT, jeho odpověď zkopíruje a v Kontrole odpovědí klepne na **Vložit odpověď**.
3. Aplikace odpověď porovná s klíčem a uloží. Klíč se tím nemění.
4. Přes **Poslat Filipovi** odešle soubor `navrhy-oprav.json` libovolnou aplikací.
5. Filip návrhy ověří v předpisu, upraví `questions.json` a zvýší číslo verze.
6. Ségra soubor načte přes **Importovat otázky**. Uvidí souhrn změn a potvrdí ho. Do úkolu 2.4 místo toho dostane nové APK.

Celé zadání pro ChatGPT je ve funkci `textProChat`. Ke každé otázce vyžaduje těchto 8 řádků:

```
ID: ob-001
SPRÁVNĚ: A, B, C nebo NELZE
ZNĚNÍ: doslova opsaná vybraná možnost
ZDROJ: předpis, paragraf, odstavec, písmeno
ODKAZ: adresa stránky s předpisem
DŮVOD: nejvýš 2 věty
JISTOTA: vysoká nebo nízká
KONEC
```

**Kontroly**

- Do schránky jde vždy původní pořadí možností, i když je aplikace na obrazovce míchá.
- Současný klíč v zadání není, aby ho ChatGPT jen neodkýval. Shodu porovná až aplikace.
- Písmeno musí sedět k opsanému znění. Odhalí to přehozené možnosti i odpověď pod cizím ID.
- Návrh s neznámým ID nebo chybějícím řádkem aplikace odmítne a řekne proč. Ostatní z téže dávky uloží.
- Odpověď v jiném formátu uloží jako poznámku, pokud se kopírovala jediná otázka.
- Import odmítne starší verzi, duplicitní ID, jiný počet možností než tři a neplatný klíč.
- Neplatný soubor nezmění nic. Před importem se současná sada uloží, aby šla vrátit.

## Hlášení chyb

- Pády a události si aplikace zapisuje do souborů v telefonu, nezávisle na databázi. Deník má omezenou velikost.
- Po pádu nabídne Domů kartu **Nahlásit**. Hlášení jde poslat i z Nastavení a nikdy se neposílá samo.
- Před odesláním jde zobrazit, co v něm je. Oslovení ani jméno sovy neobsahuje.
- Po pádu do 10 sekund od startu běží příště jen nouzová obrazovka, bez databáze a otázek.

## Zvláštní část: Zahraniční vztahy a služba

Zvláštní část je řízený rozhovor před komisí, ne test. Aplikace proto místo A/B/C používá kartičky a zkoušení nanečisto.

**Pravidla zkoušky:** losují se 3 okruhy z 20. Příprava trvá 15 až 30 minut, celá část i s ní zpravidla nejvýš 60 minut. Uspět je potřeba aspoň ve 2 okruzích ze 3.

### Kartičky

- Na líci je otázka, na rubu 3 až 6 bodů, které mají zaznít, a strana v učebním textu.
- Ségra odpoví nahlas nebo v duchu, otočí kartičku a odškrtne body, které řekla.
- Podle odškrtnutých bodů kartičku naplánuje stejný algoritmus FSRS jako u testových otázek.
- Ke každému okruhu patří i kostra odpovědi: úvod, hlavní body, závěr.
- Obsah je v souboru `okruhy.json` a opravuje se stejným kolečkem jako otázky.

### Zkoušení nanečisto

1. Aplikace vylosuje 3 okruhy z 20.
2. Běží příprava, výchozí délka je 15 minut.
3. Ségra mluví ke každému okruhu a potom odškrtne, co zaznělo.
4. Každý okruh sama ohodnotí uspěla nebo neuspěla. Složeno je od 2 ze 3.

### Kolik okruhů stačí umět

| Zvládnuté okruhy z 20 | Šance vylosovat aspoň 2 ze 3 zvládnuté |
| --- | --- |
| 10 | 50 % |
| 14 | 80 % |
| 16 | 91 % |
| 18 | 98 % |

### Stáří učebního textu

Text má 104 stran a je z prosince 2024. Kapitola 20 staví na zákoně č. 234/2014 Sb., zatímco zkoušku už upravuje zákon č. 195/2026 Sb. o státních zaměstnancích. Ověřit je potřeba i údaje, které rychle stárnou, například programové prohlášení vlády z roku 2022 nebo volební období Evropského parlamentu 2019–2024. Takové kartičky dostanou příznak `overit`.

## Sova, animace a upozornění

### Sova

Průvodcem je sova úřednice s razítkem. Oslovuje ségru jménem a za složený test orazí papír „SCHVÁLENO“.

- První verze má tři nálady: v klidu, raduje se, povzbuzuje. Později přibude přemýšlí a spí.
- Objevuje se na úvodu, na začátku a konci učení a na prázdných obrazovkách. U otázky je jen malá v rohu.
- Hlášky jsou v souboru `hlasky.json` a vybírají je pravidla podle výsledků. Filip do nich může dopsat vlastní.
- Kreslí se jako vektor po částech, aby šly zvlášť hýbat oči, křídla a razítko.

### Animace

| Moment | Co se stane | Délka |
| --- | --- | --- |
| Správná odpověď | Tlačítko zezelená, zapruží, vyletí z něj jiskry, krátká vibrace | 0,75 s |
| Série správných v učení | Slovo přes obrazovku: 3 Paráda, 5 Skvěle, 8 Famózní, od 12 po čtyřech Nezastavitelná | 1,2 s |
| Konec učení | Ohňostroj, bez chyby dvakrát delší | 3 až 4 s |
| Chybná odpověď | Jemné zatřesení, pak se rozsvítí správná možnost | 0,3 s |
| Další otázka | Karta odjede do strany, nová přijede | 0,2 s |
| Konec testu | Kruh se plní a číslo naskakuje přes značku 23 | 1,5 s |
| Složeno | Razítko „SCHVÁLENO“, ohňostroj, silnější vibrace, povýšení | 4 s |
| Nesloženo | Klidný přechod na „chybělo ti 2“ a tlačítko Procvičit chyby | 0,5 s |
| Otázka přejde do „umím“ | Políčko v mapě se přebarví | 0,4 s |
| Splněná denní dávka | Kruh dne se uzavře | 0,8 s |

Klepnutí každou animaci přeskočí. Efekty a vibrace jdou vypnout a aplikace respektuje systémové vypnutí animací. Správnost se nikdy nepozná jen podle barvy, vždy je u ní i ikona.

### Upozornění

- Nejvýš jedno denně v čase, který si ségra vybere. Výchozí je 18:00.
- Když už ten den trénovala, nepřijde nic.
- Text je konkrétní: „Dnes 20 otázek, asi 10 minut. Nejvíc zlobí lhůty.“
- Tlačítka: Začít, Jen 5 otázek, Za hodinu.
- Po třech ignorovaných se ozve jen jednou za tři dny a nabídne kratší dávku. Bez výčitek.
- Týden před zkouškou připomene ostrý test, den předem jen lehké opakování.
- O povolení aplikace požádá až po prvním dokončeném učení.

## Vzhled

Aplikace převezme vzhled z [učební stránky](https://claude.ai/artifact/J2b71DfME8dSYD1rdTa4nH): petrolejová, meruňková a pečetní červená.

| Barva | Světlý režim | Tmavý režim | Použití |
| --- | --- | --- | --- |
| top | #0B5258 | #07393E | Horní plocha, hlavní tlačítka |
| bg | #FFFFFF | #0C1F22 | Pozadí |
| panel | #F1F6F5 | #12292D | Karta s otázkou |
| ink | #122A2D | #E9F3F1 | Text |
| mute | #4A6366 | #A3BCBB | Vedlejší text |
| line | #CBD9D8 | #2C494C | Linky a okraje |
| soft | #FFE8D3 | #3A2A1F | Kostra odpovědi, poznámka Aktuálně |
| red | #C2301C | #FF8F78 | Razítko, chyba, čísla okruhů |
| ok | #0B6B55 | #6FD6B6 | Správně, pokrok |

- Nadpisy písmem Alegreya Bold, ostatní text Alegreya Sans. Obě písma budou přibalená v aplikaci.
- Text má aspoň 16 sp, tlačítka jsou vysoká aspoň 48 dp a mají rohy 6 dp. Karty mají rohy 10 dp.
- Sova se překreslí z SVG na učební stránce do `VectorDrawable`.

## Architektura a data

Jeden modul s balíčky `ui`, `domain` a `data`, bez DI frameworku.

![Diagram: Vše běží v telefonu, ven jdou jen texty a soubory oprav (architektura aplikace · čtyři vrstvy a dvě cesty ven)](images/chart-414fc16488651105.png)

+ Telefon, bez oprávnění k internetu
  + UI v Compose · Učení, ostrý test, přehled, opravy, nastavení · Sova a animace
  + ViewModel · Stav obrazovky a časovač testu · Obnova rozdělaného testu
  + Doména (highlighted) · Losování, výběr otázek, FSRS, statistiky, kontrola importu · Čistý Kotlin, testy bez emulátoru
  + Room (SQLite) · Odpovědi, sezení, návrhy · Import otázek ji nemaže
  + questions.json · Otázky, klíč, zdroje, štítky · Import ho nahradí celý
+ ChatGPT · Navrhne klíč a zdroj · Nic neschvaluje
+ Filip · Ověří návrhy · Vydá novou verzi sady
+ UI v Compose → ViewModel
+ ViewModel → Doména
+ Doména → Room (SQLite)
+ Doména → questions.json
+ UI v Compose ↔ ChatGPT: schránka
+ questions.json ↔ Filip: soubor

Otázky a pokrok jsou oddělené, takže nová sada otázek nikdy nesmaže historii.

### Technologie

- Kotlin, Jetpack Compose, Navigation, kotlinx.serialization.
- Room pro odpovědi, DataStore pro nastavení, WorkManager pro upozornění.
- Animace nástroji Compose a `Canvas`, bez Lottie.
- Minimálně Android 8.0 (API 26).
- Soubory se posílají systémovým sdílením a načítají systémovým výběrem souboru.

### Formát otázek

```
{
  "verze": 3,
  "platnost": "2026-12-31",
  "otazky": [
    {
      "id": "ob-001",
      "okruh": 1, "predpis": "Ústavní zákon č. 1/1993 Sb., …",
      "stitky": ["lhuta"],
      "text": "…",
      "odpovedi": ["…", "…", "…"],
      "spravna": 1,
      "zdroj": "zákon č. 195/2026 Sb., § …",
      "duvod": "…",
      "overeno": true
    }
  ]
}
```

Pole `spravna` je pořadí od nuly, tedy 0 = A, 1 = B, 2 = C. Hodnota null znamená, že klíč chybí. Taková otázka se zatím nezařadí do učení ani do testu.

### Tabulky v databázi

| Tabulka | Obsah |
| --- | --- |
| odpoved | ID otázky, zvolená možnost, čas, doba odpovědi, jistota, režim, sezení |
| sezeni | Režim, začátek, konec, vylosované otázky, výsledek testu |
| navrh | ID otázky, stará a nová možnost, zdroj, důvod, jistota, stav, datum |

### Pravidla pro data

- **Odpověď se ukládá jako zvolená možnost v původním pořadí.** Správnost se dopočítá z aktuálního klíče.
- **Oprava klíče** nechává stejné ID. Statistiky a FSRS se přepočítají z historie.
- **Změna znění nebo možností** znamená nové ID. Stará historie zůstane, ale nepočítá se.
- **Výsledek ostrého testu** se po opravě klíče přepočítá a označí jako upravený.
- **Záloha pokroku** je ruční export do souboru a jde znovu načíst.
- **Podpisový klíč** musí být u všech sestavení stejný. S jiným klíčem by šla nová verze nahrát až po odinstalaci, a tím by zmizel pokrok.

### Výkon

Otázky se načtou jednou při startu do paměti a databáze běží mimo hlavní vlákno. Cíl je start do 1 sekundy a další otázka do 0,1 sekundy po klepnutí. Měří se na release sestavení, debug je v Compose znatelně pomalejší.

## Etapy a kritéria hotovo

Po etapě 2 je hotová první verze a ségra se z ní může učit. Každá etapa končí sestavením nahraným v telefonu.

### Etapa 1: učení a test

- [ ] Všech 300 otázek je v `questions.json` a projde kontrolou importu.
- [ ] Učení funguje v režimu letadlo a chybné otázky se v sezení vracejí.
- [ ] Ostrý test losuje 30 různých otázek, hlídá 30 minut a přežije ukončení aplikace.
- [ ] 22 správných znamená nesloženo, 23 složeno. Obojí hlídá automatický test.
- [ ] Každá odpověď se uloží včetně jistoty a režimu.

### Etapa 2: opravy, sova, upozornění

- [ ] Celé kolečko projde: kopírovat, vložit návrh, exportovat, opravit, importovat.
- [ ] Po importu zůstane pokrok a výsledky se přepočítají podle nového klíče.
- [ ] Poškozený nebo starší soubor nic nezmění a aplikace vysvětlí proč.
- [ ] Sova má jméno, barvu a tři nálady. Animace odpovědí a konce testu jdou přeskočit i vypnout.
- [ ] Upozornění přijde na telefonu ségry i po restartu a po noci bez používání.
- [ ] Záloha pokroku jde uložit a znovu načíst.

### Etapa 3: chytrý výběr

- [ ] FSRS se spočítá z historie nasbírané v etapách 1 a 2.
- [ ] Priorita má testy: jistá chyba předběhne nejistou, slabý okruh předběhne silný.
- [ ] Denní dávka vychází z data zkoušky.

### Etapa 4: statistiky a ozdoby

- [ ] Šance na složení odpovídá tabulce v kapitole Statistiky, když mají všechny otázky stejnou úspěšnost.
- [ ] Mapa otázek, zisk bodů a jistota proti skutečnosti.
- [ ] Text upozornění podle slabin, doplňky pro sovu, denní kruh.

### Etapa 5: zvláštní část

- [ ] Všech 20 okruhů má kostru odpovědi a kartičky s odkazem na stranu textu.
- [ ] Zastaralé údaje jsou ověřené, nebo mají příznak `overit`.
- [ ] Zkoušení nanečisto losuje 3 různé okruhy a hlídá čas přípravy.

## Jak pracovat s levnějším modelem

Každý dílčí úkol se zadává samostatně, v nové konverzaci a v uvedeném pořadí. Úkoly označené **silnější model** se levnějšímu nevyplatí dávat, chyba v nich se hledá dlouho.

1. Zkopíruj text níže a doplň jeden úkol.
2. Přilož kapitolu, na kterou úkol odkazuje, a soubory, které má měnit.
3. Spusť kontrolu. Když neprojde, pošli modelu celý výpis chyby.
4. Ulož funkční stav do gitu a teprve potom zadej další úkol.
5. Když model neuspěje ani napodruhé, vrať změny a dej úkol silnějšímu.

```
Jsi vývojář pro Android. Kotlin, Jetpack Compose, jeden modul,
balíček cz.uz.trener, minSdk 26. Texty v aplikaci jsou česky,
uživatelka se oslovuje v ženském rodě.

Pravidla:
- Udělej jen tento úkol. Neměň soubory, které v něm nejsou.
- Nepřidávej knihovny ani oprávnění, pokud to úkol neříká.
- Nikdy nepřidávej oprávnění INTERNET.
- Balíček domain nesmí importovat nic z android.* ani androidx.*.
- Názvy a typy ze Smluveného rozhraní neměň.
- Když ti něco chybí, zeptej se a nic si nevymýšlej.
- Na konci vypiš změněné soubory a příkaz, kterým to ověřím.

Úkol: …
Hotovo, když: …
```

### Smluvené rozhraní

Tyto typy vzniknou v úkolu 1.2 a ostatní úkoly na nich staví.

```
data class Otazka(
    val id: String, val okruh: Int, val predpis: String?,
    val stitky: List<String>, val text: String,
    val odpovedi: List<String>, val spravna: Int?,
    val zdroj: String?, val duvod: String?, val overeno: Boolean)

enum class Rezim { UCENI, TEST }
enum class Jistota { VIM, NEJISTA }

data class Odpoved(
    val otazkaId: String, val zvolena: Int?,   // původní pořadí, null = bez odpovědi
    val cas: Long, val trvaniMs: Long,
    val jistota: Jistota?, val rezim: Rezim, val sezeniId: Long)

data class VysledekTestu(val spravne: Int, val celkem: Int, val slozeno: Boolean)

fun losujTest(otazky: List<Otazka>, pocet: Int = 30, random: Random): List<Otazka>
fun vyhodnotTest(odpovedi: List<Odpoved>, klic: Map<String, Int>): VysledekTestu
fun zkontrolujSadu(json: String, soucasnaVerze: Int): VysledekKontroly
fun textProChat(otazky: List<Otazka>): String
fun prectiNavrhy(text: String, otazky: List<Otazka>, kopirovane: Set<String>): VysledekCteni
fun vyberOtazky(stav: StavUceni, pocet: Int, ted: Long, random: Random): List<Otazka>
fun sanceNaSlozeni(uspesnost: List<Double>, pokusu: Int = 10_000, random: Random): Double
```

Čas a náhoda se vždy předávají zvenku, aby šly funkce testovat.

## Dílčí úkoly

Úkolů je 34. Čísla odpovídají etapám, 27 úkolů zvládne levnější model a 7 patří silnějšímu.

### Etapa 1: učení a test

- [ ] **1.1 Kostra projektu** (levnější model)
  - Udělej: v Android Studiu založ Empty Activity, přidej Navigation, Room, DataStore, WorkManager a kotlinx.serialization. Vytvoř balíčky `ui`, `domain`, `data`.
  - Hotovo, když: `./gradlew assembleDebug` projde a v manifestu není INTERNET.
- [ ] **1.2 Datové typy** (levnější model)
  - Udělej: přepiš Smluvené rozhraní do `domain`. Doplň výsledkové typy `VysledekKontroly` a `VysledekCteni` (úspěch s daty, nebo seznam českých chyb) a prázdný `StavUceni`. Funkce zatím vrací `TODO()`.
  - Hotovo, když: projekt se přeloží a `domain` neimportuje Android.
- [ ] **1.3 Zkušební data** (levnější model)
  - Udělej: do `src/test/resources` vytvoř sadu 40 smyšlených otázek s klíčem ve formátu `questions.json`.
  - Hotovo, když: soubor jde načíst a každá otázka má tři různé možnosti.
- [ ] **1.4 Načtení a kontrola sady** (levnější model)
  - Udělej: načtení `questions.json` z assets a funkci `zkontrolujSadu` podle kapitoly Opravy odpovědí, část Kontroly.
  - Hotovo, když: testy pokryjí starší verzi, duplicitní ID, dvě možnosti, klíč 3, klíč null a poškozený JSON.
- [ ] **1.5 Databáze** (levnější model)
  - Udělej: tabulky `odpoved`, `sezeni` a `navrh` v Room, DAO a repozitář s `Flow`.
  - Hotovo, když: instrumentovaný test uloží a přečte odpověď i sezení.
- [ ] **1.6 Losování a vyhodnocení testu** (levnější model)
  - Udělej: `losujTest` a `vyhodnotTest`. Losuje se jen z otázek, které mají klíč.
  - Hotovo, když: test ověří 30 různých otázek, 22 správných = nesloženo, 23 = složeno a prázdnou odpověď jako chybu.
- [ ] **1.7 Fronta učení** (levnější model)
  - Udělej: jednoduchý `vyberOtazky` (chyby, nejisté, neviděné) a vracení chybné otázky po 5 až 10 dalších.
  - Hotovo, když: test ověří pořadí i to, že se chyba vrátí ve stejném sezení.
- [ ] **1.8 Téma a společné prvky** (levnější model)
  - Udělej: barvy, písma, tlačítko, kartu a pruh pokroku podle kapitoly Vzhled, světlý i tmavý režim.
  - Hotovo, když: každý prvek má `@Preview` v obou režimech.
- [ ] **1.9 Obrazovka učení** (levnější model)
  - Udělej: otázku, tři možnosti v náhodném pořadí, tlačítka Vím a Nejsem si jistá, vyhodnocení a souhrn. Ukládá se původní pořadí možnosti.
  - Hotovo, když: test ověří, že po zamíchání se uloží správné číslo možnosti.
- [ ] **1.10 Časovač a obnova testu** (**silnější model**)
  - Udělej: ViewModel ostrého testu. Ukládá čas konce, ne zbývající sekundy, a každou odpověď hned do databáze.
  - Hotovo, když: po ukončení procesu test pokračuje se správným časem a po vypršení se sám odevzdá.
- [ ] **1.11 Obrazovka ostrého testu** (levnější model)
  - Udělej: přechod mezi otázkami, označení k pozdější kontrole, odevzdání a výsledek nad hotovým ViewModelem z 1.10.
  - Hotovo, když: před odevzdáním není nikde vidět, co je správně.
- [ ] **1.12 Úvod a navigace** (levnější model)
  - Udělej: úvodní obrazovku, přehled testů a přechody mezi obrazovkami.
  - Hotovo, když: rozdělané sezení jde z úvodu dokončit.
- [ ] **1.13 Klíč k 300 otázkám** (**silnější model** a kontrola člověkem)
  - Udělej: po deseti otázkách doplň `spravna`, `zdroj` a `duvod` podle platného předpisu. `overeno` nech na false.
  - Hotovo, když: Filip každou odpověď porovnal s předpisem a nastavil `overeno`.

### Etapa 2: opravy, sova, upozornění

- [ ] **2.1 Text pro chat** (levnější model)
  - Udělej: `textProChat` pro 1 až 10 otázek podle vzoru v kapitole Opravy odpovědí a kopírování do schránky.
  - Hotovo, když: test porovná celý výstup se vzorem a možnosti jsou v původním pořadí.
- [ ] **2.2 Čtení návrhu** (levnější model)
  - Udělej: `prectiNavrhy`. Snese prázdné řádky, tučné písmo, malá písmena a text okolo.
  - Hotovo, když: test pokryje 1 i 10 návrhů, neznámé ID, chybějící řádek a odpověď v jiném formátu.
- [ ] **2.3 Obrazovka návrhů a export** (levnější model)
  - Udělej: seznam návrhů, vložení ze schránky a sdílení souboru přes systémovou nabídku.
  - Hotovo, když: exportovaný soubor jde otevřít v počítači a obsahuje verzi sady.
- [ ] **2.4 Import sady** (levnější model)
  - Udělej: výběr souboru, kontrolu z 1.4, souhrn změn a potvrzení. Předchozí sadu uchovej.
  - Hotovo, když: chybný soubor nic nezmění a předchozí sada jde vrátit.
- [ ] **2.5 Přepočet po změně klíče** (**silnější model**)
  - Udělej: přepočet statistik a výsledků testů podle kapitoly Pravidla pro data.
  - Hotovo, když: test změní klíč jedné otázky a ověří novou úspěšnost i příznak upraveného testu.
- [ ] **2.6 Sova** (levnější model)
  - Udělej: převod SVG do vektorů, tři nálady, výběr barvy a hlášky z `hlasky.json`.
  - Hotovo, když: všechny nálady mají `@Preview` ve světlém i tmavém režimu.
- [ ] **2.7 Animace odpovědí a karet** (levnější model)
  - Udělej: první tři řádky tabulky Animace a jejich vypínač. Vibrace přes `HapticFeedback`, bez dalšího oprávnění.
  - Hotovo, když: klepnutí animaci přeskočí a systémové vypnutí animací platí.
- [ ] **2.8 Konec testu** (levnější model)
  - Udělej: plnící se kruh se značkou 23, razítko SCHVÁLENO, konfety v `Canvas` a klidnou variantu pro neúspěch.
  - Hotovo, když: `@Preview` ukáže výsledky 22, 23 a 30.
- [ ] **2.9 Upozornění** (levnější model)
  - Udělej: denní upozornění přes WorkManager, volbu času a žádost o povolení po prvním učení.
  - Hotovo, když: test ověří, že po tréninku ani podruhé za den nic nepřijde.
- [ ] **2.10 Nastavení a první spuštění** (levnější model)
  - Udělej: jméno, sovu, datum zkoušky a vypínače v DataStore.
  - Hotovo, když: hodnoty přežijí restart aplikace.
- [ ] **2.11 Záloha pokroku** (levnější model)
  - Udělej: export a načtení celé historie s číslem verze formátu.
  - Hotovo, když: test zálohu uloží, smaže databázi a obnoví stejná data.

### Etapa 3: chytrý výběr

- [ ] **3.1 FSRS** (**silnější model**)
  - Udělej: převezmi existující implementaci FSRS s otevřenou licencí. Vzorce nepiš z paměti. Napoj ji na tabulku hodnocení v kapitole Výběr otázek.
  - Hotovo, když: výsledky souhlasí s referenčními testy převzaté knihovny a stav jde celý spočítat z historie.
- [ ] **3.2 Priorita** (**silnější model**)
  - Udělej: nahraď vnitřek `vyberOtazky` vzorcem z kapitoly Výběr otázek. Váhy dej na jedno místo.
  - Hotovo, když: testy potvrdí pořadí a asi pětinu neviděných nebo náhodných otázek.
- [ ] **3.3 Denní dávka** (levnější model)
  - Udělej: výpočet podle data zkoušky a zobrazení na úvodu. Bez data 20 otázek.
  - Hotovo, když: test pokryje zkoušku za 60 dní, zítra, dnes a v minulosti.

### Etapa 4: statistiky a ozdoby

- [ ] **4.1 Šance na složení** (**silnější model**)
  - Udělej: `sanceNaSlozeni` a odhad úspěšnosti pro každou otázku včetně neviděných.
  - Hotovo, když: pro stejnou úspěšnost všech otázek vyjde 80 % → 76 %, 85 % → 93 % a 90 % → 99 %, s odchylkou do 2 bodů.
- [ ] **4.2 Mapa otázek a okruhy** (levnější model)
  - Udělej: mřížku 300 políček ve čtyřech stavech a úspěšnost podle okruhů a štítků.
  - Hotovo, když: stav se pozná i bez barev a mapa se vejde na šířku 360 dp.
- [ ] **4.3 Doplňky** (levnější model)
  - Udělej: denní kruh, další nálady sovy a text upozornění podle nejslabšího štítku.
  - Hotovo, když: bez nasbíraných dat se ukáže obecný text, ne prázdné místo.

### Etapa 5: zvláštní část

- [ ] **5.1 Načtení okruhů** (levnější model)
  - Udělej: typy a načtení `okruhy.json`. Soubor má u každého okruhu pole `kostra`, `karticky`, `testove` a `doplnujici`.
  - Hotovo, když: test načte 20 okruhů, 217 kartiček, 119 testových a 56 doplňujících otázek.
- [ ] **5.2 Kartičky** (levnější model)
  - Udělej: obrazovku s odškrtáváním bodů. Všechny body = Good, aspoň polovina = Hard, méně = Again.
  - Hotovo, když: poznámka `aktualne` je vidět vždy, když ji otázka má, spolu se stranou textu.
- [ ] **5.3 Zkoušení nanečisto** (levnější model)
  - Udělej: losování 3 okruhů, čas na přípravu a hodnocení. Časovač převezmi z 1.10.
  - Hotovo, když: test ověří tři různé okruhy a složení od dvou úspěšných.
- [ ] **5.4 Závěrečná kontrola** (**silnější model**)
  - Udělej: projdi celý kód proti tomuto zadání. Hledej ztrátu dat, chyby v čase a otázky přiřazené ke špatnému klíči.
  - Hotovo, když: každý nález má soubor, řádek a test, který ho zachytí.

## Otevřené otázky

- [ ] Kdy je zkouška? Podle toho se určí, co se stihne před ní.
- [ ] Existuje novější učební text ke zvláštní části? Ten dodaný je z prosince 2024, před novým zákonem o státních zaměstnancích.
- [x] Odkud vezmeme klíč k 300 otázkám? Oficiální seznam správné odpovědi neobsahuje. Klíč, zdroje a důvody jsou doplněné v `questions.json` od verze 2.
- [ ] Jaký telefon a verzi Androidu ségra má?
- [ ] Zůstane průvodcem sova, nebo má ségra radši jiné zvíře?
- [ ] Losuje úřad otázky z každého okruhu? Vyhláška poměr neuvádí, aplikace proto losuje ze všech 300 rovnoměrně.

## Zdroje

- [Vyhláška č. 255/2026 Sb., o úřednické zkoušce](https://www.epravo.cz/_dataPublic/sbirky/2026/Sb_2026_255_PZZ.pdf): 30 otázek z 300, tři možnosti, 30 minut, hranice 23.
- [Portál veřejné správy, obecná část úřednické zkoušky](https://portal.gov.cz/sluzby-vs/vykonani-obecne-casti-urednicke-zkousky-S83375): klíč správných odpovědí se nezveřejňuje (podle úryvku ve vyhledávání, stránku se nepodařilo načíst celou).

* [Zkušební otázky k obecné části 2026, verze ze 17. 12. 2026](https://vlada.gov.cz/assets/Statni_sluzba/urednicka_zkouska/materialy_k_uz/Obecna_cast_UZ_-_zkusebni_otazky_2026_-_20261217.pdf): 300 otázek ve 4 okruzích (110, 15, 150 a 25).
* [Zkušební okruhy oboru 08, 2025](https://mv.gov.cz/npo/soubor/zo-08-zahranicni-vztahy-a-sluzba-2025-20250217-pdf.aspx): 20 okruhů, odpovídají kapitolám učebního textu.
* Studijní text MZV Zahraniční vztahy a služba, prosinec 2024 (dodaný soubor).
