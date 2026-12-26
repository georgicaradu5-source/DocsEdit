package com.editordocs.app.i18n

import com.editordocs.app.SafeSave
import com.editordocs.app.core.DocxLimits.Companion.MB
import com.editordocs.app.core.FileLimitException
import com.editordocs.app.core.FileSort
import com.editordocs.app.core.PdfLimits
import com.editordocs.app.core.PdfProblem
import com.editordocs.app.core.StyleNames

/** Textele aplicației în română. */
object RoStrings : Strings {
    override val styleNames = StyleNames.RO

    override val common = object : CommonStrings {
        override val back = "Înapoi"
        override val backTip = "Înapoi. Dacă ai modificări nesalvate, te întreb înainte dacă vrei să le salvezi."
        override val undo = "Anulează"
        override val undoTip = "Anulează ultima modificare. Poți apăsa de mai multe ori."
        override val redo = "Refă"
        override val redoTip = "Refă modificarea pe care tocmai ai anulat-o."
        override val save = "Salvează"
        override val cancel = "Anulează"
        override val close = "Închide"
        override val discard = "Renunță"
        override val ok = "Bine"
        override val delete = "Șterge"
        override val unsavedTitle = "Modificări nesalvate"
        override val exitWithoutSaving = "Ieși fără salvare"
        override fun nextFileText(current: String, next: String) = "„$current” are modificări nesalvate. Ce fac cu ele înainte să deschid „$next”?"
        override val dontSave = "Nu salva"
        override val stayHere = "Rămâi aici"
        override val savingState = "Se salvează…"
        override val savedState = "Salvat ✓"
        override val unsavedState = "Modificări nesalvate"
    }

    override val main = object : MainStrings {
        override val onlyDocxPdf = "Documénté deschide doar documente Word (.docx) și PDF, iar fișierul ales nu pare să fie nici una, nici alta."
        override val newDocumentFileName = "Document nou.docx"
        override fun draftMessage(name: String, time: String) =
            "Aplicația s-a închis înainte să salvezi „$name” ($time).\n\nVrei să recuperezi modificările?"
        override val recover = "Recuperează"
        override val discardChanges = "Renunță la ele"
        override val exitTitle = "Ieși din aplicație?"
        override val exitText = "Documénté se va închide complet."
        override val exit = "Ieși"
        override val stay = "Rămân"
        override val crashTitle = "Aplicația s-a închis data trecută"
        override val crashText = "Copiază detaliile de mai jos și trimite-le, ca eroarea să poată fi reparată."
        override val crashCopy = "Copiază și închide"
        override val crashClipLabel = "Eroare Documénté"
    }

    override val home = object : HomeStrings {
        override val newDocument = "Document nou"
        override val open = "Deschide"
        override val recents = "Recente"
        override val recentsEmpty = "Fișierele pe care le deschizi vor apărea aici."
        override val opening = "Se deschide…"
        override val cannotOpenTitle = "Nu pot deschide fișierul"
        override fun cannotOpenGone(name: String) =
            "Nu găsesc acum „$name”. Poate a fost mutat, redenumit sau șters ori, dacă e în Google Drive sau în altă aplicație de acest fel, îi trebuie internet.\n\nRămâne în listă până îl scoți tu."
        override fun cannotOpenNoAccess(name: String) =
            "Telefonul nu mai lasă aplicația să deschidă „$name”. Poate a fost mutat sau șters ori l-ai primit din altă aplicație (de exemplu WhatsApp). Dacă îl mai ai, caută-l cu butonul „Deschide”.\n\nRămâne în listă până îl scoți tu."
        override val tryAgain = "Încearcă din nou"
        override val remove = "Scoate"
        override val removed = "Scos din listă. Fișierul nu a fost șters."
        override val logoDescription = "Documénté: arată rețelele sociale"
        override val logoTip = "Atinge logo-ul ca să vezi, sub el, paginile aplicației pe Instagram, Facebook, TikTok, YouTube și site-ul. Atinge-l din nou ca să le ascunzi."
        override val guide = "Ghid de utilizare"
        override val guideTip = "Ghid de utilizare: cum funcționează fiecare parte a aplicației."
        override val about = "Despre aplicație"
        override val aboutTip = "Despre aplicație: versiunea, contact pentru sugestii și susținere."
        override val languageTip = "Limba aplicației / App language: română sau English."
        override val location = "Locație"
        override val options = "Opțiuni"
        override val optionsTip = "Opțiuni pentru acest fișier (de exemplu, scoate-l din listă)."
        override val removeFromList = "Scoate din listă"
        override val removeFromListTip = "Scoate fișierul doar din lista de recente. Fișierul în sine rămâne neatins pe telefon."
        override val backups = "Copii de siguranță"
        override val backupsTip = "Copii de siguranță: versiunile de dinainte ale documentelor pe care le-ai suprascris. Le poți deschide, salva în altă parte sau restaura."
        override fun today(time: String) = "azi, $time"
        override fun yesterday(time: String) = "ieri, $time"
        override val sortTip = "Ordinea listei: după ultima deschidere, nume, tip sau locație. Alegerea se ține minte."
        override val sortRecent = "Ultima deschidere"
        override val sortNameAz = "Nume A–Z"
        override val sortNameZa = "Nume Z–A"
        override val sortType = "Tip (Word, apoi PDF)"
        override val sortLocation = "Locație"
        override val filterTip = "Arată toate fișierele sau doar documentele Word ori doar PDF-urile. Alegerea se ține minte."
        override val filterAll = "Toate"
        override val filterEmpty = "Niciun fișier de acest tip în Recente."
    }

