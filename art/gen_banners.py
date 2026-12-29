#!/usr/bin/env python3
"""Genera los banners de cabecera de Where's my car! (SVG + JPG + VectorDrawable).

Escena común: coche en vista lateral delante de un bosque, el dueño detrás del
coche pensando en una interrogación, y el nombre de la app en horizontal.
Cuatro estilos: A diurno, B atardecer, C nocturno, D retro-póster (el elegido).

Todo se construye como lista de PRIMITIVAS (paths sin transformaciones raras que
Android pueda comer): el mismo modelo se renderiza a SVG (preview vectorial),
JPG (preview 2x para la terminal) y VectorDrawable Android. El rótulo se TRAZA
desde Lato Black (SIL OFL) a paths: en Android no hay fuentes, el texto pintado
en el drawable viaja garantizado.

Uso: /tmp/svgenv/bin/python art/gen_banners.py  (necesita cairosvg + fontTools)
"""
import random
***REMOVED***
import zlib

import cairosvg
from fontTools import ttLib
from fontTools.pens.svgPathPen import SVGPathPen

W, H = 1080, 270
GROUND = 196
TITLE = "Where's my car!"
BLACK_TTF = "/usr/share/fonts/truetype/lato/Lato-Black.ttf"  # SIL OFL: trazable y reutilizable

_FONT = {}


def traced_paths(text, size, center_x, baseline_y):
    """Paths del texto trazado (coords ya a escala/pxl, y hacia abajo)."""
    if "f" not in _FONT:
        _FONT["f"] = ttLib.TTFont(BLACK_TTF)
    font = _FONT["f"]
    upem = font["head"].unitsPerEm
    cmap = font.getBestCmap()
    glyphs = font.getGlyphSet()
    scale = size / upem
    runs = []
    for ch in text:
        name = cmap.get(ord(ch))
        if name is None:
            continue
        g = glyphs[name]
        pen = SVGPathPen(g)
        g.draw(pen)
        runs.append((pen.getCommands(), g.width * scale))
    total = sum(w for _, w in runs)

    # Caja de TINTA real (anclas de los paths), no anchos de avance: el centrado
    # por avance desplaza el rótulo por los side bearings (letras muy distintas).
    # Los paths de SVGPathPen usan M/L/H/V/Q/C/Z absolutos; cada comando consume
    # un número distinto de coordenadas — hay que caminarlos, no alternar tokens.
    def local_xs(d):
        out = []
        for cmd, args in re.findall(r"([MLHVQCZ])([^MLHVQCZ]*)", d):
            nums = [float(t) for t in args.replace(",", " ").split()]
            if cmd == "V" or cmd == "Z":
                continue  # V: solo y; Z: sin números
            if cmd == "H":
                out += nums
            else:  # M/L/Q/C: todos los valores son pares (x, y...)
                out += nums[0::2]
        return out

    cum = 0.0
    ink_lo = ink_hi = None
    for cmds, adv in runs:
        lxs = local_xs(cmds)
        if lxs:
            lo, hi = min(lxs) * scale + cum, max(lxs) * scale + cum
            ink_lo = lo if ink_lo is None else min(ink_lo, lo)
            ink_hi = hi if ink_hi is None else max(ink_hi, hi)
        cum += adv
    x = center_x - (ink_lo + ink_hi) / 2

    out = []
    for cmds, adv in runs:
        # re-escala cada glifo a coords absolutas del banner (VectorDrawable no
        # maneja transform="translate scale"): aplicamos a mano sobre los números.
        d = scale_path(cmds, scale, x, baseline_y)
        if d:  # el espacio no tiene contorno: VectorDrawable rechaza pathData vacío
            out.append(d)
        x += adv
    return out


