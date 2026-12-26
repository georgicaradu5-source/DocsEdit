package com.editordocs.app.i18n

import com.editordocs.app.SafeSave
import com.editordocs.app.core.DocxLimits.Companion.MB
import com.editordocs.app.core.FileLimitException
import com.editordocs.app.core.FileSort
import com.editordocs.app.core.PdfLimits
import com.editordocs.app.core.PdfProblem
import com.editordocs.app.core.StyleNames

/** Textele aplicației în engleză. */
object EnStrings : Strings {
    override val styleNames = StyleNames.EN

    override val common = object : CommonStrings {
        override val back = "Back"
        override val backTip = "Back. If you have unsaved changes, I'll ask whether you want to save them first."
        override val undo = "Undo"
        override val undoTip = "Undo the last change. You can tap it several times."
        override val redo = "Redo"
        override val redoTip = "Redo the change you just undid."
        override val save = "Save"
        override val cancel = "Cancel"
        override val close = "Close"
        override val discard = "Cancel"
        override val ok = "OK"
        override val delete = "Delete"
        override val unsavedTitle = "Unsaved changes"
        override val exitWithoutSaving = "Exit without saving"
        override fun nextFileText(current: String, next: String) = "“$current” has unsaved changes. What should I do with them before opening “$next”?"
        override val dontSave = "Don't save"
        override val stayHere = "Stay here"
        override val savingState = "Saving…"
        override val savedState = "Saved ✓"
        override val unsavedState = "Unsaved changes"
    }

    override val main = object : MainStrings {
        override val onlyDocxPdf = "Documénté only opens Word documents (.docx) and PDFs, and the file you chose doesn't seem to be either."
        override val newDocumentFileName = "New document.docx"
        override fun draftMessage(name: String, time: String) =
            "The app closed before you saved “$name” ($time).\n\nDo you want to recover your changes?"
        override val recover = "Recover"
        override val discardChanges = "Discard them"
        override val exitTitle = "Exit the app?"
        override val exitText = "Documénté will close completely."
        override val exit = "Exit"
        override val stay = "Stay"
        override val crashTitle = "The app closed unexpectedly last time"
        override val crashText = "Copy the details below and send them to me, so the error can be fixed."
        override val crashCopy = "Copy and close"
        override val crashClipLabel = "Documénté error"
    }

    override val home = object : HomeStrings {
        override val newDocument = "New document"
        override val open = "Open"
        override val recents = "Recent"
        override val recentsEmpty = "Files you open will appear here."
        override val opening = "Opening…"
        override val cannotOpenTitle = "Can't open the file"
        override fun cannotOpenGone(name: String) =
            "I can't find “$name” right now. It may have been moved, renamed or deleted or, if it's in Google Drive or a similar app, it may need internet.\n\nIt stays in the list until you remove it."
        override fun cannotOpenNoAccess(name: String) =
            "The phone no longer lets the app open “$name”. It may have been moved or deleted, or you received it from another app (such as WhatsApp). If you still have it, find it with the “Open” button.\n\nIt stays in the list until you remove it."
        override val tryAgain = "Try again"
        override val remove = "Remove"
        override val removed = "Removed from the list. The file wasn't deleted."
        override val logoDescription = "Documénté: show social media"
        override val logoTip = "Tap the logo to see, below it, the app's pages on Instagram, Facebook, TikTok, YouTube and its website. Tap it again to hide them."
        override val guide = "User guide"
        override val guideTip = "User guide: how every part of the app works."
        override val about = "About the app"
        override val aboutTip = "About the app: version, contact for suggestions, and support."
        override val languageTip = "App language / Limba aplicației: English or română."
        override val location = "Location"
        override val options = "Options"
        override val optionsTip = "Options for this file (for example, remove it from the list)."
        override val removeFromList = "Remove from list"
        override val removeFromListTip = "Removes the file from the recent list only. The file itself stays untouched on your phone."
        override val backups = "Backups"
        override val backupsTip = "Backups: the previous versions of documents you overwrote. You can open them, save them elsewhere or restore them."
        override fun today(time: String) = "today, $time"
        override fun yesterday(time: String) = "yesterday, $time"
        override val sortTip = "List order: by last opened, name, type or location. Your choice is remembered."
        override val sortRecent = "Last opened"
        override val sortNameAz = "Name A–Z"
        override val sortNameZa = "Name Z–A"
        override val sortType = "Type (Word, then PDF)"
        override val sortLocation = "Location"
        override val filterTip = "Show all files, only Word documents or only PDFs. Your choice is remembered."
        override val filterAll = "All"
        override val filterEmpty = "No files of this type in Recent."
    }

