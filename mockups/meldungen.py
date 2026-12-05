#!/usr/bin/env python3
"""Mockup of the notifications on Android and iPhone: writes mockups/meldungen.html.

Rendered to 07-meldungen.png with a Chromium browser:
    "Microsoft Edge" --headless --force-device-scale-factor=2 --screenshot=07-meldungen.png --window-size=860,780 --hide-scrollbars meldungen.html
"""
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = "../android/app/src/main/assets"
FONT = "../android/app/src/main/res/font/varela_round.ttf"

# Android only takes a white silhouette as the small icon.
TROLLEY = ('<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.4" '
           'stroke-linecap="round" stroke-linejoin="round"><path d="M17 17l3-13h2"/><path d="M5 7h13l-2 10H7z" '
           'fill="#fff"/><circle cx="14" cy="21" r="1.600"/><path d="M7 18l-1 3"/></svg>')

NOTES = [
    ("17:42", "f2", "Anna ist am Poschte", "Coop. Fehlt noch etwas?", "Artikel ergänzen"),
    ("17:30", "m1", "Dringend: Milch, 2 l", "Von Peter auf «Coop» gesetzt", ""),
    ("16:05", "f2", "3 neue Artikel auf «Migros»", "Anna: Brot, Zopf, Rüebli", ""),
    ("12:18", "g3", "Einkauf erledigt", "Lea: 12 gekauft, 2 noch offen", ""),
]


def android(time, who, title, text, action):
    button = f'<div class="act">{action}</div>' if action else ""
    return f"""<div class="a"><div class="small">{TROLLEY}</div><div class="main">
<div class="meta">Poschte! · Familie · {time}</div><b>{title}</b><div>{text}</div>{button}</div>
<img class="face" src="{ASSETS}/avatare/{who}.webp"></div>"""


def iphone(time, who, title, text, action):
    return f"""<div class="i"><img class="app" src="bilder/icon.png"><div class="main">
<div class="line"><b>{title}</b><span>{time}</span></div><div>{text}</div></div></div>"""


CSS = f"""
@font-face{{font-family:Varela;src:url({FONT})}}
*{{box-sizing:border-box;margin:0}}
body{{width:860px;height:780px;background:#fff;font:14px/1.4 -apple-system,Roboto,sans-serif;color:#1d1a24;
  display:flex;gap:40px;padding:20px 30px}}
figure{{width:380px}}
figcaption{{font:17px Varela,sans-serif;margin-bottom:10px;text-align:center}}
.phone{{height:660px;border-radius:44px;border:9px solid #111;overflow:hidden;padding:18px 12px}}
.droid{{background:#E9E4EF}}
.apple{{background:linear-gradient(165deg,#6E5A86,#2E1A47 75%);color:#fff}}
.clock{{font-size:52px;text-align:center;line-height:1.1}}
.date{{text-align:center;margin-bottom:16px;font-size:14px}}
.a{{display:flex;gap:10px;background:#fff;padding:13px 14px;margin-bottom:3px;border-radius:6px}}
.a:first-of-type{{border-radius:24px 24px 6px 6px}}
.a:last-of-type{{border-radius:6px 6px 24px 24px}}
.small{{flex:none;width:22px;height:22px;border-radius:50%;background:#F4701B;display:flex;align-items:center;justify-content:center}}
.main{{flex:1;min-width:0}}
.meta{{font-size:11px;color:#6B6478}}
.face{{width:40px;height:40px;border-radius:50%;align-self:center}}
.act{{margin-top:8px;color:#B9530B;font-weight:700}}
.i{{display:flex;gap:11px;align-items:center;background:rgba(255,255,255,.2);border-radius:22px;padding:12px 14px;margin-bottom:8px}}
.i .app{{width:38px;height:38px;border-radius:9px}}
.line{{display:flex;justify-content:space-between;gap:8px}}
.line span{{font-size:12px;opacity:.7}}
p.note{{position:absolute;bottom:14px;left:30px;right:30px;text-align:center;font-size:13px;color:#6B6478}}
"""

head = '<div class="clock">17:42</div><div class="date">Samstag, 5. Dezember</div>'
html = f"""<!doctype html><meta charset="utf-8"><style>{CSS}</style>
<figure><figcaption>Android</figcaption><div class="phone droid">{head}{"".join(android(*n) for n in NOTES)}</div></figure>
<figure><figcaption>iPhone (Web-App)</figcaption><div class="phone apple">{head}{"".join(iphone(*n) for n in NOTES)}</div></figure>
<p class="note">Die Form gibt das Handy vor. Von Poschte! kommen Symbol, Farbe, Bild der Person und Text.</p>"""
(HERE / "meldungen.html").write_text(html)
