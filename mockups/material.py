#!/usr/bin/env python3
"""Mockup "Material You": writes mockups/material.html (render: Chromium, window 1360 x 900, to 09-material.png)."""
from pathlib import Path

A = "../android/app/src/main/assets"

# Tonal palettes as Material You would derive them from a wallpaper (light, dark, other wallpaper).
PAL = {
    "hell": dict(p="#00696A", op="#fff", pc="#9CF1F1", opc="#002020", sc="#CCE8E7", osc="#051F1F", sf="#F4FBFA", sl="#EEF5F4",
                 sc2="#E8EFEE", sh="#E2E9E9", ov="#3F4948", ol="#BEC8C8", on="#161D1D", tc="#D8E2FF", otc="#001A41", bg="#DDE4E4"),
    "dunkel": dict(p="#80D5D5", op="#003737", pc="#004F50", opc="#9CF1F1", sc="#334B4B", osc="#CCE8E7", sf="#0E1514", sl="#161D1D",
                   sc2="#1A2121", sh="#252B2B", ov="#BEC8C8", ol="#3F4948", on="#DDE4E3", tc="#2C4678", otc="#D8E2FF", bg="#050A0A"),
    "warm": dict(p="#8F4C00", op="#fff", pc="#FFDCC2", opc="#2E1500", sc="#F2DFD1", osc="#2A1709", sf="#FFF8F5", sl="#FCF1EA",
                 sc2="#F6EBE3", sh="#F0E5DD", ov="#51443B", ol="#D5C3B7", on="#201A16", tc="#D9E7CB", otc="#142109", bg="#E8DDD4"),
}


def av(k, n=26):
    return f'<img class="av" src="{A}/avatare/{k}.webp" style="width:{n}px;height:{n}px">'


def row(slug, name, info="", done=False, flag=False):
    cls = "item done" if done else "item"
    f = '<span class="flag">Nicht gefunden</span>' if flag else ""
    i = f'<small>{info}</small>' if info else ""
    chk = '<span class="chk on">✓</span>' if done else '<span class="chk"></span>'
    return (f'<div class="{cls}">{chk}<div class="pic"><img src="{A}/artikel/{slug}.webp"></div>'
            f'<div class="t"><b>{name}</b>{i}</div>{f}</div>')


def phone(key, label):
    return f"""<div class="col"><div class="phone {key}">
<div class="status"><span>18:30</span><span>◖●●● ▮</span></div>
<div class="bar"><span class="ib">☰</span><div class="av-stack">{av('f2')}{av('m1')}{av('g3')}</div></div>
<div class="large">Familie</div>
<div class="sub">7 noch zu holen · 3 von 10 im Wägeli</div>
<div class="wave"><svg viewBox="0 0 300 12" preserveAspectRatio="none"><path d="M0 6 Q 6 0 12 6 T 24 6 T 36 6 T 48 6 T 60 6 T 72 6 T 84 6 T 96 6" /><path class="rest" d="M100 6 H300"/></svg></div>
<div class="chips"><span class="chip on">✓ Coop</span><span class="chip">Migros</span><span class="chip">Baumarkt</span></div>
<div class="sec">Obst und Gemüse</div>
<div class="grp">
{row('ruebli', 'Rüebli', '1 kg')}{row('tomate', 'Tomaten', '', False, True)}{row('gurke', 'Gurke')}
</div>
<div class="sec">Milch und Eier</div>
<div class="grp">
{row('milch', 'Milch', '2 l')}{row('eier', 'Eier', '6')}
</div>
<div class="sec">Im Wägeli</div>
<div class="grp">
{row('brot', 'Brot', 'dunkel', True)}{row('butter', 'Butter', '', True)}
</div>
<div class="fab">＋ Artikel hinzufügen</div>
<div class="pillnav"></div>
</div><div class="cap">{label}</div></div>"""


css = ""
for k, p in PAL.items():
    css += f""".{k}{{--p:{p['p']};--op:{p['op']};--pc:{p['pc']};--opc:{p['opc']};--sc:{p['sc']};--osc:{p['osc']};--sf:{p['sf']};--sl:{p['sl']};--sc2:{p['sc2']};--sh:{p['sh']};--ov:{p['ov']};--ol:{p['ol']};--on:{p['on']};--tc:{p['tc']};--otc:{p['otc']}}}\n"""