    override val details = object : DetailsStrings {
        override val title = "File details"
        override val menuTip = "The title, author, dates, company and everything else the file remembers about itself. You can change them."
        override val button = "Details"
        override fun savedAs(name: String) = "Saved: $name"
        override val done = "Done"
        override val doneTip = "Keeps the changes and returns to the document. They reach the file when you save."
        override val note = "Tap a field to change it. Changes reach the file when you save the document, and they stay exactly like that: the app never alters them."
        override val fileSection = "The file"
        override val aboutSection = "About the document"
        override val historySection = "Dates and people"
        override val companySection = "Company and app"
        override val customSection = "Custom properties"
        override val showOther = "Show the rest (counts, technical data)"
        override val hideOther = "Hide the rest"
        override val fileName = "Name"
        override val fileSize = "Size"
        override val notSavedYet = "Not saved yet"
        override val datePattern = "yyyy-MM-dd HH:mm"
        override fun dateHint(example: String) = "Write the date like this: $example"
        override val numberHint = "Write just a number."
        override val pickDate = "Pick the day from a calendar"
        override val wrongTitle = "A field isn't right"
        override fun wrongText(label: String) = "Check “$label”."
        override val fix = "Fix it"
        override val dropChange = "Leave it as it was"
        override fun label(name: String) = when (name) {
            "title" -> "Title"
            "subject" -> "Subject"
            "creator" -> "Author"
            "keywords" -> "Keywords"
            "category" -> "Category"
            "description" -> "Description"
            "contentStatus" -> "Status"
            "language" -> "Language"
            "identifier" -> "Identifier"
            "version" -> "Version"
            "created" -> "Created on"
            "modified" -> "Modified on"
            "lastModifiedBy" -> "Last modified by"
            "lastPrinted" -> "Printed on"
            "revision" -> "Revision number"
            "TotalTime" -> "Editing time (minutes)"
            "Company" -> "Company"
            "Manager" -> "Manager"
            "Application" -> "App it was made in"
            "AppVersion" -> "App version"
            "Template" -> "Template"
            "Pages" -> "Pages"
            "Words" -> "Words"
            "Characters" -> "Characters without spaces"
            "CharactersWithSpaces" -> "Characters with spaces"
            "Lines" -> "Lines"
            "Paragraphs" -> "Paragraphs"
            "DocSecurity" -> "Protection (code)"
            "TitlesOfParts" -> "Titles of parts"
            "HeadingPairs" -> "Kinds of parts"
            "HyperlinkBase" -> "Hyperlink base"
            else -> name
        }
    }

    override val social = object : SocialStrings {
        override val website = "Website"
        override val followUs = "Follow us"
    }

    override val about = object : AboutStrings {
        override val title = "About"
        override fun version(v: String) = "Version $v"
        override val description = "An editor for Word (.docx) and PDF documents, right on your phone. " +
            "Your files stay on your phone: the app has no internet access and sends nothing anywhere."
        override val guideTitle = "User guide"
        override val guideText = "How every part of the app works: editing, formatting, footnotes, search, saving, PDFs."
        override val openGuide = "Open the guide"
        override val openGuideTip = "Open the guide: how every part of the app works, chapter by chapter."
        override val feedbackTitle = "Suggestions and problems"
        override val feedbackText = "Have an idea, need a feature, or found something that doesn't work right? Write to me, I read everything."
        override val sendEmail = "Send an email"
        override val sendEmailTip = "Opens your email app with the address, subject and phone details already filled in. If you have several email apps and none is set as default, your phone asks which one to use. You just write the message."
        override fun emailSubject(version: String) = "Documénté $version – suggestion"
        override fun emailBody(version: String, phone: String, android: String) =
            "\n\n\n—\nApp version: $version\nPhone: $phone\nAndroid $android"
        override fun noEmailApp(email: String) = "No email app found. I copied the address: $email"
        override val supportTitle = "Support the app"
        override val supportText = "Documénté is free and has no ads. If it helped you, you can buy me a coffee. Thank you! ☕"
        override val supportButton = "Buy me a coffee via Revolut"
        override val supportButtonTip = "Opens the Revolut app on the author's page (revolut.me/georgidmm), where you can send any amount, however small. If you don't have Revolut, I'll ask whether you want to install it or open the page in your browser. Thank you!"
        override val revolutWillOpen = "The Revolut app will open."
        override val revolutNotInstalledHint = "Revolut will open (the app isn't installed on this phone)."
        override val revolutMissingTitle = "Revolut isn't installed"
        override val revolutMissingText = "You can install the Revolut app from the Play Store, or open the page in your browser, where you can also pay by card."
        override val installRevolut = "Install Revolut"
        override val openInBrowser = "Open in browser"
        override val noBrowser = "No browser found."
        override val licenses = "Licenses"
        override fun licenseTip(name: String, license: String) = "License for $name: $license. Tap to read the full text."
        override val tapForText = " · tap for text"
        override val licenseInter = "Inter (the app's font)"
        override val licenseLiberation = "Liberation Serif / Sans (document fonts)"
        override val licenseCarlito = "Carlito (replacement for Calibri)"
        override val licenseSimpleIcons = "Simple Icons (social media logos; trademarks belong to their owners)"
    }

