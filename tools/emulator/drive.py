"""
Folosește aplicația pe un telefon virtual, ca un om: deschide, scrie, salvează, exportă, schimbă limba, și face capturi.
Găsește butoanele după textele din i18n, deci nu trebuie schimbat când se schimbă un text.

    python3 tools/emulator/drive.py <aplicația.apk> <dosar pentru capturi>

Un pas picat nu le oprește pe celelalte; la sfârșit, codul de ieșire e 1 dacă a picat vreunul.
"""
import contextlib
import io
import os
import re
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET
import zipfile
from random import Random

import probe_docs

PKG = "com.editordocs.app"
HERE = os.path.dirname(os.path.abspath(__file__))
DOWNLOADS = "/sdcard/Download"
DOC = "Raport gradina.docx"
LONG = "Cerere pentru aprobarea lucrarilor din gradina cartierului varianta finala corectata 3.docx"
PDF = "Factura.pdf"
GONE = "Lista plante.docx"
HEAVY = "Lucrare lunga.docx"
FILLER = "/data/local/tmp/umplutura"

out_dir = "capturi"
lang = "ro"
shots = 0
failed = []


# ---------- Telefonul ----------

def adb(*args, timeout=60, binary=False):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    return r.stdout if binary else r.stdout.decode("utf-8", "replace")


def sh(cmd, timeout=60):
    return adb("shell", cmd, timeout=timeout)


class Node:
    def __init__(self, e):
        self.text, self.desc = e.get("text") or "", e.get("content-desc") or ""
        self.enabled, self.pkg, self.cls = e.get("enabled") == "true", e.get("package") or "", e.get("class") or ""
        self.box = tuple(map(int, re.findall(r"-?\d+", e.get("bounds") or "[0,0][0,0]")))

    @property
    def center(self):
        return (self.box[0] + self.box[2]) // 2, (self.box[1] + self.box[3]) // 2


def screen():
    """Ce e pe ecran acum. Cât se mișcă ceva, telefonul refuză să spună: încercăm din nou."""
    for _ in range(6):
        raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        end = raw.rfind("</hierarchy>")
        if end > 0:
            try:
                return [Node(e) for e in ET.fromstring(raw[raw.index("<?xml"):end + 12]).iter("node")]
            except ET.ParseError:
                pass
        time.sleep(0.7)
    return []


def find(label, exact=True, nodes=None):
    for n in nodes if nodes is not None else screen():
        for t in (n.text, n.desc):
            if (t == label) if exact else (label.lower() in t.lower()):
                return n
    return None


def wait(label, seconds=20, exact=True):
    end = time.time() + seconds
    while True:
        n = find(label, exact)
        if n:
            return n
        if time.time() > end:
            raise AssertionError(f"nu apare „{label}”; pe ecran: {visible()}")
        time.sleep(0.5)


def visible():
    return [t for n in screen() for t in (n.text, n.desc) if t][:40]


def tap(target, seconds=20, exact=True):
    n = target if isinstance(target, Node) else wait(target, seconds, exact)
    sh("input tap %d %d" % n.center)
    time.sleep(0.8)
    return n


def back():
    sh("input keyevent KEYCODE_BACK")
    time.sleep(1)


