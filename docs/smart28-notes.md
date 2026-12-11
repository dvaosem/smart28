# smart28 – poznámky a rozhodnutia (stav 11. 12. 2026)

## Kde čo je
- Web: https://dvaosem.com/smart28/smart28.html (hosting dvaosem.com, nasadenie cez HTTPS API h28api.php – „use api“, token je v Google Drive Hosting28-API.txt, nikdy nie v repozitári).
- APK: tento repozitár, build cez GitHub Actions pri pushi do `main` → release `build-N`, appka sa sama aktualizuje.
- Backend: Firebase Cloud Functions projekt smart28-6dc0b (zdrojový kód nie je v repozitári), Tuya kľúče sú v Google Secret Manager tohto projektu.
- Prihlásenie webu: Firebase dvaosem-hub, PHP endpointy overujú token cez /app/h28-auth.php (ALLOWED_UIDS).

## Moduly webu (smart28/, načítava layout.js; pri zmene modulu zvýšiť `V`)
alerts-ui, features, quick…quick7, sync, desktop, heatplan, timer, ux, ux2, lock, manual, export, pc, import.
- switch.js – iOS prepínače namiesto ZAP/VYP.
- timer.js – 24 h čas všade, „Časovanie“ (zapnúť o / vypnúť o) v detaile.
- ux.js / ux2.js – slovenské názvy Tuya kódov, premenovanie zariadení (s28names), poradie Nastavení, ID zariadenia v detaile.
- lock.js + lock.php – odomknutie zámku (dvojité ťuknutie), Tuya kľúče v _private/lock-config.php.
- manual.js – návod termostatu AE-668D-WIFI (PDF smart28/manual/termostat-ae668d.pdf), diagnostika „Údaje z termostatu“, Nastavenia → Kúrenie (kontrola automatiky, duplicitné rozvrhy, referenčný teplomer), 🔥 odhad kúrenia na karte.
- export.js + export.php – Nastavenia → Export nastavení → _private/export-latest.json (len kľúče s28*).
- import.js + import.php – Claude pripraví _private/import-pending.json, appka ukáže kartu „📥 …“ a po potvrdení vykoná (command / scheduleDisable / scheduleDelete / programDisable); výsledok v import-done-*.json.
- pc.js – PC (≥ 1000 px): ľavé bočné menu so skokmi na skupiny, Nastavenia v dvoch stĺpcoch.

## Zariadenia – zistené fakty
- Podlaha Hala, Podlaha Kuchyňa: AE-668D-WIFI. Tuya `mode`: hot = Auto (vnútorný program), cold = Ručne. `sensor_choose` pozná len in/out; „oba“ (menu 02 = 02) sa nastavuje len na termostate. Teplotu podlahy ani stav relé cloud neposiela (`temp_current2 = 30` je statická hodnota). `temp_set_f`/`temp_current_f` sú nezmyselné, skryté.
- Chodba: polstupňový termostat, props TempSet/TempCurrent/floorTemp = °C × 2.
- Teplota dom (wsdcg, Wi-Fi): va_temperature v desatinách °C – referenčná teplota doma (dlaždica „teplota doma“, widgety).
- Svetlo lampa roh: Wi-Fi spojenie stratené, ide len cez Bluetooth → v smart28 offline; treba znova pripojiť na 2,4 GHz Wi-Fi.
- Bluetooth teplomer bez brány cloud nevidí – potrebná Tuya BLE/multimode brána.

## Rozhodnutia
- Kúrenie bez automatiky: Hala a Kuchyňa ručne (cieľ 23 °C podľa potreby), rozvrhy Haly vypnuté, duplicity zmazané (import 8. 12. 2026).
- Dlaždica Domov: len „teplota doma“ (bez cieľa).
- Widget Hala: predvolene „Doma (teplomer)“, voľba „Hala – vzduch“ zvlášť (build-11).

## Otvorené
- Widget odomknutia zámku v APK (po overení odomykania z webu).
- Časovače uložené priamo v termostatoch cez Smart Life smart28 nevidí – kontrolovať v Smart Life.