    override val details = object : DetailsStrings {
        override val title = "Detalii fișier"
        override val menuTip = "Titlul, autorul, datele, firma și tot ce mai ține minte fișierul despre el. Le poți schimba."
        override val button = "Detalii"
        override fun savedAs(name: String) = "Salvat: $name"
        override val done = "Gata"
        override val doneTip = "Păstrează schimbările și întoarce-te la document. Ajung în fișier când salvezi."
        override val note = "Atinge un câmp ca să-l schimbi. Schimbările ajung în fișier când salvezi documentul și rămân exact așa: aplicația nu le mai modifică."
        override val fileSection = "Fișierul"
        override val aboutSection = "Despre document"
        override val historySection = "Date și persoane"
        override val companySection = "Firmă și aplicație"
        override val customSection = "Proprietăți proprii"
        override val showOther = "Arată și restul (numărători, date tehnice)"
        override val hideOther = "Ascunde restul"
        override val fileName = "Nume"
        override val fileSize = "Mărime"
        override val notSavedYet = "Încă nesalvat"
        override val datePattern = "dd.MM.yyyy HH:mm"
        override fun dateHint(example: String) = "Scrie data așa: $example"
        override val numberHint = "Scrie doar un număr."
        override val pickDate = "Alege ziua din calendar"
        override val wrongTitle = "Un câmp nu e scris bine"
        override fun wrongText(label: String) = "Verifică „$label”."
        override val fix = "Corectez"
        override val dropChange = "Las cum era"
        override fun label(name: String) = when (name) {
            "title" -> "Titlu"
            "subject" -> "Subiect"
            "creator" -> "Autor"
            "keywords" -> "Cuvinte-cheie"
            "category" -> "Categorie"
            "description" -> "Descriere"
            "contentStatus" -> "Stare"
            "language" -> "Limbă"
            "identifier" -> "Identificator"
            "version" -> "Versiune"
            "created" -> "Creat la"
            "modified" -> "Modificat la"
            "lastModifiedBy" -> "Modificat ultima dată de"
            "lastPrinted" -> "Tipărit la"
            "revision" -> "Numărul reviziei"
            "TotalTime" -> "Timp de editare (minute)"
            "Company" -> "Firmă"
            "Manager" -> "Manager"
            "Application" -> "Aplicația în care a fost făcut"
            "AppVersion" -> "Versiunea aplicației"
            "Template" -> "Șablon"
            "Pages" -> "Pagini"
            "Words" -> "Cuvinte"
            "Characters" -> "Caractere fără spații"
            "CharactersWithSpaces" -> "Caractere cu spații"
            "Lines" -> "Rânduri"
            "Paragraphs" -> "Paragrafe"
            "DocSecurity" -> "Protecție (cod)"
            "TitlesOfParts" -> "Titlurile părților"
            "HeadingPairs" -> "Felul părților"
            "HyperlinkBase" -> "Baza legăturilor"
            else -> name
        }
    }

    override val social = object : SocialStrings {
        override val website = "Site"
        override val followUs = "Urmărește-ne"
    }

    override val about = object : AboutStrings {
        override val title = "Despre"
        override fun version(v: String) = "Versiunea $v"
        override val description = "Editor de documente Word (.docx) și PDF, direct pe telefon. " +
            "Fișierele tale rămân pe telefon: aplicația nu are acces la internet și nu trimite nimic nicăieri."
        override val guideTitle = "Ghid de utilizare"
        override val guideText = "Cum funcționează fiecare parte a aplicației: editarea, formatarea, notele de subsol, căutarea, salvarea, PDF-urile."
        override val openGuide = "Deschide ghidul"
        override val openGuideTip = "Deschide ghidul: cum funcționează fiecare parte a aplicației, pe capitole."
        override val feedbackTitle = "Sugestii și probleme"
        override val feedbackText = "Ai o idee, ți-ar trebui o funcție sau ai găsit ceva ce nu merge bine? Scrie-mi, citesc tot."
        override val sendEmail = "Trimite un e-mail"
        override val sendEmailTip = "Deschide aplicația ta de e-mail cu adresa, subiectul și detaliile telefonului deja completate. Dacă ai mai multe aplicații de e-mail și niciuna aleasă ca implicită, telefonul te întreabă cu care. Tu scrii doar mesajul."
        override fun emailSubject(version: String) = "Documénté $version – sugestie"
        override fun emailBody(version: String, phone: String, android: String) =
            "\n\n\n—\nVersiunea aplicației: $version\nTelefon: $phone\nAndroid $android"
        override fun noEmailApp(email: String) = "Nu am găsit o aplicație de e-mail. Am copiat adresa: $email"
        override val supportTitle = "Susține aplicația"
        override val supportText = "Documénté e gratuită și fără reclame. Dacă te-a ajutat, îmi poți face cinste cu o cafea. Mulțumesc! ☕"
        override val supportButton = "Fă-mi cinste prin Revolut"
        override val supportButtonTip = "Deschide aplicația Revolut la pagina autorului (revolut.me/georgidmm), unde poți trimite o sumă oricât de mică. Dacă nu ai Revolut, te întreb dacă vrei să-l instalezi sau să deschizi pagina în browser. Mulțumesc!"
        override val revolutWillOpen = "Se deschide aplicația Revolut."
        override val revolutNotInstalledHint = "Se deschide Revolut (aplicația nu e instalată pe telefon)."
        override val revolutMissingTitle = "Revolut nu e instalat"
        override val revolutMissingText = "Poți instala aplicația Revolut din Magazin Play, sau poți deschide pagina în browser, unde poți plăti și cu cardul."
        override val installRevolut = "Instalează Revolut"
        override val openInBrowser = "Deschide în browser"
        override val noBrowser = "Nu am găsit un browser."
        override val licenses = "Licențe"
        override fun licenseTip(name: String, license: String) = "Licența pentru $name: $license. Apasă ca să citești textul complet."
        override val tapForText = " · apasă pentru text"
        override val licenseInter = "Inter (fontul aplicației)"
        override val licenseLiberation = "Liberation Serif / Sans (fonturi pentru documente)"
        override val licenseCarlito = "Carlito (înlocuitor pentru Calibri)"
        override val licenseSimpleIcons = "Simple Icons (siglele rețelelor sociale; mărcile aparțin proprietarilor lor)"
    }

    /** „2 comentarii”, „24 de comentarii”. */
    private fun comments(n: Int) = if (n % 100 in 1..19) "$n comentarii" else "$n de comentarii"

