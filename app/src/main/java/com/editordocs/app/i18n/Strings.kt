package com.editordocs.app.i18n

import com.editordocs.app.SafeSave
import com.editordocs.app.core.FileLimitException
import com.editordocs.app.core.FileSort
import com.editordocs.app.core.PdfProblem
import com.editordocs.app.core.StyleNames

/**
 * Toate textele aplicației, grupate pe ecrane. Fiecare limbă are o implementare ([RoStrings], [EnStrings]).
 * Textele care se termină în `Tip` sunt explicațiile lungi din căsuța care apare la apăsare lungă.
 */
interface Strings {
    val common: CommonStrings
    val main: MainStrings
    val home: HomeStrings
    val social: SocialStrings
    val details: DetailsStrings
    val about: AboutStrings
    val guideTitle: String
    val guide: List<GuideSection>
    val editor: EditorStrings
    val toolbar: ToolbarStrings
    val find: FindStrings
    val stats: StatsStrings
    val pdf: PdfStrings
    val files: FileStrings
    val backups: BackupStrings
    val errors: ErrorStrings

    /** Numele stilurilor cunoscute din Word (Titlu 1 / Heading 1…). */
    val styleNames: StyleNames
}

/** Un capitol din ghid: titlu și rânduri. Un rând care începe cu „• ” e o bulină; cu „## ” e un subtitlu. */
class GuideSection(val title: String, val lines: List<String>)

interface CommonStrings {
    val back: String
    val backTip: String
    val undo: String
    val undoTip: String
    val redo: String
    val redoTip: String
    val save: String
    val cancel: String
    val close: String
    val discard: String
    val ok: String
    val delete: String
    val unsavedTitle: String
    val exitWithoutSaving: String
    /** Alt fișier ([next]) vrea locul celui nesalvat ([current]). */
    fun nextFileText(current: String, next: String): String
    val dontSave: String
    val stayHere: String
    val savingState: String
    val savedState: String
    val unsavedState: String
}

interface MainStrings {
    val onlyDocxPdf: String
    val newDocumentFileName: String
    fun draftMessage(name: String, time: String): String
    val recover: String
    val discardChanges: String
    val exitTitle: String
    val exitText: String
    val exit: String
    val stay: String
    val crashTitle: String
    val crashText: String
    val crashCopy: String
    val crashClipLabel: String
}

interface DetailsStrings {
    val title: String
    val menuTip: String
    /** Pe butonul din mesajul de după „Salvează ca”. */
    val button: String
    fun savedAs(name: String): String
    val done: String
    val doneTip: String
    val note: String
    val fileSection: String
    val aboutSection: String
    val historySection: String
    val companySection: String
    val customSection: String
    val showOther: String
    val hideOther: String
    val fileName: String
    val fileSize: String
    val notSavedYet: String
    /** Cum se scriu datele (zi, lună, an, oră). */
    val datePattern: String
    fun dateHint(example: String): String
    val numberHint: String
    val pickDate: String
    val wrongTitle: String
    fun wrongText(label: String): String
    val fix: String
    val dropChange: String
    /** Numele pe înțeles al unui detaliu din fișier; numele din fișier dacă nu îl cunoaștem. */
    fun label(name: String): String
}

interface HomeStrings {
    val newDocument: String
    val open: String
    val recents: String
    val recentsEmpty: String
    val opening: String
    val cannotOpenTitle: String
    fun cannotOpenGone(name: String): String
    fun cannotOpenNoAccess(name: String): String
    val tryAgain: String
    val remove: String
    val removed: String
    val logoDescription: String
    val logoTip: String
    val guide: String
    val guideTip: String
    val about: String
    val aboutTip: String
    /** Scris în ambele limbi, ca să-l găsească oricine. */
    val languageTip: String
    val location: String
    val options: String
    val optionsTip: String
    val removeFromList: String
    val removeFromListTip: String
    val backups: String
    val backupsTip: String
    fun today(time: String): String
    fun yesterday(time: String): String
    // Sortare și filtru în Recente
    val sortTip: String
    val sortRecent: String
    val sortNameAz: String
    val sortNameZa: String
    val sortType: String
    val sortLocation: String
    val filterTip: String
    val filterAll: String
    val filterEmpty: String
}

interface SocialStrings {
    val website: String
    val followUs: String
}