def scale_path(cmds, s, tx, ty):
    """Reescala el path del glifo (y arriba) a coords del banner (y abajo):
    x' = x*s + tx; y' = -y*s + ty. Cada comando consume pares, o x solos (H)
    o y solos (V): hay que transformar según el comando."""
    def transform(cmd, args):
        nums = [float(t) for t in args.replace(",", " ").split()]
        if not nums:
            return cmd
        if cmd == "H":
            vals = [f"{n * s + tx:.2f}" for n in nums]
        elif cmd == "V":
            vals = [f"{-n * s + ty:.2f}" for n in nums]
        else:  # M/L/Q/C: pares (x, y)
            vals = [f"{n * s + tx if i % 2 == 0 else -n * s + ty:.2f}"
                    for i, n in enumerate(nums)]
        return cmd + " " + " ".join(vals)

    return " ".join(transform(c, a)
                    for c, a in re.findall(r"([MLHVQCZ])([^MLHVQCZ]*)", cmds))


# ---------------------------------------------------------------- primitivas
# Cada primitiva: dict kind in {path}, con d, fill/stroke/sw/alpha/join/cap.

def P(d, fill=None, stroke=None, sw=None, alpha=None, join=None, cap=None, grad=None,
      filltype=None):
    return dict(d=d, fill=fill, stroke=stroke, sw=sw, alpha=alpha,
                join=join, cap=cap, grad=grad, filltype=filltype)


def rect_p(x, y, w, h, rx=0):
    # esquinas redondeadas con Q (no arcos 'a'): scale_path solo camina M L H V Q C Z
    if rx and w > 2 * rx and h > 2 * rx:
        r = rx
        return (f"M{x + r:.2f} {y:.2f} h{w - 2 * r:.2f} Q{x + w:.2f} {y:.2f} {x + w:.2f} {y + r:.2f} "
                f"v{h - 2 * r:.2f} Q{x + w:.2f} {y + h:.2f} {x + w - r:.2f} {y + h:.2f} "
                f"h{-(w - 2 * r):.2f} Q{x:.2f} {y + h:.2f} {x:.2f} {y + h - r:.2f} "
                f"v{-(h - 2 * r):.2f} Q{x:.2f} {y:.2f} {x + r:.2f} {y:.2f} Z")
    return f"M{x:.2f} {y:.2f} h{w:.2f} v{h:.2f} h{-w:.2f} Z"


def circle_p(cx, cy, r):
    k = r * 0.5523
    return (f"M{cx - r:.1f} {cy:.1f} C{cx - r:.1f} {cy - k:.1f} {cx - k:.1f} {cy - r:.1f} {cx:.1f} {cy - r:.1f} "
            f"C{cx + k:.1f} {cy - r:.1f} {cx + r:.1f} {cy - k:.1f} {cx + r:.1f} {cy:.1f} "
            f"C{cx + r:.1f} {cy + k:.1f} {cx + k:.1f} {cy + r:.1f} {cx:.1f} {cy + r:.1f} "
            f"C{cx - k:.1f} {cy + r:.1f} {cx - r:.1f} {cy + k:.1f} {cx - r:.1f} {cy:.1f} Z")


def ellipse_p(cx, cy, rx, ry):
    kx, ky = rx * 0.5523, ry * 0.5523
    return (f"M{cx - rx:.1f} {cy:.1f} C{cx - rx:.1f} {cy - ky:.1f} {cx - kx:.1f} {cy - ry:.1f} {cx:.1f} {cy - ry:.1f} "
            f"C{cx + kx:.1f} {cy - ry:.1f} {cx + rx:.1f} {cy - ky:.1f} {cx + rx:.1f} {cy:.1f} "
            f"C{cx + rx:.1f} {cy + ky:.1f} {cx + kx:.1f} {cy + ry:.1f} {cx:.1f} {cy + ry:.1f} "
            f"C{cx - kx:.1f} {cy + ry:.1f} {cx - rx:.1f} {cy + ky:.1f} {cx - rx:.1f} {cy:.1f} Z")


def poly_p(points, close=True):
    parts = points.replace(",", " ").split()
    coords = [(float(parts[i]), float(parts[i + 1])) for i in range(0, len(parts), 2)]
    d = f"M{coords[0][0]} {coords[0][1]} " + " ".join(f"L{a} {b}" for a, b in coords[1:])
    return d + (" Z" if close else "")


def line_p(x1, y1, x2, y2):
    return f"M{x1} {y1} L{x2} {y2}"