    override val editor = object : EditorStrings {
        override val draftRecovered = "Modificările nesalvate au fost recuperate. Apasă Salvează ca să le păstrezi."
        override fun hasComments(n: Int) =
            if (n == 1) "Documentul are un comentariu. Atinge textul colorat ca să-l citești."
            else "Documentul are ${comments(n)}. Atinge textul colorat ca să le citești."
        override fun hasLostComments(n: Int) =
            if (n == 1) "Documentul are un comentariu care nu poate fi citit. Rămâne în fișier așa cum e."
            else "Documentul are ${comments(n)} care nu pot fi citite. Rămân în fișier așa cum sunt."
        override val comment = "Comentariu"
        override val readComments = "Citește comentariile"
        override fun commentOn(text: String) = "La textul: „$text”"
        override val commentNoAuthor = "Autor necunoscut"
        override val commentNoText = "(comentariu fără text)"
        override val commentResolved = "Rezolvat"
        override val editCommentedText = "Editează textul"
        override val hasTrackedChanges =
            "Documentul are modificări urmărite. Rămân în fișier, dar aici nu sunt marcate, iar ce scrii tu nu se notează ca modificare."
        override fun commentLostText(n: Int) =
            if (n == 1) "Ai șters textul unui comentariu. Comentariul a rămas în document."
            else "Ai șters textul a ${comments(n)}. Comentariile au rămas în document."
        override fun fieldRemoved(n: Int) =
            if (n == 1) "Ai șters un câmp (text pe care Word îl actualizează singur)."
            else "Ai șters mai multe câmpuri (texte pe care Word le actualizează singur)."
        override val cannotWriteOriginal = "Nu pot scrie în fișierul original. Alege unde să salvez."
        override fun saveFailed(error: String) = "Nu am putut salva: $error"
        override fun pdfCreated(name: String) = "PDF creat: $name"
        override fun pdfFailed(error: String) = "Nu am putut crea PDF-ul: $error"
        override val pictureNotShown = "Imagine care nu poate fi afișată"
        override val pictureProblemsTitle = "Imagini incomplete în PDF"
        private fun images(n: Int) = if (n % 100 in 1..19) "$n imagini" else "$n de imagini"
        override fun hiddenPictures(n: Int) =
            if (n == 1) "O imagine nu poate fi afișată. În locul ei va fi un chenar cu un text."
            else "${images(n)} nu pot fi afișate. În locul lor vor fi chenare cu un text."
        override fun partialPictures(n: Int) =
            if (n == 1) "O imagine se vede doar în parte: lipsesc unele linii sau texte desenate peste ea."
            else "${images(n)} se văd doar în parte: lipsesc unele linii sau texte desenate peste ele."
        override val pictureProblemsHint = "Dacă înlocuiești desenul din Word cu o poză (PNG sau JPG), apare întreg. Documentul rămâne neschimbat."
        override val exportAnyway = "Exportă oricum"
        override fun tocFailed(error: String) = "Nu am putut actualiza cuprinsul: $error"
        override val saveTip = "Salvează documentul. Dacă e fișierul original, te întreb înainte să-l suprascriu (sau îl poți salva ca altă copie)."
        override val more = "Mai multe"
        override val moreTip = "Mai multe: Caută și înlocuiește, Statistici, Detalii fișier, Salvează ca…, zoom normal, Exportă ca PDF."
        override val findReplace = "Caută și înlocuiește"
        override val findReplaceTip = "Caută un cuvânt sau o expresie în tot documentul (inclusiv în note și tabele) și, dacă vrei, o înlocuiești cu altceva."
        override val updateToc = "Actualizează cuprinsul"
        override val updateTocTip = "Recalculează numerele de pagină din cuprins după paginarea de acum. Titlurile pe care nu le găsesc în text rămân neschimbate."
        override val statistics = "Statistici"
        override val statisticsTip = "Numără paginile, cuvintele, caracterele (cu și fără spații), paragrafele și rândurile, ca în Word."
        override val saveAs = "Salvează ca…"
        override val saveAsTip = "Salvează documentul ca fișier nou, cu numele și în locul pe care le alegi. Originalul rămâne neschimbat."
        override val zoomNormal = "Zoom normal (anulează mărirea cu degetele)"
        override val zoomNormalTip = "Readuce pagina la mărimea obișnuită, după ce ai mărit sau micșorat cu două degete."
        override val exportPdf = "Exportă ca PDF"
        override val exportPdfTip = "Creează un PDF cu documentul, așezat pe pagini ca aici. Documentul Word rămâne neschimbat."
        override fun openFailed(error: String) = "Nu am putut deschide documentul:\n$error"
        override val creatingPdf = "Se creează PDF-ul…"
        override val paginating = "Se calculează paginile…"
        override val overwriteTitle = "Suprascrii fișierul original?"
        override fun overwriteText(name: String) = "„$name” va fi înlocuit cu versiunea modificată.\n\n" +
            "Cu „Salvează ca…” alegi alt nume sau alt loc, iar originalul rămâne neatins."
        override val dontAskAgain = "Nu mai întreba pentru acest document"
        override val overwrite = "Suprascrie originalul"
        override val copySuffix = " (copie)"
        override val saveBeforeExit = "Vrei să salvezi documentul înainte să ieși?"
        override val tocNotFoundTitle = "Nu am găsit un cuprins"
        override val tocUpdatedTitle = "Cuprins actualizat"
        override val tocNotFoundText = "Caut rânduri de forma „Titlu → număr de pagină” (cu tab între ele), ca în cuprinsurile din Word, " +
            "fie automate, fie scrise de mână. În acest document nu am găsit așa ceva."
        override fun tocChanged(changed: Int, checked: Int) = when (changed) {
            0 -> "Numerele de pagină erau deja corecte ($checked rânduri verificate)."
            1 -> "Am schimbat numărul de pagină la un rând (din $checked verificate)."
            else -> "Am schimbat numărul de pagină la $changed rânduri (din $checked verificate)."
        }
        override val tocUndoHint = "Dacă nu-ți place rezultatul, ↶ Anulează le readuce pe toate."
        override val tocMissingHeader = "Titluri pe care nu le-am găsit în text (au rămas neschimbate):"
        override val tocMissingHint = "Un titlu se găsește când textul lui din document e la fel ca în cuprins."
        override val tocPagesNote = "Paginile sunt cele calculate de aplicație și pot diferi puțin de Word."
        override val page = "Pagina"
        override val pageBreak = "pagină nouă"
        override val footnotesHeader = "Note de subsol"
        override val image = "Imagine"
    }

