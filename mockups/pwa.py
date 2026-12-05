#!/usr/bin/env python3
"""Mockup of the iPhone web app (PWA): writes mockups/pwa.html, reusing the parts of farbe.py."""
import sys
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import farbe as f  # noqa: E402

FONT = "../android/app/src/main/res/font/varela_round.ttf"


def head(title=""):
    t = f'<div class="title">{title}</div>' if title else ""
    return f"""<div class="head"><div class="status"><span>18:30</span><span class="island"></span><span>●●● ▮</span></div>
<div class="brand"><img class="logo" src="bilder/icon.png"><div class="word">Poschte<i>!</i></div></div>{t}</div><div class="awning"></div>"""


def step(number, text):
    return f'<div class="step"><b>{number}</b><div>{text}</div></div>'


SHARE = ('<svg width="19" height="22" viewBox="0 0 19 22" fill="none" stroke="#0A7AFF" stroke-width="1.8" '
         'style="vertical-align:-5px"><path d="M5.500 8H2v13h15V8h-3.500M9.500 14V1.500M5.500 5l4-3.800 4 3.800"/></svg>')

invite = head("Du bist eingeladen") + f"""
<div class="body">
  <p class="lead">Diese Einladung führt in die Gruppe <b>Familie</b>. So kommt Poschte! auf dein iPhone:</p>
  {step(1, '<b>Einladung kopieren</b><div class="btn">Einladung kopieren</div>')}
  {step(2, f'Unten auf <b>Teilen</b> {SHARE} tippen, dann <b>Zum Home-Bildschirm</b>.')}
  {step(3, '<b>Poschte!</b> über das neue Symbol öffnen und dort einfügen.')}
  <p class="small">Android-Handy? <u>App herunterladen</u></p>
</div>
<div class="safari"><span>‹</span><span>›</span><span class="ring">{SHARE}</span><span>▤</span><span>⧉</span><em>poschte.rolfwalker.ch</em></div>"""

APPS = "".join(f'<div class="app"><div style="background:{c}"></div><span></span></div>'
               for c in ["#8FC7F2", "#9BD48B", "#F2C879", "#E59AB4", "#B8A5E3", "#8ED6CF", "#F29C8B"])
home = f"""<div class="wall"><div class="status"><span>18:31</span><span class="island"></span><span>●●● ▮</span></div>
<div class="apps">{APPS}<div class="app new"><img src="bilder/icon.png"><span>Poschte!</span></div></div></div>"""

first = head() + f"""
<div class="body center">
  <img class="art" src="{f.ART}/art_willkommen.jpg">
  <h3>Fast geschafft</h3>
  <p class="lead">Füge die kopierte Einladung ein. Das iPhone fragt kurz nach, ob du das erlaubst.</p>
</div>
<div class="button" style="bottom:78px">Einladung einfügen</div>
<div class="button ghost">QR-Code scannen</div>"""

def pill(key, name):
    return f'<span class="pill">{f.avatar(key, 24)}{name}</span>'


pills = f'<div class="pills">{pill("f2", "Anna")}{pill("m1", "Peter")}{pill("g3", "Lea")}</div>'
liste = head("Familie").replace('</div><div class="awning">', pills + '</div><div class="awning">') \
    + f.liste.split('<div class="awning"></div>', 1)[1] \
    .replace("<s>Butter</s>", "<s>Butter</s><small>Peter</small>").replace("<s>Zopf</s>", "<s>Zopf</s><small>Lea</small>") \
    .replace('<img src="bilder/icon.png" style=', f'<img src="{f.ART}/wagen.png" style=')

CSS = f.CSS + f"""
@font-face{{font-family:Varela;src:url({FONT})}}
.word,.title,h3{{font-family:Varela,sans-serif;font-weight:400}}
.title{{font-size:29px}}
.status{{align-items:center;height:42px;padding-top:6px}}
.island{{width:112px;height:30px;border-radius:16px;background:#000}}
.body{{padding:12px 20px;font-size:15px;line-height:1.45}}
.center{{text-align:center}}
.lead{{margin:4px 0 14px}}
.center h3{{font-size:27px;margin:14px 0 4px}}
.art{{width:100%;height:330px;object-fit:cover;border-radius:26px}}
.step{{display:flex;gap:12px;background:#fff;border-radius:20px;padding:14px;margin-bottom:10px}}
.step>b{{flex:none;width:28px;height:28px;border-radius:50%;background:#3A2A45;color:#fff;text-align:center;line-height:28px}}
.step>div{{flex:1;padding-top:3px}}
.btn{{margin-top:10px;background:#F4701B;color:#fff;font-weight:800;text-align:center;border-radius:24px;padding:12px}}
.small{{text-align:center;color:#6B6478;font-size:13px;margin-top:16px}}
.safari{{position:absolute;left:0;right:0;bottom:0;height:78px;background:#F3F1F5;display:grid;grid-template-columns:repeat(5,1fr);
  align-items:center;justify-items:center;color:#0A7AFF;font-size:22px;padding-bottom:18px}}
.safari em{{position:absolute;bottom:8px;font-style:normal;font-size:12px;color:#6B6478}}
.ring{{width:42px;height:42px;border-radius:50%;box-shadow:0 0 0 3px #F4701B;display:flex;align-items:center;justify-content:center}}
.wall{{height:100%;background:linear-gradient(165deg,#6E5A86,#2E1A47 70%);color:#fff}}
.apps{{display:grid;grid-template-columns:repeat(4,1fr);gap:22px 0;padding:26px 14px}}
.app{{display:flex;flex-direction:column;align-items:center;gap:6px;font-size:11px}}
.app div,.app img{{width:62px;height:62px;border-radius:15px}}
.app div{{opacity:.55}}
.app.new img{{box-shadow:0 0 0 4px #FFD84D}}
.pills{{display:flex;gap:7px;margin-top:8px}}
.pill{{display:flex;align-items:center;gap:6px;background:rgba(255,255,255,.14);border-radius:18px;padding:4px 11px 4px 4px;font-size:13px;font-weight:600}}
.receipt small{{font-size:13px}}
.bar,.fill{{height:6px;border-radius:3px}}
.bar img{{top:-15px;width:36px;height:36px;border-radius:0}}
.ghost{{background:#EFE6F6;color:#2E1A47;box-shadow:none}}
"""

screens = [
    (invite, "1. Einladung in Safari", "Der Link aus WhatsApp öffnet diese Seite. Hier wird noch nicht angemeldet, die Einladung bleibt gültig."),
    (home, "2. Symbol auf dem Home-Bildschirm", "Das iPhone legt das Symbol an. Ab jetzt startet Poschte! wie eine App, ohne Safari-Leisten."),
    (first, "3. Erster Start", "Erst hier wird die Einladung eingelöst. Steht jemand mit dem QR-Code daneben, geht auch Scannen."),
    (liste, "4. Danach", "Gleiche Ansichten wie auf Android: Liste, Artikelwahl, Gruppen, Einstellungen."),
]

html = f"<!doctype html><meta charset='utf-8'><style>{CSS}</style><div class='row4'>" + "".join(
    f"<figure><div class='phone'>{body}</div><figcaption><b>{title}</b>{text}</figcaption></figure>" for body, title, text in screens
) + "</div>"
(HERE / "pwa.html").write_text(html)