def pine(x, w, h, fill):
    base = GROUND + 6
    return [
        P(rect_p(x - 3, base - 14, 6, 16, 2), fill),
        P(poly_p(f"{x - w / 2},{base - 8} {x},{base - h * 0.66} {x + w / 2},{base - 8}"), fill),
        P(poly_p(f"{x - w * 0.40},{base - h * 0.42} {x},{base - h} {x + w * 0.40},{base - h * 0.42}"), fill),
    ]


def forest(back, front, seed):
    rng = random.Random(seed)
    prims, x = [], -30
    while x < W + 40:
        prims += pine(x, rng.randint(64, 96), rng.randint(110, 165), back)
        x += rng.randint(48, 88)
    x = -10
    while x < W + 30:
        prims += pine(x, rng.randint(56, 84), rng.randint(74, 118), front)
        x += rng.randint(96, 150)
    return prims


def car(body, glass, wheel, rim, shadow, outline=None):
    stroke = outline or wheel
    prims = [P(ellipse_p(290, 214, 150, 9), shadow, alpha=0.35)]
    prims.append(P(
        "M150 178 Q148 158 174 155 L206 151 L246 119 Q252 115 262 115 L336 115 "
        "Q350 116 356 126 L396 152 L420 157 Q429 159 429 170 L429 186 "
        "Q429 193 421 193 L158 193 Q150 193 150 184 Z",
        body, stroke=stroke if outline else None, sw=3 if outline else None))
    prims.append(P(poly_p("235,141 252,122 290,122 290,141"), glass))
    prims.append(P(poly_p("296,122 330,122 348,141 296,141"), glass))
    prims.append(P(line_p(293, 141, 293, 188), stroke=stroke, sw=2.5))
    prims.append(P(rect_p(300, 146, 16, 4, 2), stroke))
    for cx in (205, 395):
        prims.append(P(circle_p(cx, 192, 23), wheel))
        prims.append(P(circle_p(cx, 192, 9.5), rim))
        prims.append(P(circle_p(cx, 192, 3), wheel))
    return prims


def owner(person, thought, outline=None, bubble=True):
    """Dueño del coche: figura anatómica por PIEZAS, cada una con su color y el
    mismo contorno que el coche (cabelllo, cara, chaqueta, brazos con manos,
    pantalón, zapatos) — como el coche tiene carrocería/cristales/llantas.
    `person` = dict(skin, hair, jacket, pants, shoe)."""
    o = outline
    sw = 3 if o else None
    skin, hair, jacket, pants, shoe = (person["skin"], person["hair"],
                                       person["jacket"], person["pants"], person["shoe"])
    prims = [
        # piernas (pantalón) y zapatos, mirando hacia el coche
        P(rect_p(481.5, 148, 8, 40, 4), pants, stroke=o, sw=sw),
        P(rect_p(494.5, 148, 8, 40, 4), pants, stroke=o, sw=sw),
        P(rect_p(475.5, 184, 13, 7, 3.5), shoe, stroke=o, sw=sw),
        P(rect_p(489.5, 184, 13, 7, 3.5), shoe, stroke=o, sw=sw),
        # cuello + torso (chaqueta)
        P(rect_p(489, 100, 6, 12, 2), skin, stroke=o, sw=sw),
        P("M478 112 Q492 105 506 112 L509 150 Q492 156 475 150 Z", jacket, stroke=o, sw=sw),
        # brazo izquierdo junto al cuerpo (manga + mano)
        P("M479 120 L473 136 L477 149", stroke=jacket, sw=6.5, cap="round", join="round"),
        P(circle_p(477.5, 150.5, 3.6), skin, stroke=o, sw=sw),
        # brazo derecho levantado, mano a la barbilla (pose de pensar)
        P("M504 120 L516 131 L502 107", stroke=jacket, sw=6.5, cap="round", join="round"),
        P(circle_p(501.5, 106.5, 3.8), skin, stroke=o, sw=sw),
        # cabeza: cara y cabello (casquete calado sobre el cráneo)
        P(circle_p(492, 90, 12), skin, stroke=o, sw=sw),
        P("M480.5 91 C480 76.5 504 76.5 503.5 91 C498.5 84.5 485.5 84 480.5 91 Z",
          hair, stroke=o, sw=sw),
    ]
    if bubble:
        prims += [
            P(circle_p(523, 92, 3.5), thought),
            P(circle_p(543, 78, 6), thought),
            P(ellipse_p(576, 50, 33, 25), thought),
            *[P(d, person.get("glyph", "#233138")) for d in traced_paths("?", 38, 576, 64)],
        ]
    return prims


