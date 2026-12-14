package com.editordocs.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Un capitol din ghid: titlu și rânduri. Un rând care începe cu „• ” e o bulină; cu „## ” e un subtitlu. */
private class GuideSection(val title: String, val lines: List<String>)

private val Guide = listOf(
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
            "• ⋮ de lângă fișier → „Scoate din listă” (fișierul nu se șterge din telefon).",
            "• Dacă un fișier a fost mutat sau șters, aplicația îți spune și îl scoate din listă.",
            "• ⓘ → Despre: versiunea, contact și susținere. ? → acest ghid.",
            "• Atinge logo-ul ca să vezi paginile aplicației pe Instagram, Facebook, TikTok, YouTube și site-ul (vor fi active în curând).",
            "• „Înapoi” te întreabă dacă vrei să ieși; dacă da, aplicația se închide complet.",
            "Poți deschide fișiere și din alte aplicații (WhatsApp, Gmail, manager de fișiere): „Deschide cu” → Documénté.",
        ),
    ),
    GuideSection(
        "Documente Word: editarea textului",
        listOf(
            "Documentul apare pe pagini, ca în Word, cu notele de subsol jos pe fiecare pagină.",
            "• Atinge un paragraf ca să scrii în el. Apare tastatura și, deasupra ei, bara de formatare.",
            "• Enter împarte paragraful în două; ștergerea de la începutul unui paragraf îl unește cu cel de dinainte.",
            "• ✓ (Gata), în dreapta barei, termină editarea și ascunde tastatura. La fel și „Înapoi”.",
            "• Se editează un paragraf pe rând; selecția nu poate trece dintr-un paragraf în altul.",
            "• ↶ Anulează și ↷ Refă sunt sus, în bara documentului.",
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
            "• Copie de siguranță: înainte de prima suprascriere, aplicația păstrează intern o copie a originalului (ultimele 10).",
            "• Ciornă automată: la câteva secunde după fiecare modificare, aplicația ține o ciornă. Dacă telefonul închide aplicația înainte să salvezi, la următoarea pornire te întreabă dacă vrei să recuperezi modificările.",
            "• Sus, sub nume, vezi starea: „Modificări nesalvate”, „Se salvează…” sau „Salvat ✓”.",
            "• Salvarea schimbă doar paragrafele modificate; restul documentului rămâne exact ca în original.",
        ),
    ),
    GuideSection(
        "Export ca PDF",
        listOf(
            "⋮ → „Exportă ca PDF” creează un PDF din document, cu pagini A4, margini, note de subsol și numere de pagină.",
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
            "• Fișierele .doc vechi (Word 97-2003) nu se pot deschide; salvează-le întâi ca .docx.",
            "• PDF-urile protejate cu parolă nu se pot deschide.",
        ),
    ),
    GuideSection(
        "Confidențialitate",
        listOf(
            "Aplicația nu are acces la internet: fișierele tale nu pleacă nicăieri.",
            "Ciorna și copiile de siguranță stau în memoria internă a aplicației și se șterg odată cu ea.",
            "Dacă aplicația se oprește din cauza unei erori, la pornire îți arată raportul; îl poți copia și trimite pe e-mail (Despre → Trimite un e-mail).",
        ),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val open = remember { mutableStateListOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ghid de utilizare") },
                navigationIcon = {
                    Tip("Înapoi") {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Înapoi") }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(Guide) { i, section ->
                val expanded = i in open
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { if (expanded) open.remove(i) else open.add(i) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                    }
                    AnimatedVisibility(expanded) {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            section.lines.forEach { line -> GuideLine(line) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideLine(line: String) {
    when {
        line.startsWith("## ") -> Text(
            line.removePrefix("## "),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp),
        )
        line.startsWith("• ") -> Row {
            Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(line.removePrefix("• "), style = MaterialTheme.typography.bodyMedium)
        }
        else -> Text(line, style = MaterialTheme.typography.bodyMedium)
    }
}