    override val toolbar = object : ToolbarStrings {
        override val bold = "Îngroșat"
        override val boldTip = "Îngroșat (bold): litere mai groase. Selectează textul înainte, sau apasă și apoi scrie."
        override val italic = "Cursiv"
        override val italicTip = "Cursiv (italic): litere înclinate."
        override val underline = "Subliniat"
        override val underlineTip = "Subliniat: o linie sub text."
        override val strike = "Tăiat"
        override val strikeTip = "Tăiat: o linie peste text."
        override val superscript = "Exponent"
        override val superscriptTip = "Exponent: text mic, ridicat (ca la m²)."
        override val subscript = "Indice"
        override val subscriptTip = "Indice: text mic, coborât (ca la H₂O)."
        override val textColor = "Culoare text"
        override val textColorTip = "Culoarea literelor pentru textul selectat."
        override val highlight = "Evidențiere"
        override val highlightTip = "Evidențiere: culoare de fundal pentru textul selectat, ca un marker. „Fără” o scoate."
        override val textPanel = "Text: stil, font, mărime"
        override val textPanelTip = "Arată sau ascunde rândul cu stilul paragrafului (Normal, Titlu 1…), fontul, mărimea literelor, tăiat, exponent și indice."
        override val paragraphPanel = "Paragraf: aliniere, liste, spațiere"
        override val paragraphPanelTip = "Arată sau ascunde rândul cu alinierea, listele, retragerea, spațierea dintre rânduri și „Pagină nouă”."
        override val footnote = "Notă¹"
        override val footnoteTip = "Adaugă o notă de subsol unde e cursorul. Numărul se pune singur, iar nota apare jos, pe pagina ei."
        override val done = "Gata"
        override val doneTip = "Gata: termini editarea paragrafului și ascunzi tastatura."
        override val style = "Stil"
        override val styleTip = "Stilul paragrafului: Normal, Titlu 1, Titlu 2… Titlurile sunt cele care apar în cuprins."
        override val font = "Font"
        override val fontTip = "Fontul literelor (de exemplu Times New Roman)."
        override val size = "Mărime"
        override val sizeTip = "Mărimea literelor, în puncte. 12 e mărimea obișnuită pentru text."
        override val alignLeft = "Aliniere la stânga"
        override val alignLeftTip = "Aliniere la stânga."
        override val alignCenter = "Centrat"
        override val alignCenterTip = "Centrat: textul la mijlocul rândului (bun pentru titluri)."
        override val alignRight = "Aliniere la dreapta"
        override val alignRightTip = "Aliniere la dreapta."
        override val justify = "Aliniere stânga-dreapta"
        override val justifyTip = "Stânga-dreapta (justify): rândurile se întind pe toată lățimea, ca în cărți."
        override val bullets = "Listă cu buline"
        override val bulletsTip = "Listă cu buline (•). Apasă din nou ca să scoți paragraful din listă."
        override val numbering = "Listă numerotată"
        override val numberingTip = "Listă numerotată (1., 2., 3.). Apasă din nou ca să scoți paragraful din listă."
        override val indentLess = "Micșorează retragerea"
        override val indentLessTip = "Mută paragraful mai spre stânga. Într-o listă, urcă un nivel."
        override val indentMore = "Mărește retragerea"
        override val indentMoreTip = "Mută paragraful mai spre dreapta. Într-o listă, coboară un nivel (sub-punct)."
        override val lineSpacing = "Spațiere între rânduri"
        override val lineSpacingTip = "Distanța dintre rândurile paragrafului: 1,0 · 1,15 · 1,5 · 2,0…"
        override val pageBreakBefore = "Pagină nouă"
        override val pageBreakBeforeTip = "Paragraful începe mereu pe o pagină nouă (de exemplu la un capitol nou)."
        override val textColorNames = listOf(
            "Automat (negru)", "Gri închis", "Roșu", "Roșu aprins", "Portocaliu", "Galben închis",
            "Verde", "Verde închis", "Albastru", "Albastru închis", "Mov",
        )
        override val highlightColorNames = listOf("Fără", "Galben", "Verde", "Turcoaz", "Roz", "Albastru", "Roșu", "Gri deschis")
        override val autoColorTip = "Automat: culoarea obișnuită a textului (negru). Scoate o culoare pusă înainte."
        override fun colorTip(name: String) = "Literele textului selectat devin: ${name.lowercase()}."
        override val noHighlightTip = "Fără: scoate evidențierea de pe textul selectat."
        override fun highlightColorTip(name: String) = "Textul selectat primește fundal ${name.lowercase()}, ca un marker."
        override fun styleOptionTip(name: String, level: Int?) = when {
            level == null && name == "Normal" -> "Normal: stilul obișnuit pentru textul documentului."
            level == null -> "Stilul „$name” din document: fontul, mărimea și spațierea lui se aplică întregului paragraf."
            level == 0 -> "„$name”: titlul principal al documentului. Nu apare de obicei în cuprins."
            else -> "„$name”: titlu de nivel $level. Apare în cuprins" +
                (if (level == 1) " (de exemplu titlul unui capitol)." else ", sub titlurile de nivel ${level - 1}.")
        }
        override val fontSerifTip = "Times New Roman: fontul clasic, cu „piciorușe”, cerut des la lucrări și referate."
        override val fontSansTip = "Arial: font simplu, fără „piciorușe”, ușor de citit pe ecran."
        override val fontCalibriTip = "Calibri: fontul obișnuit din Word-urile noi, rotunjit și aerisit."
        override val fontMonoTip = "Courier New: toate literele au aceeași lățime, ca la mașina de scris (bun pentru cod)."
        override fun sizeOptionTip(size: String, pt: Float) = when {
            pt < 10f -> "$size puncte: literă foarte mică (pentru note sau detalii)."
            pt < 12f -> "$size puncte: literă mică (de exemplu pentru notele de subsol)."
            pt == 12f -> "12 puncte: mărimea obișnuită pentru textul unei lucrări."
            pt <= 16f -> "$size puncte: puțin mai mare decât textul obișnuit (bun pentru titluri)."
            else -> "$size puncte: literă mare, pentru titluri sau coperți."
        }
        override fun spacingOptionTip(label: String, value: Int) = when (value) {
            240 -> "Spațiere $label: rândurile stau cât mai aproape (la un rând)."
            276 -> "Spațiere $label: puțin mai aerisit decât la un rând (ca în Word-urile noi)."
            360 -> "Spațiere $label (un rând și jumătate): cerută des la lucrări de licență."
            480 -> "Spațiere $label: un rând liber între rânduri (la două rânduri)."
            else -> "Spațiere $label: distanță foarte mare între rânduri."
        }
    }

    override val find = object : FindStrings {
        override val placeholder = "Caută în document"
        override val previous = "Rezultatul anterior"
        override val previousTip = "Rezultatul anterior."
        override val next = "Rezultatul următor"
        override val nextTip = "Rezultatul următor."
        override val close = "Închide căutarea"
        override val closeTip = "Închide căutarea."
        override val replace = "Înlocuiește"
        override val replaceShowTip = "Arată câmpul pentru textul cu care înlocuiești."
        override val matchCaseTip = "Aa: ține cont de literele mari și mici („Leasing” nu mai găsește „leasing”)."
        override val ignoreDiacritics = "ă = a"
        override val ignoreDiacriticsTip = "ă = a: caută fără diacritice („operatiuni” găsește și „operațiuni”)."
        override val wholeWord = "Cuvânt întreg"
        override val wholeWordTip = "Doar cuvinte întregi („lea” nu mai găsește „leasing”)."
        override val replaceWith = "Înlocuiește cu"
        override val replaceCurrentTip = "Înlocuiește doar rezultatul curent (portocaliu) și treci la următorul."
        override val replaceAll = "Toate"
        override val replaceAllTip = "Înlocuiește toate rezultatele. Le poți anula pe toate cu un singur ↶."
        override fun replacedMessage(n: Int) = when (n) {
            0 -> "Nu am putut înlocui nimic."
            1 -> "Am înlocuit o apariție. Poți anula cu ↶."
            else -> "Am înlocuit $n apariții. Poți anula toate odată cu ↶."
        }
    }