# Paletas de la figura por estilo (piel, pelo, chaqueta, pantalón, zapato):
# colores planos de la misma carta que el coche, todos legibles sobre el sol coral.
PERSON_D = dict(skin="#f0c090", hair="#46311f", jacket="#5b7290", pants="#2c3e4d",
                shoe="#233138")
PERSON_A = dict(skin="#f0c090", hair="#3d2b1f", jacket="#33415c", pants="#26323f",
                shoe="#1f2733")
PERSON_B = dict(skin="#eab98f", hair="#241a2a", jacket="#7c4a63", pants="#3a2f52",
                shoe="#171226")
PERSON_C = dict(skin="#dcb58e", hair="#231a10", jacket="#7a6a44", pants="#233a52",
                shoe="#0a1626")


# ---------------------------------------------------------------- icono
# Icono adaptativo (viewport 108): la escena del banner destilada para legibilidad
# a 48dp — el launcher recorta a r=34dp; el dueño completo del banner es ilegible
# a ese tamaño, así que viaja la interrogación (la idea central) y, opcional, el
# dueño diminuto asomando tras el coche. Dos variantes de preview: E1/E2.

def transform_path(d, s, tx, ty):
    """Escala/traslada una path de escena (y hacia abajo, sin flip — el flip de
    fuente solo lo necesita scale_path). Mayúsculas absolutas (x*s+tx), minúsculas
    relativas (x*s). Sin arcos A/a: el generador ya no los emite (rect_p usa Q)."""
    out = []
    for cmd, args in re.findall(r"([MLHVQCZmlhvqcz])([^MLHVQCZmlhvqcz]*)", d):
        nums = [float(t) for t in args.replace(",", " ").split()]
        if not nums:
            out.append(cmd)
            continue
        up = cmd.isupper()
        if cmd in "Hh":
            vals = [f"{n * s + (tx if up else 0):.2f}" for n in nums]
        elif cmd in "Vv":
            vals = [f"{n * s + (ty if up else 0):.2f}" for n in nums]
        else:  # M L Q C: pares (x, y)
            vals = []
            for i, n in enumerate(nums):
                off = (tx if i % 2 == 0 else ty) if up else 0
                vals.append(f"{n * s + off:.2f}")
        out.append(cmd + " " + " ".join(vals))
    return " ".join(out)


def path_points(d):
    """Puntos ancla (x, y) de una path: caja de contorno para centrar/escalar.
    Camina los comandos (las minúsculas relativas acumulan sobre el lápiz)."""
    pts, x, y = [], 0.0, 0.0
    for cmd, args in re.findall(r"([MLHVQCZmlhvqcz])([^MLHVQCZmlhvqcz]*)", d):
        nums = [float(t) for t in args.replace(",", " ").split()]
        up = cmd.isupper()
        if cmd in "MmLl":
            for i in range(0, len(nums) - 1, 2):
                x = nums[i] + (0 if up else x)
                y = nums[i + 1] + (0 if up else y)
                pts.append((x, y))
        elif cmd in "QqCc":
            for i in range(0, len(nums) - 1, 2):
                pts.append((nums[i] + (0 if up else x), nums[i + 1] + (0 if up else y)))
            x = nums[-2] + (0 if up else x)
            y = nums[-1] + (0 if up else y)
        elif cmd in "Hh":
            for n in nums:
                x = n if up else x + n
                pts.append((x, y))
        elif cmd in "Vv":
            for n in nums:
                y = n if up else y + n
                pts.append((x, y))
    return pts


def bbox(prims):
    xs, ys = [], []
    for p in prims:
        for x, y in path_points(p["d"]):
            xs.append(x)
            ys.append(y)
    return min(xs), min(ys), max(xs), max(ys)


