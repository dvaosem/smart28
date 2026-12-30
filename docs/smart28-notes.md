# smart28 – poznámky a rozhodnutia (stav 30. 12. 2026)

## Kde čo je
- Web: https://dvaosem.com/smart28/smart28.html (hosting dvaosem.com, nasadenie cez HTTPS API h28api.php – „use api“, token je v Google Drive Hosting28-API.txt, nikdy nie v repozitári).
- APK: tento repozitár, build cez GitHub Actions pri pushi do `main` → release `build-N`, appka sa sama aktualizuje.
- Backend: Firebase Cloud Functions projekt smart28-6dc0b (zdrojový kód nie je v repozitári), Tuya kľúče sú v Google Secret Manager tohto projektu.
- Prihlásenie webu: Firebase dvaosem-hub, PHP endpointy overujú token cez /app/h28-auth.php (ALLOWED_UIDS).

## Moduly webu (smart28/, načítava layout.js; pri zmene modulu zvýšiť `V`)
alerts-ui, features, quick…quick7, sync, desktop, heatplan, timer, ux, ux2, lock, manual, export, pc, import, order, gate, log.
- log.js – denník appky (výpadky/návraty zariadení, zmeny stavov, príkazy, chyby; s28log, max 1000, len keď je appka otvorená; widget/Android Auto nezapisuje). Ide s exportom.
- export.js – karta „Export a denník“: „Odoslať všetko“ (denník, čerstvé stavy, história z cloudu, časovače). Čaká na #vSet, lebo settings.js sa môže načítať neskôr.
- sync.js – server odmieta neznáme kľúče a jeden zhodí celú dávku → posiela po jednom, odmietnuté preskočí. Podľa všetkého odmieta s28order, poradie kariet sa preto medzi zariadeniami nesynchronizuje.
- Panel „Appearance · all 28 apps“ (shared/skins28.js) je len v Nastaveniach (data-settings v smart28.html); spodný panel skins28 je na PC vypnutý v pc.js.
- order.js – presúvanie kariet (dlhé podržanie / ťahanie myšou), poradie v s28order.
- gate.js – „Gate“ (relé na parkovisku) = impulz jedným ťuknutím (vyp → 1 s → zap → 2 s → vyp, impulz robí appka; inching v Tuya podľa používateľa 30. 12. nefunguje, relé ostáva zapnuté). Stav z dverového senzora, ktorého názov obsahuje bránu/gate (od 29. 12. je senzor znova).
- quick7.js – režimy svetla vrátane „Žiarovka“ (biela najteplejšia / RGB teplá žltá).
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

- Gate (relé brány): keď je v Tuya appke „dostupný“ a v smart28 offline, relé stratilo Wi-Fi a Tuya ide cez Bluetooth/LAN → reštart relé, signál 2,4 GHz.
- RGB pásy (kitchen light, LED strip - WiFi, kategória dd): cloud funkcia odmieta Json príkazy („colour_data: typ Json nie je podporovaný“) → farbu zo smart28 nastaviť nejde, kým sa neupraví backend (kód nemáme). Farba sa zatiaľ nastavuje v Tuya.
- Západ/východ slnka: smart28 časovanie to nevie (pevný čas v backende). Vonkajšie svetlá riešené automatizáciou v Tuya (Západ slnka +30 min / Východ slnka); smart28 automatizácie Tuya nevidí – pozor na konfliktné pevné časovače v smart28.

## Rozhodnutia
- Kúrenie bez automatiky: Hala a Kuchyňa ručne (cieľ 23 °C podľa potreby), rozvrhy Haly vypnuté, duplicity zmazané (import 8. 12. 2026).
- Dlaždica Domov: len „teplota doma“ (bez cieľa).
- Brána: jedno ťuknutie = impulz (web, widget, Android Auto; aktuálne build-16).
- Widget Hala: predvolene „Doma (teplomer)“, voľba „Hala – vzduch“ zvlášť (build-11).

## Otvorené
- Backend: povoliť Json príkazy (farba RGB pásov), prípadne časovanie podľa slnka – treba kód cloud funkcie.
- Brána: 30. 12. relé Gate bolo zaseknuté (nešlo ani cez Tuya), pomohol reset. Pri opakovaní najprv reset relé. Overiť, že po ťuknutí vo widgete (build-16) skončí Gate v Tuya na vypnuté.
- Brána senzor: vyriešené, 30. 12. online, batéria 92 %, stav zatvorená. Relé má v Tuya názov „Brána“.
- Výpadky zariadení (export 30. 12.): prepojenie s Tuya funguje, offline hlási Tuya cloud („device is offline“). Zariadenia vypadávajú a vracajú sa → najpravdepodobnejšie nestabilná Wi-Fi (nepotvrdené). Offline: Chodník terasa, Svetlo kuchyňa, Bazen (časovače 29. 12. zlyhali), spálňa svetlo; Zásuvka kuchyňa kolíše. Postup: reštart routera, potom napájanie zariadení, o deň nový export a porovnať denník.
- Správa Wi-Fi zariadení (Telekom router, časové pravidlá): odložené.
- Relé Gate v Tuya: inching je nastavený na 2 s, ale nefunguje (nespoliehať sa), switch type „button“ OK, relay status odporúčané prepnúť z „Remember last status“ na Off.
- Smart28 posiela bráne príkaz len pri ťuknutí; k exportu z 24. 12. nemá Gate časovač, program ani scénu (kód cloud funkcie neoverený).
- Widget odomknutia zámku v APK (po overení odomykania z webu).
- Časovače uložené priamo v termostatoch cez Smart Life smart28 nevidí – kontrolovať v Smart Life.
