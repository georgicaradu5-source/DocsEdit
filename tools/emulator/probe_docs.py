"""Documente inventate pentru proba pe telefonul virtual: un .docx cu de toate și un PDF simplu."""
import hashlib
import io
import random
import struct
import zipfile
import zlib

W = 'xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"'
HEAD = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>\n'
CT = "application/vnd.openxmlformats-officedocument.wordprocessingml."
REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/"


def run(text, props=""):
    return f'<w:r>{f"<w:rPr>{props}</w:rPr>" if props else ""}<w:t xml:space="preserve">{text}</w:t></w:r>'


def par(content, style=None, extra=""):
    st = f'<w:pStyle w:val="{style}"/>' if style else ""
    return f"<w:p><w:pPr>{st}{extra}</w:pPr>{content}</w:p>"


def comment(i, text):
    return (f'<w:commentRangeStart w:id="{i}"/>{run(text)}<w:commentRangeEnd w:id="{i}"/>'
            f'<w:r><w:commentReference w:id="{i}"/></w:r>')


def cell(text, head=False):
    shade = '<w:shd w:val="clear" w:fill="E2EFD9"/>' if head else ""
    return f'<w:tc><w:tcPr><w:tcW w:w="3000" w:type="dxa"/>{shade}</w:tcPr>{par(run(text, "<w:b/>" if head else ""))}</w:tc>'


def table(rows):
    trs = "".join(f'<w:tr>{"<w:trPr><w:tblHeader/></w:trPr>" if i == 0 else ""}{"".join(cell(c, i == 0) for c in r)}</w:tr>' for i, r in enumerate(rows))
    return f'<w:tbl><w:tblPr><w:tblW w:w="9000" w:type="dxa"/></w:tblPr><w:tblGrid>{"<w:gridCol w:w=\'3000\'/>" * 3}</w:tblGrid>{trs}</w:tbl>'


def body():
    lorem = ("Echipa a plantat salcâmi și tei pe marginea drumului, apoi a udat fiecare rând de două ori pe săptămână. "
             "Vecinii au ajutat la transport, iar primăria a trimis unelte.")
    out = [
        par(run("Raport despre grădina din cartier"), "Heading1"),
        par(run("Primul paragraf, ușor de atins. ") + run(lorem)),
        par(run("Text ") + run("îngroșat", "<w:b/>") + run(", ") + run("înclinat", "<w:i/>") + run(" și ")
            + run("colorat", '<w:color w:val="C00000"/>') + run(".") + '<w:r><w:rPr><w:vertAlign w:val="superscript"/></w:rPr><w:footnoteReference w:id="2"/></w:r>'),
        par(run("Costurile", ""), "Heading2"),
        par(run("Pentru pomi s-au cheltuit ") + comment(0, "două mii de lei") + run(", iar pentru unelte ") + comment(1, "trei sute") + run(".")),
        table([("Ce", "Câte", "Preț"), ("Salcâmi", "40", "1.200 lei"), ("Tei", "20", "800 lei"), ("Lopeți", "6", "300 lei")]),
        par(run("Ce urmează", ""), "Heading2"),
    ]
    out += [par(run(f"{i}. ") + run(lorem)) for i in range(1, 13)]
    return "".join(out)


STYLES = f'''{HEAD}<w:styles {W}><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman"/><w:sz w:val="24"/></w:rPr></w:rPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:pPr><w:spacing w:after="120" w:line="276" w:lineRule="auto"/></w:pPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:pPr><w:keepNext/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:pPr><w:keepNext/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:b/><w:sz w:val="28"/></w:rPr></w:style>
</w:styles>'''


def note(i, kind, inner):
    return f'<w:footnote {kind} w:id="{i}">{inner}</w:footnote>'


