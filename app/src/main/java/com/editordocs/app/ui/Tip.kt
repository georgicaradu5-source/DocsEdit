package com.editordocs.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Când ții apăsat pe [content], apare o căsuță mică cu [text] (nu o fereastră).
 * Căsuța rămâne până atingi în altă parte; dacă textul e lung, se poate derula.
 * Pentru textele de mai jos (Tips) se arată descrierea lungă.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tip(text: String, content: @Composable () -> Unit) {
    val full = Tips[text] ?: text
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Box(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
                    Text(full)
                }
            }
        },
        state = rememberTooltipState(isPersistent = true),
    ) {
        content()
    }
}

/**
 * O opțiune dintr-un meniu derulant care, la apăsare lungă, arată căsuța cu explicația [tip]
 * (sau descrierea lungă din [Tips], dacă [tip] e un nume scurt de acolo).
 * Apăsarea scurtă alege opțiunea, ca înainte.
 */
@Composable
fun TipMenuItem(
    text: @Composable () -> Unit,
    tip: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Tip(tip) {
        DropdownMenuItem(text = text, onClick = onClick, enabled = enabled, leadingIcon = leadingIcon)
    }
}

/** Descrierile mai lungi, după numele scurt al butonului. */
private val Tips = mapOf(
    // Editorul de documente – bara de sus
    "Înapoi" to "Înapoi. Dacă ai modificări nesalvate, te întreb înainte dacă vrei să le salvezi.",
    "Anulează" to "Anulează ultima modificare. Poți apăsa de mai multe ori.",
    "Refă" to "Refă modificarea pe care tocmai ai anulat-o.",
    "Salvează" to "Salvează documentul. Dacă e fișierul original, te întreb înainte să-l suprascriu (sau îl poți salva ca altă copie).",
    // Bara de formatare
    "Îngroșat" to "Îngroșat (bold): litere mai groase. Selectează textul înainte, sau apasă și apoi scrie.",
    "Cursiv" to "Cursiv (italic): litere înclinate.",
    "Subliniat" to "Subliniat: o linie sub text.",
    "Tăiat" to "Tăiat: o linie peste text.",
    "Exponent" to "Exponent: text mic, ridicat (ca la m²).",
    "Indice" to "Indice: text mic, coborât (ca la H₂O).",
    "Culoare text" to "Culoarea literelor pentru textul selectat.",
    "Evidențiere" to "Evidențiere: culoare de fundal pentru textul selectat, ca un marker. „Fără” o scoate.",
    "Text: stil, font, mărime" to "Arată sau ascunde rândul cu stilul paragrafului (Normal, Titlu 1…), fontul, mărimea literelor, tăiat, exponent și indice.",
    "Paragraf: aliniere, liste, spațiere" to "Arată sau ascunde rândul cu alinierea, listele, retragerea, spațierea dintre rânduri și „Pagină nouă”.",
    "Notă de subsol" to "Adaugă o notă de subsol unde e cursorul. Numărul se pune singur, iar nota apare jos, pe pagina ei.",
    "Gata" to "Gata: termini editarea paragrafului și ascunzi tastatura.",
    "Stil" to "Stilul paragrafului: Normal, Titlu 1, Titlu 2… Titlurile sunt cele care apar în cuprins.",
    "Font" to "Fontul literelor (de exemplu Times New Roman).",
    "Mărime" to "Mărimea literelor, în puncte. 12 e mărimea obișnuită pentru text.",
    "Aliniere la stânga" to "Aliniere la stânga.",
    "Centrat" to "Centrat: textul la mijlocul rândului (bun pentru titluri).",
    "Aliniere la dreapta" to "Aliniere la dreapta.",
    "Aliniere stânga-dreapta" to "Stânga-dreapta (justify): rândurile se întind pe toată lățimea, ca în cărți.",
    "Listă cu buline" to "Listă cu buline (•). Apasă din nou ca să scoți paragraful din listă.",
    "Listă numerotată" to "Listă numerotată (1., 2., 3.). Apasă din nou ca să scoți paragraful din listă.",
    "Micșorează retragerea" to "Mută paragraful mai spre stânga. Într-o listă, urcă un nivel.",
    "Mărește retragerea" to "Mută paragraful mai spre dreapta. Într-o listă, coboară un nivel (sub-punct).",
    "Spațiere între rânduri" to "Distanța dintre rândurile paragrafului: 1,0 · 1,15 · 1,5 · 2,0…",
    "Pagină nouă" to "Paragraful începe mereu pe o pagină nouă (de exemplu la un capitol nou).",
    "Pagină standard" to "Pagina standard are 1.800 de caractere cu spații. E o normă folosită la traduceri și uneori la lucrări, ca să compari lungimea textelor indiferent de font și margini.",
    "Mai multe" to "Mai multe: Caută și înlocuiește, Statistici, Salvează ca…, zoom normal, Exportă ca PDF.",
    // Caută și înlocuiește
    "Rezultatul anterior" to "Rezultatul anterior.",
    "Rezultatul următor" to "Rezultatul următor.",
    "Închide căutarea" to "Închide căutarea.",
    "Înlocuiește (arată)" to "Arată câmpul pentru textul cu care înlocuiești.",
    "Aa" to "Aa: ține cont de literele mari și mici („Leasing” nu mai găsește „leasing”).",
    "ă = a" to "ă = a: caută fără diacritice („operatiuni” găsește și „operațiuni”).",
    "Cuvânt întreg" to "Doar cuvinte întregi („lea” nu mai găsește „leasing”).",
    "Înlocuiește rezultatul" to "Înlocuiește doar rezultatul curent (portocaliu) și treci la următorul.",
    "Înlocuiește tot" to "Înlocuiește toate rezultatele. Le poți anula pe toate cu un singur ↶.",
    // PDF
    "Derulează" to "Mută: derulezi și miști pagina fără să desenezi pe ea.",
    "Creion" to "Creion: desenezi liber cu degetul, în culoarea aleasă.",
    "Marker" to "Marker: evidențiezi cu o linie groasă și transparentă.",
    "Text" to "Text: atinge pagina unde vrei să scrii un text.",
    "Anulează ultima modificare" to "Anulează ultimul desen sau text adăugat.",
    "Salvează PDF" to "Salvează PDF-ul modificat ca fișier nou. Originalul rămâne neschimbat.",
    "Șterge pagina" to "Scoate pagina din PDF-ul salvat. Originalul rămâne neschimbat.",
    // Ecranul principal
    "Deschide ghidul" to "Deschide ghidul: cum funcționează fiecare parte a aplicației, pe capitole.",
    "Trimite un e-mail" to "Deschide aplicația ta de e-mail cu adresa, subiectul și detaliile telefonului deja completate. Dacă ai mai multe aplicații de e-mail și niciuna aleasă ca implicită, telefonul te întreabă cu care. Tu scrii doar mesajul.",
    "Fă-mi cinste cu o cafea" to "Deschide aplicația Revolut la pagina autorului (revolut.me/georgidmm), unde poți trimite o sumă oricât de mică. Dacă nu ai Revolut, te întreb dacă vrei să-l instalezi sau să deschizi pagina în browser. Mulțumesc!",
    "Ghid de utilizare" to "Ghid de utilizare: cum funcționează fiecare parte a aplicației.",
    "Despre aplicație" to "Despre aplicație: versiunea, contact pentru sugestii și susținere.",
    "Scoate din listă" to "Scoate fișierul doar din lista de recente. Fișierul în sine rămâne neatins pe telefon.",
    // Meniul ⋮ din editorul de documente
    "Caută și înlocuiește" to "Caută un cuvânt sau o expresie în tot documentul (inclusiv în note și tabele) și, dacă vrei, o înlocuiești cu altceva.",
    "Actualizează cuprinsul" to "Recalculează numerele de pagină din cuprins după paginarea de acum. Titlurile pe care nu le găsesc în text rămân neschimbate.",
    "Statistici" to "Numără paginile, cuvintele, caracterele (cu și fără spații), paragrafele și rândurile, ca în Word.",
    "Salvează ca…" to "Salvează documentul ca fișier nou, cu numele și în locul pe care le alegi. Originalul rămâne neschimbat.",
    "Zoom normal" to "Readuce pagina la mărimea obișnuită, după ce ai mărit sau micșorat cu două degete.",
    "Exportă ca PDF" to "Creează un PDF cu documentul, așezat pe pagini ca aici. Documentul Word rămâne neschimbat.",
    "Logo" to "Atinge logo-ul ca să vezi paginile aplicației pe Instagram, Facebook, TikTok, YouTube și site-ul. Atinge-l din nou ca să le ascunzi.",
    "Opțiuni" to "Opțiuni pentru acest fișier (de exemplu, scoate-l din listă).",
)
