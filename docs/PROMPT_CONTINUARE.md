# Prompt pentru continuarea lucrului la Documénté

> Copiază tot ce e sub linia de mai jos și lipește-l ca prim mesaj într-un chat nou
> (Claude Code, cu repository-ul `georgicaradu5-source/DocsEdit` atașat).
> Dacă vrei să lucrăm pe lucrarea ta de licență, atașează din nou și fișierul .docx.

---

Continuăm lucrul la **Documénté**, aplicația mea Android pentru editat documente Word (.docx) și PDF pe telefon. Repository: `georgicaradu5-source/DocsEdit` (public). Mai jos e tot contextul; citește-l înainte să faci ceva.

## Despre mine și cum vreau să lucrăm

- Scrie-mi **în română**, pe înțeles, fără jargon. Sunt începător cu GitHub și am doar noțiuni de bază de programare.
- Lucrez **doar de pe un telefon Android** (Xiaomi), fără calculator. Fă tu toată partea mecanică (cod, commit, push, release); eu instalez APK-ul și testez pe telefon.
- Vreau lucruri făcute **bine, nu doar să treacă testele**: fidelitate completă față de documentele reale (de exemplu lucrarea mea de licență), interfață frumoasă și cod bine organizat, care să nu îngrădească dezvoltarea viitoare. Nu e nevoie să micșorăm aplicația cu orice preț.
- Spune-mi clar ce ai verificat și ce n-ai putut verifica (nu ai telefon sau emulator: UI-ul îl testez eu).
- La fiecare versiune nouă, dă-mi linkul de release și o listă scurtă cu ce s-a schimbat și ce să încerc.

## Cum se construiește și se publică

- **Push direct pe `main`.** Fiecare push declanșează GitHub Actions (`.github/workflows/build.yml`), care construiește APK-ul **release** (R8 activ, semnat cu `app/debug.keystore`, aceeași cheie ca înainte, deci se instalează peste versiunea veche) și publică un release `v0.1.<run_number>` cu fișierul `Documente-<N>.apk`.
- Un mesaj de commit cu `[skip ci]` nu declanșează construirea (pentru modificări doar de documentație).
- **Nu se poate compila Android local** în mediul cloud (dl.google.com e blocat). Compilarea se verifică doar prin CI: după push, urmărește rularea și citește erorile `e:` din log dacă pică.
- `gh` merge doar prin **REST** (GraphQL e blocat): de exemplu
  `gh api "repos/georgicaradu5-source/DocsEdit/actions/runs?per_page=1" --jq '.workflow_runs[0] | .id, .status, .conclusion'`,
  `gh api repos/georgicaradu5-source/DocsEdit/releases/latest --jq '.tag_name'`,
  log de eroare: `gh run view <id> -R georgicaradu5-source/DocsEdit --log-failed | grep "e: "` (dacă nu merge, `gh api .../actions/runs/<id>/jobs`, apoi logul job-ului).
- Autorul commit-urilor e deja configurat cu adresa noreply din config-ul repo-ului. Fără force-push.
- Crearea unui mediu cloud nou a fost refuzată de pe telefon (doar „deny” era disponibil): nu propune din nou.
- `proguard-rules.pro`: `-dontobfuscate` (rapoarte de eroare lizibile) și reguli `-keep` pentru pdfbox, jsoup, richeditor și `core`. Dacă adaugi o bibliotecă ce folosește reflecție, adaugă reguli.

## Tehnologii

Kotlin, Jetpack Compose, Material3 (BOM 2025.06.00), AGP 8.10.1, Kotlin 2.1.21, compileSdk/targetSdk 35, minSdk 26. Biblioteci: `richeditor-compose 1.0.0-rc13` (editorul unui paragraf), `jsoup 1.18.3` (XML), `pdfbox-android 2.0.27.0`, `material-icons-extended`. Fonturi incluse (OFL): Liberation Serif/Sans, Carlito (pentru documente), Inter (UI); licențele sunt în `app/src/main/assets/licente/` (+ Apache 2.0, MIT jsoup, PdfBox).

## Structura codului (`app/src/main/java/com/editordocs/app/`)