def docx():
    parts = {
        "[Content_Types].xml": f'''{HEAD}<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="{CT}document.main+xml"/><Override PartName="/word/styles.xml" ContentType="{CT}styles+xml"/><Override PartName="/word/footnotes.xml" ContentType="{CT}footnotes+xml"/><Override PartName="/word/comments.xml" ContentType="{CT}comments+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/></Types>''',
        "_rels/.rels": f'''{HEAD}<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="{REL}officeDocument" Target="word/document.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/></Relationships>''',
        "word/_rels/document.xml.rels": f'''{HEAD}<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="{REL}styles" Target="styles.xml"/><Relationship Id="rId2" Type="{REL}footnotes" Target="footnotes.xml"/><Relationship Id="rId3" Type="{REL}comments" Target="comments.xml"/></Relationships>''',
        "word/document.xml": f'''{HEAD}<w:document {W}><w:body>{body()}<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>''',
        "word/styles.xml": STYLES,
        "word/footnotes.xml": f'''{HEAD}<w:footnotes {W}>{note(0, 'w:type="separator"', "<w:p><w:r><w:separator/></w:r></w:p>")}{note(1, 'w:type="continuationSeparator"', "<w:p><w:r><w:continuationSeparator/></w:r></w:p>")}{note(2, "", par('<w:r><w:footnoteRef/></w:r>' + run(" O notă de subsol inventată.")))}</w:footnotes>''',
        "word/comments.xml": f'''{HEAD}<w:comments {W}><w:comment w:id="0" w:author="Ana Exemplu" w:date="2026-12-01T10:30:00Z" w:initials="AE">{par(run("Verifică suma, te rog."))}</w:comment><w:comment w:id="1" w:author="Ion Probă" w:date="2026-12-02T08:05:00Z" w:initials="IP">{par(run("Aici lipsește bonul."))}{par(run("Îl caut mâine."))}</w:comment></w:comments>''',
        "docProps/core.xml": f'''{HEAD}<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>Grădina din cartier</dc:title><dc:creator>Ana Exemplu</dc:creator><cp:lastModifiedBy>Ion Probă</cp:lastModifiedBy><dcterms:created xsi:type="dcterms:W3CDTF">2026-11-30T09:00:00Z</dcterms:created><dcterms:modified xsi:type="dcterms:W3CDTF">2026-12-02T08:10:00Z</dcterms:modified></cp:coreProperties>''',
    }
    return pack(parts)


def pack(parts):
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for name, data in parts.items():
            z.writestr(name, data)
    return out.getvalue()


def png(width, height, seed):
    """O poză care nu se comprimă, ca o fotografie: puncte la întâmplare, mereu aceleași pentru același [seed]."""
    noise = random.Random(seed).randbytes(width * height)
    rows = b"".join(b"\0" + noise[y * width:(y + 1) * width] for y in range(height))

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 0, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(rows, 1)) + chunk(b"IEND", b""))


