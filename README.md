# Editor Documente

Aplicație Android pentru scris documente Word (.docx) și editat fișiere PDF direct pe telefon.

## Ce știe să facă (versiunea 0.1)

**Documente Word (.docx)**
- document nou sau deschiderea unui fișier .docx existent;
- îngroșat, cursiv, subliniat, tăiat;
- mărimea literelor, titluri (Titlu 1, 2, 3);
- culoarea textului și evidențiere (marker);
- aliniere stânga, centru, dreapta, stânga-dreapta;
- liste cu buline și liste numerotate;
- salvare ca .docx (se deschide în Word, Google Docs, LibreOffice);
- export ca PDF.

**PDF**
- vizualizarea tuturor paginilor;
- desen cu creionul și marker (evidențiere), în mai multe culori;
- adăugare de text oriunde pe pagină;
- ștergerea paginilor;
- butonul „Anulează” pentru ultima modificare;
- salvare ca fișier PDF nou (originalul rămâne neschimbat).

## Limite actuale

- Imaginile și tabelele din fișierele .docx nu sunt încă afișate (tabelele apar ca rânduri de text).
- La deschiderea unui .docx, prima salvare îți cere un fișier nou, ca să nu pierzi din greșeală ceva din original.
- Textul deja existent într-un PDF nu poate fi modificat, doar acoperit sau completat.

## Cum instalezi aplicația pe telefon

1. Pe telefon, intră pe pagina proiectului de pe GitHub, apoi la **Releases** (în dreapta sau jos pe pagină).
2. Deschide cea mai nouă versiune și apasă pe fișierul `EditorDocumente-….apk`.
3. După descărcare, deschide fișierul. Telefonul te poate întreba dacă permiți instalarea din această sursă: alege **Permite**.
4. Gata! Aplicația apare ca „Editor Documente”.

Pentru o versiune nouă, repeți pașii. Se instalează peste cea veche și nu trebuie să o dezinstalezi.

## Cum se construiește aplicația

GitHub construiește aplicația singur (în fila **Actions**) la fiecare modificare a codului
și o publică la **Releases**. Nu ai nevoie de nimic instalat pe calculator.

Pentru programatori: proiectul e scris în Kotlin, cu Jetpack Compose.
- `app/src/main/java/com/editordocs/app/ui/`: ecranele aplicației;
- `app/src/main/java/com/editordocs/app/docx/`: citirea și scrierea fișierelor .docx;
- `app/src/main/java/com/editordocs/app/pdf/`: afișarea, adnotarea și salvarea PDF-urilor.

Construire locală: `./gradlew assembleDebug` (necesită Android SDK).