    override val editor = object : EditorStrings {
        override val draftRecovered = "Your unsaved changes were recovered. Tap Save to keep them."
        override fun hasComments(n: Int) =
            if (n == 1) "This document has a comment. Tap the coloured text to read it."
            else "This document has $n comments. Tap the coloured text to read them."
        override fun hasLostComments(n: Int) =
            if (n == 1) "This document has a comment that can't be read. It stays in the file as it is."
            else "This document has $n comments that can't be read. They stay in the file as they are."
        override val comment = "Comment"
        override val readComments = "Read the comments"
        override fun commentOn(text: String) = "On the text: “$text”"
        override val commentNoAuthor = "Unknown author"
        override val commentNoText = "(comment without text)"
        override val commentResolved = "Resolved"
        override val editCommentedText = "Edit the text"
        override val hasTrackedChanges =
            "This document has tracked changes. They stay in the file, but they aren't marked here, and what you type isn't tracked."
        override fun commentLostText(n: Int) =
            if (n == 1) "You deleted the text of a comment. The comment is still in the document."
            else "You deleted the text of $n comments. The comments are still in the document."
        override fun fieldRemoved(n: Int) =
            if (n == 1) "You deleted a field (text that Word updates by itself)."
            else "You deleted several fields (text that Word updates by itself)."
        override val cannotWriteOriginal = "I can't write to the original file. Choose where to save."
        override fun saveFailed(error: String) = "Couldn't save: $error"
        override fun pdfCreated(name: String) = "PDF created: $name"
        override fun pdfFailed(error: String) = "Couldn't create the PDF: $error"
        override val pictureNotShown = "This picture can't be shown"
        override val pictureProblemsTitle = "Incomplete pictures in the PDF"
        override fun hiddenPictures(n: Int) =
            if (n == 1) "One picture can't be shown. A box with a short text takes its place."
            else "$n pictures can't be shown. Boxes with a short text take their place."
        override fun partialPictures(n: Int) =
            if (n == 1) "One picture is shown only in part: some lines or text drawn on top of it are missing."
            else "$n pictures are shown only in part: some lines or text drawn on top of them are missing."
        override val pictureProblemsHint = "If you replace the drawing in Word with a PNG or JPG picture, it shows completely. The document stays unchanged."
        override val exportAnyway = "Export anyway"
        override fun tocFailed(error: String) = "Couldn't update the table of contents: $error"
        override val saveTip = "Save the document. If it's the original file, I'll ask before overwriting it (or you can save it as a copy)."
        override val more = "More"
        override val moreTip = "More: Find and replace, Statistics, File details, Save as…, normal zoom, Export as PDF."
        override val findReplace = "Find and replace"
        override val findReplaceTip = "Search for a word or phrase in the whole document (including footnotes and tables) and, if you want, replace it with something else."
        override val updateToc = "Update table of contents"
        override val updateTocTip = "Recalculates the page numbers in the table of contents using the current layout. Headings I can't find in the text stay unchanged."
        override val statistics = "Statistics"
        override val statisticsTip = "Counts pages, words, characters (with and without spaces), paragraphs and lines, like Word does."
        override val saveAs = "Save as…"
        override val saveAsTip = "Save the document as a new file, with the name and location you choose. The original stays unchanged."
        override val zoomNormal = "Normal zoom (undo pinch zoom)"
        override val zoomNormalTip = "Brings the page back to its normal size after zooming in or out with two fingers."
        override val exportPdf = "Export as PDF"
        override val exportPdfTip = "Creates a PDF of the document, laid out on pages as shown here. The Word document stays unchanged."
        override fun openFailed(error: String) = "Couldn't open the document:\n$error"
        override val creatingPdf = "Creating the PDF…"
        override val paginating = "Calculating pages…"
        override val overwriteTitle = "Overwrite the original file?"
        override fun overwriteText(name: String) = "“$name” will be replaced with the edited version.\n\n" +
            "With “Save as…” you choose another name or location, and the original stays untouched."
        override val dontAskAgain = "Don't ask again for this document"
        override val overwrite = "Overwrite original"
        override val copySuffix = " (copy)"
        override val saveBeforeExit = "Do you want to save the document before you leave?"
        override val tocNotFoundTitle = "No table of contents found"
        override val tocUpdatedTitle = "Table of contents updated"
        override val tocNotFoundText = "I look for lines like “Heading → page number” (with a tab between them), as in Word tables of contents, " +
            "either automatic or typed by hand. I didn't find anything like that in this document."
        override fun tocChanged(changed: Int, checked: Int) = when (changed) {
            0 -> "The page numbers were already correct ($checked lines checked)."
            1 -> "I changed the page number on one line (out of $checked checked)."
            else -> "I changed the page number on $changed lines (out of $checked checked)."
        }
        override val tocUndoHint = "If you don't like the result, ↶ Undo restores them all."
        override val tocMissingHeader = "Headings I couldn't find in the text (left unchanged):"
        override val tocMissingHint = "A heading is found when its text in the document matches the table of contents."
        override val tocPagesNote = "Pages are calculated by the app and may differ slightly from Word."
        override val page = "Page"
        override val pageBreak = "page break"
        override val footnotesHeader = "Footnotes"
        override val image = "Image"
    }

