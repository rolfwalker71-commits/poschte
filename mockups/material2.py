#!/usr/bin/env python3
"""Material You, three different directions: writes mockups/material2.html (render 1360 x 900 to 10-material-richtungen.png)."""
from pathlib import Path

A = "../android/app/src/main/assets"
P = {  # light palettes: primary, onPrimary, primaryContainer, onPC, secondaryContainer, onSC, tertiaryContainer, onTC, surface, container, containerHigh, onSurface, variant, outline
    "a": "#4A5FA8 #fff #DCE1FF #00164D #DDE1F9 #161B2C #FFD9E3 #3E001E #FAF8FF #EFEDF5 #E9E7F0 #1A1B21 #45464F #C6C6D0",
    "b": "#3B6A3D #fff #BCF0B8 #002106 #D4E8D0 #0F1F10 #BFE9F0 #001F24 #F7FBF1 #ECF0E8 #E6EAE2 #181D17 #424940 #C2C9BD",
    "c": "#8B4A62 #fff #FFD9E4 #3A0720 #F2DDE3 #26181C #FFDBCB #2F1400 #FFF8F8 #F8EBEE #F2E5E8 #201A1B #4F4448 #D2C3C8",
}
names = "p op pc opc sc osc tc otc sf c ch on ov ol".split()
css = "".join(f".{k}{{" + "".join(f"--{n}:{v};" for n, v in zip(names, s.split())) + "}\n" for k, s in P.items())


def av(k, n=28):
    return f'<img class="av" src="{A}/avatare/{k}.webp" style="width:{n}px;height:{n}px">'


def im(s, n=44):
    return f'<img src="{A}/artikel/{s}.webp" style="width:{n}px;height:{n}px">'


status = '<div class="status"><span>18:30</span><span>◖●●● ▮</span></div>'

# A: big expressive tiles, one hero card, floating toolbar
def tile(s, name, info, tone, big=False):
    return f'<div class="tile t{tone} {"big" if big else ""}">{im(s, 64 if big else 46)}<b>{name}</b><small>{info}</small></div>'

a = f"""<div class="phone a">{status}
<div class="top"><div><small>Wocheneinkauf</small><h1>Familie</h1></div><div class="stack">{av('f2')}{av('m1')}{av('g3')}</div></div>
<div class="hero"><div><b>7 noch zu holen</b><span>Anna ist gerade im Laden</span></div><div class="ring"><svg viewBox="0 0 48 48"><circle cx="24" cy="24" r="20"/><circle class="v" cx="24" cy="24" r="20" stroke-dasharray="38 126" transform="rotate(-90 24 24)"/></svg><i>3/10</i></div></div>
<div class="tiles">
{tile('ruebli','Rüebli','1 kg',1,True)}{tile('milch','Milch','2 l',2)}{tile('eier','Eier','6',3)}
{tile('tomate','Tomaten','',3)}{tile('gurke','Gurke','',1)}{tile('brot','Brot','dunkel',2,True)}
{tile('butter','Butter','',2)}{tile('apfel','Äpfel','5',1)}
</div>
<div class="bartool"><span class="seg on">Offen</span><span class="seg">Im Wägeli</span><span class="seg">Verlauf</span><span class="plus">＋</span></div>
</div><div class="cap">A. Kacheln, gross und farbig<br><small>Behält die Kacheln, grosse Formen, Ring statt Balken, Leiste unten statt Kopf.</small></div>"""

# B: aisle carousels, search bar on top, bottom navigation
def card(s, name, info, done=False):
    return f'<div class="card {"dn" if done else ""}"><div class="img">{im(s, 68)}</div><b>{name}</b><small>{info}</small></div>'

b = f"""<div class="phone b">{status}
<div class="search"><span>☰</span><em>Artikel suchen oder sagen …</em><span class="mic">🎙</span>{av('g3', 30)}</div>
<div class="sech"><b>Obst und Gemüse</b><span>3</span></div>
<div class="car">{card('ruebli','Rüebli','1 kg')}{card('tomate','Tomaten','!')}{card('gurke','Gurke','')}{card('apfel','Äpfel','5')}</div>
<div class="sech"><b>Milch und Eier</b><span>2</span></div>
<div class="car">{card('milch','Milch','2 l')}{card('eier','Eier','6')}{card('butter','Butter','')}</div>
<div class="sech"><b>Im Wägeli</b><span>3</span></div>
<div class="car">{card('brot','Brot','dunkel',True)}{card('schoggi','Schoggi','',True)}</div>
<div class="nav"><div class="n on"><u>🛒</u>Einkauf</div><div class="n"><u>👥</u>Gruppe</div><div class="n"><u>🕘</u>Verlauf</div><div class="n"><u>⚙</u>Mehr</div></div>
</div><div class="cap">B. Gänge als Karussell<br><small>Suche zuoberst, Gänge wie im Laden, Navigationsleiste unten.</small></div>"""