interface AboutStrings {
    val title: String
    fun version(v: String): String
    val description: String
    val guideTitle: String
    val guideText: String
    val openGuide: String
    val openGuideTip: String
    val feedbackTitle: String
    val feedbackText: String
    val sendEmail: String
    val sendEmailTip: String
    fun emailSubject(version: String): String
    fun emailBody(version: String, phone: String, android: String): String
    fun noEmailApp(email: String): String
    val supportTitle: String
    val supportText: String
    val supportButton: String
    val supportButtonTip: String
    val revolutWillOpen: String
    val revolutNotInstalledHint: String
    val revolutMissingTitle: String
    val revolutMissingText: String
    val installRevolut: String
    val openInBrowser: String
    val noBrowser: String
    val licenses: String
    fun licenseTip(name: String, license: String): String
    val tapForText: String
    val licenseInter: String
    val licenseLiberation: String
    val licenseCarlito: String
    val licenseSimpleIcons: String
}

interface EditorStrings {
    val draftRecovered: String
    /** La deschidere: ce are documentul și nu se vede în aplicație. */
    fun hasComments(n: Int): String
    /** Documentul are semne de comentarii, dar comentariile lipsesc din fișier sau nu se pot citi. */
    fun hasLostComments(n: Int): String
    val comment: String
    val readComments: String
    fun commentOn(text: String): String
    val commentNoAuthor: String
    val commentNoText: String
    val commentResolved: String
    val editCommentedText: String
    val hasTrackedChanges: String
    /** După o ștergere (cu butonul „Anulează”). */
    fun commentLostText(n: Int): String
    fun fieldRemoved(n: Int): String
    val cannotWriteOriginal: String
    fun saveFailed(error: String): String
    fun pdfCreated(name: String): String
    fun pdfFailed(error: String): String
    /** În chenarul din locul unei imagini (în editor și în PDF). */
    val pictureNotShown: String
    /** Înainte de export: imagini care nu vor apărea în PDF sau vor apărea doar în parte. */
    val pictureProblemsTitle: String
    fun hiddenPictures(n: Int): String
    fun partialPictures(n: Int): String
    val pictureProblemsHint: String
    val exportAnyway: String
    fun tocFailed(error: String): String
    val saveTip: String
    val more: String
    val moreTip: String
    val findReplace: String
    val findReplaceTip: String
    val updateToc: String
    val updateTocTip: String
    val statistics: String
    val statisticsTip: String
    val saveAs: String
    val saveAsTip: String
    val zoomNormal: String
    val zoomNormalTip: String
    val exportPdf: String
    val exportPdfTip: String
    fun openFailed(error: String): String
    val creatingPdf: String
    val paginating: String
    val overwriteTitle: String
    fun overwriteText(name: String): String
    val dontAskAgain: String
    val overwrite: String
    val copySuffix: String
    val saveBeforeExit: String
    val tocNotFoundTitle: String
    val tocUpdatedTitle: String
    val tocNotFoundText: String
    fun tocChanged(changed: Int, checked: Int): String
    val tocUndoHint: String
    val tocMissingHeader: String
    val tocMissingHint: String
    val tocPagesNote: String
    val page: String
    val pageBreak: String
    val footnotesHeader: String
    val image: String
}

interface ToolbarStrings {
    val bold: String
    val boldTip: String
    val italic: String
    val italicTip: String
    val underline: String
    val underlineTip: String
    val strike: String
    val strikeTip: String
    val superscript: String
    val superscriptTip: String
    val subscript: String
    val subscriptTip: String
    val textColor: String
    val textColorTip: String
    val highlight: String
    val highlightTip: String
    val textPanel: String
    val textPanelTip: String
    val paragraphPanel: String
    val paragraphPanelTip: String
    val footnote: String
    val footnoteTip: String
    val done: String
    val doneTip: String
    val style: String
    val styleTip: String
    val font: String
    val fontTip: String
    val size: String
    val sizeTip: String
    val alignLeft: String
    val alignLeftTip: String
    val alignCenter: String
    val alignCenterTip: String
    val alignRight: String
    val alignRightTip: String
    val justify: String
    val justifyTip: String
    val bullets: String
    val bulletsTip: String
    val numbering: String
    val numberingTip: String
    val indentLess: String
    val indentLessTip: String
    val indentMore: String
    val indentMoreTip: String
    val lineSpacing: String
    val lineSpacingTip: String
    val pageBreakBefore: String
    val pageBreakBeforeTip: String
    /** În aceeași ordine ca TextColors din bara de formatare. */
    val textColorNames: List<String>
    /** În aceeași ordine ca HighlightColors din bara de formatare. */
    val highlightColorNames: List<String>
    val autoColorTip: String
    fun colorTip(name: String): String
    val noHighlightTip: String
    fun highlightColorTip(name: String): String
    fun styleOptionTip(name: String, level: Int?): String
    val fontSerifTip: String
    val fontSansTip: String
    val fontCalibriTip: String
    val fontMonoTip: String
    fun sizeOptionTip(size: String, pt: Float): String
    fun spacingOptionTip(label: String, value: Int): String
}