    override val toolbar = object : ToolbarStrings {
        override val bold = "Bold"
        override val boldTip = "Bold: thicker letters. Select the text first, or tap it and then type."
        override val italic = "Italic"
        override val italicTip = "Italic: slanted letters."
        override val underline = "Underline"
        override val underlineTip = "Underline: a line under the text."
        override val strike = "Strikethrough"
        override val strikeTip = "Strikethrough: a line through the text."
        override val superscript = "Superscript"
        override val superscriptTip = "Superscript: small, raised text (as in m²)."
        override val subscript = "Subscript"
        override val subscriptTip = "Subscript: small, lowered text (as in H₂O)."
        override val textColor = "Text color"
        override val textColorTip = "Letter color for the selected text."
        override val highlight = "Highlight"
        override val highlightTip = "Highlight: a background color for the selected text, like a marker. “None” removes it."
        override val textPanel = "Text: style, font, size"
        override val textPanelTip = "Shows or hides the row with the paragraph style (Normal, Heading 1…), font, letter size, strikethrough, superscript and subscript."
        override val paragraphPanel = "Paragraph: alignment, lists, spacing"
        override val paragraphPanelTip = "Shows or hides the row with alignment, lists, indentation, line spacing and “Page break”."
        override val footnote = "Note¹"
        override val footnoteTip = "Adds a footnote at the cursor. The number is set automatically and the note appears at the bottom of its page."
        override val done = "Done"
        override val doneTip = "Done: finish editing the paragraph and hide the keyboard."
        override val style = "Style"
        override val styleTip = "Paragraph style: Normal, Heading 1, Heading 2… Headings are what appears in the table of contents."
        override val font = "Font"
        override val fontTip = "The letter font (for example Times New Roman)."
        override val size = "Size"
        override val sizeTip = "Letter size, in points. 12 is the usual size for body text."
        override val alignLeft = "Align left"
        override val alignLeftTip = "Align left."
        override val alignCenter = "Center"
        override val alignCenterTip = "Center: text in the middle of the line (good for headings)."
        override val alignRight = "Align right"
        override val alignRightTip = "Align right."
        override val justify = "Justify"
        override val justifyTip = "Justify: lines stretch across the full width, like in books."
        override val bullets = "Bulleted list"
        override val bulletsTip = "Bulleted list (•). Tap again to take the paragraph out of the list."
        override val numbering = "Numbered list"
        override val numberingTip = "Numbered list (1., 2., 3.). Tap again to take the paragraph out of the list."
        override val indentLess = "Decrease indent"
        override val indentLessTip = "Moves the paragraph to the left. In a list, goes up one level."
        override val indentMore = "Increase indent"
        override val indentMoreTip = "Moves the paragraph to the right. In a list, goes down one level (sub-item)."
        override val lineSpacing = "Line spacing"
        override val lineSpacingTip = "The distance between the paragraph's lines: 1.0 · 1.15 · 1.5 · 2.0…"
        override val pageBreakBefore = "Page break"
        override val pageBreakBeforeTip = "The paragraph always starts on a new page (for example at a new chapter)."
        override val textColorNames = listOf(
            "Automatic (black)", "Dark gray", "Red", "Bright red", "Orange", "Dark yellow",
            "Green", "Dark green", "Blue", "Dark blue", "Purple",
        )
        override val highlightColorNames = listOf("None", "Yellow", "Green", "Turquoise", "Pink", "Blue", "Red", "Light gray")
        override val autoColorTip = "Automatic: the usual text color (black). Removes a color set earlier."
        override fun colorTip(name: String) = "The selected text becomes ${name.lowercase()}."
        override val noHighlightTip = "None: removes the highlight from the selected text."
        override fun highlightColorTip(name: String) = "The selected text gets a ${name.lowercase()} background, like a marker."
        override fun styleOptionTip(name: String, level: Int?) = when {
            level == null && name == "Normal" -> "Normal: the usual style for the document's text."
            level == null -> "The document's “$name” style: its font, size and spacing apply to the whole paragraph."
            level == 0 -> "“$name”: the document's main title. It usually doesn't appear in the table of contents."
            else -> "“$name”: level $level heading. It appears in the table of contents" +
                (if (level == 1) " (for example a chapter title)." else ", under level ${level - 1} headings.")
        }
        override val fontSerifTip = "Times New Roman: the classic font with serifs, often required for theses and papers."
        override val fontSansTip = "Arial: a simple font without serifs, easy to read on screen."
        override val fontCalibriTip = "Calibri: the usual font in newer Word versions, rounded and airy."
        override val fontMonoTip = "Courier New: every letter has the same width, like a typewriter (good for code)."
        override fun sizeOptionTip(size: String, pt: Float) = when {
            pt < 10f -> "$size points: very small letters (for notes or details)."
            pt < 12f -> "$size points: small letters (for example for footnotes)."
            pt == 12f -> "12 points: the usual size for the text of a paper."
            pt <= 16f -> "$size points: a bit larger than body text (good for headings)."
            else -> "$size points: large letters, for titles or cover pages."
        }
        override fun spacingOptionTip(label: String, value: Int) = when (value) {
            240 -> "Spacing $label: lines as close as possible (single spacing)."
            276 -> "Spacing $label: slightly airier than single spacing (as in newer Word versions)."
            360 -> "Spacing $label (one and a half lines): often required for theses."
            480 -> "Spacing $label: an empty line between lines (double spacing)."
            else -> "Spacing $label: a very large distance between lines."
        }
    }

    override val find = object : FindStrings {
        override val placeholder = "Search the document"
        override val previous = "Previous result"
        override val previousTip = "Previous result."
        override val next = "Next result"
        override val nextTip = "Next result."
        override val close = "Close search"
        override val closeTip = "Close search."
        override val replace = "Replace"
        override val replaceShowTip = "Shows the field for the replacement text."
        override val matchCaseTip = "Aa: match uppercase and lowercase (“Leasing” no longer finds “leasing”)."
        override val ignoreDiacritics = "ă = a"
        override val ignoreDiacriticsTip = "ă = a: search ignoring diacritics (“operatiuni” also finds “operațiuni”)."
        override val wholeWord = "Whole word"
        override val wholeWordTip = "Whole words only (“lea” no longer finds “leasing”)."
        override val replaceWith = "Replace with"
        override val replaceCurrentTip = "Replaces only the current result (orange) and moves to the next one."
        override val replaceAll = "All"
        override val replaceAllTip = "Replaces all results. You can undo them all with a single ↶."
        override fun replacedMessage(n: Int) = when (n) {
            0 -> "Nothing could be replaced."
            1 -> "Replaced one occurrence. You can undo with ↶."
            else -> "Replaced $n occurrences. You can undo them all at once with ↶."
        }
    }

