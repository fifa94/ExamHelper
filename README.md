# ExamHelper

Offline aplikace pro Android na přípravu k úřednické zkoušce. Kompletní zadání je ve složce `Tasks`.

## Sestavení

Projekt otevři v Android Studiu, nebo použij příkazovou řádku:

| Co | Příkaz |
| --- | --- |
| Testy | `./gradlew testDebugUnitTest` |
| Nahrát do telefonu | `./gradlew installRelease` |
| Zkušební verze se 40 smyšlenými otázkami | `./gradlew installRelease -PzkusebniSada` |

Zkušební verze je v telefonu samostatná aplikace s vlastním pokrokem.
Testy ukládají snímky obrazovek do `app/build/snimky`.

## Otázky

Aplikace bere otázky z `Questions/questions.json`. Všech 300 má klíč, zdroj a důvod. Po každé změně souboru zvyš `verze`.
Otázka s `"spravna": null` se do učení ani do testu nezařadí.
Pro ostrý test jich musí mít klíč aspoň 30.

## Hlášky sovy

Texty jsou v `app/src/main/assets/hlasky.json` a dají se tam volně dopisovat. Skupiny: `uvod`, `posta`, `resty`, `radost`, `povzbuzeni`.

## Když něco spadne

Aplikace nemá internet, takže nic neposílá sama. Pád zapíše do telefonu a při dalším spuštění nabídne odeslání hlášení.
Totéž jde kdykoli v **Nastavení, Nahlásit problém**. Když spadne do 10 sekund od startu, spustí se příště jen obrazovka s hlášením.

V souboru `hlaseni.txt` je popis od uživatelky, verze a telefon, stav otázek a pokroku, výpisy pádů, důvody ukončení ze systému
a poslední události. Oslovení ani jméno sovy v něm nejsou. Přesná čísla řádků dohledá `retrace` se souborem `mapping.txt` téže verze.

## Nové vydání

1. V `app/build.gradle.kts` zvyš `versionCode` i `versionName`.
2. Spusť `./gradlew vydani`. APK a jeho `mapping.txt` budou ve složce `vydani`, která není v gitu. Mapování si nech ke každé verzi.

## Podpisový klíč

**Vyřeš před první instalací do telefonu ségry.** Aktualizace musí mít stejný podpis jako nainstalovaná verze,
jinak jde nahrát až po odinstalaci a tím zmizí pokrok. Bez vlastního klíče se použije ladicí klíč tohoto počítače.

1. Vytvoř klíč: `keytool -genkeypair -keystore trener.jks -alias trener -keyalg RSA -keysize 4096 -validity 10000`
2. V kořeni projektu vytvoř `keystore.properties`:

   ```
   storeFile=trener.jks
   storePassword=…
   keyAlias=trener
   keyPassword=…
   ```

3. Oba soubory si zálohuj mimo počítač. Do gitu se neukládají.