# C: plain, calm list with swipe, bottom app bar + FAB, list switcher
def li(s, name, info, done=False, extra=""):
    return f'<div class="li {"done" if done else ""}"><div class="rd">{"✓" if done else ""}</div>{im(s, 40)}<div class="t"><b>{name}</b><small>{info}</small></div>{extra}</div>'

c = f"""<div class="phone c">{status}
<div class="ctop"><div class="drop">Familie ▾</div><div class="stack">{av('f2', 30)}{av('m1', 30)}{av('g3', 30)}</div></div>
<div class="prog"><div style="width:30%"></div></div>
<div class="who"><span>{av('f2', 22)}Anna im Laden</span><span class="chip">Ich gehe auch</span></div>
{li('ruebli','Rüebli','1 kg · Gemüse')}
{li('tomate','Tomaten','Gemüse','', '<span class="nf">Nicht gefunden</span>')}
{li('gurke','Gurke','Gemüse')}
{li('milch','Milch','2 l · Milch')}
{li('eier','Eier','6 · Milch')}
<div class="done-h">Im Wägeli · 3 ▾</div>
{li('brot','Brot','dunkel', True)}
<div class="bapp"><span>☰</span><span>🔍</span><span>🎙</span><div class="fab2">＋</div></div>
</div><div class="cap">C. Ruhige Liste<br><small>Zeilen ohne Karten, wischen zum Abhaken, Bottom App Bar mit FAB.</small></div>"""