def fit(prims, box):
    """Escala/trasunta las primitivas al rectángulo objetivo (con margen)."""
    x0, y0, x1, y1 = box
    bx0, by0, bx1, by1 = bbox(prims)
    sw, sh = bx1 - bx0, by1 - by0
    s = min((x1 - x0) / sw, (y1 - y0) / sh)
    tx = (x0 + x1) / 2 - (bx0 + bx1) / 2 * s
    ty = (y0 + y1) / 2 - (by0 + by1) / 2 * s
    return tf(prims, s, tx, ty)


def tf(prims, s, tx, ty):
    return [P(transform_path(p["d"], s, tx, ty), p["fill"], p["stroke"],
              p["sw"] * s if p["sw"] else None, p["alpha"], p["join"], p["cap"], p["grad"],
              p.get("filltype"))
            for p in prims]


def icon_core_prims(with_owner, mono=False):
    """Core del icono EN COORDS DE ESCENA (coche del banner + brazo + bocanube + ?).
    En modo mono, bocanube y ? se fusionan en un solo path evenOdd ANTES de escalar:
    el ? queda como HUECO legible (el relleno par-impar cancela el interior)."""
    prims = []
    if with_owner:  # dueño diminuto asomando tras el coche (variante E2)
        # En el launcher el dueño mide ~8 dp: detalle multicolor sería barro;
        # viaja silueta monocroma igual que en los previews E1/E2 ya elegidos.
        prims += owner(dict(skin="#233138", hair="#233138", jacket="#233138",
                            pants="#233138", shoe="#233138"), "#f5ead2", bubble=False)
    prims += car("#2f4b56", "#f5ead2", "#233138", "#e07a5f", "#6b5c46", "#233138")
    if not with_owner:  # E1 sin figura: la manga hace de gesto desde el coche
        prims.append(P("M503 116 L515 131 L499 106", stroke="#233138", sw=7,
                       cap="round", join="round"))
    prims.append(P(circle_p(523, 92, 3.5), "#f5ead2"))
    prims.append(P(circle_p(543, 78, 6), "#f5ead2"))
    q_paths = traced_paths("?", 38, 576, 64)
    if mono:
        prims.append(dict(d=ellipse_p(576, 50, 33, 25) + " " + " ".join(q_paths),
                          fill="#000000", stroke=None, sw=None, alpha=None,
                          join=None, cap=None, grad=None, filltype="evenOdd"))
    else:
        prims.append(P(ellipse_p(576, 50, 33, 25), "#f5ead2"))
        prims += [P(d, "#233138") for d in q_paths]
    if mono:  # todo negro, sin contornos decorativos: siluetas
        prims = [P(p["d"], "#000000" if p["fill"] else None, "#000000" if p["stroke"] else None,
                   p["sw"], p["alpha"], p["join"], p["cap"], p["grad"],
                   p.get("filltype"))
                 for p in prims]
    # El launcher recorta a r=34/108: el core cabe en la zona segura (26..82).
    return fit(prims, (26, 28, 84, 74))


def icon_scene(with_owner):
    prims = [
        P(rect_p(0, 0, 108, 108), grad="sky"),          # cielo crema (mismo degradado)
        P(circle_p(54, 44, 27), "#e07a5f"),             # sol coral gigante
        *pine(30, 26, 46, "#31625a"), *pine(84, 22, 40, "#40796a"),
        P(rect_p(0, 74, 108, 34), "#d9c398"),           # suelo arena
        P(ellipse_p(55, 73, 30, 2.6), "#6b5c46", alpha=0.35),
    ]
    prims += icon_core_prims(with_owner)
    return prims


def icon_monochrome():
    """Capa <monochrome> del adaptive-icon (lanzadores de tema monocromo)."""
    prims = [
        *pine(30, 26, 46, "#000000"), *pine(84, 22, 40, "#000000"),
        P(rect_p(0, 74, 108, 34), "#000000"),
    ]
    prims += icon_core_prims(with_owner=True, mono=True)
    return prims


def stars():
    rng = random.Random(21)
    return [P(circle_p(rng.randint(20, W - 20), rng.randint(12, 130), round(rng.uniform(0.8, 1.7), 1)),
               "#ffffff", alpha=float(rng.choice((0.5, 0.75, 0.95))))
            for _ in range(46)]


