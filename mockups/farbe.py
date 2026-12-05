#!/usr/bin/env python3
"""Mockup "more colour": writes mockups/farbe.html from the app's own pictures."""
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = "../android/app/src/main/assets"
ART = "../android/app/src/main/res/drawable-nodpi"

# One colour per aisle: the tile tells where in the shop the item is.
GREEN, WARM, BLUE, RED, YELLOW, PINK = "#D6F0C8", "#FFE2B8", "#D3E9FB", "#FFD6CF", "#FFEFA6", "#F6D9EE"


def img(slug, size):
    return f'<img src="{ASSETS}/artikel/{slug}.webp" style="width:{size}px;height:{size}px">'


def tile(slug, name, colour, info="", flag=""):
    mark = f'<b class="flag">{flag}</b>' if flag else ""
    extra = f"<small>{info}</small>" if info else ""
    return f'<div class="tile" style="background:{colour}">{mark}<div class="plate">{img(slug, 50)}</div><span>{name}</span>{extra}</div>'


def avatar(key, size=34):
    return f'<img class="av" src="{ASSETS}/avatare/{key}.webp" style="width:{size}px;height:{size}px">'


def top(title, right="", sub=""):
    logo = '<img class="logo" src="bilder/icon.png">'
    return f"""<div class="head">
  <div class="status"><span>18:30</span><span>●●● ▮</span></div>
  <div class="brand">{logo}<div class="word">Poschte<i>!</i></div><div class="right">{right}</div></div>
  <div class="title">{title}</div>{f'<div class="sub">{sub}</div>' if sub else ''}
</div><div class="awning"></div>"""


liste = top(
    "Familie",
    avatar("f2") + avatar("m1") + avatar("g3") + '<span class="gear">⚙</span>',
) + f"""
<div class="chips"><span class="chip on">Wocheneinkauf</span><span class="chip">Baumarkt</span><span class="chip">Fest am Samstag</span></div>
<div class="progress">
  <div class="row"><b>7 noch zu holen</b><span>3 von 10 im Wägeli</span></div>
  <div class="bar"><div class="fill" style="width:30%"></div><img src="bilder/icon.png" style="left:calc(30% - 17px)"></div>
</div>
<div class="grid">
  {tile('ruebli', 'Rüebli', GREEN, '1 kg')}
  {tile('banane', 'Bananen', GREEN)}
  {tile('tomate', 'Tomaten', GREEN, '', '!')}
  {tile('gurke', 'Gurke', GREEN)}
  {tile('brot', 'Brot', WARM, 'dunkel')}
  {tile('milch', 'Milch', BLUE, '2 l')}
  {tile('eier', 'Eier', BLUE, '6')}
</div>
<div class="receipt"><b>Gerade gekauft</b>
  <div>{avatar('m1', 24)}<s>Butter</s><em>18:12</em></div>
  <div>{avatar('g3', 24)}<s>Zopf</s><em>18:09</em></div>
</div>
<div class="button">＋ Artikel hinzufügen</div>"""


def group(name, colour, entries):
    return f'<div class="aisle"><span style="background:{colour}"></span>{name}</div><div class="grid">' + "".join(
        tile(s, n, colour) for s, n in entries
    ) + "</div>"


def cat(slug, name, colour, on=False):
    return f'<div class="cat{" on" if on else ""}"><div style="background:{colour}"><p>{img(slug, 38)}</p></div>{name}</div>'


wahl = f"""<div class="head slim"><div class="status"><span>18:31</span><span>●●● ▮</span></div>
  <div class="search"><span>←</span><div>Artikel suchen</div><span>🎤</span></div></div><div class="awning"></div>
<div class="cats">{cat('apfel', 'Gemüse', GREEN, True)}{cat('brot', 'Brot', WARM)}{cat('milch', 'Milch', BLUE)}{cat('poulet', 'Fleisch', RED)}{cat('spaghetti', 'Vorrat', YELLOW)}{cat('schoggi', 'Süsses', PINK)}</div>
""" + group("Früchte und Gemüse", GREEN, [("ruebli", "Rüebli"), ("apfel", "Äpfel"), ("banane", "Bananen"), ("tomate", "Tomaten"),
                                            ("gurke", "Gurke"), ("zwiebeln", "Zwiebeln"), ("broccoli", "Broccoli"), ("lauch", "Lauch")]) \
    + group("Brot und Backwaren", WARM, [("brot", "Brot"), ("zopf", "Zopf"), ("gipfeli", "Gipfeli"), ("ruchbrot", "Ruchbrot")]) \
    + '<div class="button">3 Artikel hinzufügen</div>'


