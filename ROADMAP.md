# Documénté – roadmap până la lansarea pe Google Play

**Ținta:** aplicația publicată pe Google Play, **gratuită și fără reclame**, apoi conturile sociale
și campania de adopție.

**Versiunea stabilă de acum:** [v0.1.29](https://github.com/georgicaradu5-source/DocsEdit/releases/tag/v0.1.29)
(Word și PDF, română și engleză, salvare verificată, copii de siguranță).

**Cum se folosește lista:**
- fiecare punct are un cod (ex. `B1`) și se poate face într-un chat separat, de obicei într-o singură versiune nouă;
- în chat spui „lucrăm la punctul B1 din ROADMAP.md”;
- când un punct e gata, se bifează aici (☐ → ☑) și se trece versiunea în care a apărut.

Ordinea fazelor contează. În interiorul unei faze, punctele sunt în ordinea recomandată.

**Mărime:**
- **S** = câteva ore de lucru;
- **M** = o zi;
- **L** = mai multe sesiuni; se împarte în pași, fiecare cu versiunea lui.

---

## Ce înseamnă „gata” pentru orice punct

- Merge pe telefon (testat de tine) și nu strică nimic din ce mergea înainte.
- Orice text nou e în română **și** engleză (`i18n/`), inclusiv căsuțele de la apăsare lungă.
- Ghidul din aplicație (RO + EN) și `README.md` descriu funcția nouă.
- Ce se schimbă în `core/` e verificat cu `tools/coretest` (pe lucrarea de licență, unde se poate).
- Fișierul salvat se deschide corect în Word sau Google Docs, iar ce n-a fost atins rămâne neschimbat.
- Aplicația rămâne fără permisiunea INTERNET. Dacă un punct ar cere-o, întâi decizi tu, pentru că
  schimbă promisiunea „fișierele nu pleacă nicăieri”.

---

## Faza A – Fundație: siguranță și stabilitate

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| A0 | Verificarea pe telefon a v0.1.27–v0.1.29 (limbă, iconițe sociale, căsuțe în meniuri, copii de siguranță) și reparațiile | S | ☐ |
| A1 | Siguranța fișierelor: limite la deschidere, salvare verificată, copie la fiecare suprascriere, ecranul „Copii de siguranță” | M | ☑ v0.1.29 |
| A2 | **Cheie de semnare privată** în locul `debug.keystore` | S | ☐ |
| A3 | Teste automate în CI | M | ☐ |
| A4 | Stabilitate pe documente mari | M | ☐ |

**A2 – cheie de semnare privată.** Cheia de acum e publică în repo, cu parola „android”. Oricine
poate face un APK fals care se instalează ca „actualizare” peste Documénté.
- Ce se face:
  - se generează o cheie nouă, care nu intră în repo;
  - cheia ajunge în GitHub Secrets (`UPLOAD_KEYSTORE_BASE64`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, `UPLOAD_KEY_PASSWORD`);
  - `build.gradle.kts` o citește din variabile de mediu. Dacă lipsesc (de exemplu într-un PR), se folosește cheia debug, ca construirea să nu pice;
  - `*.jks` și `upload*.keystore` se adaugă în `.gitignore`.
- Ce faci tu:
  - pui secretele din browser (repo → Settings → Secrets and variables → Actions);
  - salvezi fișierul cheii și parolele într-un loc sigur (de exemplu Google Drive). **Fără ele nu mai poți publica actualizări.**
- De știut: după schimbare, versiunea veche trebuie **dezinstalată o singură dată**, apoi se instalează cea nouă. De aceea punctul se face **înainte** să dai aplicația altor oameni.

**A3 – teste automate în CI.** Testele din `tools/coretest` rulează la fiecare push:
- deschidere, editare, salvare, căutare, statistici, cuprins;
- fișiere stricate sau „otrăvite”;
- verificarea că `RoStrings` și `EnStrings` nu au texte goale.

Dacă un test pică, nu se publică versiunea.

**A4 – stabilitate pe documente mari.**
- Se măsoară timpul și memoria la deschidere, derulare, editare și export PDF, pe documente de 100+ pagini cu imagini.
- Se repară ce e lent sau crapă.
- Se pregătește un set de documente de test (lucrarea de licență, un document cu multe tabele, unul cu multe imagini, unul generat de Google Docs și unul de LibreOffice).

---

## Faza B – Editare de bază (fără ea, primele recenzii ar fi negative)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| B1 | **Selecție pe mai multe paragrafe**: ștergerea unui bloc de text, formatare aplicată pe toată selecția | L | ☐ |
| B2 | **Copiază / Taie / Lipește** între paragrafe și din alte aplicații, păstrând formatarea simplă (B/I/U) | M | ☐ |
| B3 | „Corectează diacriticele”: ş/ţ cu sedilă → ș/ț cu virgulă în tot documentul, cu un singur Anulează; opțional ghilimele „ ” | S | ☐ |
| B4 | Caractere speciale (§ – „ ” ² ° € etc.) dintr-un panou | S | ☐ |

B1 e cel mai mare punct din tot roadmap-ul. Modelul de acum editează un singur paragraf odată
(`EditorController`, `DocxDocument.applyEdit`), deci B1 se împarte în pași:
1. selecția vizuală;
2. ștergerea;
3. formatarea;
4. Anulează pentru toată operația.

---

## Faza C – „Kitul de birocrație” (motivul principal pentru care oamenii o instalează)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| C1 | **Trimite și Printează**: „Trimite ca PDF” / „Trimite .docx” spre WhatsApp, e-mail etc. și printare prin sistemul Android | S | ☐ |
| C2 | **Ecranul PDF refăcut** în stilul celui de Word: nume sub unelte, aceeași bară, aceleași căsuțe | M | ☐ |
| C3 | **Pagini PDF**: reordonare (trage cu degetul), rotire, **îmbinarea mai multor PDF-uri** într-unul | M | ☐ |
| C4 | **Semnătură**: o desenezi o dată, se salvează în aplicație și o pui cu un deget pe PDF și pe .docx (ca imagine) | M | ☐ |
| C5 | **Formulare PDF**: completarea câmpurilor reale (casete de text, bife, liste), nu doar text pus peste pagină | M | ☐ |
| C6 | **Scanare cu camera în PDF**, cu decuparea automată a marginilor | L | ☐ |
| C7 | Deschiderea directă a atașamentelor din Gmail și WhatsApp, verificată cu fișiere reale | S | ☐ |

**Capcane:**
- C4 pe .docx are nevoie de inserarea imaginilor (D3). Se poate face întâi doar pe PDF.
- C6: scannerul gata făcut de la Google (ML Kit Document Scanner) e cel mai simplu.
  - Aplicația tot n-ar cere INTERNET, dar Play Services descarcă modulul de scanare.
  - Nu ar mai merge pe F-Droid.
  - Alternativa e o scanare proprie (CameraX + decupare). E mai mult de lucru, dar fără Google.
  - **Decizia e a ta** înainte de începere.

Cu fazele A–C gata, scenariul „completezi și trimiți un formular de pe telefon” e complet.

---

## Faza D – Documente de lucru (studenți, freelanceri, teren)

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| D1 | **Verificare după ghidul facultății** (UCB Pitești): font, mărime, spațiere, margini, titluri, cu raport. Ghidul îl dai tu ca PDF | M | ☐ |
| D2 | **Tabele editabile**: inserare tabel, adăugare/ștergere de rânduri și coloane | L | ☐ |
| D3 | **Inserare imagini** (din galerie sau cameră), cu mărime și aliniere | M | ☐ |
| D4 | **Pagină**: margini, orientare, antet și subsol editabile (ex. logo de firmă), numere de pagină | M | ☐ |
| D5 | **Șabloane**: cerere, declarație pe proprie răspundere, ofertă, deviz, contract simplu, proces-verbal. Datele tale (nume, adresă, CNP opțional) se completează o dată și se pun singure | M | ☐ |

---

## Faza E – Pregătirea pentru Google Play

Se face **după** fazele A–C (D poate continua în paralel). Regulile Google se schimbă, așa că
la începutul fiecărui punct se reverifică în documentația oficială. Datele de mai jos vin dintr-un
raport din 14 dec. 2026 și **trebuie confirmate atunci**.

| Cod | Ce | Mărime | Stare |
|---|---|---|---|
| E1 | **Două variante de build** (`github` și `play`), cu același `applicationId` | S | ☐ |
| E2 | **API 36** (`compileSdk`/`targetSdk` = 36) | M | ☐ |
| E3 | **Android App Bundle (.aab)** în workflow | S | ☐ |
| E4 | **Politica de confidențialitate** pe GitHub Pages | S | ☐ |
| E5 | **Fișa din magazin** (`docs/play-listing.md`, RO + EN) | S | ☐ |
| E6 | **Grafică**: icon 512×512, imagine 1024×500, 4–8 capturi de ecran (RO și EN) | S | ☐ |
| E7 | **Donații în afara Play** | S | ☐ |
| E8 | **Cont Play Console + test închis** | – | ☐ |
| E9 | **Raportul pre-launch** din Play Console | S | ☐ |
| E10 | **Producție**: cererea de acces, review, publicare | – | ☐ |

**E1 – două variante de build.**
- `github`: ca acum, cu butonul Revolut.
- `play`: fără niciun link spre plăți sau donații și fără `<queries>` pentru Revolut.
- `TIP_URL` din `AboutScreen.kt` devine un câmp `BuildConfig`.
- Motivul: politica de plăți Google Play interzice trimiterea spre alte metode de plată, inclusiv donații.

**E2 – API 36.** Cerut pentru aplicațiile noi.
- Se verifică dacă AGP 8.10.1 ajunge.
- Efectele Android 16 de verificat:
  - edge-to-edge obligatoriu (barele de sistem și tastatura);
  - „predictive back”;
  - pe ecrane mari, restricțiile de orientare și redimensionare sunt ignorate.

**E3 – .aab în workflow.**
- `bundlePlayRelease` se adaugă în workflow.
- `Documente-play-<N>.aab` se atașează la release.
- APK-ul `github` se publică în continuare la Releases.
- Pe PR-uri doar se construiește, fără publicare și fără secrete.

**E4 – politica de confidențialitate.** `docs/privacy.html` în română și engleză, cu adevărul:
- fără INTERNET;
- nu se colectează, trimite sau partajează date;
- fișierele rămân pe telefon;
- e-mailul de contact.

GitHub Pages se activează din Settings → Pages.

**E5 – fișa din magazin.**
- Titlu (max 30 de caractere, cu cuvinte cheie, ex. „Documénté: editor DOCX și PDF”).
- Descriere scurtă (max 80) și lungă (max 4000).
- Răspunsurile pentru formularul *Data safety* și pentru chestionarul de clasificare a conținutului.
- **Fără „Word” sau „Microsoft”** ca nume de produs. Se poate scrie „compatibil cu fișiere .docx”.

**E7 – donații în afara Play.**
- Secțiunea „Susține proiectul” în README.
- `.github/FUNDING.yml` cu linkul Revolut.

**E8 – cont Play Console și test închis.**
- Contul: 25 $ o singură dată, verificare cu buletinul. Se face din Chrome, cu „Site pentru desktop”.
- Se creează aplicația: gratuită, fără reclame.
- Formularele: Data safety, clasificare, public țintă.
- Testul închis: **minimum 12 testeri, înscriși continuu 14 zile**, care chiar folosesc aplicația. Strângi 15–20, ca rezervă; colegii de facultate sunt ideali.
- Tot aici: înregistrarea pachetului `com.editordocs.app` cu cheia de la GitHub (verificarea dezvoltatorilor Android), ca APK-ul de pe GitHub să se poată instala în continuare.

**E9 – raportul pre-launch.** Play Console rulează aplicația pe telefoane reale. Se repară
crash-urile și problemele de afișare găsite.

**De știut:**
- Play semnează aplicația cu cheia Google. Versiunea din Play **nu** se instalează peste APK-ul de pe GitHub, nici invers: fiecare utilizator alege o sursă.
- **Declarația de trader** (raportul spune că termenul e 1 februarie 2027):
  - cât timp aplicația e gratuită, fără reclame și fără plăți în aplicație, ești *non-trader* și se văd doar numele, țara și e-mailul;
  - folosește un **e-mail separat** de dezvoltator.

---

## Faza F – Lansare și adopție (în mare parte fără cod)

| Cod | Ce | Stare |
|---|---|---|
| F1 | Rezervă numele de cont pe TikTok, Instagram, YouTube, Facebook (chiar dacă nu postezi încă) | ☐ |
| F2 | E-mail dedicat pentru feedback și pentru Play Console; schimbat în aplicație (`AboutScreen`) | ☐ |
| F3 | Iconul final și o pagină simplă de prezentare (GitHub Pages, lângă politica de confidențialitate) | ☐ |
| F4 | Legarea conturilor în aplicație: completezi `url` în `ui/SocialLinks.kt` | ☐ |
| F5 | Personajul și campania: fiecare funcție nouă devine un episod („acum face și devize”) | ☐ |
| F6 | Opțional: IzzyOnDroid (preia APK-ul direct din Releases) și F-Droid (construiește din sursă; nu merge dacă C6 folosește Play Services) | ☐ |

---

## Mai târziu (după lansare, după cerere)

- Comentarii și modificări urmărite: le vezi, accepți sau respingi (pentru avocați și HR). Mare.
- Deschiderea fișierelor .doc, .odt, .rtf.
- Mai multe documente deschise odată.
- Câmpuri: cuprins automat generat, trimiteri, numerotarea figurilor.
- PDF: editarea textului existent.
- „Bacșiș” prin Google Play Billing. **Doar** dacă aplicația are sute sau mii de utilizatori activi și după ce vorbești cu un contabil:
  - te face „trader”, iar adresa și telefonul devin publice;
  - au loc obligații fiscale (D212, eventual cod de TVA pentru servicii din străinătate);
  - un PFA și o adresă de firmă ar ajuta.

---

## Decizii luate

- Aplicația din Play e **complet gratuită, fără reclame și fără plăți**. Donațiile rămân în afara
  Play: butonul Revolut în varianta de pe GitHub, README, FUNDING.yml.
- Google Play Billing nu se adaugă deocamdată.
- Interfața e în română și engleză (făcut în v0.1.28).
- Aplicația nu cere permisiunea INTERNET.
