#!/usr/bin/env python3
"""UI proposals (category colours, list header, list view, swipe, done animation): writes ui-vorschlaege.html."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
A = "../android/app/src/main/assets"
SRC = HERE.parent / "android/app/src/main/assets/artikel"


def cut(slug, thresh=22):
    out = HERE / "bilder/frei" / f"{slug}.png"
    if out.exists():
        return
    im = Image.open(SRC / f"{slug}.webp").convert("RGBA")
    im.save(out)


# category: light bg, light text, dark bg, dark text
CAT = {
    "gemuese": ("Obst & Gemüse", "#DDEFD0", "#1B3A10", "#2C4A22", "#CFEBBF"),
    "milch": ("Milch & Eier", "#D8E6FA", "#0C2D57", "#27405F", "#CFE0FA"),
    "brot": ("Brot & Backwaren", "#F8E6C4", "#4A3000", "#55411A", "#F6DFAE"),
    "fleisch": ("Fleisch", "#F9D9DC", "#511422", "#5A2D35", "#F7D3D8"),
    "getraenke": ("Getränke", "#E4DEF8", "#2A1E5C", "#3E3566", "#E0D8FA"),
}
names = "p op pc opc sc osc sf c ch on ov ol".split()
PAL = {
    "hell": "#4A5FA8 #fff #DCE1FF #00164D #DDE1F9 #161B2C #FAF8FF #EFEDF5 #E9E7F0 #1A1B21 #45464F #C6C6D0",
    "dunkel": "#B6C4FF #182E78 #31478F #DCE1FF #404659 #DDE1F9 #121318 #1E1F25 #292A2F #E3E2E9 #C6C6D0 #45464F",
}
css = "".join(f".{k}{{" + "".join(f"--{n}:{v};" for n, v in zip(names, s.split())) + "}\n" for k, s in PAL.items())
for k, (_, lb, lt, db, dt) in CAT.items():
    css += f".hell .k-{k}{{--kb:{lb};--kt:{lt}}} .dunkel .k-{k}{{--kb:{db};--kt:{dt}}}\n"


def av(k, n=28):
    return f'<img class="av" src="{A}/avatare/{k}.webp" style="width:{n}px;height:{n}px">'


def im(slug, n):
    cut(slug)
    return f'<img class="p" src="bilder/frei/{slug}.png" style="width:{n}px;height:{n}px">'


status = '<div class="status"><span>18:30</span><span>◖●●● ▮</span></div>'
bar = '<div class="bartool"><span class="seg on">Offen</span><span class="seg">Im Wägeli</span><span class="seg">Verlauf</span><span class="plus">＋</span></div>'


def head():
    segs = "".join(f'<i class="k-{k}" style="flex:{w}"></i>' for k, w in [("gemuese", 4), ("milch", 3), ("brot", 2), ("fleisch", 1), ("getraenke", 2)])
    return f"""<div class="top"><div><small>Wocheneinkauf ▾</small><h1>Familie</h1></div><div class="stack">{av('f2')}{av('m1')}{av('g3')}</div></div>