    override val stats = object : StatsStrings {
        override val title = "Statistics"
        override val pages = "Pages"
        override val words = "Words"
        override val charsWithSpaces = "Characters (with spaces)"
        override val charsNoSpaces = "Characters (no spaces)"
        override val paragraphs = "Paragraphs"
        override val standardPages = "Standard pages (1,800 characters)"
        override val standardPageTip = "A standard page has 1,800 characters including spaces. It's a norm used for translations and sometimes for papers, to compare text lengths regardless of font and margins."
        override val footnotes = "Footnotes"
        override val wordsInNotes = "Words in footnotes"
        override val tables = "Tables"
        override val images = "Images"
        override val includeFootnotes = "Include footnotes"
        override val note = "Counted like Word does. The page count is the app's own and may differ slightly from Word."
    }

    override val pdf = object : PdfStrings {
        override fun problem(reason: PdfProblem.Reason, pages: Int) = when (reason) {
            PdfProblem.Reason.PASSWORD ->
                "This PDF is protected with a password, and Documénté can't open such files yet. Open it in an app that asks for the password, save it without one, then try again."
            PdfProblem.Reason.DAMAGED ->
                "The file isn't a valid PDF or is damaged. If you downloaded or received it, download it again: it may not have arrived whole."
            PdfProblem.Reason.TOO_MANY_PAGES ->
                "This PDF has $pages pages, more than I can open without freezing the phone (at most ${PdfLimits.MAX_PAGES})."
            PdfProblem.Reason.CANNOT_REWRITE ->
                "This PDF is damaged inside: it can be read, but not rewritten with changes. What you drew is still here, and the original file wasn't touched."
        }
        override val pageFailed = "This page can't be shown: it is damaged or too big for the phone's memory. The other pages work normally."
        override fun preparing(page: Int, of: Int) = "Preparing the pages: $page of $of"
        override val slowToOpen = "This is taking longer than usual. You can wait, or leave with “Back”."
        override fun openFailed(error: String) = "Couldn't open the PDF: $error"
        override fun saved(name: String) = "Saved: $name"
        override fun saveFailed(error: String) = "Couldn't save: $error"
        override val editedSuffix = " (edited)"
        override val undoLast = "Undo last change"
        override val undoLastTip = "Undo the last drawing or text you added."
        override val savePdfTip = "Save the edited PDF as a new file. The original stays unchanged."
        override val hand = "Scroll"
        override val handTip = "Move: scroll and move the page without drawing on it."
        override val pen = "Pen"
        override val penTip = "Pen: draw freely with your finger, in the chosen color."
        override val marker = "Marker"
        override val markerTip = "Marker: highlight with a thick, transparent line."
        override val text = "Text"
        override val textTip = "Text: tap the page where you want to write some text."
        override val penColorNames = listOf("black", "blue", "red", "green", "yellow")
        override fun colorTip(name: String) = "Color: $name"
        override fun pageOf(page: Int, total: Int) = "Page $page of $total"
        override val deletePage = "Delete page"
        override val deletePageTip = "Removes the page from the saved PDF. The original stays unchanged."
        override val addTextTitle = "Add text"
        override val writeHere = "Type here…"
        override val add = "Add"
        override val deletePageTitle = "Delete this page?"
        override val deletePageText = "The page will be missing from the saved file. The original file stays unchanged."
        override val saveBeforeExit = "Do you want to save the PDF before you leave?"
    }

    override val files = object : FileStrings {
        override val internalStorage = "Internal storage"
        override val sdCard = "SD card"
        override val downloads = "Downloads"
        override val fileManager = "File manager"
    }

