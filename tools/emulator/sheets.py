"""Pune capturile micșorate pe câteva planșe, ca să poată fi văzute repede: sheets.py <capturi> <planșe>"""
import glob
import os
import sys

from PIL import Image, ImageDraw

src, dst = sys.argv[1], sys.argv[2]
W, PER = 330, 8
os.makedirs(dst, exist_ok=True)
files = sorted(glob.glob(f"{src}/*.png"))
for k in range(0, len(files), PER):
    pics = []
    for f in files[k:k + PER]:
        im = Image.open(f).convert("RGB")
        pics.append((os.path.basename(f)[:-4], im.resize((W, im.height * W // im.width), Image.LANCZOS)))
    cols, h = 4, max(im.height for _, im in pics) + 20
    sheet = Image.new("RGB", (cols * (W + 8), ((len(pics) + cols - 1) // cols) * h), "#888")
    draw = ImageDraw.Draw(sheet)
    for i, (name, im) in enumerate(pics):
        x, y = i % cols * (W + 8) + 4, i // cols * h
        draw.text((x, y + 4), name, fill="white")
        sheet.paste(im, (x, y + 18))
    sheet.save(f"{dst}/{k // PER + 1}.jpg", quality=70)