def title_prims(text_fill, text_shadow, size=54, baseline=258):
    prims = []
    if text_shadow:
        prims += [P(d, text_shadow, alpha=0.4)
                  for d in traced_paths(TITLE, size, 543, baseline + 3)]
    prims += [P(d, text_fill) for d in traced_paths(TITLE, size, 540, baseline)]
    return prims


# ---------------------------------------------------------------- render
def to_svg(prims, sky, vw=None, vh=None):
    vw = vw or W
    vh = vh or H
    sky_a, sky_b = sky
    body = []
    for p in prims:
        attrs = ""
        if p["grad"] == "sky":
            attrs = f' fill="url(#sky)"'
        else:
            if p["fill"]:
                attrs += f' fill="{p["fill"]}"'
            else:
                attrs += ' fill="none"'
            if p["stroke"]:
                attrs += f' stroke="{p["stroke"]}" stroke-width="{p["sw"]}"'
            if p["cap"]:
                attrs += f' stroke-linecap="{p["cap"]}"'
            if p["join"]:
                attrs += f' stroke-linejoin="{p["join"]}"'
            if p["filltype"]:
                attrs += f' fill-rule="{p["filltype"].lower()}"'
        if p["alpha"] is not None:
            attrs += f' opacity="{p["alpha"]}"'
        body.append(f'  <path d="{p["d"]}"{attrs}/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vw} {vh}" width="{vw}" height="{vh}">\n'
            f'  <defs><linearGradient id="sky" x1="0" y1="0" x2="0" y2="1">\n'
            f'    <stop offset="0" stop-color="{sky_a}"/><stop offset="1" stop-color="{sky_b}"/>\n'
            f'  </linearGradient></defs>\n' + "\n".join(body) + "\n</svg>\n")


def a_hex(color, alpha=None):
    c = color.lstrip("#")
    a = "FF" if alpha is None else f"{int(round(alpha * 255)):02x}"
    return f"#{a}{c.upper()}"


def to_vector(prims, sky, wdp=360, hdp=90, vw=None, vh=None):
    """VectorDrawable Android (minSdk 30: gradientes aapt soportados de sobra)."""
    vw = vw or W
    vh = vh or H
    sky_a, sky_b = sky
    out = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" '
           f'xmlns:aapt="http://schemas.android.com/aapt" '
           f'android:width="{wdp}dp" android:height="{hdp}dp" '
           f'android:viewportWidth="{vw}" android:viewportHeight="{vh}">']
    for p in prims:
        attrs = f'    <path android:pathData="{p["d"]}"'
        if p["grad"] == "sky":
            attrs += ">"
            out.append(attrs)
            out.append('      <aapt:attr name="android:fillColor">')
            out.append(f'        <gradient android:type="linear" android:startX="0" android:startY="0" '
                       f'android:endX="0" android:endY="{vh}">')
            out.append(f'          <item android:offset="0" android:color="{a_hex(sky_a)}"/>')
            out.append(f'          <item android:offset="1" android:color="{a_hex(sky_b)}"/>')
            out.append("        </gradient>")
            out.append("      </aapt:attr>")
            out.append("    </path>")
            continue
        closed = p["d"].rstrip().endswith("Z")
        if p["fill"]:
            attrs += f' android:fillColor="{a_hex(p["fill"], p["alpha"] if closed else None)}"'
            if p["filltype"]:
                attrs += f' android:fillType="{p["filltype"]}"'
        if p["stroke"]:
            attrs += (f' android:strokeColor="{a_hex(p["stroke"], p["alpha"] if not closed else None)}"'
                      f' android:strokeWidth="{p["sw"]}"')
            if p["cap"]:
                attrs += f' android:strokeLineCap="{p["cap"]}"'
            if p["join"]:
                attrs += f' android:strokeLineJoin="{p["join"]}"'
        out.append(attrs + "/>")
    out.append("</vector>")
    return "\n".join(out) + "\n"