- `core/` (Kotlin simplu + jsoup, fără Android, testabil pe JVM):
  - `DocxPackage` (arhiva, părți păstrate byte cu byte, citire tolerantă la CRC greșit);
  - `DocxDocument`: modelul de blocuri (paragrafe, tabele, containere BODY/CELL/FOOTNOTE), parsare în `ParaContent` (text + `CharInfo` per caracter, cu „atomi” pentru note, imagini, câmpuri, marcaje invizibile), `applyEdit`, `mergeWithPrevious`, formatare de paragraf, liste, note de subsol (inserare, renumerotare), `replaceMatches` (căutare/înlocuire), `setTocNumbers` (cuprins), istoric Anulează/Refă (`History`), `prepareSave`/`markSaved` (la salvare se rescriu doar părțile modificate);
  - `Styles`, `Numbering`, `Props`, `Model`, `Xml`, `Template` (document nou), `Diff`;
  - `Search.kt` (`TextSearch`, `SearchOptions`), `Stats.kt` (statistici ca în Word), `Toc.kt` (găsirea cuprinsului: câmp TOC/PAGEREF sau rânduri „Titlu<tab>număr” scrise de mână).
- `ui/`: `HomeScreen`, `DocEditorScreen`, `PdfEditorScreen`, `AboutScreen`, `GuideScreen` (ghidul de utilizare, pe capitole), `SplashScreen`, `Theme` (paleta de brand, fonturi Inter), `Tip` (căsuțele de explicații la apăsare lungă, cu textele lungi în harta `Tips`), `PinchZoom`.
- `ui/editor/`: `EditorController` (paragraful activ, commit, formatare, zoom, căutare, cuprins), `DocumentView` (afișare pe pagini, cu notele jos pe fiecare pagină, tabele cu layout propriu, evidențierea căutării), `FormatToolbar` (bara de jos, cu ✓ fixat în dreapta), `FindReplaceBar`, `StatsDialog`, `SearchHits`, `AppFonts`, `StyleMapping`.
- `pdf/`: `DocSnapshot` (copie imuabilă pentru lucru în fundal), `DocPdfExporter` (paginare + export PDF; `paginate()` dă `PageMap`), `PdfPages` (randare), `PdfSaver`, `Marks`.
- Rădăcina pachetului: `MainActivity` (navigare simplă între ecrane, splash, dialog de ieșire, recuperarea ciornei), `Recents`, `FileLocation` (locația reală a fișierului din `/proc/self/fd`), `Drafts` (ciorna automată), `CrashReport`, `FileUtils` (mesaje de eroare prietenoase).
- `tools/coretest/`: program JVM care rulează `core/` pe un .docx real (editare, document nou, căutare, statistici, cuprins). Vezi comentariul din `tools/coretest/build.gradle.kts`. Folosește-l înainte de orice schimbare în `core/`; verifică rezultatul și cu python-docx și comparând XML-ul.

## Capcane cunoscute (importante)

- jsoup: `Element.attr(key, value)` transformă cheia în litere mici pe elemente neatașate. În `core` se folosește **mereu** extensia `Element.set(key, value)` din `Xml.kt`.
- Compose: `BoxWithConstraints` (SubcomposeLayout) crapă sub măsurare intrinsecă (`IntrinsicSize.Min`). Tabelele folosesc un `Layout` propriu (`TableRowLayout`).
- richeditor: ascunde fundalul textului selectat; după evidențiere, deselectăm și aplicăm `addSpanStyle(range)` (altfel culoarea apare abia la următoarea modificare).
- Nu scrie state Compose în timpul compoziției (de exemplu `finishEditing()` se cheamă din `onClick`, nu din `remember`).
- Activitatea are `configChanges` setat: rotirea sau schimbarea temei nu recreează ecranul (starea e în `remember`).
- `DocSnapshot.of(doc)` pe firul principal; `paginate`/`export` pe `Dispatchers.Default`.

## Ce face aplicația acum (v0.1.25)

- **Ecran principal**:
  - logo, butoanele Document nou și Deschide;
  - Recente cu locația fișierului și data;
  - butoane ? (Ghid) și ⓘ (Despre);
  - „Înapoi” cere confirmare, apoi închide aplicația complet (`finishAndRemoveTask`).
- **Pornire**: animația cu „D”-ul și accentul galben (~2,3 s), care pornește doar când fereastra e vizibilă; apare și la deschiderea unui fișier.
- **Word**:
  - afișare pe pagini, cu note de subsol pe fiecare pagină;
  - editare pe paragraf; B/I/U, culori, evidențiere, panourile TEXT (stil, font, mărime, tăiat, exponent, indice) și PARAGRAF (aliniere, liste, retragere, spațiere, pagină nouă);
  - note de subsol noi; Anulează/Refă; zoom cu două degete;
  - Caută și înlocuiește; Statistici (exact ca Word pe lucrarea de test); Actualizează cuprinsul;
  - salvare cu întrebare înainte de suprascriere, Salvează ca, copie de siguranță internă, ciornă automată cu recuperare;
  - export PDF.