interface FindStrings {
    val placeholder: String
    val previous: String
    val previousTip: String
    val next: String
    val nextTip: String
    val close: String
    val closeTip: String
    val replace: String
    val replaceShowTip: String
    val matchCaseTip: String
    val ignoreDiacritics: String
    val ignoreDiacriticsTip: String
    val wholeWord: String
    val wholeWordTip: String
    val replaceWith: String
    val replaceCurrentTip: String
    val replaceAll: String
    val replaceAllTip: String
    fun replacedMessage(n: Int): String
}

interface StatsStrings {
    val title: String
    val pages: String
    val words: String
    val charsWithSpaces: String
    val charsNoSpaces: String
    val paragraphs: String
    val standardPages: String
    val standardPageTip: String
    val footnotes: String
    val wordsInNotes: String
    val tables: String
    val images: String
    val includeFootnotes: String
    val note: String
}

interface PdfStrings {
    /** De ce nu se poate deschide sau rescrie; [pages] = câte pagini are, dacă sunt prea multe. */
    fun problem(reason: PdfProblem.Reason, pages: Int): String
    /** În locul unei pagini care nu se poate desena. */
    val pageFailed: String
    /** La deschiderea unui PDF cu multe pagini. */
    fun preparing(page: Int, of: Int): String
    val slowToOpen: String
    fun openFailed(error: String): String
    fun saved(name: String): String
    fun saveFailed(error: String): String
    val editedSuffix: String
    val undoLast: String
    val undoLastTip: String
    val savePdfTip: String
    val hand: String
    val handTip: String
    val pen: String
    val penTip: String
    val marker: String
    val markerTip: String
    val text: String
    val textTip: String
    /** În aceeași ordine ca PenColors din editorul PDF. */
    val penColorNames: List<String>
    fun colorTip(name: String): String
    fun pageOf(page: Int, total: Int): String
    val deletePage: String
    val deletePageTip: String
    val addTextTitle: String
    val writeHere: String
    val add: String
    val deletePageTitle: String
    val deletePageText: String
    val saveBeforeExit: String
}

interface FileStrings {
    val internalStorage: String
    val sdCard: String
    val downloads: String
    val fileManager: String
}

interface ErrorStrings {
    val fileGone: String
    val noPermission: String
    val notDocx: String
    val tooLarge: String
    val readWrite: String
    fun unexpected(detail: String): String
    val cannotOpen: String
    val cannotWrite: String
    val noSpace: String
    /** Fișierul e altceva decât un .docx obișnuit: ce e și ce poate face omul. */
    fun special(sort: FileSort): String
    /** Fișierul depășește o limită de siguranță; [limit] e în octeți, număr de părți sau raport, după [reason]. */
    fun limit(reason: FileLimitException.Reason, limit: Long): String
    /** Salvarea n-a ieșit identică; spune ce s-a întâmplat cu fișierul. */
    fun saveCheck(failure: SafeSave.Failure): String
    /** Ca [saveCheck], când motivul e că s-a terminat locul. */
    fun saveNoSpace(failure: SafeSave.Failure): String
}

/** Ecranul „Copii de siguranță”. */
interface BackupStrings {
    val title: String
    /** Întrebarea de dinainte de a scrie peste un fișier a cărui versiune de acum nu se poate păstra. */
    val cannotKeepTitle: String
    /** [noSpace]: fișierul se citește, dar nu mai e loc pe telefon pentru copie; altfel, fișierul nu se poate citi. */
    fun cannotKeepText(name: String, noSpace: Boolean): String
    val saveAnyway: String
    val sortTip: String
    val sortByDocument: String
    val sortNewest: String
    val sortOldest: String
    val sortLargest: String
    val intro: String
    val empty: String
    fun count(n: Int): String
    val open: String
    val openTip: String
    val restore: String
    val restoreTip: String
    val saveAs: String
    val saveAsTip: String
    val deleteTip: String
    val deleteAll: String
    val deleteAllTip: String
    val oldCopyNoOriginal: String
    val restoreTitle: String
    fun restoreText(name: String, time: String): String
    val deleteTitle: String
    fun deleteText(time: String): String
    val deleteAllTitle: String
    val deleteAllText: String
    fun restored(name: String): String
    fun restoreFailed(error: String): String
    val restoreNoAccess: String
    fun saved(name: String): String
    fun saveFailed(error: String): String
    /** Numele propus când salvezi sau deschizi o copie: „Lucrare (copie 14 dec. 2026, 15.30)”. */
    fun copyBaseName(base: String, time: String): String
}