# ---------------------------------------------------------------- estilos
def build(name, sky, back, front, ground, body, glass, wheel, rim, person, thought,
          text_fill, text_shadow, extras=(), shadow="#000000", outline=None,
          vector=False):
    sky_a, sky_b = sky
    prims = [P(rect_p(0, 0, W, H), grad="sky")]
    prims += list(extras)
    # crc32, NO hash(): el hash() de str está sembrado por proceso
    # (PYTHONHASHSEED), así que cada ejecución del generador producía un bosque
    # distinto y los banners commiteados no eran reproducibles.
    prims += forest(back, front, seed=zlib.crc32(name.encode()) % 99)
    prims.append(P(rect_p(0, GROUND, W, H - GROUND), ground))
    prims += owner(person, thought, outline)  # figura al lado del coche (no se solapan)
    prims += car(body, glass, wheel, rim, shadow, outline)
    prims += title_prims(text_fill, text_shadow)

    svg = to_svg(prims, sky)
    with open(f"art/{name}.svg", "w") as fh:
        fh.write(svg)
    cairosvg.svg2png(bytestring=svg.encode(), write_to=f"art/{name}.jpg",
                     background_color="#ffffff", output_width=W * 2)
    made = [f"art/{name}.svg", f"art/{name}.jpg"]
    if vector:
        vd = to_vector(prims, sky)
        path = "app/src/main/res/drawable/header_banner.xml"
        with open(path, "w") as fh:
            fh.write(vd)
        made.append(path)
    print(" · ".join(made))


# A · diurno
build("banner_a_diurno",
      sky=("#8ec9f0", "#dff3ff"), back="#3f7a5c", front="#57996e",
      ground="#7fae62", body="#d94f3d", glass="#cfeaf7", wheel="#26282e",
      rim="#d7d9dd", person=PERSON_A, thought="#ffffff",
      text_fill="#14263d", text_shadow="#ffffff")

# B · atardecer
build("banner_b_atardecer",
      sky=("#ffc46b", "#ff7e5f"), back="#463a55", front="#372c47",
      ground="#2e2440", body="#221a30", glass="#ffce7a", wheel="#171226",
      rim="#8a7f99", person=PERSON_B, thought="#ffe6a6",
      text_fill="#fff4dd", text_shadow=None,
      extras=[P(circle_p(760, 150, 66), "#ffd979", alpha=0.9)])

# C · nocturno
build("banner_c_nocturno",
      sky=("#0a1b36", "#14365e"), back="#15344f", front="#1e4566",
      ground="#0e2440", body="#31486b", glass="#ffd76e", wheel="#0a1626",
      rim="#9db4d4", person=PERSON_C, thought="#e8f0fa",
      text_fill="#e9f2ff", text_shadow=None,
      extras=stars() + [
          P(circle_p(946, 46, 24), "#f4e9c8"),
          P(circle_p(936, 40, 24), "#0d2242"),
          P(poly_p("150,168 46,146 40,208 150,186"), "#ffd76e", alpha=0.22),
      ])

# D · retro póster (elegido → también VectorDrawable de la app)
build("banner_d_retro",
      sky=("#f5ead2", "#f0dfbd"), back="#31625a", front="#40796a",
      ground="#d9c398", body="#2f4b56", glass="#f5ead2", wheel="#233138",
      rim="#e07a5f", person=PERSON_D, thought="#f5ead2",
      text_fill="#233138", text_shadow=None, outline="#233138", shadow="#6b5c46",
      extras=[P(circle_p(560, 146, 112), "#e07a5f", alpha=0.85)],
      vector=True)


# ---------------------------------------------------------------- icono launcher
# Icono adaptativo (viewport 108) con el MISMO lenguaje visual que la opción D:
# cielo crema, sol coral gigante tras el coche (recortado por el launcher), bosque,
# suelo arena y la interrogación en bocanube. El launcher recorta a r=34dp de 108dp
# y agranda ~1.5x, así que el core (coche+bocanube) encaja en la zona segura 26..82
# con fit(). Dos variantes para elegir: E1 sin peatón (más limpio), E2 con el dueño
# diminuto asomando tras el coche (más fiel a la escena del banner).

