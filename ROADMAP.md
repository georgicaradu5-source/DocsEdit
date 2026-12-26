# Documénté – roadmap până la lansarea pe Google Play

**Ținta:** aplicația publicată pe Google Play, **gratuită, fără reclame și fără conturi**. Apoi conturile
sociale și campania de adopție.

**Versiunea stabilă de acum:** [v0.1.40](https://github.com/georgicaradu5-source/DocsEdit/releases/tag/v0.1.40)
(Word și PDF, română și engleză, salvare verificată, copii de siguranță).

## Principiile produsului (după ele se decide orice)

1. **Niciodată nu pierdem munca omului.** Un document stricat înseamnă o recenzie de o stea și un
   utilizator pierdut pentru totdeauna. Siguranța datelor e înaintea oricărei funcții noi.
2. **Fidelitate.** Ce nu atingi rămâne exact cum era. Documentul trebuie să se deschidă corect în
   Word, Google Docs și LibreOffice.
3. **Confidențialitate reală.** Fără INTERNET, fără conturi, fără analitice, fără reclame. Fișierele
   nu pleacă din telefon, nici măcar prin backup-uri automate.
4. **Simplu pentru oricine.** Română și engleză, explicații la apăsare lungă, mesaje de eroare pe înțeles.
5. **Calitate verificabilă.** Ce se poate testa automat se testează automat (tu testezi doar de pe
   un singur telefon).

## Cum se folosește lista

- Fiecare punct are un cod (ex. `A2`) și se face într-un chat separat („lucrăm la punctul A2 din ROADMAP.md”).
- Când e gata, se bifează (☐ → ☑) cu versiunea în care a apărut.
- Mărimea unui punct:
  - **S** = câteva ore;
  - **M** = o zi;
  - **L** = mai multe sesiuni, împărțite în pași, fiecare cu versiunea lui.
- **„Tu”** marchează pașii pe care îi faci tu (conturi, decizii, bani, testare pe telefon).
- Datele și regulile Google de mai jos (termene, cerințe) vin dintr-un raport din 14 dec. 2026.
  **Se reconfirmă în documentația oficială** când se ajunge la ele: se schimbă des.

### Ce înseamnă „gata” pentru orice punct

- [ ] Merge pe telefon (testat de tine) și nu strică nimic din ce mergea înainte.
- [ ] Testele automate trec (după A4/A5: și cele noi pentru funcția respectivă).
- [ ] Fișierul salvat se deschide corect în Word sau Google Docs; ce n-a fost atins rămâne neschimbat.
- [ ] Orice text nou e în română **și** engleză (`i18n/`), inclusiv căsuțele de la apăsare lungă.
- [ ] Arată bine:
  - în tema întunecată;
  - cu textul telefonului mărit;
  - pe ecran mic și pe tabletă;
  - în modul orizontal.
- [ ] Butoanele noi au descriere pentru TalkBack (cititorul de ecran).
- [ ] Ghidul din aplicație (RO + EN), `README.md` și `CHANGELOG.md` sunt la zi.
- [ ] Nicio permisiune nouă. Dacă una pare necesară, **decizi tu** înainte.

---

## Ce lipsea din planul anterior (rezumatul analizei)

| # | Ce am trecut cu vederea | De ce contează | Unde se rezolvă |
|---|---|---|---|
| 1 | **Backup-ul automat Google e pornit** (`allowBackup="true"`, fără reguli) | Ciorna și copiile de siguranță ale documentelor tale ajung în backup-ul Google Drive. Asta contrazice promisiunea „fișierele nu pleacă nicăieri” și politica de confidențialitate | **A1** ☑ rezolvat în v0.1.34 |
| 2 | **`applicationId` (`com.editordocs.app`) e permanent pe Play** | După prima publicare nu se mai poate schimba. Dacă îl vrei altfel, trebuie schimbat **odată cu cheia**: o singură dezinstalare, nu două | **Z1** |
| 3 | **Fiecare push publică direct „ultima versiune”** | Nu există o diferență între „în lucru” și „stabil”. Un build stricat ajunge la toți cei care descarcă de pe GitHub | **A3** |
| 4 | **Numerotarea versiunilor** depinde de numărul rulării GitHub | Dacă workflow-ul e refăcut, numărul o ia de la 1, iar Play refuză versiuni „mai mici” | **Z4** |
| 5 | **Lipsesc testele pe telefon virtual (emulator)** | Tu testezi pe un singur Xiaomi. Un emulator în CI poate deschide, edita și salva un document la fiecare versiune și poate face automat capturile pentru Play | **A5** |
| 6 | **Lipsește un set de documente de referință** (Word, Google Docs, LibreOffice, WPS, protejate cu parolă, cu modificări urmărite) | Fidelitatea „ca în Word” trebuie dovedită pe documente variate, nu doar pe lucrarea de licență | **A6** |
| 7 | **Modificările urmărite și documentele protejate** | Editarea unui paragraf cu modificări urmărite poate da rezultate neașteptate. Un .docx protejat cu parolă primește acum mesajul greșit („nu e document valid”) | **A7** |
| 8 | **PDF-urile „otrăvite”** nu au limite (doar .docx are) | Un PDF construit special poate bloca aplicația | **A8** |
| 9 | **Biblioteca editorului e versiune de test** (`richeditor-compose 1.0.0-rc13`) | Fără plan de actualizare a bibliotecilor, apar probleme de securitate și de compatibilitate cu Android nou | **A9** |
| 10 | **Arhitectura pentru selecția pe mai multe paragrafe** | Editorul e construit în jurul unui singur paragraf. B1 fără un plan întâi riscă să strice ce merge | **B0** |
| 11 | **Accesibilitate, tablete, orientare, tema întunecată** | Raportul pre-launch din Play le semnalează. Android 16 ignoră blocarea orientării pe ecrane mari | **Q1–Q3** |
| 12 | **Testul închis de 14 zile e pe drumul critic** | Contul Play, verificarea identității și cei 12 testeri durează săptămâni. Trebuie pornite **în paralel** cu dezvoltarea, nu la final. Testul închis e și programul de beta | **E-timpuriu** |
| 13 | **Tipul contului Play** (personal sau organizație) | Contul de organizație (ex. PFA cu D-U-N-S) e scutit de testul cu 12 testeri, dar vine cu alte obligații. Decizia se ia înainte de a plăti | **Z3** |
| 14 | **Numele și marca** | „Documénté” trebuie verificat la mărci (OSIM, EUIPO), în Play, la domenii și la conturile sociale **înainte** de investiția în marketing | **Z2** |
| 15 | **Securitatea conturilor** | Pierderea contului GitHub sau Google = pierderea aplicației. Trebuie 2FA și copii ale cheii în două locuri | **Z5** |
| 16 | **Cum afli dacă merge bine, fără analitice** | Play Console arată gratuit, fără nicio bibliotecă în aplicație: instalări, dezinstalări, crash-uri (Android vitals), recenzii. Trebuie stabilite ținte clare | **F7** |
| 17 | **Partajarea sigură a fișierelor** (la Trimite) | Trebuie făcută prin `FileProvider`, fără a expune fișierele interne ale aplicației | **C1** |
| 18 | **Ce e nou + istoricul versiunilor** | Utilizatorii și Play cer note pentru fiecare versiune | **A3** |

---

## Drumul critic (ordinea recomandată)

**Decizie (15 dec. 2026):** deciziile ireversibile (faza Z) se amână cât mai mult; lucrul merge înainte pe aplicație (A → B → C → Q).
Termenul-limită pentru Z: **înainte ca primul om în afară de tine să instaleze aplicația** (tester, prieten, test închis pe Play).
Până atunci doar tu instalezi APK-ul, deci schimbarea cheii sau a identificatorului costă o singură dezinstalare, a ta.
**Tot înainte de primul tester: A14** (toate situațiile găsite în care se poate pierde sau strica un document).

```
A (fundație) → B (editare) → [Z, chiar înainte de primul tester] → E-timpuriu: cont Play + test închis
                                              → C (birocrație) + Q (calitate) → E (Play) → lansare → F
D (documente de lucru) poate veni înainte sau după lansare, după feedback-ul testerilor.
```

Lansarea nu trebuie să aștepte tot. **Versiunea 1.0 = fazele Z + A + B + C1–C3 + Q + E.**
C4–C7 și D devin actualizări după lansare. Fiecare actualizare e și un „episod” pentru campanie.

---

## Faza Z – Decizii ireversibile (înainte să dai aplicația altcuiva)

> **Amânată la cererea ta (15 dec. 2026).** Se face chiar înainte de primul tester. Până atunci: nu trimite APK-ul nimănui și nu publica linkul.
> Z1 e pregătit: explicația și recomandarea (păstrarea `com.editordocs.app`) sunt în chatul din 15 dec.; cheia se generează atunci.

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| Z1 | **Identitatea tehnică finală**: `applicationId` + **cheia de semnare privată** | S | ☐ |
| Z2 | **Tu:** verificarea numelui „Documénté” | – | ☐ |
| Z3 | **Tu:** decizia pentru contul Play, **personal** sau **organizație** | – | ☐ |
| Z4 | **Versiuni profesioniste** | S | ☐ |
| Z5 | **Tu:** securitatea conturilor | – | ☐ |

**Z1 – identitatea tehnică finală.** Le schimbăm **împreună**, ca dezinstalarea să fie una singură.
- **`applicationId`:** decizi dacă rămâne `com.editordocs.app` sau devine altul (ex. legat de numele final sau de domeniu). După Play nu se mai poate schimba.
- **Cheia de semnare privată:**
  - cheia de acum e publică în repo, cu parola „android”, deci oricine poate face un APK fals ca „actualizare”;
  - se face o cheie nouă (PKCS12, RSA 4096, alias „upload”), care nu intră în repo;
  - cheia stă în GitHub Secrets: `UPLOAD_KEYSTORE_BASE64`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, `UPLOAD_KEY_PASSWORD`;
  - dacă secretele lipsesc (într-un PR), se folosește cheia debug, ca build-ul să nu pice;
  - `*.jks` și `upload*.keystore` intră în `.gitignore`.
- **Tu:**
  - pui secretele din browser (repo → Settings → Secrets and variables → Actions);
  - păstrezi fișierul cheii și parolele în **două** locuri sigure (ex. Google Drive + un manager de parole). Pierderea lor = varianta de pe GitHub nu mai poate fi actualizată niciodată;
  - dezinstalezi o dată versiunea veche, după ce salvezi ce ai în „Copii de siguranță”.

**Z2 – verificarea numelui „Documénté”.** Se verifică în:
- bazele de mărci OSIM și EUIPO (TMview);
- Google Play: nume asemănătoare;
- domenii libere (.ro / .app);
- numele de cont pe TikTok, Instagram, YouTube și Facebook.

Dacă numele e liber, rezervi imediat conturile sociale și domeniul, chiar dacă nu le folosești încă.

**Z3 – contul Play: personal sau organizație.**
- **Personal:**
  - 25 $;
  - verificare cu buletinul;
  - test închis obligatoriu: 12 testeri × 14 zile.
- **Organizație** (ex. PFA, cu număr D-U-N-S gratuit):
  - scutit de testul cu 12 testeri (de reconfirmat);
  - datele firmei apar în Play;
  - are obligații contabile.

Recomandare: **personal, ca non-trader**, dacă nu ai deja PFA. Testul închis e oricum util ca beta.

**Z4 – versiuni profesioniste.**
- **Numele versiunii:** `MAJOR.MINOR.PATCH` (la lansare devine **1.0.0**).
- **`versionCode`:** se calculează sigur, fără să depindă de numărul rulării.
- **`CHANGELOG.md`** în română și engleză.

**Z5 – securitatea conturilor.**
- 2FA pe GitHub și pe contul Google al dezvoltatorului.
- Un **e-mail dedicat** proiectului (pentru Play, feedback și conturi sociale), schimbat și în aplicație (Despre).
- Codurile de recuperare puse la loc sigur.

---

## Faza A – Fundație: siguranță, calitate, automatizare

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| A0 | **Tu + eu:** verificarea pe telefon a v0.1.27–v0.1.29 (limbă, iconițe sociale, căsuțe în meniuri, copii de siguranță) și reparațiile; **găsit: pagina „fuge” la atingere în editor (☑ v0.1.30), rândul de sus al ecranului principal (☑ v0.1.31), sortare în Recente și Copii de siguranță (☑ v0.1.32)**; confirmat pe telefon (15 dec.): pagina nu mai fuge, panoul „Urmărește-ne”, sortarea în Recente, restaurarea, căsuțele; sortarea în Copii de siguranță confirmată în v0.1.34 | M | ☑ v0.1.34 |
| A1 | **Confidențialitate: fără backup automat al documentelor** (decizie: doar setările în backup) | S | ☑ v0.1.34 |
| A2 | Siguranța fișierelor .docx: limite la deschidere, salvare verificată, copie la fiecare suprascriere, ecranul „Copii de siguranță” | M | ☑ v0.1.29 |
| A3 | **Flux de versiuni: „în lucru” vs „stabil”** | S | ☐ |
| A4 | **Teste automate în CI** | M | ☑ v0.1.35 |
| A5 | **Test pe emulator în CI** | M | ☐ |
| A6 | **Setul de documente de referință** (fidelitate) | M | ☐ |
| A7 | **Documente speciale tratate cinstit** | S | în probă (PR 5 și PR 7) |
| A8 | **Limite pentru PDF** | S | în probă (PR 7) |
| A11 | **Semnele care nu se văd (comentarii, bookmark-uri, câmpuri) rămân la locul lor** la orice editare | M | ☑ v0.1.40 |
| A12 | **Exportul PDF: fidelitate** (găsit pe lucrarea de licență, 23 dec. 2026) | M | în probă (PR 2) |
| A13 | **Compatibilitate: ce are Word și aplicația nu arată** | L (pe bucăți) | ☐ |
| A14 | 🔴 **Nu pierdem niciun document** (verificarea din 26 dec. 2026) – **blochează primul tester** | L (pe bucăți) | ☐ |
| A9 | **Bibliotecile la zi** | S | ☐ |
| A10 | **Performanță și memorie** | M | ☐ |

**A0 – ce s-a găsit pe telefon (14 dec. 2026, v0.1.29, Xiaomi):**
- 🔴 **Prioritar: pagina „fuge” când atingi un paragraf ca să-l editezi.** ☑ v0.1.30 (confirmat pe telefon)
  - **Cauza găsită:** biblioteca de interfață derula singură lista: la focus, când apar tastatura și bara de formatare (aliniind marginea **întregului** paragraf, nu rândul atins) și când lista se reface după recalcularea paginilor (notele și semnele de pagină se mută). În plus, rezultatul căutării era adus din nou în ecran de fiecare dată când paragraful lui reapărea.
  - **Reparația:** derularea automată e oprită în document (`NoAutoScroll`); `ui/editor/ScrollKeeper.kt` ține paragraful atins în același loc, urcă lista doar cât să se vadă rândul cu cursorul și păstrează punctul dintre degete la zoom.
  - Documentul se derulează singur, iar omul nu mai găsește locul unde voia să scrie. E cea mai gravă problemă de folosire găsită până acum: se repară **prima**.
  - Cauze posibile, de verificat în `ui/editor/DocumentView.kt` și `EditorController`:
    1. textul afișat (`DisplayText`) e înlocuit cu editorul (`BasicRichTextEditor`), care are altă înălțime;
    2. la activare se confirmă paragraful anterior, se recalculează lista sau paginile și se mută ce e deasupra;
    3. tastatura apare (`imePadding`) și micșorează ecranul;
    4. cererea de focus derulează pentru a aduce câmpul în vedere;
    5. `scrollTarget` sau `LaunchedEffect(target, rev)` se declanșează după o modificare.
  - **Ce înseamnă „gata”:**
    - paragraful atins rămâne pe ecran în același loc (sau urcă doar cât să nu fie acoperit de tastatură);
    - cursorul apare unde ai atins;
    - merge la fel la trecerea de la un paragraf la altul, în tabele, în note și cu zoom.
- **Rândul de sus al ecranului principal e prea aglomerat.** ☑ v0.1.31: varianta „rând propriu sub logo” (panou „Urmărește-ne” pe toată lățimea, trece pe rândul următor dacă nu încape; pe tabletă conținutul e centrat, max. 640 dp). Când atingi logo-ul, iconițele sociale (Instagram, Facebook, TikTok, YouTube, Site) nu încap: ultima („Site”) e tăiată pe jumătate și se lipește de butonul de limbă. Rândul se poate derula, dar nu se vede asta, deci pare stricat.
  - **Se regândește ecranul**, nu doar se micșorează iconițele. De exemplu:
    - rândul de sus păstrează doar logo-ul + limbă / ? / ⓘ;
    - iconițele sociale apar pe un rând propriu, sub logo (animat, pe toată lățimea);
    - sau ajung într-o secțiune „Urmărește-ne” în Despre / în partea de jos a ecranului principal.
  - Trebuie să arate bine:
    - pe telefoane înguste (360 dp);
    - cu textul mărit;
    - în ambele limbi;
    - pe tabletă.
  - Se verifică și cu o captură din emulator (după A5) sau cu o captură de la tine.
- **Sortare în liste (cerere):** ☑ v0.1.32 (căutarea după nume în Recente nu s-a făcut: lista are cel mult 20 de fișiere).
  - **Recente:** după ultima deschidere (implicit), nume (A–Z / Z–A), tip (Word / PDF), locație. Opțional un filtru Word/PDF și căutare după nume când lista e lungă.
  - **Copii de siguranță:** după dată (cele mai noi / cele mai vechi), document (grupat, ca acum), mărime.
  - Alegerea se ține minte. Butonul de sortare are căsuță la apăsare lungă și texte în RO + EN.
  - Se face odată cu ecranul principal regândit.
- Ce merge: limba se schimbă peste tot pe ecranul principal (EN în captură); butonul „Copii de siguranță” încape lângă „Recente”; locațiile din Recente apar corect.
- De verificat în continuare: căsuțele din meniuri (apăsare lungă vs scurtă), ecranul „Copii de siguranță”, restaurarea.

**A1 – fără backup automat al documentelor.** ☑ v0.1.34
- **Decizia (15 dec.):** în backup rămân doar setările.
- `res/xml/backup_rules.xml` (Android 6–11) și `res/xml/data_extraction_rules.xml` (Android 12+, backup și mutare pe telefon nou) includ **doar** `setari.xml` (limba, ordinea listelor).
- Nu intră: documente, ciornă, copii de siguranță, cache, Recente. Recente nu se copiază pentru că pe alt telefon aplicația n-ar mai avea voie să deschidă acele fișiere (toate ar apărea „nu mai poate fi deschis”).

**A3 – flux de versiuni „în lucru” vs „stabil”.**
- Push pe `main` → build marcat **„pre-release”**, ca să nu apară ca „ultima versiune”.
- Versiunea **stabilă** se publică doar când tu spui „e bună” (printr-o etichetă `vX.Y.Z`).
- Linkul permanent „ultima versiune stabilă” arată mereu versiunea testată.
- În aplicație, „Ce e nou” apare la prima pornire după actualizare.

**A14 – nu pierdem niciun document.** 🔴 Blochează primul tester. Găsite la verificarea independentă a PR-urilor 2–7 (26 dec. 2026). Sunt mai vechi decât ele: toate erau deja în v0.1.40.
Fiecare problemă are un test care o reproduce. Cele nereparate sunt oprite cu `@Ignore("problema N")`, ca versiunea să se poată construi; **reparată înseamnă că testul ei rulează și trece**.
`tools/apptest` = aplicația întreagă, cu ecranele ei; `tools/coretest` (`FootnoteLossTest`, `RandomStepsTest`) = notele de subsol.

| Nr. | Ce se întâmplă | Gravitate | Unde se repară | Stare |
|---|---|---|---|---|
| 1 | Deschizi alt fișier (din WhatsApp, Fișiere) peste unul nesalvat: aplicația nu întreabă. Ciorna e una singură, deci al doilea document o înlocuiește pe a primului | foarte gravă | PR A | reparată, în probă (PR A) |
| 2 | Textul notei de subsol dispare după ștergere + ciornă sau salvare + „Anulează” (și la „Refă” pe o notă nouă; și ce scrii într-o notă a cărei trimitere e într-o casetă de text) | foarte gravă | PR B | reparată, în probă (PR B) |
| 3 | Restaurarea celei mai vechi copii, când lista e plină (10), șterge chiar copia cerută | gravă | PR C | reparată, în probă (PR C) |
| 4 | „Salvează ca”, PDF-ul și „Salvează copia” peste un fișier care există: nicio copie de siguranță a celui vechi | gravă | PR C | reparată, în probă (PR C) |
| 5 | Un PDF desenat nu se salvează | gravă | PR 7 | în probă (PR 7) |
| 6 | Ce scrii cât se salvează se pierde la Înapoi → „Salvează” | gravă | PR A | reparată, în probă (PR A) |
| 7 | Ce desenezi pe PDF cât se salvează nu ajunge în fișier, iar la ieșire nu ești întrebat | gravă | PR A | reparată, în probă (PR A) |
| 8 | „Recuperează”, apoi Înapoi înainte să se încarce: ciorna se șterge | gravă | PR A | reparată, în probă (PR A) |
| 9 | Ce schimbi într-un tabel aflat într-o notă de subsol nu se salvează, deși scrie „Salvat” | gravă, rară | PR B | reparată, în probă (PR B) |
| 10 | Prima scriere iese tăiată, a doua nu se mai deschide: versiunea veche nu e pusă la loc | medie | PR C | reparată, în probă (PR C) |
| 11 | Nu se poate face copia de siguranță, dar salvarea merge mai departe peste document | medie | PR C | reparată, în probă (PR C) |
| 12 | Ciorna apare doar după o pauză de 3 secunde și nu când pleci din aplicație. La PDF nu există deloc ciornă | medie | PR A | la Word: reparată, în probă (PR A); la PDF: ☐, amânată, o hotărâm după PR C |

Bănuite, din citirea codului (fără test încă; întâi se reproduc, apoi se repară):

| Cod | Ce bănuim | Unde | Stare |
|---|---|---|---|
| b1 | O ciornă veche poate fi oferită după salvare sau după „Ieși fără salvare” (reprodusă: dacă ieși cât se scrie ciorna) | `Drafts.kt`, `ui/DocEditorScreen.kt` | reparată, în probă (PR A) |
| b2 | „Anulează” în PDF, după o salvare, nu arată că fișierul s-a schimbat | `ui/PdfEditorScreen.kt` | ☐ |
| b3 | Două salvări în același timp folosesc același fișier temporar (reprodusă, mai grav decât bănuiam: în `A.docx` ajungea textul din `B.docx`) | `Storage.kt`, `SafeSave.kt` | reparată, în probă (PR C) |
| b4 | Un PDF semnat își pierde semnătura la salvare, fără avertisment | `pdf/PdfSaver.kt` | ☐ |
| b5 | Aplicația se poate închide când adaugi o notă sau detalii într-un fișier Word neobișnuit | `core/DocxPackage.kt` | ☐ |
| b6 | Mesaj greșit când nu e loc pe telefon (reprodusă: „nu pot scrie în fișierul original”, „PDF-ul e deteriorat”, „fișierul nu a ieșit identic”) | `Storage.kt`, `FileUtils.kt`, `Backups.kt` | reparată, în probă (PR C) |
| b7 | O notă de subsol nouă, pusă într-un tabel aflat într-o altă notă, închide aplicația (reprodusă la PR B; Word nu permite note în note, deci butonul trebuie oprit acolo) | `ui/editor/EditorController.kt` | reparată, în probă (PR „nu se închide cât scrii”) |
| b8 | Același fișier poate veni cu două adrese (ex. din WhatsApp și din Fișiere): ciorna lui nu e găsită dacă îl deschizi din alt loc | `MainActivity.kt`, `Drafts.kt` | ☐ |
| b9 | O notă nouă pusă înaintea uneia vechi: LibreOffice arată textele celor două note inversate, pentru că le ia după numărul lor intern, nu după trimitere (reprodusă la PR B; fișierul e corect după standard). De văzut în Word și în Google Docs | `core/DocxDocument.kt` | ☐ |
| b10 | O literă venită exact când se așază lista documentului închide aplicația: după o pauză din scris (lista se reface la 0,9 secunde de la ultima literă), când lista urmărește cursorul sau când o tragi cu degetul. **Nu e rară**: în test, cu pauze țintite acolo, aplicația se închidea de fiecare dată, după 8–59 de litere. E mai veche decât PR-urile 2–9. Greșeala e în biblioteca de scris (`richeditor-compose` 1.0.0-rc13; reparată la ei din 1.0.0); am ocolit-o din aplicație. Tot aici: literele venite imediat după Enter, după Backspace la început de paragraf sau după trecerea la alt paragraf se pierdeau ori ajungeau în alt loc | `ui/editor/EditorSync.kt`, `EditorController.kt` | reparată, în probă (PR „nu se închide cât scrii”) |
| b11 | Dacă aplicația se închide din eroare, ce ai scris de la ultima ciornă se pierde (5 secunde de lucru, până la un minut la documentele mari). Acum scrie întâi o ciornă de urgență, verificată, lângă cea bună, pe care n-o atinge; la pornire o oferă pe ea prima | `CrashReport.kt`, `Drafts.kt`, `ui/DocEditorScreen.kt` | reparată, în probă (PR „nu se închide cât scrii”) |
| b12 | După Enter într-o celulă de tabel, paragraful nou nu se desena: cursorul dispărea și nu mai aveai unde scrie până nu atingeai iar textul. Veche, probabil și în `main` | `ui/editor/DocumentView.kt` | reparată, în probă (PR „nu se închide cât scrii”) |
| b13 | Mesajele din document apăreau în spatele tastaturii, deci „Nu am putut salva” nu se vedea cât scrii. Veche, găsită la PR C pe telefonul virtual | `ui/DocEditorScreen.kt` | reparată, în probă (PR C) |

Mărunte, reproduse, fără text pierdut: (a) un rând nou din fișierul Word rupe paragraful în două la prima modificare (`core/DocxDocument.kt`, test cu `@Ignore("mărunt a")`); (b) un titlu unit cu un paragraf obișnuit arată pe ecran altfel decât după redeschidere. Din citirea codului: (c) o imagine dintr-un tabel aflat într-o notă e căutată în locul greșit, deci nu se vede sau se vede alta (`ui/editor/DocumentView.kt`, `pdf/DocSnapshot.kt`).

Copiile de siguranță, după PR C:
- orice scriere în afara aplicației („Salvează”, „Salvează ca…”, PDF, „Salvează copia”, „Restaurează”) trece prin același loc (`SafeSave.overwrite`), care păstrează întâi ce era în fișier;
- **PDF-urile au sertarul lor**, separat de Word: ultimele 3 versiuni ale fiecărui PDF, cel mult 100 MB împreună. Un PDF nu poate scoate niciodată o copie Word. Word rămâne ca înainte: 10 de fiecare document, 300 MB. Împreună, cel mult 400 MB; cea mai nouă copie rămâne oricum, și dacă e ea singură mai mare;
- „Restaurează” scrie direct doar unde aplicația mai are acces la fișier (cele din Recente). La celelalte, după ce repornești aplicația, întreabă, iar calea bună e „Salvează ca…”.

Ciorna la documentele mari, măsurată la PR B pe telefonul virtual (101 pagini, 150 de note, 25 de poze, 13,6 MB):
- pregătirea ține ecranul pe loc 69 ms, iar scrierea durează 1,5 secunde, în fundal;
- fiecare ciornă scrie 13,6 MB, deci la 5 secunde ar fi scris circa 160 MB pe minut;
- ales: la documentele mici, tot la 5 secunde. De la circa 1 MB în sus, mai rar, ca să nu scrie peste 12 MB pe minut, dar cel puțin o dată pe minut. La fel dacă ecranul stă pe loc peste 50 ms la două ciorne la rând;
- când pleci din aplicație, ciorna se scrie imediat, oricât de mare e documentul.

**A4 – teste automate în CI.** ☑ v0.1.35 `tools/coretest` devine test JUnit rulat la fiecare push. Acoperă:
- deschidere, editare, salvare, căutare, statistici, cuprins;
- fișiere stricate sau „otrăvite”;
- **„dus-întors”**: deschis și salvat fără modificări = aceleași părți, octet cu octet;
- `RoStrings`/`EnStrings` fără texte goale.

Dacă un test pică, nu se publică versiunea.

**A5 – test pe emulator în CI.** Varianta mică e în probă (PR 3): fluxul „Ecrane pe telefon virtual” (`.github/workflows/ecrane.yml`, `tools/emulator/`), separat de construire, pe Android 15. Rămâne pentru varianta mare: și pe Android 8, și capturile pentru Play.
- Un telefon Android virtual rulează aplicația la fiecare versiune: o pornește, deschide un document, editează, salvează, exportă PDF, schimbă limba.
- Face **capturi de ecran automate** (RO și EN, temă luminoasă și întunecată), atașate la build. Ele devin capturile pentru Play (E6) și îți arată UI-ul fără să instalezi.

**A6 – setul de documente de referință.** Folderul de test conține documente făcute în:
- Word (cu stiluri, liste, tabele, note, imagini, cuprins automat);
- Google Docs;
- LibreOffice;
- WPS;
- plus lucrarea de licență (dacă vrei s-o incluzi; altfel o copie anonimizată).

Pentru fiecare document există valorile de referință (cuvinte, caractere, pagini din Word) și testul de „dus-întors”.

**A7 – documente speciale tratate cinstit.**
- **.docx protejat cu parolă:** mesajul spune asta (acum zice „nu e document valid”).
- **.doc, .odt, .rtf:** mesaj clar cu ce poate face omul.
- **Documente cu modificări urmărite sau comentarii:** avertisment la deschidere („se păstrează, dar nu se văd; editarea paragrafelor cu modificări urmărite le poate accepta”) sau blocarea editării doar pe acele paragrafe.
- **Formatul .dotx/.docm:** comportament clar.
- În probă (PR 7): fișierul e recunoscut după conținut (`core/FileSniffer.kt`), nu după nume, iar mesajul spune ce e (cu parolă, .doc, .odt, .rtf, .dotx, .docm, tabel sau prezentare, gol, PDF cu numele schimbat) și ce se poate face. La „Deschide” se pot alege și fișierele acestea, ca omul să afle de ce nu merg.

- Avertismentul pentru comentarii și modificări urmărite: ☑ v0.1.40. Restul punctului rămâne de făcut.
- **Comentariile, doar de citit** (cerere): textul comentat e colorat, iar la atingere se deschide jos un panou cu autorul, data, textul și răspunsurile. În fișier nu se schimbă nimic. În probă. Scrisul comentariilor rămâne pentru după lansare.

**A12 – exportul PDF.** Găsit pe o lucrare reală (52 de pagini). Ordinea stabilită (23 dec. 2026):
1. Ultimul rând al fiecărui paragraf își pierdea spațierea: paragrafele se lipeau. În probă.
2. Titluri rămase singure la finalul paginii: oricâte titluri la rând merg cu primele două rânduri de text sau cu primul rând de tabel. În probă.
3. Numărul paginii peste ultima notă: un subsol mai înalt decât marginea împinge textul în sus. În probă.
4. Rândurile cuprinsului scris de mână rupte înaintea punctelor: lățimea literelor era rotunjită (de aici și „S tudiu”). În probă.
5. Simbolurile introduse din Word (`w:sym`) se văd, în editor și în PDF. În probă.
6. „ti” lipsă din textul copiat: literele nu se mai leagă. În probă.
7. Imaginile EMF/WMF, fără motor de desenare: se folosește imaginea obișnuită dinăuntru; altfel, un chenar cu „Imagine care nu poate fi afișată” și un avertisment înainte de export. În probă. Formele pline desenate peste imagine (la sigla de probă, emblema) se văd și ele: doar contur și culoare, `core/EmfShapes.kt`. La restul (linii, texte, rotiri, decupaje), aplicația spune că imaginea se vede doar în parte.

- **Reguli găsite prin comparația cu Word** (tot în probă): rândurile se umplu pe rând, nu echilibrat; între paragrafe contează spațiul cel mai mare, nu suma; niciun rând de paragraf singur la capătul paginii; fără spațiu înainte sus pe o pagină începută pentru că nu mai era loc; adresele web lungi se rup; înălțimea rândului include distanța cerută de font; spațierea de sub ultimul rând al paginii poate ieși în margine; linia de deasupra notelor ocupă un rând.
- **Comparația cu Word:** un document salvat de Word ține minte unde începea fiecare pagină (`w:lastRenderedPageBreak`). Pe capitolul de probă (15 pagini), toate cele 15 încep la fel ca în Word.
- `tools/pdftest`: testele acestea rulează cu motorul de text din Android și opresc publicarea dacă pică.
- **Adăugate la cererea utilizatorului (24 dec. 2026)**, tot în probă: tabulatorii aleși în document (stânga, centru, dreapta, zecimal, cu puncte), deci cuprinsul automat iese ca în Word; „…” stricate la trecerea din .doc (U+0085 și celelalte coduri Windows) se văd în editor și în PDF, dar rămân în fișier cum erau; capul de tabel (sau primul rând) nu rămâne singur jos pe pagină, chiar dacă Word l-ar lăsa.
- De decis: capul de tabel marcat în Word cu „Repetare rânduri antet” nu se repetă pe pagina următoare; un titlu urmat de un rând gol rămâne singur jos (așa face și Word).
- Mai târziu: caractere fără desen în font (pătrățele); textul din controale (`w:sdt`) și ecuațiile lipsesc din PDF; restul listei A13.

**A13 – compatibilitate.** Inventar făcut din cod (23 dec. 2026). Toate se păstrează în fișier, dar nu se văd, în editor sau în PDF:
1. **Lipsește conținut:** desenele EMF/WMF fără o imagine obișnuită înăuntru; casete de text, forme, grafice și SmartArt; ecuații; antetul paginii (din subsol se văd textul și numărul paginii, fără imagini); textul notelor de final.
2. **Arată altfel:** majuscule mici, chenare de paragraf, tabulatori cu puncte (cuprinsul automat), poziția imaginilor lângă text, imagini decupate, stilurile și chenarele tabelelor, coloane, fără număr pe prima pagină, secțiuni cu alt format (ex. o pagină culcată).
3. **Fonturi:** orice alt font decât Times New Roman, Arial, Calibri și Courier New e înlocuit cu cel mai apropiat, deci rândurile și paginile pot diferi.

Până sunt făcute, avertismentul de la deschidere (A7) poate spune și ce lipsește din punctul 1.

**A8 – limite pentru PDF.**
- Mărime, număr de pagini și memorie la randare.
- Mesaj clar pentru PDF-uri stricate, protejate sau uriașe, în loc de blocare.
- În probă (PR 7): cel mult 5.000 de pagini și 300 MB; imaginea unei pagini are o limită după memoria telefonului; o pagină stricată nu le oprește pe celelalte; dacă la salvare nu ajunge memoria, desenele rămân pe ecran.
- Găsit de telefonul virtual (în probă, PR 7): **salvarea unui PDF desenat nu mergea din 14 decembrie (același cod e și în v0.1.40)**: biblioteca închidea fișierul înainte să-l verificăm, deci apărea „sync failed” și rămânea un fișier gol. Originalul nu era atins. Acum un desen nici nu mai încarcă fonturi, de care nu are nevoie. `tools/pdftest` are și teste pentru salvarea PDF-urilor.

**A9 – bibliotecile la zi.**
- Actualizări automate propuse (Dependabot).
- Un plan pentru `richeditor-compose`: versiunea finală, când apare; altfel rămânem pe versiunea fixată, cu teste care o acoperă.
- Pentru fiecare actualizare: testele A4/A5 trebuie să treacă.

**A10 – performanță și memorie.** Ținte măsurate pe emulator, inclusiv pe un telefon modest (2–3 GB RAM):
- pornire < 1,5 s;
- deschiderea lucrării de licență < 3 s;
- derulare fără sacadări;
- export PDF de 100 de pagini fără să se blocheze.

Se repară ce nu se încadrează.

---

## Faza B – Editare de bază (fără ea, primele recenzii ar fi negative)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| B0 | **Planul de arhitectură** pentru selecție peste paragrafe | S | ☐ |
| B1 | **Selecție pe mai multe paragrafe**: ștergerea unui bloc, formatare pe toată selecția, Anulează pentru toată operația | L | ☐ |
| B2 | **Copiază / Taie / Lipește** între paragrafe și din alte aplicații, păstrând formatarea simplă (B/I/U, liste) | M | ☐ |
| B3 | **„Corectează diacriticele”**: ş/ţ cu sedilă → ș/ț cu virgulă în tot documentul, cu un singur Anulează; opțional ghilimele „ ” | S | ☐ |
| B4 | **Caractere speciale** (§ – „ ” ² ° € etc.) dintr-un panou | S | ☐ |
| B5 | **Corector ortografic al tastaturii** și sugestiile ei: verificare că merg normal în editor (RO și EN) | S | ☐ |

**B0 – planul de arhitectură.** Editorul de acum lucrează pe un singur paragraf (`EditorController`,
`DocxDocument.applyEdit`). Planul descrie:
- cum se modelează o selecție peste paragrafe, tabele și note;
- cum se șterge sau formatează;
- cum funcționează Anulează;
- ce se împarte din `DocxDocument.kt` (peste 1.300 de rânduri) ca să rămână ușor de întreținut.

Planul se scrie în `docs/arhitectura-selectie.md`, înainte de cod.

---

## Faza C – „Kitul de birocrație” (motivul principal pentru care oamenii o instalează)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| C1 | **Trimite și Printează** | S | ☐ |
| C2 | **Ecranul PDF refăcut** în stilul celui de Word: nume sub unelte, aceeași bară, aceleași căsuțe, Refă | M | ☐ |
| C3 | **Pagini PDF**: reordonare (trage cu degetul), rotire, **îmbinarea mai multor PDF-uri**, extragerea unor pagini | M | ☐ |
| C4 | **Semnătură** | M | ☐ |
| C5 | **Formulare PDF**: câmpurile reale (casete de text, bife, liste), nu doar text pus peste pagină | M | ☐ |
| C6 | **Scanare cu camera în PDF**, cu decuparea automată a marginilor | L | ☐ |
| C7 | **Atașamente din Gmail și WhatsApp**: deschidere directă, verificată cu fișiere reale; „Salvează ca” când fișierul primit nu poate fi suprascris | S | ☐ |
| C8 | **PDF → Word („Salvează PDF ca .docx”)**: textul PDF-ului devine un document Word editabil (cerere, 15 dec. 2026) | L | ☐ |

**C1 – Trimite și Printează.**
- „Trimite ca PDF” / „Trimite .docx” spre WhatsApp, e-mail etc., prin `FileProvider`, fără a expune fișierele interne.
- Printare prin sistemul Android.

**C8 – PDF → Word.**
- Pe dispozitiv, fără internet, cu `pdfbox` (deja în aplicație): textul fiecărei pagini, grupat în paragrafe; titluri după mărimea fontului; îngroșat / cursiv când fontul o spune; salturi de pagină între pagini; imaginile copiate ca imagini (după D3).
- Tabelele și coloanele de text se recunosc cât se poate; ce nu se poate reface fidel se spune cinstit înainte de conversie („aspectul poate diferi de original”).
- **PDF scanat (doar imagini):** n-are text; e nevoie de recunoaștere de text (OCR). Decizie separată, ca la C6: Google ML Kit (simplu, dar cu Play Services) sau o variantă proprie, mai grea.
- Se verifică pe PDF-uri reale: ghidul de licență, formulare de la instituții, PDF-uri exportate din Word.
- Originalul PDF rămâne neatins; rezultatul se salvează ca fișier .docx nou.

**C4 – semnătură.**
- O desenezi o dată și se salvează în aplicație.
- Pe PDF o pui cu un deget, o muți și o redimensionezi.
- Pe .docx se pune ca imagine, după D3, sau mai întâi doar pe PDF.

**C6 – decizia ta înainte de începere.**
- **Scannerul Google (ML Kit):**
  - simplu și de calitate;
  - aplicația tot n-ar cere INTERNET, dar Play Services descarcă modulul;
  - nu mai merge pe F-Droid.
- **Scanare proprie (CameraX + decupare):**
  - mai mult de lucru;
  - fără Google;
  - cere permisiunea CAMERĂ (doar la folosire).

---

## Faza D – Documente de lucru (studenți, freelanceri, teren)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| D1 | **Verificare după ghidul facultății** (UCB Pitești; ghidul îl dai tu ca PDF): font, mărime, spațiere, margini, titluri, cu raport. Gândit general, ca alte facultăți să poată fi adăugate ușor | M | ☐ |
| D2 | **Tabele editabile**: inserare, rânduri și coloane noi sau șterse | L | ☐ |
| D3 | **Inserare imagini** (din galerie sau cameră), cu mărime și aliniere | M | ☐ |
| D4 | **Pagină**: margini, orientare, antet și subsol editabile (ex. logo de firmă), numere de pagină | M | ☐ |
| D6 | **Mărimea și detaliile fișierului** (cerere, 23 dec. 2026) | M | în probă (mărimea: PR 4; detaliile: PR 6) |
| D5 | **Șabloane**: cerere, declarație pe proprie răspundere, ofertă, deviz, contract simplu, proces-verbal | M | ☐ |

**D6 – mărimea și detaliile fișierului.**
- Mărimea fiecărui fișier în Recente și în Copii de siguranță. În probă, împreună cu reparațiile ecranului principal (fișierele care nu se deschid rămân în listă, „Anulează” după „Scoate din listă”, numele lungi tăiate la mijloc, fără panoul social până există conturile).
- Ecranul „Detalii fișier”: toate metadatele documentului (titlu, autor, ultima persoană care l-a modificat, date, cuvinte-cheie, companie, aplicație, timp de editare, proprietăți proprii).
- Se pot edita și rămân exact cum le-ai salvat: aplicația nu le mai schimbă la salvările următoare.
- Se deschide din meniu, nu la fiecare salvare; la „Salvează ca” poate avea un buton opțional.

**D5 – datele personale din șabloane.** Datele tale (nume, adresă) se completează o dată și se pun
singure. Ele stau doar în aplicație și se pot șterge oricând. CNP-ul doar dacă vrei, cu avertisment.

---

## Faza Q – Calitate pentru lansare (ce verifică Google și ce observă oamenii)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| Q1 | **Accesibilitate** | M | ☐ |
| Q2 | **Ecrane și moduri** | M | ☐ |
| Q3 | **Android 16 / API 36** | M | ☐ |
| Q4 | **Prima pornire** | S | ☐ |
| Q5 | **Iconul final**, adaptiv și monocrom (Android 13+), plus ecranul de pornire curat pe toate versiunile | S | ☐ |
| Q6 | **Revizia textelor** RO și EN: ton, greșeli, consecvență, plurale corecte | S | ☐ |

**Q1 – accesibilitate.**
- TalkBack: toate butoanele au nume.
- Contrast suficient.
- Ținte de atingere de cel puțin 48 dp.
- Textul mărit al telefonului nu strică ecranele.

**Q2 – ecrane și moduri.**
- Tema întunecată verificată peste tot.
- Tabletă și telefon pliabil.
- Orizontal.
- Tastatura nu acoperă textul editat.

**Q3 – Android 16 / API 36.**
- Edge-to-edge obligatoriu.
- „Predictive back”.
- Pe ecrane mari, blocarea orientării e ignorată.
- Se verifică dacă AGP 8.10.1 ajunge.
- Necesar pentru Play (E2).

**Q4 – prima pornire.**
- 2–3 ecrane scurte: ce face aplicația, unde sunt copiile de siguranță, că fișierele rămân pe telefon.
- Ecranele goale arată ce poți face.
- Un document demonstrativ pe care îl poți încerca fără risc.

---

## Faza E – Google Play

### E-timpuriu (pornit după faza B, în paralel cu C și Q)

| Cod | Ce | Stare |
|---|---|---|
| E0 | **Tu:** contul Play Console (din Chrome, „Site pentru desktop”), după decizia Z3; verificarea identității poate dura zile | ☐ |
| E1 | **Două variante de build** (`github` / `play`), același `applicationId` | ☐ |
| E2 | **API 36** (vezi Q3) și **.aab** în workflow | ☐ |
| E3 | **Politica de confidențialitate** pe GitHub Pages | ☐ |
| E4 | **Tu:** **testul închis** | ☐ |

**E1 – două variante de build.**
- `github`: cu butonul Revolut.
- `play`: fără niciun link spre plăți sau donații și fără `<queries>` pentru Revolut.
- `TIP_URL` devine câmp `BuildConfig`.
- Motivul: politica de plăți Google interzice trimiterea spre alte metode de plată, inclusiv donații.

**E2 – .aab în workflow.**
- `bundlePlayRelease` se adaugă în workflow.
- `.aab` se atașează la release.
- Pe PR-uri doar se construiește, fără publicare și fără secrete.

**E3 – politica de confidențialitate** (`docs/privacy.html`, RO + EN). Spune adevărul:
- fără INTERNET;
- nu se colectează, trimite sau partajează date;
- fără backup automat al documentelor (după A1);
- e-mailul de contact.

**E4 – testul închis.** 15–20 de testeri (colegi de facultate), ca să rămână cel puțin 12 înscriși
14 zile la rând și care chiar folosesc aplicația.
- Testerii primesc **o listă scurtă de sarcini pe săptămână** (deschide lucrarea, editează, exportă PDF, trimite), ca utilizarea să fie reală.
- Primești feedback structurat (un formular simplu sau e-mailul dedicat).
- Testul e totodată **programul de beta**: fiecare versiune nouă ajunge la ei.

### E-final (înainte de producție)

| Cod | Ce | Stare |
|---|---|---|
| E5 | **Fișa din magazin**, localizată RO + EN (`docs/play-listing.md`) | ☐ |
| E6 | **Grafica** | ☐ |
| E7 | **Formularele Play** | ☐ |
| E8 | **Raportul pre-launch** din Play Console: zero crash-uri, problemele de accesibilitate rezolvate | ☐ |
| E9 | **Donații în afara Play**: secțiunea „Susține proiectul” în README, `.github/FUNDING.yml` cu Revolut | ☐ |
| E10 | **Tu:** cererea de acces la producție, apoi **lansare treptată** (ex. 20% → 50% → 100%), urmărind crash-urile | ☐ |
| E11 | **Tu:** înregistrarea pachetului și a cheii de pe GitHub la verificarea dezvoltatorilor Android, ca APK-ul de pe GitHub să se poată instala în continuare | ☐ |

**E5 – fișa din magazin.**
- Titlu de max 30 de caractere, cu cuvinte cheie: „Documénté: editor DOCX și PDF”.
- Descriere scurtă (max 80) și lungă (max 4000).
- Cuvinte cheie gândite pentru căutare („editor docx”, „pdf”, „semnătură”, „lucrare licență”).
- **Fără „Word” sau „Microsoft”** ca nume de produs. Se poate scrie „compatibil cu fișiere .docx”.

**E6 – grafica.**
- Icon 512×512.
- Imagine 1024×500.
- 4–8 capturi cu texte scurte deasupra, din A5, în RO și EN.
- Opțional un clip scurt.

**E7 – formularele Play.**
- **Data safety:** fără colectare și fără partajare.
- **Clasificarea conținutului** (IARC).
- **Publicul țintă:** 13+ sau 18+, ca să evităm regulile pentru copii.
- Aplicație gratuită, fără reclame.
- **Declarația de trader:** non-trader cât nu există plăți (raportul indica termenul 1 februarie 2027).

**De știut:** Play semnează aplicația cu cheia Google. Versiunea din Play **nu** se instalează peste
APK-ul de pe GitHub, nici invers: fiecare utilizator alege o sursă.

---

## Faza F – Lansare și adopție

| Cod | Ce | Stare |
|---|---|---|
| F1 | **Tu:** conturile sociale rezervate (în Z2); legate în aplicație în `ui/SocialLinks.kt` | ☐ |
| F2 | **Pagina de prezentare** pe GitHub Pages (sau domeniul propriu): ce face, capturi, buton Play, întrebări frecvente, politica de confidențialitate, contact | ☐ |
| F3 | **Tu:** personajul și campania; calendar de conținut: fiecare funcție nouă = un episod | ☐ |
| F4 | **Canale de lansare**: grupuri de studenți, facultăți, forumuri, Reddit România, comunități de freelanceri | ☐ |
| F5 | **Recenzii**: răspunzi la fiecare în 48 de ore; problemele raportate devin puncte în acest roadmap | ☐ |
| F6 | **Alte magazine** (opțional): IzzyOnDroid (preia APK-ul din Releases), F-Droid (din sursă; nu merge dacă C6 folosește Google), Obtainium pentru actualizări de pe GitHub | ☐ |
| F7 | **Ținte măsurabile** | ☐ |

**F7 – ținte măsurabile.** Se urmăresc doar din Play Console, fără analitice în aplicație:
- utilizatori fără crash ≥ 99,5%;
- nota ≥ 4,3;
- dezinstalări în prima zi < 30%;
- primele 1.000 de instalări în 3 luni.

---

## După lansare (în funcție de cerere)

- **Ritm:** o actualizare la 2–4 săptămâni, cu note „Ce e nou”, plus verificarea lunară a crash-urilor și a recenziilor.
- **Funcții:**
  - comentarii și modificări urmărite: le vezi, accepți sau respingi (avocați, HR). Mare;
  - alte formate de documente: vezi **Faza G**;
  - mai multe documente deschise odată;
  - cuprins automat generat, trimiteri, numerotarea figurilor;
  - editarea textului existent în PDF.
- **„Bacșiș” prin Google Play Billing:** **doar** cu sute sau mii de utilizatori activi și după discuția cu un contabil:
  - te face „trader”, deci adresa și telefonul devin publice;
  - aduce obligații fiscale (D212, eventual cod de TVA pentru servicii din străinătate);
  - un PFA și o adresă de firmă ar ajuta.

---

## Faza G – Alte formate de documente (după lansare, cerere 15 dec. 2026)

Scopul: aplicația deschide cele mai folosite formate, nu doar .docx și .pdf. Ordinea propusă, după cât de des apar la oameni:

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| G1 | **.doc** (Word vechi, 97–2003): deschidere și salvare ca .docx; foarte des primit pe e-mail de la instituții | L | ☐ |
| G2 | **.odt** (LibreOffice / OpenOffice): deschidere, editare, salvare ca .odt sau .docx | L | ☐ |
| G3 | **.rtf**: deschidere și salvare ca .docx | M | ☐ |
| G4 | **.txt** (și .md): deschidere, editare, salvare | S | ☐ |
| G5 | **Export în mai multe formate**: .docx → .odt, .txt; PDF → .docx (vezi C8) | M | ☐ |
| G6 | **Doar vizualizare** pentru tabele (.xlsx, .ods, .csv) și prezentări (.pptx, .odp), dacă testerii o cer | L | ☐ |

- Până atunci, A7 spune clar, la deschiderea unui .doc / .odt / .rtf, ce poate face omul.
- Fiecare format se adaugă cu documente reale în setul de referință (A6) și cu testul de „dus-întors”.
- Fără biblioteci care cer internet sau cresc mult aplicația; se verifică mărimea APK-ului la fiecare format.

---

## Riscuri principale

| Risc | Cât de grav | Cum îl prevenim |
|---|---|---|
| Un document stricat la salvare | Foarte grav | Salvare verificată + copii (A2), teste „dus-întors” (A4, A6) |
| Pierderea cheii de semnare sau a contului | Foarte grav | Două copii ale cheii, 2FA, e-mail dedicat (Z1, Z5) |
| Respingere la review Play | Mediu | Varianta `play` curată (E1), politica de confidențialitate (E3), formulare corecte (E7) |
| Testerii nu folosesc aplicația 14 zile | Mediu | 15–20 de testeri, sarcini săptămânale (E4) |
| B1 (selecția) strică editorul | Mediu | Plan întâi (B0), teste (A4/A5), pași mici |
| Probleme de marcă la nume | Mediu | Verificarea din Z2 înainte de marketing |
| Crash-uri pe telefoane pe care nu le avem | Mediu | Emulator în CI (A5), raport pre-launch (E8), lansare treptată (E10) |

---

## Decizii

**Luate:**
- Aplicația din Play e **complet gratuită, fără reclame, fără plăți, fără conturi, fără analitice**.
  Donațiile rămân în afara Play: butonul Revolut în varianta de pe GitHub, README, FUNDING.yml.
- Google Play Billing nu se adaugă deocamdată.
- Interfața e în română și engleză (din v0.1.28).
- Aplicația nu cere permisiunea INTERNET.

**De luat (de tine):**
- Z1: `applicationId` final.
- Z3: cont personal sau organizație.
- A1: fără backup deloc sau doar al setărilor.
- C6: scanner Google sau propriu.
- Dacă lucrarea de licență intră în setul de test (A6) sau doar o copie anonimizată.