    override val backups = object : BackupStrings {
        override val title = "Backups"
        override val cannotKeepTitle = "Can't make the backup"
        override fun cannotKeepText(name: String, noSpace: Boolean) =
            if (noSpace) "There is no space left on the phone for a backup of the file “$name”. The app stopped before writing over it: the file wasn't touched, and your changes are still here.\n\n" +
                "The safest way: discard for now, free up a little space and save again. If you save anyway and there isn't enough space, the file's current version may be lost."
            else "The app can't read the file “$name”, so it can't keep its current version. It stopped before writing over it. Maybe the file was moved or deleted or, if it's in Google Drive, it needs internet.\n\n" +
                "If you save anyway and something goes wrong, the current version may be lost. If the file is new, there is nothing to lose."
        override val saveAnyway = "Save anyway"
        override val sortTip = "Backup order: by document, by date (newest or oldest first) or by size. Your choice is remembered."
        override val sortByDocument = "By document"
        override val sortNewest = "Newest first"
        override val sortOldest = "Oldest first"
        override val sortLargest = "Largest first"
        override val intro = "Before writing over a file, Documénté keeps its previous version here: " +
            "the last ${com.editordocs.app.Backups.PER_DOCUMENT} for each Word document and the last ${com.editordocs.app.Backups.PER_PDF} for each PDF. Backups stay inside the app and are deleted along with it."
        override val empty = "No backups yet. They appear here after you save over an existing file."
        override fun count(n: Int) = if (n == 1) "1 backup" else "$n backups"
        override val open = "Open"
        override val openTip = "Opens the backup in the editor so you can see what it contains. The original document isn't touched; to keep it, “Save” asks for a new location."
        override val restore = "Restore"
        override val restoreTip = "Puts the backup back in place of the original document. The document's current version is also kept here, so you can go back."
        override val saveAs = "Save as…"
        override val saveAsTip = "Saves the backup as a new file, with the name and location you choose. The original document isn't touched."
        override val deleteTip = "Permanently deletes this backup from the app. The original document isn't touched."
        override val deleteAll = "Delete all"
        override val deleteAllTip = "Permanently deletes all backups. Your documents aren't touched."
        override val oldCopyNoOriginal = "Backup from an older version of the app: the original document's location is unknown, so you can open it or save it as a new file."
        override val restoreTitle = "Restore this backup?"
        override fun restoreText(name: String, time: String) = "“$name” will be replaced with the backup from $time.\n\n" +
            "The document's current version is kept here as a backup, so you can go back."
        override val deleteTitle = "Delete this backup?"
        override fun deleteText(time: String) = "The backup from $time will be permanently deleted. The original document isn't touched."
        override val deleteAllTitle = "Delete all backups?"
        override val deleteAllText = "All backups will be permanently deleted. Your documents aren't touched."
        override fun restored(name: String) = "“$name” was restored."
        override fun restoreFailed(error: String) = "Couldn't restore: $error"
        override val restoreNoAccess = "The app is no longer allowed to write to the original document (maybe it was moved). Use “Save as…” and choose its location."
        override fun saved(name: String) = "Backup saved: $name"
        override fun saveFailed(error: String) = "Couldn't save the backup: $error"
        override fun copyBaseName(base: String, time: String) = "$base (backup $time)"
    }

    override val errors = object : ErrorStrings {
        override val fileGone = "The file no longer exists, or the app no longer has access to it."
        override val noPermission = "The app isn't allowed to use this file. Open it again with “Open”."
        override val notDocx = "The file isn't a valid Word document (.docx) or it is damaged."
        override val tooLarge = "The file is too large for the phone's memory."
        override val readWrite = "Error reading or writing the file."
        override fun unexpected(detail: String) = "Unexpected error ($detail)."
        override val cannotOpen = "The file couldn't be opened."
        override val cannotWrite = "The file couldn't be written."
        override val noSpace = "There is no space left on the phone. Free up a little and try again."
        override fun special(sort: FileSort) = when (sort) {
            FileSort.PROTECTED ->
                "This document is protected with a password, and Documénté can't open such files yet. Open it in Word or WPS, remove the password and save it, then try again."
            FileSort.DOC ->
                "This is a Word document in the old format (.doc). Open it in Word, WPS or Google Docs, save it as .docx, then open it here."
            FileSort.ODT ->
                "This is a LibreOffice document (.odt). Open it in LibreOffice, Word or Google Docs, save it as .docx, then open it here."
            FileSort.RTF ->
                "This is an RTF document. Open it in Word, WPS or LibreOffice, save it as .docx, then open it here."
            FileSort.DOTX ->
                "This is a Word template (.dotx), not a document. Open it in Word or WPS and save the new document as .docx, then open it here."
            FileSort.DOCM ->
                "This is a Word document with macros (small programs). Documénté doesn't use them. Open it in Word or WPS and save it as a plain .docx, then open it here."
            FileSort.OTHER_OFFICE ->
                "This is a spreadsheet or a presentation, not a Word document. Documénté only opens Word documents (.docx) and PDFs."
            FileSort.PDF -> "This file is actually a PDF with a changed name. Add “.pdf” at the end of its name and open it again."
            FileSort.EMPTY -> "The file is empty. Maybe it wasn't fully downloaded or copied."
            FileSort.DOCX, FileSort.UNKNOWN -> notDocx
        }
        override fun limit(reason: FileLimitException.Reason, limit: Long) = when (reason) {
            FileLimitException.Reason.FILE_TOO_LARGE ->
                "The file is larger than ${limit / MB} MB: too large to open safely on the phone."
            FileLimitException.Reason.TOO_MANY_PARTS ->
                "The document contains more than $limit internal files. It looks damaged or built to crash apps, so it wasn't opened."
            FileLimitException.Reason.PART_TOO_LARGE ->
                "A part of the document (the text or an image) would take more than ${limit / MB} MB of memory: too much for this phone."
            FileLimitException.Reason.TOTAL_TOO_LARGE ->
                "The document would take more than ${limit / MB} MB of memory: too much for this phone."
            FileLimitException.Reason.SUSPICIOUS_COMPRESSION ->
                "The document looks built to fill the phone's memory (a “zip bomb”: it unpacks to hundreds of times its size). It wasn't opened, for safety."
        }
        override fun saveNoSpace(failure: SafeSave.Failure) = "there is no space left on the phone. " + when (failure) {
            SafeSave.Failure.NOT_TOUCHED -> "The file wasn't touched, and your changes are still here: free up a little space and save again."
            SafeSave.Failure.RESTORED -> "The previous version was put back, and your changes are still here: free up a little space and save again."
            SafeSave.Failure.NOT_RESTORED ->
                "The file was left half written; you'll find its previous version in Backups (on the home screen). Your changes are still here: free up a little space and save again."
            SafeSave.Failure.NEW_FILE_BAD -> "The new file was left half written. Your changes are still here: free up a little space and save again."
            SafeSave.Failure.NO_BACKUP ->
                "The file was left half written, and its previous version has no backup. Your changes are still here: free up a little space and save again."
        }
        override fun saveCheck(failure: SafeSave.Failure) = when (failure) {
            SafeSave.Failure.NOT_TOUCHED ->
                "the file couldn't be prepared correctly. The file on your phone wasn't touched, and your changes are still here."
            SafeSave.Failure.RESTORED ->
                "the file didn't come out identical, so the previous version was put back. Your changes are still here: try again or use “Save as…”."
            SafeSave.Failure.NOT_RESTORED ->
                "the file didn't come out identical and the previous version couldn't be put back. You'll find it in Backups (on the home screen). Your changes are still here: use “Save as…”."
            SafeSave.Failure.NEW_FILE_BAD ->
                "the new file didn't come out identical. Your changes are still here: try again or choose another location."
            SafeSave.Failure.NO_BACKUP ->
                "the file didn't come out identical, and its previous version has no backup. Your changes are still here: use “Save as…” and choose another location."
        }
    }