def shot(name):
    global shots
    shots += 1
    time.sleep(0.6)
    with open(f"{out_dir}/{shots:02d}-{name}.png", "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binary=True))


# ---------- Textele aplicației ----------

def strings(code):
    """„secțiune.nume” -> text, citite din RoStrings.kt / EnStrings.kt."""
    path = f"{HERE}/../../app/src/main/java/com/editordocs/app/i18n/{code}Strings.kt"
    found, section = {}, ""
    for line in open(path, encoding="utf-8"):
        m = re.match(r"    override val (\w+) = object", line)
        if m:
            section = m.group(1)
        m = re.match(r'        override val (\w+) = "((?:[^"\\]|\\.)*)"\s*$', line)
        if m:
            found[f"{section}.{m.group(1)}"] = m.group(2).replace('\\"', '"').replace("\\n", "\n")
    return found


TEXTS = {"ro": strings("Ro"), "en": strings("En")}


def t(key):
    return TEXTS[lang][key]


# ---------- Pașii ----------

def step(name):
    def wrap(fn):
        print(f"→ {name}", flush=True)
        try:
            fn()
            print("   ok", flush=True)
        except Exception as e:  # noqa: BLE001 - orice ar fi, mergem mai departe
            failed.append(name)
            print(f"   A PICAT: {e}", flush=True)
            if not isinstance(e, AssertionError):
                traceback.print_exc()
            shot("PICAT-" + re.sub(r"[^a-z]+", "-", name.lower()))
        return fn
    return wrap


def start_app():
    sh(f"am start -W -n {PKG}/.MainActivity")


def home():
    """Înapoi la ecranul principal, orice ar fi pe ecran."""
    sh(f"am force-stop {PKG}")
    start_app()
    seen = 0
    for _ in range(20):
        nodes = screen()
        # O ciornă sau o eroare rămasă de la un pas picat: întrebarea acoperă ecranul principal.
        # (Închiderile neașteptate le numără ultimul pas, din jurnalul telefonului.)
        over = find(t("main.discardChanges"), nodes=nodes) or find(t("main.crashTitle"), nodes=nodes) and find(t("common.close"), nodes=nodes)
        if over:
            tap(over)
            seen = 0
        elif find(TEXTS["ro"]["home.newDocument"], nodes=nodes) or find(TEXTS["en"]["home.newDocument"], nodes=nodes):
            seen += 1
            if seen == 2:  # de două ori la rând: întrebarea poate apărea la o clipă după ecran
                return
        time.sleep(0.5)
    raise AssertionError(f"nu apare ecranul principal: {visible()}")


def set_lang(code):
    global lang
    button = next((n for n in screen() if "App language" in n.desc), None)
    assert button, f"nu găsesc butonul de limbă: {visible()}"
    tap(button)
    tap({"ro": "Română", "en": "English"}[code])
    lang = code
    wait(t("home.newDocument"))


def pick(name):
    """Alege fișierul în selectorul telefonului."""
    for i in range(4):
        time.sleep(1.2)
        for down in range(3 if i else 1):  # întâi ce se vede; apoi și mai jos, sub marginea ecranului
            if down:
                sh("input swipe 540 1700 540 900 400")
                time.sleep(0.8)
            n = find(name)
            if n:
                return tap(n)
        roots = find("Show roots")
        if roots:
            tap(roots)
            place = [n for n in screen() if n.text == "Downloads"]
            if place:
                tap(place[-1])
    raise AssertionError(f"nu găsesc „{name}” în selector: {visible()}")


def open_file(name):
    tap(t("home.open"))
    pick(name)


def open_from_files(name):
    """Deschide fișierul din aplicația Fișiere a telefonului, cu Documénté deja pornit."""
    sh("am start -W -a android.intent.action.VIEW_DOWNLOADS")
    pick(name)
    time.sleep(2)
    once = find("Just once", nodes=screen())  # dacă telefonul întreabă cu ce aplicație
    if once:
        app = find("Documénté")
        if app:
            tap(app)
        once = find("Just once")
        if once:
            tap(once)


def write(paragraph, text):
    """Scrie într-un paragraf și lasă tastatura deschisă."""
    n = wait(paragraph, 40, exact=False)
    sh("input tap %d %d" % (n.box[0] + 120, n.box[1] + 30))
    time.sleep(3)
    sh(f"input text {text}")
    wait(text, exact=False)


def wait_saved():
    """„Salvat ✓” stă pe ecran doar 2,5 secunde și îl putem rata; dacă a salvat sau nu spune fișierul, verificat după."""
    end = time.time() + 30
    while time.time() < end:
        nodes = screen()
        busy = find(t("common.unsavedState"), nodes=nodes) or find(t("common.savingState"), nodes=nodes)
        if find(t("editor.more"), nodes=nodes) and not busy:
            return
        time.sleep(0.5)
    raise AssertionError(f"nu s-a salvat: {visible()}")


def pull(name):
    """Fișierul de pe telefon, cum e acum."""
    tmp = f"/tmp/{os.getpid()}-luat"
    r = subprocess.run(["adb", "pull", f"{DOWNLOADS}/{name}", tmp], capture_output=True, text=True, timeout=60)
    assert r.returncode == 0, f"nu pot lua {name}: {r.stdout}{r.stderr}; sunt: {sh('ls -l ' + DOWNLOADS)}"
    with open(tmp, "rb") as f:
        data = f.read()
    os.remove(tmp)
    return data


def push(name, data):
    tmp = f"/tmp/{os.getpid()}-proba"
    with open(tmp, "wb") as f:
        f.write(data)
    adb("push", tmp, f"{DOWNLOADS}/{name}")
    os.remove(tmp)


def scan():
    """Telefonul află ce fișiere s-au schimbat în Descărcări."""
    sh("content call --method scan_volume --uri content://media --arg external_primary")


@contextlib.contextmanager
def borrowed(name, data):
    """Pune fișierul pe telefon, îl deschide în aplicație și îl ia înapoi la sfârșit."""
    push(name, data)
    scan()
    try:
        home()
        open_file(name)
        yield
    finally:
        sh(f"rm '{DOWNLOADS}/{name}'")
        scan()


def written():
    """Câți octeți a scris aplicația pe disc de când a pornit (telefonul virtual ne lasă să întrebăm)."""
    return int(re.search(r"write_bytes: (\d+)", sh(f"su 0 cat /proc/$(pidof {PKG})/io")).group(1))


def draft_log():
    """Ce spune aplicația despre fiecare ciornă scrisă."""
    return re.findall(r"ciornă: .*", sh("logcat -d -s Documente"))


def save_over(name):
    """În selectorul de salvare: alege fișierul care există deja și confirmă că scrii peste el."""
    pick(name)
    tap(next((n for n in screen() if n.text.upper() == "SAVE"), "SAVE"))
    time.sleep(1)
    yes = next((n for n in screen() if n.text.upper() == "OK"), None)
    assert yes, f"telefonul nu întreabă dacă scrii peste „{name}”: {visible()}"
    tap(yes)


def kept_copies():
    """Copiile de siguranță din aplicație: [(numele fișierului copiei, conținutul)], cele mai noi primele."""
    folder = f"/data/data/{PKG}/files/copii_de_siguranta"
    names = [n for n in sh(f"su 0 ls -t {folder}").split() if n.endswith((".docx", ".pdf"))]
    return [(n, adb("exec-out", f"su 0 cat {folder}/{n}", binary=True)) for n in names]


def until(what, ok, seconds=40):
    end = time.time() + seconds
    while not ok():
        assert time.time() < end, f"{what}; pe ecran: {visible()}; jurnal: {sh('logcat -d -v brief -s Documente')[-1500:]}"
        time.sleep(1)


def words(data):
    """Textul unui document Word; gol dacă fișierul e scris doar pe jumătate."""
    try:
        return re.sub("<[^>]+>", "", zipfile.ZipFile(io.BytesIO(data)).read("word/document.xml").decode("utf-8"))
    except (zipfile.BadZipFile, KeyError):
        return ""


def room():
    """Câți MB mai sunt liberi pe telefon."""
    return int(sh("df -k /data").strip().splitlines()[-1].split()[3]) // 1024


def fill(leave):
    """Umple memoria până rămân [leave] MB. Când vede că nu mai e loc, telefonul golește memoria temporară a aplicațiilor: umplem din nou."""
    calm, tries = 0, 0
    while calm < 8:
        extra = room() - leave
        if extra > 1:
            assert tries < 30, f"nu pot umple memoria: mai sunt liberi {room()} MB"
            sh(f"su 0 fallocate -l {extra}M {FILLER}-{time.time():.0f}", timeout=300)
            calm, tries = 0, tries + 1
        else:
            calm += 1
        time.sleep(1.5)


def look(**kw):
    """Cum arată telefonul: temă, mărimea textului, lățimea în dp."""
    if "dark" in kw:
        sh(f"cmd uimode night {'yes' if kw['dark'] else 'no'}")
    if "font" in kw:
        sh(f"settings put system font_scale {kw['font']}")
    if "width" in kw:
        sh(f"wm density {round(1080 * 160 / kw['width'])}")
    time.sleep(2)


def prepare(apk):
    print(adb("install", "-r", apk, timeout=180).strip(), flush=True)
    sh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0")
    sh("settings put secure show_ime_with_hard_keyboard 1; svc power stayon true")
    sh("wm size 1080x2340")
    look(width=411, dark=False, font=1.0)
    push(DOC, probe_docs.docx())
    push(LONG, probe_docs.docx())
    push(PDF, probe_docs.pdf())
    scan()
    sh("logcat -b crash -c")


def main():
    @step("pornește")
    def _():
        start_app()
        time.sleep(4)
        home()
        set_lang("ro")
        shot("acasa-gol")

    @step("deschide un document")
    def _():
        open_file(DOC)
        wait("Primul paragraf", 40, exact=False)
        time.sleep(2)
        shot("document")

    @step("citește un comentariu")
    def _():
        n = wait("Pentru pomi s-au cheltuit", exact=False)
        spot = n.box[0] + (n.box[2] - n.box[0]) * 63 // 100, n.box[1] + 30  # pe „două mii de lei”
        sh("input tap %d %d" % spot)
        wait("Ana Exemplu")
        wait("1 dec. 2026, 10:30", exact=False)
        shot("comentariu")
        tap(t("editor.editCommentedText"))
        time.sleep(2)
        assert not find("Ana Exemplu"), "panoul nu s-a închis"
        back()  # închide tastatura
        back()  # închide editarea
        assert find("Primul paragraf", exact=False), "am ieșit din document"

    @step("scrie într-un paragraf")
    def _():
        n = wait("Primul paragraf", exact=False)
        sh("input tap %d %d" % (n.box[0] + 120, n.box[1] + 30))
        time.sleep(3)
        sh("input text PROBA")
        wait(t("common.unsavedState"))
        wait("PROBA", exact=False)
        shot("scris")

    @step("salvează peste original")
    def _():
        before = zipfile.ZipFile(io.BytesIO(probe_docs.docx()))
        tap(t("common.save"))
        tap(t("editor.overwrite"))
        wait_saved()
        after = zipfile.ZipFile(io.BytesIO(pull(DOC)))
        xml = after.read("word/document.xml").decode("utf-8")
        assert "PROBA" in xml, "textul scris nu e în fișier"
        for tag in ("commentRangeStart", "commentReference", "footnoteReference", "w:tblHeader"):
            assert xml.count(tag) == before.read("word/document.xml").decode("utf-8").count(tag), f"s-a pierdut {tag}"
        for part in before.namelist():
            if part != "word/document.xml":
                assert after.read(part) == before.read(part), f"s-a schimbat {part}"
        shot("salvat")

    @step("detalii fișier")
    def _():
        before = zipfile.ZipFile(io.BytesIO(pull(DOC)))
        tap(t("editor.more"))
        tap(t("details.title"))
        wait("Ana Exemplu")
        shot("detalii")
        sh("input swipe 500 1900 500 700 600")
        time.sleep(1)
        shot("detalii-date")
        tap(t("details.pickDate"))
        time.sleep(1)
        shot("detalii-calendar")
        assert find("noiembrie 2026", exact=False), f"calendarul nu e în limba aplicației: {visible()}"
        tap(t("common.cancel"))
        for _ in range(2):
            sh("input swipe 500 700 500 2000 400")
        tap("Grădina din cartier")
        sh("input keyevent KEYCODE_MOVE_END")
        sh("input text X9")
        wait("Grădina din cartierX9")
        shot("detalii-scris")
        tap(t("details.done"))
        wait(t("common.unsavedState"))
        tap(t("common.save"))
        tap(t("editor.overwrite"))  # întreabă la fiecare salvare, cât nu ai bifat să nu mai întrebe
        wait_saved()
        after = zipfile.ZipFile(io.BytesIO(pull(DOC)))
        assert "<dc:title>Grădina din cartierX9</dc:title>" in after.read("docProps/core.xml").decode("utf-8"), "titlul nou nu e în fișier"
        for part in before.namelist():
            if part != "docProps/core.xml":
                assert after.read(part) == before.read(part), f"s-a schimbat {part}"

    @step("exportă PDF")
    def _():
        tap(t("editor.more"))
        shot("meniu")
        tap(t("editor.exportPdf"))
        time.sleep(2)
        shot("selector-salvare")
        button = next((n for n in screen() if n.text.upper() == "SAVE"), None)
        assert button, f"nu găsesc butonul de salvare: {visible()}"
        tap(button)
        time.sleep(6)
        shot("dupa-export")
        data = pull(DOC.replace(".docx", ".pdf"))
        assert data[:5] == b"%PDF-" and b"%%EOF" in data[-64:], f"PDF-ul nu e bun ({len(data)} octeți)"
        print(f"   PDF de {len(data) // 1024} KB, {len(re.findall(rb'/Type */Page[^s]', data))} pagini")

    @step("șterge o notă de subsol, se scrie ciorna, Anulează, salvează")
    def _():
        name, text = "Nota de subsol.docx", "O notă de subsol inventată"
        with borrowed(name, probe_docs.docx()):
            n = wait("înclinat", 40, exact=False)
            sh("input tap %d %d" % (n.box[0] + 120, n.box[1] + 30))
            time.sleep(3)
            sh("input keyevent KEYCODE_MOVE_END; input keyevent KEYCODE_DEL")
            wait(t("common.unsavedState"))
            sh("logcat -b main -c")
            time.sleep(8)
            assert draft_log(), "ciorna nu s-a scris"
            shot("nota-stearsa")
            tap(t("common.undo"))
            tap(t("common.save"))
            tap(t("editor.overwrite"))
            wait_saved()
            after = probe_docs.unzip(pull(name))
            assert "footnoteReference" in after["word/document.xml"].decode("utf-8"), "trimiterea nu s-a întors"
            assert text in after["word/footnotes.xml"].decode("utf-8"), "textul notei s-a pierdut"
            shot("nota-inapoi")

    @step("deschide un PDF, desenează și salvează")
    def _():
        home()
        open_file(PDF)
        wait(t("pdf.pen"))
        time.sleep(3)
        tap(t("pdf.pen"))
        sh("input swipe 300 900 700 1000 600")
        time.sleep(1)
        tap(t("pdf.text"))
        sh("input tap 300 1200")
        tap(next(n for n in screen() if n.cls.endswith("EditText")))
        sh("input text Aprobat")
        tap(t("pdf.add"))
        shot("pdf")
        tap(t("common.save"))
        time.sleep(2)
        button = next((n for n in screen() if n.text.upper() == "SAVE"), None)
        assert button, f"nu găsesc butonul de salvare: {visible()}"
        tap(button)
        since = time.time()
        edited = PDF.replace(".pdf", t("pdf.editedSuffix") + ".pdf")
        try:
            data = b""
            while not data and time.time() - since < 90:
                time.sleep(1)
                data = pull(edited)
            why = sh("logcat -d -v brief -s Documente")
            assert data, f"nu s-a salvat nimic: {why[:2500]}"
            print(f"   salvat în {time.time() - since:.0f} s")
            time.sleep(2)
            data = pull(edited)
            assert data[:5] == b"%PDF-" and b"%%EOF" in data[-64:], f"PDF-ul nu e bun ({len(data)} octeți)"
            assert pull(PDF) == probe_docs.pdf(), "s-a schimbat originalul"
        finally:
            sh(f"rm '{DOWNLOADS}/{edited}'")
            scan()

    @step("ecranul principal cu fișiere")
    def _():
        home()
        open_file(LONG)
        wait("Primul paragraf", 40, exact=False)
        home()
        wait(t("home.recents"))
        shot("acasa-ro")
        tap(t("home.options"))
        shot("acasa-optiuni")
        back()

    @step("un fișier care nu se mai poate deschide")
    def _():
        push(GONE, probe_docs.docx())
        scan()
        home()
        open_file(GONE)
        wait("Primul paragraf", 40, exact=False)
        sh(f"rm '{DOWNLOADS}/{GONE}'")
        scan()
        home()
        tap(GONE)
        wait(t("home.cannotOpenTitle"))
        shot("nu-se-deschide")
        push(GONE, probe_docs.docx())
        scan()
        tap(t("home.tryAgain"))
        time.sleep(3)
        if find(t("home.cannotOpenTitle")):
            back()  # telefonul i-a dat fișierului pus la loc altă adresă; contează că a rămas în listă
            wait(GONE)
        else:
            home()

    @step("scoate din listă și anulează")
    def _():
        home()
        row = wait(DOC)
        dots = [n for n in screen() if n.desc == t("home.options")]
        tap(min(dots, key=lambda n: abs(n.center[1] - row.center[1])))
        tap(t("home.removeFromList"))
        wait(t("home.removed"))
        assert not find(DOC), "fișierul e încă în listă"
        shot("scos-din-lista")
        tap(t("common.undo"))
        time.sleep(1)
        tap(DOC)
        wait("PROBA", 40, exact=False)

    @step("alt fișier peste unul nesalvat")
    def _():
        home()
        open_file(DOC)
        write("ușor de atins", "NESALVAT")
        open_from_files(LONG)
        wait(t("common.dontSave"))
        shot("alt-fisier")
        tap(t("common.stayHere"))
        wait("NESALVAT", exact=False)
        open_from_files(LONG)
        tap(t("common.dontSave"))
        wait(LONG, 40)
        wait("Primul paragraf", 40, exact=False)
        assert not find("NESALVAT", exact=False), "a rămas documentul vechi pe ecran"
        assert "NESALVAT" not in zipfile.ZipFile(io.BytesIO(pull(DOC))).read("word/document.xml").decode("utf-8"), "a salvat fără să-i cer"

    @step("telefonul închide aplicația cu modificări nesalvate")
    def _():
        home()
        open_file(DOC)
        write("ușor de atins", "CIORNA")
        sh("input keyevent KEYCODE_HOME")
        time.sleep(2)
        sh(f"am kill {PKG}")
        time.sleep(1)
        assert not sh(f"pidof {PKG}").strip(), "aplicația încă merge"
        start_app()
        wait(t("main.recover"))
        shot("ciorna")
        tap(t("main.recover"))
        wait("CIORNA", 40, exact=False)

    @step("scrie peste un minut fără pauză într-un document lung")
    def _():
        data = probe_docs.long_docx()
        with borrowed(HEAVY, data):
            write("ușor de atins", "INCEPUT")
            time.sleep(20)  # se scrie prima ciornă și se termină așezarea în pagini
            sh("logcat -b main -c")
            sh(f"dumpsys gfxinfo {PKG} reset")
            pid, before, start = sh(f"pidof {PKG}").strip(), written(), time.time()
            # Mai mult de un minut: la un document așa mare, ciorna se scrie cel mult o dată pe minut (DraftPace).
            count = int(sh('n=0; end=$(($(date +%s)+75)); while [ $(date +%s) -lt $end ]; do n=$((n+1)); input text "w$n%s"; sleep 0.1; done; echo $n', timeout=150).split()[-1])
            spent, drafts = time.time() - start, draft_log()
            assert sh(f"pidof {PKG}").strip() == pid, "aplicația s-a închis"
            print(f"   document de {len(data) / 1e6:.1f} MB; {count} cuvinte în {spent:.0f} s; {len(drafts)} ciorne")
            for d in drafts:
                print("     " + d)
            print(f"   scris pe disc: {(written() - before) / 1e6 / spent * 60:.1f} MB pe minut")
            frames = sh(f"dumpsys gfxinfo {PKG}")
            print("   " + "; ".join(re.findall(r"(?:Total frames rendered|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile|Number Slow UI thread): .*", frames)[:7]))
            print("   " + "".join(re.findall(r"HISTOGRAM: .*", frames)[:1]))
            shot("document-lung")
            assert drafts, "nicio ciornă în tot acest timp"
            # La ieșirea din aplicație, ciorna ia tot, oricât de rar s-ar scrie altfel.
            sh("input keyevent KEYCODE_HOME")
            time.sleep(6)
            sh(f"am kill {PKG}")
            time.sleep(1)
            start_app()
            tap(t("main.recover"))
            wait("INCEPUT", 60, exact=False)
            assert find(f"w{count} ", exact=False), f"lipsește ultimul cuvânt (w{count}): {visible()}"
            home()

    @step("scrie cu pauze, Enter și Backspace într-un document lung, apoi salvează")
    def _():
        # Pauzele cad și în jurul a 0,9 s, când se reface lista; literele de după Enter și Backspace vin lipite de ele.
        random = Random(10)
        text, caret, keys, letters = "", 0, [], 0

        def press(*what):
            nonlocal text, caret, letters
            codes = []
            if what[0] == "Backspace":
                # Cu săgeata, câte un pas pe cadru: telefonul virtual desenează rar, iar tastele căzute în același cadru
                # pornesc toate de la cursorul de dinainte.
                keys.append("sleep 0.3")
                keys.extend(["input keyevent 21; sleep 0.25"] * (caret - text.rindex("\n", 0, caret) - 1))
            for k in what:
                if k == "litere":
                    for _ in range(random.randint(2, 4)):
                        text = text[:caret] + chr(97 + letters % 26) + text[caret:]
                        codes.append(29 + letters % 26)
                        caret, letters = caret + 1, letters + 1
                elif k == "Enter":
                    text = text[:caret] + "\n" + text[caret:]
                    codes.append(66)
                    caret += 1
                else:  # la începutul paragrafului: se unește cu cel de dinainte
                    caret = text.rindex("\n", 0, caret)
                    text = text[:caret] + text[caret + 1:]
                    codes.append(67)
            keys.append("input keyevent " + " ".join(map(str, codes)) + f"; sleep {random.choice([0, 0.2, 0.4, 0.6, 0.8, 1.2])}")

        for i in range(24):
            press("Enter", "litere")
            press("litere")
            if i % 3 == 2:
                press("Backspace", "litere")
        with borrowed(HEAVY, probe_docs.long_docx()):
            write("ușor de atins", "INCEPUT")
            pid, start = sh(f"pidof {PKG}").strip(), time.time()
            sh("; ".join(keys), timeout=300)
            print(f"   {letters} litere în {time.time() - start:.0f} s")
            assert sh(f"pidof {PKG}").strip() == pid, "aplicația s-a închis"
            shot("pauze")
            tap(t("common.save"))
            tap(t("editor.overwrite"))
            time.sleep(3)
            wait_saved()
            xml = zipfile.ZipFile(io.BytesIO(pull(HEAVY))).read("word/document.xml").decode("utf-8")
            got = "\n".join("".join(re.findall(r"<w:t(?: [^>]*)?>([^<]*)</w:t>", p)) for p in xml.split("</w:p>"))
            at = got.index("INCEPUT") + len("INCEPUT")
            assert got[at:at + len(text)] == text, f"lipsesc litere sau s-au mutat:\n{text!r}\n{got[at:at + len(text) + 20]!r}"

    @step("salvează ca peste un document existent: versiunea lui rămâne în copii")
    def _():
        name, parts = "Alt document.docx", probe_docs.unzip(probe_docs.docx())
        parts["word/document.xml"] = parts["word/document.xml"].replace(b"Primul paragraf", b"Versiunea VECHE")
        old = probe_docs.pack(parts)
        push(name, old)
        scan()
        try:
            home()
            open_file(DOC)
            write("ușor de atins", "PESTEALT")
            tap(t("editor.more"))
            tap(t("editor.saveAs"))
            save_over(name)
            until("nu s-a scris peste document", lambda: "PESTEALT" in words(pull(name)))
            assert "VECHE" not in words(pull(name)), "a rămas ceva din versiunea veche"
            kept = [d for _, d in kept_copies()]
            assert old in kept, f"versiunea veche nu e în copii ({len(kept)} copii)"
            assert "PESTEALT" not in words(pull(DOC)), "s-a schimbat și originalul"
        finally:
            sh(f"rm '{DOWNLOADS}/{name}'")
            scan()

    @step("PDF peste un PDF existent, apoi restaurează versiunea veche")
    def _():
        name, old = "Alt PDF.pdf", probe_docs.pdf(3)
        push(name, old)
        scan()
        try:
            home()
            open_file(DOC)
            wait("ușor de atins", 40, exact=False)
            tap(t("editor.more"))
            tap(t("editor.exportPdf"))
            save_over(name)
            until("PDF-ul nu s-a scris", lambda: pull(name) != old and b"%%EOF" in pull(name)[-64:])
            copy, data = kept_copies()[0]
            assert copy.endswith(".pdf") and data == old, f"cea mai nouă copie e {copy}, {len(data)} octeți"
            time.sleep(5)
            back()
            wait(t("home.newDocument"))
            tap(t("home.backups"))
            wait(name)
            shot("copie-pdf")
            row = wait(name)
            dots = [n for n in screen() if n.desc == t("home.options")]
            tap(min((n for n in dots if n.center[1] >= row.box[1]), key=lambda n: n.center[1] - row.box[1]))
            tap(t("backups.restore"))
            wait(t("backups.restoreTitle"))
            tap([n for n in screen() if n.text == t("backups.restore")][-1])
            until("PDF-ul vechi nu s-a întors", lambda: pull(name) == old)
        finally:
            sh(f"rm '{DOWNLOADS}/{name}'")
            scan()

    @step("documentul e șters cât scrii în el")
    def _():
        name = "Sters intre timp.docx"
        push(name, probe_docs.docx())
        scan()
        try:
            home()
            open_file(name)
            write("ușor de atins", "NUSEPIERDE")
            bar = wait(t("toolbar.done"))  # bara de scris, lipită de tastatură
            sh(f"rm '{DOWNLOADS}/{name}'")
            scan()
            tap(t("common.save"))
            tap(t("editor.overwrite"))
            said = wait(t("editor.cannotWriteOriginal"), 30)
            assert said.box[3] <= bar.box[3], f"mesajul e în spatele tastaturii: {said.box}, bara de deasupra ei: {bar.box}"
            shot("sters-intre-timp")
            wait("NUSEPIERDE", exact=False)
            tap(t("common.save"))
            time.sleep(2)
            tap(next((n for n in screen() if n.text.upper() == "SAVE"), "SAVE"))
            until("nu s-a salvat în locul nou", lambda: name in sh("ls " + DOWNLOADS) and "NUSEPIERDE" in words(pull(name)))
        finally:
            sh(f"rm '{DOWNLOADS}/{name}'")
            scan()

    @step("memoria telefonului se umple cât scrii")
    def _():
        data = probe_docs.long_docx()
        size, typed = len(data) / 1e6, "MEMORIEPLINA"
        try:
            with borrowed(HEAVY, data):
                write("ușor de atins", typed)
                time.sleep(20)  # se scrie ciorna
                # Întâi loc cât pentru documentul pregătit, dar nu și pentru copia de siguranță. Dacă telefonul mai
                # eliberează ceva între timp și salvarea reușește, scriem încă o literă și lăsăm și mai puțin loc.
                for leave in (1.5, 0.9, 0.3):
                    fill(round(size * leave))
                    free, end, wrote = room(), time.time() + 90, False
                    tap(t("common.save"))
                    tap(t("editor.overwrite"))
                    while not (said := find("nu mai e loc pe telefon", exact=False)):
                        wrote = pull(HEAVY) != data
                        if wrote:
                            break
                        assert time.time() < end, f"nici n-a salvat, nici n-a spus de ce; liberi {room()} MB; {visible()}"
                    print(f"   documentul are {size:.1f} MB, liberi {free} MB: " + ("a salvat" if wrote else said.text[:200]))
                    if not wrote:
                        break
                    until("salvarea nu s-a terminat", lambda: typed in words(pull(HEAVY)))
                    assert data in [d for _, d in kept_copies()], "a salvat fără copie de siguranță"
                    time.sleep(3)
                    data = pull(HEAVY)
                    typed += "X"
                    sh("input text X")
                    wait(typed, exact=False)
                    time.sleep(20)
                assert not wrote, "memoria nu s-a umplut"
                shot("memorie-plina")
                asked = find(t("backups.cannotKeepTitle"))
                assert pull(HEAVY) == data, "documentul s-a schimbat, deși nu era loc"
                sh(f"su 0 rm -f {FILLER}*")
                if asked:
                    tap(t("common.discard"))
                wait(typed, exact=False)
                tap(t("common.save"))
                tap(t("editor.overwrite"))
                until("nu s-a salvat nici după ce s-a făcut loc", lambda: typed in words(pull(HEAVY)), 90)
                assert data in [d for _, d in kept_copies()], "versiunea veche nu e în copii"
        finally:
            sh(f"su 0 rm -f {FILLER}*")

    @step("se închide din eroare: ciorna de urgență")
    def _():
        home()
        open_file(DOC)
        write("ușor de atins", "INAINTE")
        before = adb("logcat", "-b", "crash", "-d")
        assert PKG not in before, before[:3000]
        sh(f"input text NOU; am crash {PKG}")  # o eroare cerută de noi, la o clipă după ultima literă
        time.sleep(4)
        assert "shell-induced crash" in adb("logcat", "-b", "crash", "-d"), "aplicația nu s-a închis din eroare"
        sh("logcat -b crash -c")  # pe aceasta am cerut-o noi
        print("   " + ", ".join(sh(f"su 0 ls /data/data/{PKG}/files/ciorna").split()))
        sh(f"am force-stop {PKG}")
        start_app()
        wait(t("main.recover"), 40)  # întrebarea despre ciornă vine peste fereastra cu eroarea, care rămâne până o închizi
        shot("dupa-eroare")
        tap(t("main.recover"))
        wait(t("main.crashTitle"))
        tap(t("common.close"))
        wait("INAINTENOU", 40, exact=False)
        shot("ciorna-de-urgenta")
        home()

    @step("copii de siguranță")
    def _():
        home()
        tap(t("home.backups"))
        time.sleep(2)
        shot("copii")

    @step("temă întunecată")
    def _():
        home()
        look(dark=True)
        shot("acasa-intunecat")

    @step("engleză, ecran îngust")
    def _():
        look(width=360)
        home()
        set_lang("en")
        shot("acasa-en-intunecat-360")
        look(dark=False)
        shot("acasa-en-360")

    @step("text mărit")
    def _():
        set_lang("ro")
        look(font=1.3)
        shot("acasa-text-1.3")
        look(font=2.0)
        shot("acasa-text-2.0")
        tap(t("home.backups"))
        time.sleep(2)
        shot("copii-text-2.0")

    @step("documentul cu text mărit, întunecat")
    def _():
        look(font=1.3, dark=True)
        home()
        tap("Cerere pentru", exact=False)
        wait("Primul paragraf", 40, exact=False)
        time.sleep(2)
        shot("document-intunecat-1.3")

    @step("salvează ca, apoi detaliile fișierului nou")
    def _():
        home()
        open_file(DOC)
        wait("PROBA", 40, exact=False)
        tap(t("editor.more"))
        tap(t("editor.saveAs"))
        time.sleep(2)
        button = next((n for n in screen() if n.text.upper() == "SAVE"), None)
        assert button, f"nu găsesc butonul de salvare: {visible()}"
        tap(button)
        try:
            tap(t("details.button"))
            wait(t("details.title"))
            wait("(1).docx", exact=False)
            shot("detalii-dupa-salveaza-ca")
        finally:
            sh(f"rm '{DOWNLOADS}/{DOC.replace('.docx', ' (1).docx')}'")
            scan()

    # La sfârșit, ca fișierele de aici să nu împingă din Recente ce caută pașii de mai sus.
    @step("fișiere care nu se pot deschide")
    def _():
        look(dark=False, font=1.0, width=411)
        for name, data, text in (
            ("Contract cu parola.docx", probe_docs.ole("Root Entry", "EncryptionInfo", "EncryptedPackage"), "protejat cu parolă"),
            ("Cerere veche.doc", probe_docs.ole("Root Entry", "1Table", "WordDocument"), "formatul vechi (.doc)"),
            ("Trunchiat.docx", probe_docs.docx()[:3000], "deteriorat"),
            ("Extras cu parola.pdf", probe_docs.pdf(extra=probe_docs.lock()), "PDF-ul e protejat cu parolă"),
            ("Descarcare gresita.pdf", "<html>Pagina nu există</html>".encode(), "nu e un PDF valid"),
            ("Prea lung.pdf", probe_docs.pdf(5001), "mai multe decât pot deschide"),
        ):
            with borrowed(name, data):
                wait(text, 40, exact=False)
                shot("special-" + name.split(".")[0].replace(" ", "-"))

    @step("un PDF cu pagini imposibile")
    def _():
        # Una lată cât un afiș de stradă, una îngustă cât o panglică: ecranul și memoria trebuie să le ducă.
        with borrowed("Pagini ciudate.pdf", probe_docs.pdf(300, boxes={0: (14400, 40), 1: (30, 14400)})):
            wait("Pagina 1 din 300", 60)
            time.sleep(2)
            shot("pdf-pagini-ciudate")
            for _ in range(12):
                sh("input swipe 500 2000 500 400 150")
            time.sleep(3)
            assert find("Pagini ciudate.pdf") and find(t("common.save")), f"nu mai e pe ecran PDF-ul: {visible()}"
            shot("pdf-pagini-ciudate-jos")

    @step("fără închideri neașteptate")
    def _():
        crash = adb("logcat", "-b", "crash", "-d")
        assert PKG not in crash, crash[:3000]


if __name__ == "__main__":
    apk, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    prepare(apk)
    main()
    print(f"\n{shots} capturi; " + (f"au picat {len(failed)}: {', '.join(failed)}" if failed else "toți pașii au mers"))
    sys.exit(1 if failed else 0)