- **PDF**: vizualizare, creion, marker, text, culori, ștergere pagini, Anulează, salvare ca fișier nou, zoom.
- **Despre**: versiune; e-mail de contact (georgicaradu5@gmail.com, cu iconiță); susținere prin Revolut (`revolut.me/georgidmm`; iconița reală a aplicației dacă e instalată, altfel ofertă de instalare sau deschidere în browser); licențe.
- Căsuțe de explicații la apăsare lungă pe toate butoanele (rămân până atingi în altă parte).

## Lucrarea mea de test

„Capitolul 1 – Cadrul teoretic al operațiunilor de leasing” (.docx):
- 49 de note de subsol, 2 tabele, o imagine cu CRC stricat;
- cuprins scris de mână (rânduri „Titlu<tab>pagină”);
- ş/ţ cu sedilă amestecate cu ș/ț.

Valori de referință:
- 4.343 de cuvinte și 31.680 de caractere cu spații (cu note);
- „leasing” × 138 (9 în note);
- cuprins: 29 de rânduri, din care 15 găsite în text.

## Limitări actuale

- **Word:**
  - un paragraf pe rând (selecția nu trece între paragrafe);
  - nu poți insera imagini sau tabele, nici schimba rândurile sau coloanele;
  - antetul/subsolul, marginile și orientarea nu se pot edita;
  - comentariile și modificările urmărite se păstrează, dar nu se văd;
  - paginarea poate diferi puțin de Word;
  - nu deschide .doc, .odt sau .rtf;
  - un singur document deschis odată.
- **PDF:**
  - textul existent nu se poate edita;
  - nu există reordonare, unire, semnătură sau formulare;
  - uneltele nu au nume scrise sub ele.
- **General:**
  - nu există butoane de Trimite sau Printează;
  - testele nu rulează în CI.
- **Siguranță:**
  - nu există limită pentru „bombe” de arhivă sau fișiere uriașe (risc de lipsă de memorie);
  - suprascrierea originalului nu e atomică;
  - copia de siguranță se face doar la prima suprascriere și nu o pot vedea sau restaura din aplicație.
  - (Aplicația nu rulează nimic din fișiere și nu are permisiune de internet.)

## Ce urmează (în ordinea propusă)

0. **Căsuțe de explicații și în meniuri** (raportat de mine pe telefon): opțiunile din meniurile derulante nu arată căsuța la apăsare lungă. Exemple:
   - meniul ⋮ din editorul Word: Caută și înlocuiește, Actualizează cuprinsul, Statistici, Salvează ca…, Zoom normal, Exportă ca PDF;
   - ⋮ de la fișierele recente („Scoate din listă”);
   - opțiunile din meniurile de culoare, stil, font, mărime și spațiere.

   Trebuie învelite cu `Tip(...)` (din `ui/Tip.kt`), cu texte lungi adăugate în harta `Tips`. Verifică pe telefon că apăsarea scurtă încă alege opțiunea și că apăsarea lungă arată căsuța.
1. **Siguranța fișierelor:**
   - limite la deschidere (mărime totală despachetată, raport de compresie, număr de părți), cu mesaj clar;
   - salvare mai sigură (scriere, verificare, apoi înlocuire);
   - copie de siguranță la fiecare suprascriere (ultimele N);
   - ecran „Copii de siguranță” pentru vizualizare și restaurare.
2. **„Corectează diacriticele”** (ş/ţ cu sedilă → ș/ț cu virgulă, în tot documentul, un singur Anulează), eventual și ghilimele românești „ ”.
3. **Verificare după ghidul facultății** (UCB Pitești; ghidul îl dau eu ca PDF): font, mărime, spațiere, margini, titluri, cu raport.
4. Butoane de Trimite și Printează; caractere speciale (§ – „” ² ° €).
5. Inserare imagine și tabel; rânduri și coloane în tabele; margini, antet și subsol.
6. PDF: nume sub unelte, ecran în stilul celui de Word, reordonare și unire de pagini, semnătură.
7. Teste automate în CI pentru `core/` (plus fișiere stricate sau „otrăvite”).

Ține la zi `README.md` și ghidul din aplicație (`GuideScreen.kt`) la fiecare funcție nouă. Începe prin a citi codul relevant și spune-mi pe scurt ce faci, apoi treci la treabă.