    override val guideTitle = "User guide"

    override val guide = listOf(
        GuideSection(
            "In short",
            listOf(
                "Documénté opens and edits Word documents (.docx) and PDF files, right on your phone.",
                "• New document: an empty Word document, ready for writing.",
                "• Open: pick a .docx or .pdf file from your phone.",
                "• Recent: the files you opened last, with where they are (e.g. “Internal storage › Download”).",
                "Tip: press and hold any button or any menu option to see what it does. The box stays until you tap somewhere else.",
            ),
        ),
        GuideSection(
            "Home screen",
            listOf(
                "• Tap a file under Recent to open it again.",
                "• Next to each file you see where it is, when you last opened it and its size. A very long name is cut in the middle, so you can see how it ends.",
                "• ⋮ next to a file → “Remove from list” (the file isn't deleted from your phone). If you tapped it by mistake, tap “Undo” in the message at the bottom.",
                "• “Backups” (right of the Recent heading): the previous versions of documents you overwrote.",
                "• Below the Recent heading: ⇅ picks the order (last opened, name A–Z or Z–A, type, location), and “All / Word / PDF” shows only one kind of file. Your choice is remembered.",
                "• If a file can't be opened (moved, deleted or, for Google Drive, no internet), the app tells you, and you can try again or remove it from the list.",
                "• ⓘ → About: version, contact and support. ? → this guide.",
                "• The language button (文A) changes the app's language: Romanian or English. The change shows right away and is remembered next time.",
                "• “Back” asks whether you want to exit; if you do, the app closes completely.",
                "You can also open files from other apps (WhatsApp, Gmail, a file manager): “Open with” → Documénté.",
            ),
        ),
        GuideSection(
            "Word documents: editing text",
            listOf(
                "The document is shown on pages, like in Word, with footnotes at the bottom of each page.",
                "• Tap a paragraph to type in it. The cursor appears where you tapped and the page stays put; it only moves up as much as needed so the keyboard doesn't cover the line you're typing on. The formatting bar appears above the keyboard.",
                "• Enter splits the paragraph in two; deleting at the start of a paragraph joins it with the one before.",
                "• ✓ (Done), on the right of the bar, finishes editing and hides the keyboard. So does “Back”.",
                "• You edit one paragraph at a time; a selection can't span two paragraphs.",
                "• ↶ Undo and ↷ Redo are at the top, in the document bar.",
                "• Word comments: the commented text is coloured. Tap it and a panel opens at the bottom with the author, the date, the comment and the replies. From there, “Edit the text” takes you to typing.",
                "• Comments can only be read: in the file they stay exactly as they were, in their place. If you delete the text of a comment, a message tells you and you can undo.",
                "• Pinch with two fingers to zoom the document in or out. ⋮ → “Normal zoom” brings it back to its usual size.",
            ),
        ),
        GuideSection(
            "Word documents: the formatting bar",
            listOf(
                "Main row:",
                "• B, I, U: bold, italic, underline.",
                "• A: letter color. The bucket: highlight (colored background, like a marker).",
                "• Tт: opens the TEXT row (style, font, size, strikethrough, superscript, subscript).",
                "• ≡: opens the PARAGRAPH row (alignment, lists, indentation, spacing, page break).",
                "• Note¹: adds a footnote at the cursor.",
                "Select the text before tapping a button; with no selection, the formatting applies to what you type next.",
                "## Styles",
                "The paragraph style (Normal, Heading 1, Heading 2…) is chosen from the TEXT row. Headings are the ones Word uses for its table of contents.",
                "## Footnotes",
                "• Numbers are set and updated automatically.",
                "• Tap a note's number in the text to jump to it, and the number at the note to jump back.",
                "• To delete a note, delete its number from the text.",
            ),
        ),
        GuideSection(
            "Find and replace",
            listOf(
                "⋮ → “Find and replace”.",
                "• Results are colored: all in yellow, the current one in orange. ↑ ↓ move between them.",
                "• It also searches tables and footnotes.",
                "• Aa: uppercase and lowercase matter. ă = a: search ignoring diacritics. Whole word: whole words only.",
                "• “Replace” shows the field for the new text: “Replace” changes the current result, “All” changes them all.",
                "• The new text keeps the old text's formatting. A single ↶ undoes all replacements made with “All”.",
            ),
        ),
        GuideSection(
            "Statistics",
            listOf(
                "⋮ → “Statistics”: pages, words, characters (with and without spaces), paragraphs, footnotes, tables and images.",
                "• Counting is done the way Word does it.",
                "• “Include footnotes” adds or removes the footnote text from the count.",
                "• Standard page = 1,800 characters including spaces (a norm used to compare text lengths).",
                "• The page count is the app's own and may differ slightly from Word's.",
            ),
        ),
        GuideSection(
            "File details",
            listOf(
                "⋮ → “File details”: the title, author, keywords, dates, who changed it last, company, app and the properties you added in Word.",
                "• Tap a field to change it. For dates you can pick the day from a calendar.",
                "• “Done” or “Back” keeps the changes; “Undo” in the editor brings the old ones back.",
                "• They reach the file when you save the document and stay exactly like that: the app never changes them by itself, not the author and not the dates.",
                "• After “Save as…” there is also a “Details” button, in case you want to fill something in for the new file.",
            ),
        ),
        GuideSection(
            "Update table of contents",
            listOf(
                "⋮ → “Update table of contents” puts on each line of the table of contents the page where its heading is now.",
                "• It works both with Word's automatic table of contents and with one typed by hand (lines “Heading → tab → number”).",
                "• The heading must appear in the document the same as in the table of contents (case and punctuation don't matter).",
                "• It also works for headings on two lines, like “CHAPTER I” followed by “Theoretical framework…”.",
                "• Lines whose headings I can't find stay unchanged; at the end I show you their list.",
                "• A single ↶ undoes all the changes.",
                "• Pages are calculated by the app and may differ slightly from Word.",
            ),
        ),
        GuideSection(
            "Saving, backups and drafts",
            listOf(
                "• 💾 Save writes over the open file. First it asks whether to overwrite the original or save it as a copy.",
                "• The “Don't ask again for this document” checkbox stops the question until you close the document.",
                "• ⋮ → “Save as…” creates a new file, with the name and location you choose.",
                "• Backups: before writing over a file (also with “Save as…” or a PDF, if you choose an existing file), the app keeps its previous version: the last 10 for each Word document and the last 3 for each PDF. PDFs have their own separate space, so they never push out the backups of Word documents. Find them on the home screen under “Backups”, where you can open, save as a new file, restore or delete them. With ⇅ you sort them by document, by date (newest or oldest first) or by size.",
                "• Verified saving: the document is first written inside the app and checked, then copied over the file, which is read back to make sure it came out identical. If something goes wrong, the previous version is put back and your changes stay in the app.",
                "• Automatic draft: every few seconds while you type (in large documents, at least once a minute) and when you leave the app, a draft is kept, one for each document. If the phone closes the app before you save, the next time it starts it asks whether you want to recover your changes.",
                "• At the top, under the name, you see the status: “Unsaved changes”, “Saving…” or “Saved ✓”.",
                "• Saving changes only the edited paragraphs; the rest of the document stays exactly as in the original.",
            ),
        ),
        GuideSection(
            "Export as PDF",
            listOf(
                "⋮ → “Export as PDF” creates a PDF from the document, with A4 pages, margins, footnotes and page numbers.",
                "The table of contents gets its dots and right-aligned numbers, like in Word, and a table's heading row is never left alone at the bottom of a page.",
                "If a picture can't be shown or shows only in part (some EMF or WMF drawings), you find out before exporting. A box with a short text takes the place of missing ones.",
                "The Word document stays unchanged.",
            ),
        ),
        GuideSection(
            "PDF files",
            listOf(
                "The tools are at the bottom:",
                "• ✋ Move: scroll and move the page without drawing.",
                "• Pen: draw freely with your finger.",
                "• Marker: highlight with a thick, transparent line.",
                "• Tт Text: tap the page where you want to write some text.",
                "• The colored dots pick the color of the pen, marker and text.",
                "• The bin next to each page removes that page from the PDF.",
                "• ↶ undoes the last drawing or text.",
                "• 💾 saves a new PDF (“… (edited).pdf”); the original stays unchanged.",
                "• Pinch with two fingers to zoom the page; with Move selected, you can move it in every direction.",
                "Text that is already in the PDF can't be changed, only added to or covered.",
            ),
        ),
        GuideSection(
            "What isn't possible (yet)",
            listOf(
                "• Images, tables (their structure), the automatic table of contents and the page header/footer are kept and shown, but can't be changed. Text inside table cells can be edited.",
                "• .doc files (Word 97-2003), .odt, .rtf, .dotx templates and .docm documents with macros can't be opened; save them as .docx first. If you pick one, the app tells you what it is and what you can do.",
                "• Password-protected Word documents and PDFs can't be opened.",
                "• PDFs with more than 5,000 pages and files over 300 MB aren't opened, so they don't freeze the phone. One damaged page doesn't stop the others.",
            ),
        ),
        GuideSection(
            "Privacy",
            listOf(
                "The app has no internet access: your files don't go anywhere.",
                "The draft and the backups are kept in the app's internal storage and are deleted along with it.",
                "The phone's automatic backup (Google) keeps only the settings: the language and the list order. Documents, the draft, the backups and the Recent list are not backed up and are not moved to a new phone.",
                "Very large or “poisoned” files (made to fill the phone's memory) aren't opened: the app tells you why instead of freezing.",
                "If the app stops because of an error, it shows you the report the next time it starts; you can copy it and send it by email (About → Send an email).",
            ),
        ),
    )
}
