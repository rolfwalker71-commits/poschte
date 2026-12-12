#!/usr/bin/env python3
"""Material You variant A in detail, product pictures cut free: writes mockups/material3.html
(render 1500 x 900 to 11-variante-a.png). Cut-outs go to bilder/frei/ (flood fill from the edge, soft edge)."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
A = "../android/app/src/main/assets"
SRC = HERE.parent / "android/app/src/main/assets/artikel"


def cut(slug, thresh=22):
    out = HERE / "bilder/frei" / f"{slug}.png"
    if out.exists():
        return
    im = Image.open(SRC / f"{slug}.webp").convert("RGB")
    w, h = im.size
    work, S = im.copy(), (255, 0, 255)
    for p in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1), (w // 2, 0), (w // 2, h - 1), (0, h // 2), (w - 1, h // 2)]:
        if work.getpixel(p) != S and sum(work.getpixel(p)) > 720:
            ImageDraw.floodfill(work, p, S, thresh=thresh)
    mask = Image.new("L", (w, h), 255)
    px, mp = work.load(), mask.load()
    for y in range(h):
        for x in range(w):
            if px[x, y] == S:
                mp[x, y] = 0
    mask = mask.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8))
    rgba = im.convert("RGBA")
    rgba.putalpha(mask)
    rgba.save(out)


names = "p op pc opc sc osc tc otc sf c ch on ov ol".split()
PAL = {
    "hell": "#4A5FA8 #fff #DCE1FF #00164D #DDE1F9 #161B2C #FFD9E3 #3E001E #FAF8FF #EFEDF5 #E9E7F0 #1A1B21 #45464F #C6C6D0",
    "dunkel": "#B6C4FF #182E78 #31478F #DCE1FF #404659 #DDE1F9 #5C3D4C #FFD9E3 #121318 #1E1F25 #292A2F #E3E2E9 #C6C6D0 #45464F",
}
css = "".join(f".{k}{{" + "".join(f"--{n}:{v};" for n, v in zip(names, s.split())) + "}\n" for k, s in PAL.items())


def av(k, n=28):
    return f'<img class="av" src="{A}/avatare/{k}.webp" style="width:{n}px;height:{n}px">'


def im(slug, n):
    cut(slug)
    return f'<img class="p" src="bilder/frei/{slug}.png" style="width:{n}px;height:{n}px">'


status = '<div class="status"><span>18:30</span><span>◖●●● ▮</span></div>'


def tile(s, name, info, tone, big=False):
    return f'<div class="tile t{tone} {"big" if big else ""}">{im(s, 92 if big else 62)}<b>{name}</b><small>{info or "&nbsp;"}</small></div>'


def liste(mode):
    return f"""<div class="phone {mode}">{status}