fertig = top("Familie", avatar("f2") + avatar("m1") + '<span class="gear">⚙</span>') + f"""
<div class="chips"><span class="chip on">Wocheneinkauf</span><span class="chip">Baumarkt</span></div>
<div class="done">
  <img src="{ART}/art_laden.jpg">
  <h3>Alles im Wägeli!</h3>
  <p>Nichts mehr zu holen. Was fehlt als Nächstes?</p>
</div>
<div class="quick"><b>Oft gebraucht</b><div class="grid">
  {tile('milch', 'Milch', BLUE)}{tile('brot', 'Brot', WARM)}{tile('eier', 'Eier', BLUE)}{tile('banane', 'Bananen', GREEN)}
</div></div>
<div class="button">＋ Artikel hinzufügen</div>"""


def member(key, name, info):
    return f'<div class="member">{avatar(key, 46)}<div><b>{name}</b><small>{info}</small></div></div>'


gruppe = top("Deine Gruppen", '<span class="gear">←</span>') + f"""
<div class="card art"><img src="{ART}/art_gruppe.jpg"></div>
<div class="card" style="border-top:7px solid #F4701B"><div class="cardhead"><b>Familie</b><span>3 Personen</span></div>
  {member('f2', 'Anna', 'du, Gruppe erstellt')}{member('m1', 'Peter', 'ist gerade im Laden')}{member('g3', 'Lea', 'dabei seit 28.11.2026')}
</div>
<div class="card" style="border-top:7px solid #1F7A50"><div class="cardhead"><b>Ferienhaus</b><span>2 Personen</span></div>
  {member('f2', 'Anna', 'du, Gruppe erstellt')}{member('m4', 'Marco', 'dabei seit 02.12.2026')}
</div>
<div class="button">Jemanden einladen (QR-Code)</div>"""

