#!/usr/bin/env python3
"""Three directions without the awning and without orange: writes mockups/konzept.html.

    python3 konzept.py   (then render with a Chromium browser: window 1360 x 1010, to 08-konzepte.png)
"""
import importlib.util
import sys
import tempfile
from pathlib import Path

from PIL import Image

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import farbe as f  # noqa: E402

spec = importlib.util.spec_from_file_location("appicon", HERE.parent / "scripts/app-icon.py")
appicon = importlib.util.module_from_spec(spec)
spec.loader.exec_module(appicon)

FONT = "../android/app/src/main/res/font/varela_round.ttf"


def icon(name, background, bag, flap):
    """The trolley of the app icon in the concept's colours."""
    appicon.BAG, appicon.FLAP, appicon.BACKGROUND = bag, flap, background
    with tempfile.TemporaryDirectory() as folder:
        art = appicon.render(folder, hub=background)
    side = art.width * 72 // 108  # the part an adaptive icon shows
    edge = (art.width - side) // 2
    square = Image.new("RGBA", art.size, background)
    square.alpha_composite(art)
    square.crop((edge, edge, edge + side, edge + side)).resize((192, 192), Image.LANCZOS).save(HERE / "bilder" / name)
    return f"bilder/{name}"


def screen(key, logo):
    def av(k, name):
        return f'<span class="pill">{f.avatar(k, 24)}{name}</span>'

    return f"""<div class="phone {key}">
<div class="head">
  <div class="status"><span>18:30</span><span>●●● ▮</span></div>
  <div class="brand"><img class="logo" src="{logo}"><div class="word">Poschte<i>!</i></div><span class="gear">⚙</span></div>
  <div class="title">Familie<span class="shop">Ich bin im Laden</span></div>
  <div class="pills">{av('f2', 'Anna')}{av('m1', 'Peter')}{av('g3', 'Lea')}</div>
</div>
<div class="chips"><span class="chip on">Coop</span><span class="chip">Migros</span><span class="chip">Baumarkt</span></div>
<div class="progress"><div class="row"><b>7 noch zu holen</b><span>3 von 10 im Wägeli</span></div>
  <div class="bar"><div class="fill" style="width:30%"></div><img src="{logo}" style="left:calc(30% - 15px)"></div></div>
<div class="grid">
  {f.tile('ruebli', 'Rüebli', f.GREEN, '1 kg')}{f.tile('banane', 'Bananen', f.GREEN)}{f.tile('tomate', 'Tomaten', f.GREEN, '', '!')}{f.tile('gurke', 'Gurke', f.GREEN)}
  {f.tile('brot', 'Brot', f.WARM, 'dunkel')}{f.tile('milch', 'Milch', f.BLUE, '2 l')}{f.tile('eier', 'Eier', f.BLUE, '6')}{f.tile('schoggi', 'Schoggi', f.PINK)}
</div>
<div class="button">＋ Artikel hinzufügen</div>
</div>"""


A = icon("konzept-a.png", "#3A2A45", "#D6336C", "#B02357")
B = icon("konzept-b.png", "#0F5F63", "#8FD9C4", "#62BFA7")
C = icon("konzept-c.png", "#3446A6", "#8E4FC4", "#7238A8")

CSS = f.CSS + f"""
@font-face{{font-family:Varela;src:url({FONT})}}
body{{width:1360px;padding:26px 40px;background:#E9E6EE}}
.row3{{display:flex;gap:34px}}
.word,.title{{font-family:Varela,sans-serif;font-weight:400}}
.phone{{height:800px}}
.gear{{margin-left:auto}}
.title{{display:flex;justify-content:space-between;align-items:center;font-size:30px;margin-top:10px}}
.shop{{font-size:13px;border-radius:20px;padding:9px 14px}}
.pills{{display:flex;gap:7px;margin-top:10px}}
.pill{{display:flex;align-items:center;gap:6px;border-radius:18px;padding:4px 11px 4px 4px;font-size:13px;font-weight:600}}
.bar img{{top:-13px;width:30px;height:30px;border-radius:9px}}
.progress{{margin-top:6px}}

/* A: the aubergine stays, ends in one large curve instead of the awning */
.a .head{{border-radius:0 0 34px 34px;padding-bottom:16px}}
.a .word i{{color:#FF6A9E}}
.a .shop,.a .pill{{background:rgba(255,255,255,.14)}}
.a .chips{{padding-top:12px}}
.a .chip.on,.a .button{{background:#C92A62;color:#fff}}
.a .button{{box-shadow:0 6px 16px rgba(201,42,98,.3)}}

/* B: no colour block at all, the page starts white; petrol carries the actions */
.b{{background:#F4F8F7;color:#10302F}}
.b .head{{background:#F4F8F7;color:#10302F}}
.b .word{{font-size:21px}} .b .word i{{color:#0E7C7B}}
.b .logo{{width:34px;height:34px;box-shadow:none}}
.b .title{{font-size:42px;margin-top:14px}}
.b .shop{{background:#fff;box-shadow:0 0 0 1.5px #0E7C7B inset;color:#0E7C7B}}
.b .pill{{background:#fff}}
.b .chips{{padding-top:10px}}
.b .chip{{background:#E2EDEB}}
.b .chip.on,.b .button{{background:#0E7C7B;color:#fff}}
.b .fill{{background:#0E7C7B}}
.b .button{{box-shadow:0 6px 16px rgba(14,124,123,.3)}}

/* C: the header floats as a card in blueberry blue */
.c{{background:#F6F5FC;color:#1F2354}}
.c .head{{background:#3446A6;margin:0 10px;border-radius:30px;padding:0 14px 14px;position:relative;top:8px}}
.c .status{{padding-left:4px}}
.c .word i{{color:#C9A6F5}}
.c .shop,.c .pill{{background:rgba(255,255,255,.17)}}
.c .chips{{padding-top:20px}}
.c .chip{{background:#E6E4F6}}
.c .chip.on,.c .button{{background:#3446A6;color:#fff}}
.c .fill{{background:#7238A8}}
.c .button{{box-shadow:0 6px 16px rgba(52,70,166,.3)}}
"""

concepts = [
    ("a", A, "A. Zwetschge und Himbeere", "Am nächsten beim Heutigen: Aubergine bleibt, Himbeer statt Orange."),
    ("b", B, "B. Hell und Petrol", "Ganz anders: kein Farbblock oben, grosser Titel, viel Weiss. Ruhig."),
    ("c", C, "C. Heidelbeere", "Der Kopf schwebt als blaue Karte, Violett am Wägeli."),
]
html = f"<!doctype html><meta charset='utf-8'><style>{CSS}</style><div class='row3'>" + "".join(
    f"<figure>{screen(key, logo)}<figcaption><b>{title}</b>{text}</figcaption></figure>" for key, logo, title, text in concepts
) + "</div>"
(HERE / "konzept.html").write_text(html)