html = f"""<!doctype html><meta charset=utf-8><style>
{css}
*{{box-sizing:border-box;margin:0}}
body{{font:14px Roboto,"Helvetica Neue",Arial,sans-serif;background:#E6EAEA;padding:26px 40px;width:1360px}}
.row3{{display:flex;gap:34px}}
.col{{width:402px}}
.phone{{position:relative;height:790px;border-radius:40px;border:10px solid #111;background:var(--sf);color:var(--on);overflow:hidden;padding:0 16px}}
.status{{display:flex;justify-content:space-between;font-size:12px;padding:10px 8px 0}}
.bar{{display:flex;justify-content:space-between;align-items:center;height:52px}}
.ib{{width:40px;height:40px;border-radius:20px;display:grid;place-items:center;font-size:20px}}
.av-stack{{display:flex}} .av{{border-radius:50%;border:2px solid var(--sf);margin-left:-8px;background:var(--sc)}}
.large{{font-size:34px;font-weight:500;letter-spacing:-.3px;margin:6px 8px 0}}
.sub{{margin:2px 8px 10px;color:var(--ov);font-size:13px}}
.wave{{margin:0 8px 12px;height:12px}} .wave svg{{width:100%;height:12px}}
.wave path{{fill:none;stroke:var(--p);stroke-width:4;stroke-linecap:round}} .wave .rest{{stroke:var(--sh)}}
.chips{{display:flex;gap:8px;margin:0 0 6px}}
.chip{{border:1px solid var(--ol);border-radius:10px;padding:7px 14px;font-size:13px;font-weight:500}}
.chip.on{{background:var(--sc);color:var(--osc);border-color:transparent}}
.sec{{margin:14px 10px 6px;font-size:13px;font-weight:600;color:var(--p);letter-spacing:.3px}}
.grp{{background:var(--sl);border-radius:28px;padding:4px;display:flex;flex-direction:column;gap:2px}}
.item{{display:flex;align-items:center;gap:12px;padding:8px 14px 8px 12px;border-radius:6px;background:var(--sc2)}}
.item:first-child{{border-radius:24px 24px 6px 6px}} .item:last-child{{border-radius:6px 6px 24px 24px}}
.item:only-child{{border-radius:24px}}
.chk{{width:22px;height:22px;border-radius:7px;border:2px solid var(--ov);flex:none;display:grid;place-items:center;font-size:14px}}
.chk.on{{background:var(--p);border-color:var(--p);color:var(--op)}}
.pic{{width:42px;height:42px;border-radius:14px;background:var(--pc);display:grid;place-items:center;flex:none}}
.pic img{{width:34px;height:34px}}
.t{{display:flex;flex-direction:column;flex:1}} .t b{{font-weight:500;font-size:16px}} .t small{{color:var(--ov);font-size:12px}}
.flag{{font-size:11px;font-weight:500;background:var(--tc);color:var(--otc);border-radius:8px;padding:4px 8px}}
.item.done{{opacity:.8}} .item.done b{{text-decoration:line-through;color:var(--ov)}}
.fab{{position:absolute;right:18px;bottom:36px;background:var(--pc);color:var(--opc);border-radius:20px;padding:0 22px;height:60px;display:flex;align-items:center;font-size:16px;font-weight:500;box-shadow:0 3px 10px #0003}}
.pillnav{{position:absolute;left:50%;bottom:8px;width:120px;height:4px;border-radius:2px;background:var(--on);opacity:.5;transform:translateX(-50%)}}
.cap{{margin-top:14px;font-size:15px;font-weight:600;color:#1b2323}} .cap::after{{content:attr(data-x)}}
.dunkel{{background:var(--sf)}}
</style>
<div class="row3">
{phone('hell', 'Hell: Farben aus dem Hintergrundbild (hier Petrol)')}
{phone('dunkel', 'Dunkel: gleiche Palette, automatisch')}
{phone('warm', 'Anderes Hintergrundbild: die App färbt sich um')}
</div>"""
(Path(__file__).parent / "material.html").write_text(html)