<div class="hero"><div class="hl"><b>12 von 20 erledigt</b><span>Anna ist im Laden</span></div>
<div class="sum"><small>geschätzt</small><b>CHF 63.40</b></div>
<div class="seg3">{segs}</div></div>"""


def tile(slug, name, info, cat, price="", big=False):
    return (f'<div class="tile k-{cat} {"big" if big else ""}"><span class="pr">{price}</span>{im(slug, 84 if big else 58)}'
            f'<b>{name}</b><small>{info or "&nbsp;"}</small></div>')


def kacheln(mode, swipe=False):
    t = [tile("ruebli", "Rüebli", "1 kg", "gemuese", "2.40", True), tile("milch", "Milch", "2 l", "milch", "3.80"), tile("eier", "Eier", "6", "milch", "3.20"),
         tile("tomate", "Tomaten", "", "gemuese", "2.90"), tile("brot", "Brot", "dunkel", "brot", "4.10", True), tile("hackfleisch", "Hackfleisch", "500 g", "fleisch", "8.90"),
         tile("butter", "Butter", "", "milch", "3.60"), tile("cola", "Cola", "6 x", "getraenke", "7.50")]
    snack = ""
    if swipe:
        t[1] = ('<div class="tile k-milch swiping"><span class="pr">3.80</span>' + im("milch", 58) + "<b>Milch</b><small>2 l</small>"
                '<div class="swhint"><i>✓</i></div></div>')
        snack = '<div class="snack">Milch gekauft<b>Rückgängig</b></div>'
    return f'<div class="phone {mode}">{status}{head()}<div class="tiles">{"".join(t)}</div>{snack}{bar}</div>'


def row(slug, name, info, cat, price="", done=False, swipe=False):
    cls = "row k-" + cat + (" done" if done else "")
    check = '<span class="chk on">✓</span>' if done else '<span class="chk"></span>'
    r = f'<div class="{cls}{" swiped" if swipe else ""}"><span class="strip"></span><span class="thumb">{im(slug, 40)}</span><div class="rt"><b>{name}</b><small>{info}</small></div><span class="rp">{price}</span>{check}</div>'
    if swipe:
        r = f'<div class="swrap k-{cat}"><div class="swbg">✓ Gekauft</div>{r}</div>'
    return r


def sect(cat, n):
    return f'<div class="sec k-{cat}"><i></i><b>{CAT[cat][0]}</b><small>{n}</small></div>'


def liste(mode, swipe=False):
    body = (sect("gemuese", 2) + row("ruebli", "Rüebli", "1 kg", "gemuese", "2.40") + row("tomate", "Tomaten", "", "gemuese", "2.90")
            + sect("milch", 3) + row("milch", "Milch", "2 l", "milch", "3.80", swipe=swipe) + row("eier", "Eier", "6", "milch", "3.20") + row("butter", "Butter", "", "milch", "3.60")
            + sect("brot", 1) + row("brot", "Brot", "dunkel", "brot", "4.10")
            + '<div class="sec gone"><i></i><b>Im Wägeli</b><small>2</small></div>' + row("cola", "Cola", "6 x", "getraenke", "7.50", done=True))
    snack = '<div class="snack">Milch gekauft<b>Rückgängig</b></div>' if swipe else ""
    return f'<div class="phone {mode}">{status}{head()}<div class="rows">{body}</div>{snack}{bar}</div>'


def frame(title, sub, cls, extra=""):
    return f'<div class="fr"><div class="stage hell">{extra}<div class="tile k-milch anim {cls}">{im("milch", 58)}<b>Milch</b><small>2 l</small><em>✓</em></div></div><b>{title}</b><small>{sub}</small></div>'


strip = ('<div class="strip4">' + frame("1 · Tippen", "0 ms", "a0") + '<span class="arrow">→</span>' + frame("2 · Haken", "0–150 ms", "a1")
         + '<span class="arrow">→</span>' + frame("3 · Schrumpfen", "150–350 ms", "a2") + '<span class="arrow">→</span>' + frame("4 · Ins Wägeli", "350–600 ms", "a3") + "</div>")

html = f"""<!doctype html><meta charset=utf-8><style>
{css}
*{{box-sizing:border-box;margin:0}}
body{{font:14px Roboto,"Helvetica Neue",Arial,sans-serif;background:#E9E7EC;padding:26px 30px;width:1700px}}
.row1{{display:flex;gap:28px}} .col{{width:390px}} .cap{{margin-top:12px;font-size:15px;font-weight:600}} .capn{{font-size:13px;color:#555;margin-top:2px}}
.phone{{position:relative;height:800px;border-radius:40px;border:10px solid #111;background:var(--sf);color:var(--on);overflow:hidden;padding:0 16px}}
.status{{display:flex;justify-content:space-between;font-size:12px;padding:10px 8px 0}}
.av{{border-radius:50%;border:2px solid var(--sf);margin-left:-8px;background:var(--sc)}} .stack{{display:flex;padding-left:8px}}
small{{color:var(--ov);font-size:12px}} .p{{object-fit:contain;filter:drop-shadow(0 3px 3px #0002)}}
.top{{display:flex;justify-content:space-between;align-items:flex-end;margin:16px 6px 10px}} h1{{font-size:34px;font-weight:500;letter-spacing:-.5px;line-height:1.05}}
.hero{{background:var(--pc);color:var(--opc);border-radius:30px 30px 30px 10px;padding:14px 20px 16px;display:grid;grid-template-columns:1fr auto;gap:2px 10px;align-items:center}}
.hero b{{font-size:19px;font-weight:500;display:block}} .hero span{{font-size:12px;opacity:.8}} .hero small{{color:inherit;opacity:.7;display:block;text-align:right}}
.sum b{{font-size:19px;text-align:right}} .seg3{{grid-column:1/3;display:flex;gap:3px;height:8px;margin-top:10px}}
.seg3 i{{border-radius:4px;background:var(--kb);filter:saturate(2.2) brightness(.85)}} .seg3 i:nth-child(n+4){{opacity:.35}}
.tiles{{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:10px}}
.tile{{position:relative;border-radius:26px;padding:12px;display:flex;flex-direction:column;min-height:104px;justify-content:flex-end;background:var(--kb);color:var(--kt)}}
.tile.big{{grid-row:span 2;border-radius:34px}} .tile b{{font-weight:500;font-size:15px}} .tile small{{color:inherit;opacity:.85}}
.tile .p{{margin-bottom:auto;margin-left:-4px}} .pr{{position:absolute;right:12px;top:10px;font-size:12px;opacity:.85}}
.swiping{{transform:translateX(34px) rotate(3deg);box-shadow:0 6px 14px #0004;z-index:2}} .swhint{{position:absolute;left:-46px;top:0;bottom:0;width:70px;border-radius:26px;background:#3B8F4C;color:#fff;display:grid;place-items:center;font-size:26px;z-index:-1}} .swhint i{{font-style:normal;margin-right:22px}}
.bartool{{position:absolute;left:16px;right:16px;bottom:22px;height:64px;border-radius:32px;background:var(--ch);box-shadow:0 2px 10px #0003;display:flex;align-items:center;gap:4px;padding:0 8px}}
.seg{{padding:10px 14px;border-radius:20px;font-weight:500;font-size:13px;color:var(--ov)}} .seg.on{{background:var(--sc);color:var(--osc)}}
.plus{{margin-left:auto;width:48px;height:48px;border-radius:24px;background:var(--p);color:var(--op);display:grid;place-items:center;font-size:26px}}
.snack{{position:absolute;left:24px;right:24px;bottom:96px;background:#2F3036;color:#fff;border-radius:14px;padding:14px 18px;display:flex;justify-content:space-between;font-size:14px}} .snack b{{color:#B6C4FF;font-weight:500}}
.rows{{margin-top:8px}} .sec{{display:flex;align-items:center;gap:8px;margin:10px 6px 4px;color:var(--ov)}} .sec i{{width:10px;height:10px;border-radius:5px;background:var(--kt)}} .sec b{{font-size:12px;font-weight:600;letter-spacing:.3px;color:var(--on)}} .sec small{{margin-left:auto}}
.sec.gone i{{background:var(--ov)}}
.row{{position:relative;display:flex;align-items:center;gap:12px;height:58px;padding:0 14px 0 10px;border-radius:20px;background:var(--kb);color:var(--kt);margin-bottom:5px}}
.strip{{display:none}} .thumb{{width:44px;height:44px;border-radius:50%;background:#fff6;display:grid;place-items:center}} .rt{{flex:1}} .rt b{{display:block;font-weight:500;font-size:15px}} .rt small{{color:inherit;opacity:.85}}
.rp{{font-size:12px;opacity:.85}} .chk{{width:26px;height:26px;border-radius:13px;border:2px solid currentColor;opacity:.6;display:grid;place-items:center;font-size:14px}} .chk.on{{background:#3B8F4C;border-color:#3B8F4C;color:#fff;opacity:1}}
.row.done{{background:var(--ch);color:var(--ov)}} .row.done b{{text-decoration:line-through}} .row.done .p{{opacity:.5;filter:grayscale(1)}}
.swrap{{position:relative;margin-bottom:5px}} .swbg{{position:absolute;inset:0 0 0 0;border-radius:20px;background:#3B8F4C;color:#fff;display:flex;align-items:center;padding-left:20px;font-weight:500}} .swrap .row{{margin:0;transform:translateX(96px);box-shadow:0 3px 8px #0003}}
.block{{margin-top:34px}} .block h2{{font-size:18px;font-weight:600;margin-bottom:14px}}
.strip4{{display:flex;align-items:center;gap:14px;background:#fff;border-radius:28px;padding:26px 30px;width:fit-content}}
.fr{{width:170px;display:flex;flex-direction:column;gap:4px;font-size:13px}} .fr small{{color:#666}} .arrow{{font-size:26px;color:#999}}
.stage{{height:170px;border-radius:22px;background:var(--sf);display:grid;place-items:center;overflow:hidden;position:relative;border:1px solid #0001}}
.anim{{width:104px;min-height:112px;position:relative}} .anim em{{display:none;position:absolute;right:8px;top:8px;width:28px;height:28px;border-radius:14px;background:#3B8F4C;color:#fff;font-style:normal;place-items:center}}
.a1{{transform:scale(.95)}} .a1 em{{display:grid}} .a2{{transform:scale(.7) translateY(30px);opacity:.55}} .a2 em{{display:grid}}
.a3{{transform:scale(.5) translateY(80px);opacity:.25}} .a3 em{{display:grid}}
.legend{{display:flex;gap:10px;flex-wrap:wrap;margin-top:12px}} .legend span{{border-radius:12px;padding:8px 14px;font-weight:500;background:var(--kb);color:var(--kt)}}
</style><div class="row1">
<div class="col">{kacheln('hell')}<div class="cap">Kacheln, hell</div><div class="capn">Kategorie-Farben, neuer Kopf mit Fortschritt und Preis</div></div>
<div class="col">{kacheln('dunkel')}<div class="cap">Kacheln, dunkel</div><div class="capn">Dieselben Farben, abgedunkelt</div></div>
<div class="col">{liste('hell')}<div class="cap">Neue Listenansicht, hell</div><div class="capn">Zeilen nach Kategorie, Daumen-Haken rechts</div></div>
<div class="col">{liste('dunkel')}<div class="cap">Neue Listenansicht, dunkel</div><div class="capn">Gekauftes wandert nach unten und wird grau</div></div>
</div>
<div class="row1 block"><div class="col">{kacheln('hell', True)}<div class="cap">Wischen auf der Kachel</div><div class="capn">Nach rechts: gekauft, Rückgängig-Leiste</div></div>
<div class="col">{liste('hell', True)}<div class="cap">Wischen in der Liste</div><div class="capn">Rechts: gekauft, links: löschen, beides mit Rückgängig</div></div>
<div style="width:760px"><h2 style="font-size:18px;font-weight:600;margin:0 0 14px">Erledigt-Animation (600 ms)</h2>{strip}
<h2 style="font-size:18px;font-weight:600;margin:30px 0 12px">Kategorie-Farben</h2><div class="legend hell">{"".join(f'<span class="k-{k}">{v[0]}</span>' for k, v in CAT.items())}</div>
<p style="margin-top:14px;color:#555;font-size:13px;max-width:700px">Jede Kategorie bekommt einen eigenen Ton; die Farbe steckt in Kachel, Zeile, Abschnitt und im Fortschrittsbalken. Aus 16 Kategorien werden 6 Farbfamilien, damit es ruhig bleibt.</p></div>
</div>"""
(HERE / "ui-vorschlaege.html").write_text(html)