<div class="top"><div><small>Wocheneinkauf ▾</small><h1>Familie</h1></div><div class="stack">{av('f2')}{av('m1')}{av('g3')}</div></div>
<div class="hero"><div><b>7 noch zu holen</b><span>Anna ist im Laden</span></div><div class="ring"><svg viewBox="0 0 48 48"><circle cx="24" cy="24" r="20"/><circle class="v" cx="24" cy="24" r="20" stroke-dasharray="38 126" transform="rotate(-90 24 24)"/></svg><i>3/10</i></div></div>
<div class="tiles">
{tile('ruebli','Rüebli','1 kg',1,True)}{tile('milch','Milch','2 l',2)}{tile('eier','Eier','6',3)}
{tile('tomate','Tomaten','',3)}{tile('gurke','Gurke','',1)}{tile('brot','Brot','dunkel',2,True)}
{tile('butter','Butter','',2)}{tile('apfel','Äpfel','5',1)}
</div>
<div class="bartool"><span class="seg on">Offen</span><span class="seg">Im Wägeli</span><span class="seg">Verlauf</span><span class="plus">＋</span></div>
</div>"""


def small(s, name, tone):
    return f'<div class="tile s t{tone}">{im(s, 58)}<b>{name}</b></div>'


add = f"""<div class="phone hell">{status}
<div class="sbar"><span>←</span><em>Banane</em><span>🎙</span></div>
<div class="chips"><span class="chip on">Alle</span><span class="chip">Zuletzt</span><span class="chip">Häufig</span><span class="chip">Obst</span></div>
<div class="sech">Vorschläge</div>
<div class="tiles four">
{small('banane','Banane',1)}{small('apfel','Apfel',3)}{small('avocado','Avocado',1)}{small('aprikosen','Aprikosen',2)}
{small('ananas','Ananas',2)}{small('aubergine','Aubergine',3)}{small('artischocken','Artischocke',1)}{small('baguette','Baguette',2)}
</div>
<div class="newrow">＋ «Banane» als eigenen Artikel dazuschreiben</div>
<div class="kbd"></div>
</div>"""

edit = f"""<div class="phone hell scrim">{status}
<div class="sheet">
<div class="grab"></div>
<div class="shead">{im('ruebli', 84)}<div><h2>Rüebli</h2><small>Gemüse · Anna, 18:12</small></div></div>
<div class="step"><span class="rb">−</span><b>1 kg</b><span class="rb">＋</span></div>
<div class="field">Notiz: «bio, keine zu grossen»</div>
<div class="acts"><span class="btn tonal">Nicht gefunden</span><span class="btn out">Entfernen</span></div>
<div class="btn fill">Speichern</div>
</div></div>"""

html = f"""<!doctype html><meta charset=utf-8><style>
{css}
*{{box-sizing:border-box;margin:0}}
body{{font:14px Roboto,"Helvetica Neue",Arial,sans-serif;background:#E9E7EC;padding:26px 30px;width:1700px}}
.row{{display:flex;gap:28px}} .col{{width:390px}}
.phone{{position:relative;height:780px;border-radius:40px;border:10px solid #111;background:var(--sf);color:var(--on);overflow:hidden;padding:0 16px}}
.status{{display:flex;justify-content:space-between;font-size:12px;padding:10px 8px 0}}
.cap{{margin-top:12px;font-size:15px;font-weight:600}}
.av{{border-radius:50%;border:2px solid var(--sf);margin-left:-8px;background:var(--sc)}} .stack{{display:flex;padding-left:8px}}
small{{color:var(--ov);font-size:12px}}
.p{{object-fit:contain;filter:drop-shadow(0 3px 3px #0002)}}
.top{{display:flex;justify-content:space-between;align-items:flex-end;margin:22px 6px 14px}} h1{{font-size:38px;font-weight:500;letter-spacing:-.5px;line-height:1.05}}
.hero{{background:var(--pc);color:var(--opc);border-radius:32px 32px 32px 10px;padding:18px 22px;display:flex;justify-content:space-between;align-items:center}}
.hero b{{font-size:22px;font-weight:500;display:block}} .hero span{{font-size:13px;opacity:.8}}
.ring{{position:relative;width:64px;height:64px}} .ring svg{{width:64px;height:64px}} .ring circle{{fill:none;stroke:#fff6;stroke-width:6}} .ring .v{{stroke:var(--p);stroke-linecap:round}}
.ring i{{position:absolute;inset:0;display:grid;place-items:center;font-style:normal;font-size:13px;font-weight:600}}
.tiles{{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:10px}}
.tile{{border-radius:26px;padding:12px;display:flex;flex-direction:column;min-height:106px;justify-content:flex-end}}
.tile.big{{grid-row:span 2;border-radius:34px}} .tile b{{font-weight:500;font-size:15px}} .tile small{{color:inherit;opacity:.7}}
.tile .p{{margin-bottom:auto;margin-left:-4px}}
.t1{{background:var(--pc);color:var(--opc)}} .t2{{background:var(--sc);color:var(--osc)}} .t3{{background:var(--tc);color:var(--otc)}}
.bartool{{position:absolute;left:16px;right:16px;bottom:22px;height:64px;border-radius:32px;background:var(--ch);box-shadow:0 2px 10px #0003;display:flex;align-items:center;gap:4px;padding:0 8px}}
.seg{{padding:10px 14px;border-radius:20px;font-weight:500;font-size:13px;color:var(--ov)}} .seg.on{{background:var(--sc);color:var(--osc)}}
.plus{{margin-left:auto;width:48px;height:48px;border-radius:24px;background:var(--p);color:var(--op);display:grid;place-items:center;font-size:26px}}
.sbar{{margin-top:14px;height:56px;border-radius:28px;background:var(--ch);display:flex;align-items:center;gap:12px;padding:0 18px;font-size:18px}} .sbar em{{flex:1;font-style:normal}}
.chips{{display:flex;gap:8px;margin:14px 2px}} .chip{{border:1px solid var(--ol);border-radius:10px;padding:7px 13px;font-size:13px;font-weight:500}} .chip.on{{background:var(--sc);color:var(--osc);border-color:transparent}}
.sech{{margin:6px 8px;font-size:13px;font-weight:600;color:var(--p)}}
.four{{grid-template-columns:repeat(4,1fr);gap:6px}} .tile.s{{min-height:100px;padding:8px;align-items:center;text-align:center;border-radius:22px}} .tile.s b{{font-size:12px}} .tile.s .p{{margin:0 0 auto}}
.newrow{{margin-top:12px;border-radius:20px;background:var(--ch);padding:16px;font-weight:500}}
.kbd{{position:absolute;left:0;right:0;bottom:0;height:250px;background:var(--c)}}
.scrim{{background:linear-gradient(#0006,#0006),var(--sf)}}
.sheet{{position:absolute;left:0;right:0;bottom:0;background:var(--sf);border-radius:32px 32px 0 0;padding:12px 20px 24px}}
.grab{{width:36px;height:4px;border-radius:2px;background:var(--ol);margin:0 auto 14px}}
.shead{{display:flex;gap:16px;align-items:center;background:var(--pc);border-radius:28px;padding:14px 18px;color:var(--opc)}} .shead h2{{font-size:28px;font-weight:500}} .shead small{{color:inherit;opacity:.75}}
.step{{display:flex;justify-content:space-between;align-items:center;background:var(--ch);border-radius:28px;padding:10px;margin-top:10px;font-size:22px;font-weight:500}}
.rb{{width:52px;height:52px;border-radius:26px;background:var(--sc);color:var(--osc);display:grid;place-items:center;font-size:24px}}
.field{{margin-top:10px;border:1px solid var(--ol);border-radius:16px;padding:16px;color:var(--ov)}}
.acts{{display:flex;gap:8px;margin-top:12px}} .btn{{flex:1;text-align:center;border-radius:22px;padding:14px;font-weight:500}}
.tonal{{background:var(--tc);color:var(--otc)}} .out{{border:1px solid var(--ol)}} .fill{{margin-top:8px;background:var(--p);color:var(--op);border-radius:28px;padding:17px;font-size:16px}}
</style><div class="row">
<div class="col">{liste('hell')}<div class="cap">Liste, hell</div></div>
<div class="col">{liste('dunkel')}<div class="cap">Liste, dunkel</div></div>
<div class="col">{add}<div class="cap">Artikelwahl</div></div>
<div class="col">{edit}<div class="cap">Detailblatt</div></div></div>"""
(HERE / "material3.html").write_text(html)