    override val stats = object : StatsStrings {
        override val title = "Statistici"
        override val pages = "Pagini"
        override val words = "Cuvinte"
        override val charsWithSpaces = "Caractere (cu spații)"
        override val charsNoSpaces = "Caractere (fără spații)"
        override val paragraphs = "Paragrafe"
        override val standardPages = "Pagini standard (1.800 caractere)"
        override val standardPageTip = "Pagina standard are 1.800 de caractere cu spații. E o normă folosită la traduceri și uneori la lucrări, ca să compari lungimea textelor indiferent de font și margini."
        override val footnotes = "Note de subsol"
        override val wordsInNotes = "Cuvinte în note"
        override val tables = "Tabele"
        override val images = "Imagini"
        override val includeFootnotes = "Include notele de subsol"
        override val note = "Numărate ca în Word. Numărul de pagini e cel din aplicație și poate diferi puțin de Word."
    }

    override val pdf = object : PdfStrings {
        override fun problem(reason: PdfProblem.Reason, pages: Int) = when (reason) {
            PdfProblem.Reason.PASSWORD ->
                "PDF-ul e protejat cu parolă, iar Documénté nu poate deschide încă astfel de fișiere. Deschide-l într-o aplicație care cere parola și salvează-l fără ea, apoi încearcă din nou."
            PdfProblem.Reason.DAMAGED ->
                "Fișierul nu e un PDF valid sau e deteriorat. Dacă l-ai descărcat sau l-ai primit, descarcă-l din nou: poate nu a ajuns întreg."
            PdfProblem.Reason.TOO_MANY_PAGES ->
                "PDF-ul are $pages de pagini, mai multe decât pot deschide fără să blochez telefonul (cel mult ${PdfLimits.MAX_PAGES})."
            PdfProblem.Reason.CANNOT_REWRITE ->
                "PDF-ul e deteriorat pe dinăuntru: se poate citi, dar nu se poate rescrie cu modificări. Ce ai desenat e încă aici, iar fișierul original nu a fost atins."
        }
        override val pageFailed = "Pagina asta nu poate fi afișată: e deteriorată sau prea mare pentru memoria telefonului. Celelalte pagini merg normal."
        override fun preparing(page: Int, of: Int) = "Pregătesc paginile: $page din $of"
        override val slowToOpen = "Durează mai mult decât de obicei. Poți aștepta sau poți ieși cu „Înapoi”."
        override fun openFailed(error: String) = "Nu am putut deschide PDF-ul: $error"
        override fun saved(name: String) = "Salvat: $name"
        override fun saveFailed(error: String) = "Nu am putut salva: $error"
        override val editedSuffix = " (editat)"
        override val undoLast = "Anulează ultima modificare"
        override val undoLastTip = "Anulează ultimul desen sau text adăugat."
        override val savePdfTip = "Salvează PDF-ul modificat ca fișier nou. Originalul rămâne neschimbat."
        override val hand = "Derulează"
        override val handTip = "Mută: derulezi și miști pagina fără să desenezi pe ea."
        override val pen = "Creion"
        override val penTip = "Creion: desenezi liber cu degetul, în culoarea aleasă."
        override val marker = "Marker"
        override val markerTip = "Marker: evidențiezi cu o linie groasă și transparentă."
        override val text = "Text"
        override val textTip = "Text: atinge pagina unde vrei să scrii un text."
        override val penColorNames = listOf("negru", "albastru", "roșu", "verde", "galben")
        override fun colorTip(name: String) = "Culoare: $name"
        override fun pageOf(page: Int, total: Int) = "Pagina $page din $total"
        override val deletePage = "Șterge pagina"
        override val deletePageTip = "Scoate pagina din PDF-ul salvat. Originalul rămâne neschimbat."
        override val addTextTitle = "Adaugă text"
        override val writeHere = "Scrie aici…"
        override val add = "Adaugă"
        override val deletePageTitle = "Ștergi pagina?"
        override val deletePageText = "Pagina va lipsi din fișierul salvat. Fișierul original rămâne neschimbat."
        override val saveBeforeExit = "Vrei să salvezi PDF-ul înainte să ieși?"
    }

    override val files = object : FileStrings {
        override val internalStorage = "Memorie internă"
        override val sdCard = "Card SD"
        override val downloads = "Descărcări"
        override val fileManager = "Manager de fișiere"
    }

    override val backups = object : BackupStrings {
        override val title = "Copii de siguranță"
        override val cannotKeepTitle = "Nu pot face copia de siguranță"
        override fun cannotKeepText(name: String, noSpace: Boolean) =
            if (noSpace) "Nu mai e loc pe telefon pentru copia de siguranță a fișierului „$name”. M-am oprit înainte să scriu peste el: fișierul e neatins, iar modificările tale sunt încă aici.\n\n" +
                "Cel mai sigur: renunță acum, eliberează puțin spațiu și salvează din nou. Dacă salvezi oricum și locul nu ajunge, versiunea de acum a fișierului se poate pierde."
            else "Nu pot citi fișierul „$name”, deci nu-i pot păstra versiunea de acum. M-am oprit înainte să scriu peste el. Poate a fost mutat sau șters ori, dacă e în Google Drive, îi trebuie internet.\n\n" +
                "Dacă salvezi oricum și ceva nu merge, versiunea de acum se poate pierde. Dacă fișierul e nou, nu ai ce pierde."
        override val saveAnyway = "Salvează oricum"
        override val sortTip = "Ordinea copiilor: pe documente, după dată (cele mai noi sau cele mai vechi) sau după mărime. Alegerea se ține minte."
        override val sortByDocument = "Pe documente"
        override val sortNewest = "Cele mai noi"
        override val sortOldest = "Cele mai vechi"
        override val sortLargest = "Cele mai mari"
        override val intro = "Înainte să scrie peste un fișier, Documénté păstrează aici versiunea lui de dinainte: " +
            "ultimele ${com.editordocs.app.Backups.PER_DOCUMENT} pentru fiecare document Word și ultimele ${com.editordocs.app.Backups.PER_PDF} pentru fiecare PDF. Copiile stau doar în aplicație și se șterg odată cu ea."
        override val empty = "Nu există încă nicio copie. Apar aici după ce salvezi peste un fișier care există."
        override fun count(n: Int) = when {
            n == 1 -> "o copie"
            n % 100 in 1..19 -> "$n copii"
            else -> "$n de copii"
        }
        override val open = "Deschide"
        override val openTip = "Deschide copia în editor, ca să vezi ce conține. Documentul original nu e atins; dacă vrei s-o păstrezi, „Salvează” îți cere un loc nou."
        override val restore = "Restaurează"
        override val restoreTip = "Pune copia înapoi în locul documentului original. Versiunea de acum a documentului se păstrează și ea aici, ca să poți reveni."
        override val saveAs = "Salvează ca…"
        override val saveAsTip = "Salvează copia ca fișier nou, cu numele și în locul pe care le alegi. Documentul original nu e atins."
        override val deleteTip = "Șterge definitiv această copie din aplicație. Documentul original nu e atins."
        override val deleteAll = "Șterge toate"
        override val deleteAllTip = "Șterge definitiv toate copiile de siguranță. Documentele tale nu sunt atinse."
        override val oldCopyNoOriginal = "Copie dintr-o versiune mai veche a aplicației: nu știu unde e documentul original, deci o poți deschide sau salva ca fișier nou."
        override val restoreTitle = "Restaurezi copia?"
        override fun restoreText(name: String, time: String) = "„$name” va fi înlocuit cu copia din $time.\n\n" +
            "Versiunea de acum a documentului se păstrează aici, ca o copie de siguranță, ca să poți reveni."
        override val deleteTitle = "Ștergi copia?"
        override fun deleteText(time: String) = "Copia din $time va fi ștearsă definitiv. Documentul original nu e atins."
        override val deleteAllTitle = "Ștergi toate copiile?"
        override val deleteAllText = "Toate copiile de siguranță vor fi șterse definitiv. Documentele tale nu sunt atinse."
        override fun restored(name: String) = "„$name” a fost restaurat."
        override fun restoreFailed(error: String) = "Nu am putut restaura: $error"
        override val restoreNoAccess = "Nu mai am voie să scriu în documentul original (poate a fost mutat). Folosește „Salvează ca…” și alege locul lui."
        override fun saved(name: String) = "Copie salvată: $name"
        override fun saveFailed(error: String) = "Nu am putut salva copia: $error"
        override fun copyBaseName(base: String, time: String) = "$base (copie $time)"
    }

