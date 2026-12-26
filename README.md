# Documénté

Aplicație Android pentru scris documente Word (.docx) și editat fișiere PDF direct pe telefon.

## Ce știe să facă

**Documente Word (.docx)**
- deschide documente mari (ex. o lucrare de licență) și le arată aproape ca în Word:
  stiluri, titluri, retrageri, spațiere, aliniere, liste numerotate, tabele, imagini,
  note de subsol, salturi de pagină;
- fonturi incluse în aplicație (echivalente pentru Times New Roman, Arial, Calibri),
  ca textul să arate la fel pe orice telefon;
- atingi un paragraf și îl editezi; pagina rămâne pe loc (urcă doar cât să nu acopere tastatura
  rândul pe care scrii), iar la mărirea cu două degete rămâne pe loc locul dintre degete;
- formatare: îngroșat, cursiv, subliniat, tăiat, exponent, indice,
  font, mărime, culoare, evidențiere (marker);
- pentru paragraf: stil (Normal, Titlu 1, 2, 3...), aliniere, liste, retragere,
  spațiere între rânduri, pagină nouă înainte;
- note de subsol noi (se renumerotează singure); atingi numărul unei note ca să sari la ea;
- Anulează / Refă;
- Caută și înlocuiește (cu opțiuni: majuscule, fără diacritice, cuvânt întreg);
- Statistici: pagini, cuvinte, caractere, numărate ca în Word;
- Detalii fișier: titlu, autor, date, firmă, proprietăți proprii; le poți schimba și rămân exact cum le-ai salvat;
- Actualizează cuprinsul (automat din Word sau scris de mână): numerele de pagină puse din nou;
- ciornă automată, recuperată dacă aplicația se închide înainte de salvare;
- salvare rapidă în același fișier, **verificată**: documentul se scrie întâi în aplicație și se
  verifică, apoi se copiază peste fișier și se citește înapoi; dacă nu iese identic, se pune la loc
  versiunea de dinainte;
- **copii de siguranță**: înainte să scrie peste un fișier, oricum ai ajuns la el („Salvează”, „Salvează ca…”, PDF,
  restaurare), aplicația păstrează versiunea de dinainte (ultimele 10 pentru fiecare document Word, ultimele 3 pentru
  fiecare PDF; PDF-urile au loc separat și nu scot copiile Word); ecranul „Copii de siguranță” (pe ecranul principal,
  lângă Recente) le arată și le poți deschide, salva ca fișier nou, restaura sau șterge;
  le poți ordona pe documente, după dată sau după mărime;
- Recente: ordonate după ultima deschidere, nume (A–Z / Z–A), tip sau locație, cu filtru
  Word / PDF; alegerile se țin minte; la fiecare fișier se văd locul, data și mărimea, iar numele lungi se taie
  la mijloc; un fișier care nu se poate deschide rămâne în listă, cu „Încearcă din nou”; ce scoți din listă poți pune la loc;
- protecție la deschidere: fișierele uriașe sau „bombele” de arhivă (făcute să umple memoria)
  nu se deschid, cu un mesaj clar în loc de blocare; la fel PDF-urile cu peste 5.000 de pagini, iar o pagină
  stricată nu le oprește pe celelalte;
- fișierele pe care nu le poate deschide (cu parolă, .doc, .odt, .rtf, .dotx, .docm) sunt recunoscute după conținut,
  iar mesajul spune ce sunt și ce poți face;
- la salvare se rescriu doar paragrafele modificate; restul documentului rămâne exact ca în original;
- comentariile din Word se pot citi: textul comentat e colorat, iar la atingere se deschide jos un panou cu
  autorul, data, comentariul și răspunsurile; în fișier rămân neschimbate;
- comentariile, bookmark-urile și câmpurile din Word rămân la locul lor orice ai edita; la deschidere
  afli dacă documentul are comentarii sau modificări urmărite (acestea nu se văd încă în aplicație);
- export ca PDF, cu pagini A4, margini, note de subsol jos pe pagină și numere de pagină;
  rândurile și paginile se împart după regulile din Word, iar cuprinsul iese cu puncte și numere aliniate; dacă o imagine nu poate fi afișată întreagă, afli înainte de export;
- simbolurile puse din Word („Inserare simbol”) se văd în editor și în PDF;
- ține apăsat pe orice buton sau opțiune dintr-un meniu ca să vezi o explicație scurtă a ce face.
- aplicația e în română și în engleză; butonul de limbă de pe ecranul principal o schimbă pe loc;
- ecranul principal arată bine și pe telefoane înguste, cu text mărit și pe tabletă (conținut centrat).