CSS = """
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:-apple-system,Roboto,Helvetica,sans-serif;color:#2E1A47;background:#E9E4EE;width:1760px;padding:30px 24px}
.row4{display:flex;gap:32px}
figure{width:404px}
figcaption{font-size:17px;line-height:1.45;margin-top:16px;padding:0 6px}
figcaption b{display:block;font-size:20px;margin-bottom:4px}
.phone{width:404px;height:858px;border:7px solid #17101F;border-radius:48px;overflow:hidden;background:#FFF9EF;position:relative}
.head{background:#3A2A45;color:#fff;padding:0 18px 10px}
.status{display:flex;justify-content:space-between;font-size:12px;padding:10px 8px 8px;opacity:.85}
.brand{display:flex;align-items:center;gap:10px;height:46px}
.logo{width:42px;height:42px;border-radius:12px;box-shadow:0 0 0 2px rgba(255,255,255,.25)}
.word{font-family:'Arial Rounded MT Bold',sans-serif;font-size:25px}
.word i{font-style:normal;color:#F4701B}
.right{margin-left:auto;display:flex;align-items:center}
.right .av{margin-left:-8px;border:2px solid #3A2A45}
.av{border-radius:50%}
.plate img,.cat div img{border-radius:12px}
.cat div{background-clip:border-box}
.gear{font-size:22px;margin-left:12px}
.title{font-family:'Arial Rounded MT Bold',sans-serif;font-size:31px;margin-top:8px}
/* the market stall awning: the one decoration that repeats on every screen */
.awning{height:22px;background:radial-gradient(circle at 22px 0,#F4701B 21px,transparent 22px) 0 0/88px 22px repeat-x,
  radial-gradient(circle at 22px 0,#FFD84D 21px,transparent 22px) 44px 0/88px 22px repeat-x}
.chips{display:flex;gap:8px;padding:8px 14px;white-space:nowrap;overflow:hidden}
.chip{border-radius:20px;padding:8px 14px;font-size:14px;font-weight:600;background:#EFE6F6}
.chip.on{background:#F4701B;color:#fff}
.progress{margin:2px 14px 4px;background:#fff;border-radius:20px;padding:12px 16px 16px}
.progress .row{display:flex;justify-content:space-between;font-size:13px;align-items:baseline}
.progress .row b{font-size:18px}
.bar{height:12px;border-radius:6px;background:#EFE6F6;margin-top:16px;position:relative}
.fill{height:12px;border-radius:6px;background:#1F7A50}
.bar img{position:absolute;top:-12px;width:34px;height:34px;border-radius:10px}
.grid{display:grid;grid-template-columns:repeat(4,1fr);gap:6px;padding:6px 14px}
.tile{border-radius:18px;min-height:104px;display:flex;flex-direction:column;align-items:center;padding:7px 2px;position:relative}
.plate{width:58px;height:58px;border-radius:18px;background:#fff;display:flex;align-items:center;justify-content:center}
.tile span{font-size:12px;font-weight:700;margin-top:5px;text-align:center}
.tile small{font-size:11px;opacity:.7}
.flag{position:absolute;top:5px;right:7px;width:19px;height:19px;border-radius:50%;background:#E2432F;color:#fff;font-size:13px;text-align:center;line-height:19px}
.receipt{position:absolute;left:0;right:0;bottom:74px;background:#fff;border-radius:24px 24px 0 0;padding:12px 18px;font-size:14px}
.receipt div{display:flex;align-items:center;gap:8px;margin-top:7px;color:#6B6478}
.receipt em{margin-left:auto;font-style:normal;font-weight:600;color:#2E1A47}
.button{position:absolute;left:16px;right:16px;bottom:14px;height:52px;border-radius:26px;background:#F4701B;color:#fff;font-weight:800;font-size:16px;display:flex;align-items:center;justify-content:center;box-shadow:0 6px 16px rgba(244,112,27,.35)}
.slim{padding-bottom:14px}
.search{display:flex;align-items:center;gap:10px;font-size:20px}
.search div{flex:1;background:#fff;color:#6B6478;border-radius:26px;padding:14px 18px;font-size:16px}
.cats{display:flex;justify-content:space-between;padding:6px 14px 2px}
.cat{display:flex;flex-direction:column;align-items:center;font-size:11px;font-weight:700;gap:4px}
.cat div{width:54px;height:54px;border-radius:18px;display:flex;align-items:center;justify-content:center;border:3px solid transparent}
.cat p{width:42px;height:42px;border-radius:13px;background:#fff;display:flex;align-items:center;justify-content:center}
.cat.on div{border-color:#F4701B}
.aisle{font-weight:800;font-size:15px;padding:10px 18px 2px;display:flex;align-items:center;gap:8px}
.aisle span{width:14px;height:14px;border-radius:5px;display:inline-block;filter:saturate(1.7) brightness(.85)}
.done{text-align:center;padding:4px 18px}
.done img{width:100%;border-radius:26px;height:236px;object-fit:cover}
.done h3{font-family:'Arial Rounded MT Bold',sans-serif;font-size:25px;margin-top:12px}
.done p{font-size:14px;color:#6B6478;margin-top:4px}
.quick{padding-top:16px}.quick>b{padding:0 18px;font-size:15px}
.card{margin:8px 14px;background:#fff;border-radius:20px;padding:12px 16px;overflow:hidden}
.card.art{padding:0;height:150px}.card.art img{width:100%;height:150px;object-fit:cover}
.cardhead{display:flex;justify-content:space-between;align-items:baseline;margin-bottom:6px}
.cardhead b{font-size:19px}.cardhead span{font-size:13px;color:#6B6478}
.member{display:flex;align-items:center;gap:12px;padding:5px 0}
.member b{display:block;font-size:15px}.member small{font-size:12px;color:#6B6478}
"""

screens = [
    (liste, "Liste", "Kopf in Aubergine mit Logo und Schriftzug, darunter eine Markise wie am Marktstand. Das Wägeli zeigt den Fortschritt. Jede Abteilung hat ihre Kachelfarbe."),
    (wahl, "Artikelwahl", "Runde Kategorie-Knöpfe mit Bild statt grauer Chips. Dieselben Farben wie auf der Liste, damit man die Abteilung auf einen Blick erkennt."),
    (fertig, "Alles erledigt", "Statt einer leeren Seite: Illustration und die oft gebrauchten Artikel zum direkten Antippen."),
    (gruppe, "Gruppen", "Illustration oben, jede Gruppe als Karte mit eigener Farbe, Avatare gross und mit Status."),
]

html = f"<!doctype html><meta charset='utf-8'><style>{CSS}</style><div class='row4'>" + "".join(
    f"<figure><div class='phone'>{body}</div><figcaption><b>{title}</b>{text}</figcaption></figure>" for body, title, text in screens
) + "</div>"
(HERE / "farbe.html").write_text(html)