# ---------------------------------------------------------------- icono notificación
def notif_prims():
    """Icono de status bar (24dp, monocromo): el sistema TIÑE solo el alfa, así que
    todo es un relleno blanco plano. Silueta del coche (carrocería + ruedas en un
    path union) + bocanube con ? HUECO (evenOdd). Sin detalle: a 24dp el cristal o
    las llantas se convierten en barro."""
    body = P("M150 178 Q148 158 174 155 L206 151 L246 119 Q252 115 262 115 L336 115 "
             "Q350 116 356 126 L396 152 L420 157 Q429 159 429 170 L429 186 "
             "Q429 193 421 193 L158 193 Q150 193 150 184 Z", "#ffffff")
    wheels = [P(circle_p(cx, 192, 23), "#ffffff") for cx in (205, 395)]
    car_sil = fit([body, *wheels], (0.5, 13.0, 15.5, 22.6))
    prims = [
        *car_sil,
        P(circle_p(12.6, 12.2, 0.75), "#ffffff"),                      # puntitos de pensamiento
        P(circle_p(14.1, 10.1, 1.1), "#ffffff"),
        dict(d=ellipse_p(18.4, 7.0, 4.6, 4.0) + " " + " ".join(traced_paths("?", 11, 18.4, 10.6)),
             fill="#ffffff", stroke=None, sw=None, alpha=None, join=None, cap=None,
             grad=None, filltype="evenOdd"),
    ]
    return prims


def car_flat_prims():
    """Silueta plana del coche (placeholder «sin foto» en las tarjetas): la misma
    carrocería+ruedas unidas del icono de notificación, en viewport 24. Negra: la
    app la tiñe con setColorFilter(SRC_IN) del color asignado a cada radio."""
    body = P("M150 178 Q148 158 174 155 L206 151 L246 119 Q252 115 262 115 L336 115 "
             "Q350 116 356 126 L396 152 L420 157 Q429 159 429 170 L429 186 "
             "Q429 193 421 193 L158 193 Q150 193 150 184 Z", "#000000")
    wheels = [P(circle_p(cx, 192, 23), "#000000") for cx in (205, 395)]
    return fit([body, *wheels], (2.0, 4.0, 22.0, 20.0))


def emit_icon(name, with_owner, vector=False):
    prims = icon_scene(with_owner)
    svg = to_svg(prims, ICON_SKY, vw=108, vh=108)
    with open(f"art/{name}.svg", "w") as fh:
        fh.write(svg)
    cairosvg.svg2png(bytestring=svg.encode(), write_to=f"art/{name}.jpg",
                     background_color="#ffffff", output_width=432)
    made = [f"art/{name}.svg", f"art/{name}.jpg"]
    if vector:
        with open("app/src/main/res/drawable/ic_launcher_foreground.xml", "w") as fh:
            fh.write(to_vector(prims, ICON_SKY, wdp=108, hdp=108, vw=108, vh=108))
        with open("app/src/main/res/drawable/ic_launcher_monochrome.xml", "w") as fh:
            fh.write(to_vector(icon_monochrome(), ICON_SKY, wdp=108, hdp=108, vw=108, vh=108))
        made += ["app/src/main/res/drawable/ic_launcher_foreground.xml",
                 "app/src/main/res/drawable/ic_launcher_monochrome.xml"]
    print(" · ".join(made))


ICON_SKY = ("#f5ead2", "#f0dfbd")
emit_icon("icon_e1_coche", with_owner=False)
emit_icon("icon_e2_con_dueno", with_owner=True, vector=True)

# Icono de status bar de la notificación (monocromo, lo tiñe el sistema).
with open("app/src/main/res/drawable/ic_stat_car.xml", "w") as fh:
    fh.write(to_vector(notif_prims(), ("#000000", "#000000"), wdp=24, hdp=24, vw=24, vh=24))
print("app/src/main/res/drawable/ic_stat_car.xml")

# Placeholder «sin foto» de las tarjetas (v0.3.6): silueta plana NEGRA que la app
# tiñe con SRC_IN del color asignado a cada radio.
with open("app/src/main/res/drawable/ic_car_flat.xml", "w") as fh:
    fh.write(to_vector(car_flat_prims(), ("#000000", "#000000"), wdp=24, hdp=24, vw=24, vh=24))
print("app/src/main/res/drawable/ic_car_flat.xml")