def long_docx(paragraphs=300, pictures=25):
    """O lucrare de vreo 100 de pagini, cu note și poze; XML-ul e „vorbăreț”, ca la un document scris luni de zile în Word."""
    words = ("grădina pomi salcâmi tei alei bănci vecinii primăria cartier apă udat pământ semințe toamnă primăvară rânduri "
             "umbră copaci frunze lopeți transport buget lucrări asociație voluntari plantare îngrijire solul plan").split()
    rnd = random.Random(2026)

    def sentence(n):
        return " ".join(rnd.choice(words) for _ in range(n)).capitalize() + ". "

    def word_run(text):
        rsid = f"00{rnd.randrange(16 ** 6):06X}"
        return (f'<w:r w:rsidR="{rsid}" w:rsidRPr="{rsid}"><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/>'
                f'<w:sz w:val="24"/><w:szCs w:val="24"/><w:lang w:val="ro-RO"/></w:rPr><w:t xml:space="preserve">{text}</w:t></w:r>')

    def picture(i):
        cx, cy = 4320000, 2880000  # 12 × 8 cm
        return par(f'<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="{cx}" cy="{cy}"/><wp:docPr id="{i + 1}" name="Poza {i + 1}"/>'
                   f'<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="{i + 1}" name="p{i}.png"/><pic:cNvPicPr/></pic:nvPicPr>'
                   f'<pic:blipFill><a:blip r:embed="rIdP{i}"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="{cx}" cy="{cy}"/></a:xfrm>'
                   f'<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r>', extra='<w:jc w:val="center"/>')

    out, notes, every = [par(run("Lucrare lungă, de probă"), "Heading1"), par(run("Începutul lucrării, ușor de atins."))], [], paragraphs // pictures
    for i in range(paragraphs):
        if i % 33 == 0:
            out.append(par(run(f"Capitolul {i // 33 + 1}"), "Heading1"))
        content = "".join(word_run(sentence(rnd.randint(8, 22))) + '<w:proofErr w:type="spellStart"/>' for _ in range(7))
        if i % 2 == 0:
            notes.append(sentence(14))
            content += f'<w:r><w:rPr><w:vertAlign w:val="superscript"/></w:rPr><w:footnoteReference w:id="{len(notes) + 1}"/></w:r>'
        out.append(par(content, extra='<w:spacing w:after="120" w:line="360" w:lineRule="auto"/><w:jc w:val="both"/>'))
        if i % every == every - 1 and i // every < pictures:
            out.append(picture(i // every))
    parts = {n: d for n, d in unzip(docx()).items() if n != "word/comments.xml"}
    ns = (W + ' xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"'
          ' xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"')
    text = parts["word/document.xml"].decode("utf-8")
    parts["word/document.xml"] = (HEAD + f"<w:document {ns}><w:body>" + "".join(out) + text[text.index("<w:sectPr>"):]).encode("utf-8")
    old = parts["word/footnotes.xml"].decode("utf-8")
    parts["word/footnotes.xml"] = (old[:old.index('<w:footnote  w:id="2">')]
                                   + "".join(note(i + 2, "", par("<w:r><w:footnoteRef/></w:r>" + run(" " + n))) for i, n in enumerate(notes)) + "</w:footnotes>").encode("utf-8")
    parts["[Content_Types].xml"] = (parts["[Content_Types].xml"].decode("utf-8").replace('<Default Extension="xml"', '<Default Extension="png" ContentType="image/png"/><Default Extension="xml"')
                                    .replace(f'<Override PartName="/word/comments.xml" ContentType="{CT}comments+xml"/>', "")).encode("utf-8")
    rels = parts["word/_rels/document.xml.rels"].decode("utf-8").replace(f'<Relationship Id="rId3" Type="{REL}comments" Target="comments.xml"/>', "")
    parts["word/_rels/document.xml.rels"] = rels.replace("</Relationships>", "".join(
        f'<Relationship Id="rIdP{i}" Type="{REL}image" Target="media/p{i}.png"/>' for i in range(pictures)) + "</Relationships>").encode("utf-8")
    for i in range(pictures):
        parts[f"word/media/p{i}.png"] = png(900, 600, i)
    return pack(parts)


def unzip(data):
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        return {n: z.read(n) for n in z.namelist()}


PAD = bytes.fromhex("28BF4E5E4E758A4164004E56FFFA01082E2E00B6D0683E802F0CA9FE6453697A")


def rc4(key, data):
    s, j, out = list(range(256)), 0, bytearray()
    for i in range(256):
        j = (j + s[i] + key[i % len(key)]) % 256
        s[i], s[j] = s[j], s[i]
    i = j = 0
    for b in data:
        i = (i + 1) % 256
        j = (j + s[i]) % 256
        s[i], s[j] = s[j], s[i]
        out.append(b ^ s[(s[i] + s[j]) % 256])
    return bytes(out)


def lock(password=b"secret"):
    """Dicționarul care cere parola la deschidere (metoda veche, pe 40 de biți)."""
    user, ident = (password + PAD)[:32], b"0123456789abcdef"
    owner = rc4(hashlib.md5(user).digest()[:5], user)
    key = hashlib.md5(user + owner + b"\xfc\xff\xff\xff" + ident).digest()[:5]
    return (f"/Encrypt << /Filter /Standard /V 1 /R 2 /O <{owner.hex()}> /U <{rc4(key, PAD).hex()}> /P -4 >> "
            f"/ID [<{ident.hex()}> <{ident.hex()}>]").encode()


def ole(*names):
    """Un fișier în formatul vechi Office, cu intrările [names] în director (atât cât să fie recunoscut)."""
    out = bytearray(512 * 4)
    out[:8] = bytes.fromhex("D0CF11E0A1B11AE1")
    for i, n in enumerate(names):
        at = 1024 + 128 * i
        name = n.encode("utf-16-le")
        out[at:at + len(name)] = name
        out[at + 64] = len(name) + 2
    return bytes(out)


def pdf(pages=2, boxes=None, missing=(), extra=b""):
    """Un PDF minim, cu un rând de text pe fiecare pagină. [boxes]: mărimi deosebite; [missing]: pagini care lipsesc din fișier."""
    boxes = boxes or {}
    objs = [b"<< /Type /Catalog /Pages 2 0 R >>",
            f"<< /Type /Pages /Count {pages} /Kids [{' '.join(f'{4 + 2 * i} 0 R' for i in range(pages))}] >>".encode(),
            b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"]
    for i in range(pages):
        text = f"BT /F1 24 Tf 72 740 Td (Factura inventata, pagina {i + 1}) Tj ET".encode()
        w, h = boxes.get(i, (595, 842))
        objs.append(b"null" if i in missing else f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {w} {h}] /Contents {5 + 2 * i} 0 R /Resources << /Font << /F1 3 0 R >> >> >>".encode())
        objs.append(b"<< /Length %d >>\nstream\n%s\nendstream" % (len(text), text))
    out, at = bytearray(b"%PDF-1.4\n"), []
    for i, o in enumerate(objs):
        at.append(len(out))
        out += b"%d 0 obj\n%s\nendobj\n" % (i + 1, o)
    xref = len(out)
    out += b"xref\n0 %d\n0000000000 65535 f \n" % (len(objs) + 1) + b"".join(b"%010d 00000 n \n" % a for a in at)
    out += b"trailer\n<< /Size %d /Root 1 0 R %s >>\nstartxref\n%d\n%%%%EOF\n" % (len(objs) + 1, extra, xref)
    return bytes(out)