**PDF**
- vizualizarea tuturor paginilor;
- desen cu creionul și marker (evidențiere), în mai multe culori;
- adăugare de text oriunde pe pagină;
- ștergerea paginilor;
- butonul „Anulează” pentru ultima modificare;
- salvare ca fișier PDF nou (originalul rămâne neschimbat).

## Confidențialitate

- aplicația nu are permisiunea INTERNET: fișierele nu pleacă de pe telefon;
- ciorna și copiile de siguranță stau în memoria internă a aplicației și se șterg odată cu ea;
- backup-ul automat al telefonului (Google) păstrează **doar setările** (limba, ordinea listelor);
  documentele, ciorna, copiile de siguranță și lista Recente nu ajung în backup și nici pe un
  telefon nou (reguli în `res/xml/backup_rules.xml` și `res/xml/data_extraction_rules.xml`).

## Limite actuale

- Se editează un paragraf pe rând; nu poți selecta text din mai multe paragrafe deodată.
- Imaginile, tabelele și câmpurile (cuprins, trimiteri) se păstrează și se afișează,
  dar nu se pot modifica (textul din celulele tabelelor se poate modifica).
- Antetul și subsolul paginii nu se pot modifica (se păstrează).
- Exportul PDF e foarte apropiat de Word, dar nu identic (împărțirea pe pagini poate diferi puțin).
- Textul deja existent într-un PDF nu poate fi modificat, doar acoperit sau completat.

Ce urmează, până la lansarea pe Google Play: vezi [ROADMAP.md](ROADMAP.md).

## Cum instalezi aplicația pe telefon

1. Pe telefon, intră pe pagina proiectului de pe GitHub, apoi la **Releases** (în dreapta sau jos pe pagină).
2. Deschide cea mai nouă versiune și apasă pe fișierul `Documente-….apk`.
3. După descărcare, deschide fișierul. Telefonul te poate întreba dacă permiți instalarea din această sursă: alege **Permite**.
4. Gata! Aplicația apare ca „Documénté”.

Pentru o versiune nouă, repeți pașii. Se instalează peste cea veche și nu trebuie să o dezinstalezi.

## Cum se construiește aplicația

GitHub construiește aplicația singur (în fila **Actions**) la fiecare modificare a codului
și o publică la **Releases**. Nu ai nevoie de nimic instalat pe calculator.

Pentru programatori: proiectul e scris în Kotlin, cu Jetpack Compose.
- `app/src/main/java/com/editordocs/app/ui/`: ecranele aplicației;
- `app/src/main/java/com/editordocs/app/i18n/`: toate textele aplicației, în română (`RoStrings`) și engleză (`EnStrings`); un text nou se adaugă în `Strings` și în ambele limbi;
- `app/src/main/java/com/editordocs/app/core/`: citirea, modificarea și salvarea fișierelor .docx (Kotlin simplu, fără Android);
- `app/src/main/java/com/editordocs/app/ui/editor/`: afișarea și editarea documentului;
- `app/src/main/java/com/editordocs/app/pdf/`: afișarea, adnotarea și salvarea PDF-urilor, exportul documentelor ca PDF.
- `SafeSave.kt` (salvarea verificată), `Backups.kt` (copiile de siguranță);
- `tools/coretest/`: testele automate pentru `core/` și pentru texte (`./gradlew -p tools/coretest test`). Rulează pe GitHub înaintea fiecărei versiuni; dacă pică unul, versiunea nu se publică. Tot aici: verificări de mână pe un document adevărat (`stats`, `search`, `toc`).
- `tools/pdftest/`: testele pentru paginile exportate (`./gradlew -p tools/pdftest test`), cu motorul de text din Android rulat pe calculator. Tot aici: paginile unui document, ca imagini (vezi `build.gradle.kts`).
- `tools/apptest/`: testele pe aplicația întreagă, cu ecranele ei (`./gradlew -p tools/apptest testDebugUnitTest`, cere Android SDK): situațiile în care se poate pierde un document (lista e în ROADMAP, A14). E un proiect separat, deci bibliotecile lui de test nu ajung în APK.

Fonturile incluse (Liberation, Carlito, Inter) sunt libere, sub licența SIL Open Font License; textele licențelor sunt în `app/src/main/assets/licente/`.

Construire locală: `./gradlew assembleDebug` (necesită Android SDK).