    override val errors = object : ErrorStrings {
        override val fileGone = "Fișierul nu mai există sau aplicația nu mai are acces la el."
        override val noPermission = "Aplicația nu are voie să folosească acest fișier. Deschide-l din nou cu „Deschide”."
        override val notDocx = "Fișierul nu este un document Word valid (.docx) sau este deteriorat."
        override val tooLarge = "Fișierul este prea mare pentru memoria telefonului."
        override val readWrite = "Eroare la citirea sau scrierea fișierului."
        override fun unexpected(detail: String) = "Eroare neașteptată ($detail)."
        override val cannotOpen = "Fișierul nu a putut fi deschis."
        override val cannotWrite = "Fișierul nu a putut fi scris."
        override val noSpace = "Nu mai e loc pe telefon. Eliberează puțin spațiu și încearcă din nou."
        override fun special(sort: FileSort) = when (sort) {
            FileSort.PROTECTED ->
                "Documentul e protejat cu parolă, iar Documénté nu poate deschide încă astfel de fișiere. Deschide-l în Word sau WPS, scoate parola și salvează-l, apoi încearcă din nou."
            FileSort.DOC ->
                "E un document Word în formatul vechi (.doc). Deschide-l în Word, WPS sau Google Docs, salvează-l ca .docx, apoi deschide-l aici."
            FileSort.ODT ->
                "E un document LibreOffice (.odt). Deschide-l în LibreOffice, Word sau Google Docs, salvează-l ca .docx, apoi deschide-l aici."
            FileSort.RTF ->
                "E un document în formatul RTF. Deschide-l în Word, WPS sau LibreOffice, salvează-l ca .docx, apoi deschide-l aici."
            FileSort.DOTX ->
                "E un șablon Word (.dotx), nu un document. Deschide-l în Word sau WPS și salvează documentul nou ca .docx, apoi deschide-l aici."
            FileSort.DOCM ->
                "E un document Word cu macrocomenzi (mici programe). Documénté nu le folosește. Deschide-l în Word sau WPS și salvează-l ca .docx obișnuit, apoi deschide-l aici."
            FileSort.OTHER_OFFICE ->
                "E un tabel sau o prezentare, nu un document Word. Documénté deschide doar documente Word (.docx) și PDF."
            FileSort.PDF -> "Fișierul e de fapt un PDF, cu numele schimbat. Pune-i la sfârșitul numelui „.pdf” și deschide-l din nou."
            FileSort.EMPTY -> "Fișierul e gol. Poate nu s-a descărcat sau nu s-a copiat până la capăt."
            FileSort.DOCX, FileSort.UNKNOWN -> notDocx
        }
        override fun limit(reason: FileLimitException.Reason, limit: Long) = when (reason) {
            FileLimitException.Reason.FILE_TOO_LARGE ->
                "Fișierul are peste ${limit / MB} MB: e prea mare ca să-l deschid în siguranță pe telefon."
            FileLimitException.Reason.TOO_MANY_PARTS ->
                "Documentul conține peste $limit de fișiere interne. Pare deteriorat sau construit ca să blocheze aplicațiile, așa că nu l-am deschis."
            FileLimitException.Reason.PART_TOO_LARGE ->
                "O parte a documentului (textul sau o imagine) ar ocupa peste ${limit / MB} MB în memorie: prea mult pentru acest telefon."
            FileLimitException.Reason.TOTAL_TOO_LARGE ->
                "Documentul ar ocupa peste ${limit / MB} MB în memorie: prea mult pentru acest telefon."
            FileLimitException.Reason.SUSPICIOUS_COMPRESSION ->
                "Documentul pare făcut ca să umple memoria telefonului (o „bombă” de arhivă: se despachetează de sute de ori mai mare). Nu l-am deschis, pentru siguranță."
        }
        override fun saveNoSpace(failure: SafeSave.Failure) = "nu mai e loc pe telefon. " + when (failure) {
            SafeSave.Failure.NOT_TOUCHED -> "Fișierul nu a fost atins, iar modificările tale sunt încă aici: eliberează puțin spațiu și salvează din nou."
            SafeSave.Failure.RESTORED -> "Am pus la loc versiunea de dinainte, iar modificările tale sunt încă aici: eliberează puțin spațiu și salvează din nou."
            SafeSave.Failure.NOT_RESTORED ->
                "Fișierul a rămas scris pe jumătate; versiunea lui de dinainte o găsești în Copii de siguranță (pe ecranul principal). Modificările tale sunt încă aici: eliberează puțin spațiu și salvează din nou."
            SafeSave.Failure.NEW_FILE_BAD -> "Fișierul nou a rămas scris pe jumătate. Modificările tale sunt încă aici: eliberează puțin spațiu și salvează din nou."
            SafeSave.Failure.NO_BACKUP ->
                "Fișierul a rămas scris pe jumătate, iar versiunea lui de dinainte nu are copie de siguranță. Modificările tale sunt încă aici: eliberează puțin spațiu și salvează din nou."
        }
        override fun saveCheck(failure: SafeSave.Failure) = when (failure) {
            SafeSave.Failure.NOT_TOUCHED ->
                "nu am putut pregăti fișierul corect. Fișierul de pe telefon nu a fost atins, iar modificările tale sunt încă aici."
            SafeSave.Failure.RESTORED ->
                "fișierul nu a ieșit identic, așa că am pus la loc versiunea de dinainte. Modificările tale sunt încă aici: încearcă din nou sau folosește „Salvează ca…”."
            SafeSave.Failure.NOT_RESTORED ->
                "fișierul nu a ieșit identic și nu am putut pune la loc versiunea de dinainte. O găsești în Copii de siguranță (pe ecranul principal). Modificările tale sunt încă aici: folosește „Salvează ca…”."
            SafeSave.Failure.NEW_FILE_BAD ->
                "fișierul nou nu a ieșit identic. Modificările tale sunt încă aici: încearcă din nou sau alege alt loc."
            SafeSave.Failure.NO_BACKUP ->
                "fișierul nu a ieșit identic, iar versiunea lui de dinainte nu are copie de siguranță. Modificările tale sunt încă aici: folosește „Salvează ca…” și alege alt loc."
        }
    }