html = f"""<!doctype html><meta charset=utf-8><style>
{css}
*{{box-sizing:border-box;margin:0}}
body{{font:14px Roboto,"Helvetica Neue",Arial,sans-serif;background:#E9E7EC;padding:26px 40px;width:1360px}}
.row{{display:flex;gap:34px}} .row>div{{width:402px}}
.phone{{position:relative;height:790px;border-radius:40px;border:10px solid #111;background:var(--sf);color:var(--on);overflow:hidden;padding:0 16px}}
.status{{display:flex;justify-content:space-between;font-size:12px;padding:10px 8px 0}}
.cap{{margin-top:14px;font-size:15px;font-weight:600;line-height:1.4}} .cap small{{font-weight:400;color:#444;font-size:13px}}
.av{{border-radius:50%;border:2px solid var(--sf);margin-left:-8px;background:var(--sc)}}
.stack{{display:flex;padding-left:8px}}
small{{color:var(--ov);font-size:12px}}
/* A */
.a .top{{display:flex;justify-content:space-between;align-items:flex-end;margin:22px 6px 14px}} .a h1{{font-size:38px;font-weight:500;letter-spacing:-.5px;line-height:1.05}}
.hero{{background:var(--pc);color:var(--opc);border-radius:32px 32px 32px 10px;padding:18px 22px;display:flex;justify-content:space-between;align-items:center}}
.hero b{{font-size:22px;font-weight:500;display:block}} .hero span{{font-size:13px;opacity:.8}}
.ring{{position:relative;width:64px;height:64px}} .ring svg{{width:64px;height:64px}} .ring circle{{fill:none;stroke:#fff8;stroke-width:6}} .ring .v{{stroke:var(--p);stroke-linecap:round}}
.ring i{{position:absolute;inset:0;display:grid;place-items:center;font-style:normal;font-size:13px;font-weight:600}}
.tiles{{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:10px}}
.tile{{border-radius:24px;padding:12px;display:flex;flex-direction:column;gap:2px;min-height:104px;justify-content:flex-end}}
.tile.big{{grid-row:span 2;border-radius:32px}} .tile b{{font-weight:500;font-size:15px}}
.t1{{background:var(--pc);color:var(--opc)}} .t2{{background:var(--sc);color:var(--osc)}} .t3{{background:var(--tc);color:var(--otc)}} .tile small{{color:inherit;opacity:.7}}
.tile img{{align-self:flex-start;margin-bottom:auto;border-radius:16px;background:#fff9;padding:3px}}
.bartool{{position:absolute;left:16px;right:16px;bottom:22px;height:64px;border-radius:32px;background:var(--ch);box-shadow:0 2px 10px #0002;display:flex;align-items:center;gap:4px;padding:0 8px}}
.seg{{padding:10px 14px;border-radius:20px;font-weight:500;font-size:13px;color:var(--ov)}} .seg.on{{background:var(--sc);color:var(--osc)}}
.plus{{margin-left:auto;width:48px;height:48px;border-radius:24px;background:var(--p);color:var(--op);display:grid;place-items:center;font-size:26px}}
/* B */
.search{{margin-top:12px;height:56px;border-radius:28px;background:var(--ch);display:flex;align-items:center;gap:12px;padding:0 10px 0 18px;box-shadow:0 1px 4px #0002}} .search em{{flex:1;color:var(--ov);font-style:normal;font-size:15px}}
.sech{{display:flex;justify-content:space-between;align-items:center;margin:16px 6px 8px}} .sech b{{font-size:18px;font-weight:500}} .sech span{{background:var(--sc);color:var(--osc);border-radius:12px;padding:2px 10px;font-weight:600;font-size:12px}}
.car{{display:flex;gap:8px;overflow:hidden;margin:0 -16px;padding:0 16px}}
.card{{flex:none;width:118px;height:150px;border-radius:28px;background:var(--pc);color:var(--opc);padding:10px;display:flex;flex-direction:column}} .card:nth-child(2){{background:var(--sc);color:var(--osc)}} .card:nth-child(3){{background:var(--tc);color:var(--otc)}} .card:nth-child(4){{background:var(--c)}}
.card .img{{flex:1;display:grid;place-items:center;background:#fff8;border-radius:20px;margin-bottom:8px}} .card b{{font-weight:500}} .card small{{color:inherit;opacity:.7;min-height:15px}}
.card.dn{{opacity:.55}} .card.dn b{{text-decoration:line-through}}
.nav{{position:absolute;left:0;right:0;bottom:0;height:80px;background:var(--ch);display:flex;justify-content:space-around;padding-top:12px;font-size:12px;font-weight:500}}
.n{{display:flex;flex-direction:column;align-items:center;gap:4px;color:var(--ov)}} .n u{{text-decoration:none;width:60px;height:30px;border-radius:15px;display:grid;place-items:center;font-size:16px}} .n.on{{color:var(--on)}} .n.on u{{background:var(--sc)}}
/* C */
.ctop{{display:flex;justify-content:space-between;align-items:center;height:60px;margin-top:6px}} .drop{{font-size:26px;font-weight:500}}
.prog{{height:4px;border-radius:2px;background:var(--ch);margin:4px 4px 12px}} .prog div{{height:4px;border-radius:2px;background:var(--p)}}
.who{{display:flex;justify-content:space-between;align-items:center;font-size:13px;color:var(--ov);margin:0 4px 6px}} .who span:first-child{{display:flex;gap:8px;align-items:center}} .who .av{{margin:0}}
.chip{{border:1px solid var(--ol);border-radius:10px;padding:6px 12px;font-weight:500;color:var(--on)}}
.li{{display:flex;align-items:center;gap:14px;height:64px;padding:0 6px;border-bottom:1px solid var(--c)}}
.rd{{width:24px;height:24px;border-radius:50%;border:2px solid var(--ol);display:grid;place-items:center;font-size:14px;flex:none}} .li.done .rd{{background:var(--p);border-color:var(--p);color:var(--op)}}
.li .t{{flex:1;display:flex;flex-direction:column}} .li b{{font-weight:500;font-size:16px}} .li.done b{{text-decoration:line-through;color:var(--ov)}}
.nf{{font-size:11px;font-weight:500;background:var(--tc);color:var(--otc);border-radius:8px;padding:4px 8px}}
.done-h{{margin:14px 6px 2px;font-size:13px;font-weight:600;color:var(--p)}}
.bapp{{position:absolute;left:0;right:0;bottom:0;height:84px;background:var(--c);display:flex;align-items:center;gap:26px;padding:0 24px;font-size:22px;color:var(--ov)}}
.fab2{{margin-left:auto;width:60px;height:60px;border-radius:18px;background:var(--pc);color:var(--opc);display:grid;place-items:center;font-size:30px;box-shadow:0 2px 8px #0003}}
</style><div class="row"><div>{a}</div><div>{b}</div><div>{c}</div></div>"""
(Path(__file__).parent / "material2.html").write_text(html)