    override val guideTitle = "Ghid de utilizare"

    override val guide = listOf(
        GuideSection(
            "Pe scurt",
            listOf(
                "Documénté deschide și modifică documente Word (.docx) și fișiere PDF, direct pe telefon.",
                "• Document nou: un document Word gol, gata de scris.",
                "• Deschide: alegi un fișier .docx sau .pdf din telefon.",
                "• Recente: fișierele deschise ultima oară, cu locul unde se află (ex. „Memorie internă › Download”).",
                "Sfat: ține apăsat pe orice buton sau pe orice opțiune dintr-un meniu ca să vezi ce face. Căsuța rămâne până atingi în altă parte.",
            ),
        ),
        GuideSection(
            "Ecranul principal",
            listOf(
                "• Atinge un fișier din Recente ca să-l deschizi din nou.",
                "• Lângă fiecare fișier vezi locul, data ultimei deschideri și mărimea. Un nume foarte lung e tăiat la mijloc, ca să se vadă și finalul.",
                "• ⋮ de lângă fișier → „Scoate din listă” (fișierul nu se șterge din telefon). Dacă ai apăsat din greșeală, atinge „Anulează” în mesajul de jos.",
                "• „Copii de siguranță” (în dreapta titlului Recente): versiunile de dinainte ale documentelor pe care le-ai suprascris.",
                "• Sub titlul Recente: ⇅ alegi ordinea (ultima deschidere, nume A–Z sau Z–A, tip, locație), iar „Toate / Word / PDF” arată doar un tip de fișier. Alegerea rămâne și data viitoare.",
                "• Dacă un fișier nu se poate deschide (mutat, șters sau fără internet, dacă e în Google Drive), aplicația îți spune și poți încerca din nou sau îl poți scoate din listă.",
                "• ⓘ → Despre: versiunea, contact și susținere. ? → acest ghid.",
                "• Butonul de limbă (文A) schimbă limba aplicației: română sau engleză. Schimbarea se vede imediat și rămâne și data viitoare.",
                "• „Înapoi” te întreabă dacă vrei să ieși; dacă da, aplicația se închide complet.",
                "Poți deschide fișiere și din alte aplicații (WhatsApp, Gmail, manager de fișiere): „Deschide cu” → Documénté.",
            ),
        ),
        GuideSection(
            "Documente Word: editarea textului",
            listOf(
                "Documentul apare pe pagini, ca în Word, cu notele de subsol jos pe fiecare pagină.",
                "• Atinge un paragraf ca să scrii în el. Cursorul apare unde ai atins, iar pagina rămâne pe loc; urcă doar cât să nu acopere tastatura rândul pe care scrii. Deasupra tastaturii apare bara de formatare.",
                "• Enter împarte paragraful în două; ștergerea de la începutul unui paragraf îl unește cu cel de dinainte.",
                "• ✓ (Gata), în dreapta barei, termină editarea și ascunde tastatura. La fel și „Înapoi”.",
                "• Se editează un paragraf pe rând; selecția nu poate trece dintr-un paragraf în altul.",
                "• ↶ Anulează și ↷ Refă sunt sus, în bara documentului.",
                "• Comentariile din Word: textul comentat e colorat. Atinge-l și jos se deschide un panou cu autorul, data, comentariul și răspunsurile. De acolo, „Editează textul” te duce la scris.",
                "• Comentariile doar se citesc: în fișier rămân exact cum erau, la locul lor. Dacă ștergi textul unui comentariu, un mesaj îți spune și poți anula.",
                "• Cu două degete mărești sau micșorezi documentul. ⋮ → „Zoom normal” te readuce la mărimea obișnuită.",
            ),
        ),
        GuideSection(
            "Documente Word: bara de formatare",
            listOf(
                "Rândul principal:",
                "• B, I, U: îngroșat, cursiv, subliniat.",
                "• A: culoarea literelor. Găletușa: evidențiere (fundal colorat, ca un marker).",
                "• Tт: deschide rândul TEXT (stil, font, mărime, tăiat, exponent, indice).",
                "• ≡: deschide rândul PARAGRAF (aliniere, liste, retragere, spațiere, pagină nouă).",
                "• Notă¹: adaugă o notă de subsol unde e cursorul.",
                "Selectează textul înainte să apeși un buton; fără selecție, formatarea se aplică la ce scrii de acum.",
                "## Stiluri",
                "Stilul paragrafului (Normal, Titlu 1, Titlu 2…) se alege din rândul TEXT. Titlurile sunt cele folosite de cuprinsul din Word.",
                "## Note de subsol",
                "• Numerele se pun și se refac singure.",
                "• Atinge numărul unei note în text ca să sari la ea, și numărul de la notă ca să te întorci.",
                "• Ca să ștergi o notă, ștergi numărul ei din text.",
            ),
        ),
        GuideSection(
            "Caută și înlocuiește",
            listOf(
                "⋮ → „Caută și înlocuiește”.",
                "• Rezultatele se colorează: galben toate, portocaliu cel curent. ↑ ↓ trec de la unul la altul.",
                "• Caută și în tabele și în notele de subsol.",
                "• Aa: contează literele mari și mici. ă = a: caută fără diacritice. Cuvânt întreg: doar cuvinte întregi.",
                "• „Înlocuiește” arată câmpul pentru textul nou: „Înlocuiește” schimbă rezultatul curent, „Toate” le schimbă pe toate.",
                "• Textul nou păstrează formatarea celui vechi. Un singur ↶ anulează toate înlocuirile făcute cu „Toate”.",
            ),
        ),
        GuideSection(
            "Statistici",
            listOf(
                "⋮ → „Statistici”: pagini, cuvinte, caractere (cu și fără spații), paragrafe, note de subsol, tabele și imagini.",
                "• Numărătoarea se face ca în Word.",
                "• „Include notele de subsol” adaugă sau scoate textul notelor din numărătoare.",
                "• Pagină standard = 1.800 de caractere cu spații (normă folosită ca să compari lungimea textelor).",
                "• Numărul de pagini e cel din aplicație și poate diferi puțin de cel din Word.",
            ),
        ),
        GuideSection(
            "Detalii fișier",
            listOf(
                "⋮ → „Detalii fișier”: titlul, autorul, cuvintele-cheie, datele, cine l-a modificat ultima dată, firma, aplicația și proprietățile puse de tine în Word.",
                "• Atinge un câmp ca să-l schimbi. La date poți alege ziua din calendar.",
                "• „Gata” sau „Înapoi” păstrează schimbările; „Anulează” din editor le aduce înapoi.",
                "• Ajung în fișier când salvezi documentul și rămân exact așa: aplicația nu le modifică singură, nici autorul, nici datele.",
                "• După „Salvează ca…” apare și un buton „Detalii”, dacă vrei să completezi ceva la fișierul nou.",
            ),
        ),
        GuideSection(
            "Actualizează cuprinsul",
            listOf(
                "⋮ → „Actualizează cuprinsul” pune la fiecare rând din cuprins pagina pe care se află acum titlul.",
                "• Merge și cu cuprinsul automat din Word, și cu unul scris de mână (rânduri „Titlu → tab → număr”).",
                "• Titlul trebuie să apară în document la fel ca în cuprins (literele mari/mici și semnele de punctuație nu contează).",
                "• Merge și pentru titluri pe două rânduri, ca „CAPITOLUL I” urmat de „Cadrul teoretic…”.",
                "• Rândurile ale căror titluri nu le găsesc rămân neschimbate; la final îți arăt lista lor.",
                "• Un singur ↶ anulează toate schimbările.",
                "• Paginile sunt cele calculate de aplicație și pot diferi puțin de Word.",
            ),
        ),
        GuideSection(
            "Salvare, copii de siguranță și ciornă",
            listOf(
                "• 💾 Salvează scrie peste fișierul deschis. Înainte, te întreabă dacă suprascrii originalul sau îl salvezi ca altă copie.",
                "• Bifa „Nu mai întreba pentru acest document” oprește întrebarea până închizi documentul.",
                "• ⋮ → „Salvează ca…” creează un fișier nou, cu numele și locul alese de tine.",
                "• Copii de siguranță: înainte să scrie peste un fișier (și la „Salvează ca…” sau la un PDF, dacă alegi un fișier care există), aplicația păstrează versiunea lui de dinainte: ultimele 10 pentru fiecare document Word și ultimele 3 pentru fiecare PDF. PDF-urile au locul lor, separat, deci nu scot niciodată copiile documentelor Word. Le găsești pe ecranul principal, la „Copii de siguranță”, unde le poți deschide, salva ca fișier nou, restaura sau șterge. Cu ⇅ le ordonezi pe documente, după dată (cele mai noi sau cele mai vechi) sau după mărime.",
                "• Salvare verificată: documentul se scrie întâi în aplicație și se verifică, abia apoi se copiază peste fișier, care e citit înapoi ca să fie sigur că a ieșit identic. Dacă ceva nu iese bine, versiunea de dinainte e pusă la loc, iar modificările tale rămân în aplicație.",
                "• Ciornă automată: la câteva secunde cât scrii (la documentele mari, la cel mult un minut) și când pleci din aplicație, se păstrează o ciornă, câte una pentru fiecare document. Dacă telefonul închide aplicația înainte să salvezi, la următoarea pornire te întreabă dacă vrei să recuperezi modificările.",
                "• Sus, sub nume, vezi starea: „Modificări nesalvate”, „Se salvează…” sau „Salvat ✓”.",
                "• Salvarea schimbă doar paragrafele modificate; restul documentului rămâne exact ca în original.",
            ),
        ),
        GuideSection(
            "Export ca PDF",
            listOf(
                "⋮ → „Exportă ca PDF” creează un PDF din document, cu pagini A4, margini, note de subsol și numere de pagină.",
                "Cuprinsul iese cu puncte și cu numerele aliniate la dreapta, ca în Word, iar capul unui tabel nu rămâne singur jos pe pagină.",
                "Dacă o imagine nu poate fi afișată sau se vede doar în parte (unele desene, EMF sau WMF), afli înainte de export. În locul celor care lipsesc apare un chenar cu un text.",
                "Documentul Word rămâne neschimbat.",
            ),
        ),
        GuideSection(
            "Fișiere PDF",
            listOf(
                "Uneltele sunt jos:",
                "• ✋ Mută: derulezi și miști pagina fără să desenezi.",
                "• Creion: desenezi liber cu degetul.",
                "• Marker: evidențiezi cu o linie groasă și transparentă.",
                "• Tт Text: atingi pagina unde vrei să scrii un text.",
                "• Bulinele colorate aleg culoarea creionului, marker-ului și textului.",
                "• Coșul de lângă fiecare pagină scoate pagina din PDF.",
                "• ↶ anulează ultimul desen sau text.",
                "• 💾 salvează un PDF nou („… (editat).pdf”); originalul rămâne neschimbat.",
                "• Cu două degete mărești pagina; cu Mută aleasă, o poți mișca în toate direcțiile.",
                "Textul care e deja în PDF nu se poate modifica, doar completa sau acoperi.",
            ),
        ),
        GuideSection(
            "Ce nu se poate (încă)",
            listOf(
                "• Imaginile, tabelele (structura lor), cuprinsul automat și antetul/subsolul paginii se păstrează și se afișează, dar nu se pot modifica. Textul din celulele tabelelor se poate modifica.",
                "• Fișierele .doc (Word 97-2003), .odt, .rtf, șabloanele .dotx și documentele cu macrocomenzi .docm nu se pot deschide; salvează-le întâi ca .docx. Dacă alegi unul, aplicația îți spune ce e și ce poți face.",
                "• Documentele Word și PDF-urile protejate cu parolă nu se pot deschide.",
                "• PDF-urile cu peste 5.000 de pagini și fișierele de peste 300 MB nu se deschid, ca să nu blocheze telefonul. O pagină deteriorată nu le oprește pe celelalte.",
            ),
        ),
        GuideSection(
            "Confidențialitate",
            listOf(
                "Aplicația nu are acces la internet: fișierele tale nu pleacă nicăieri.",
                "Ciorna și copiile de siguranță stau în memoria internă a aplicației și se șterg odată cu ea.",
                "Backup-ul automat al telefonului (Google) păstrează doar setările: limba și ordinea listelor. Documentele, ciorna, copiile de siguranță și lista Recente nu ajung în backup și nici pe un telefon nou.",
                "Fișierele foarte mari sau „otrăvite” (făcute să umple memoria telefonului) nu se deschid: aplicația spune de ce, în loc să se blocheze.",
                "Dacă aplicația se oprește din cauza unei erori, la pornire îți arată raportul; îl poți copia și trimite pe e-mail (Despre → Trimite un e-mail).",
            ),
        ),
    )
}
