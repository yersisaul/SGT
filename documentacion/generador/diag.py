"""Primitivas SVG para los diagramas de la documentación de SGT."""
from xml.sax.saxutils import escape

SANS = "Segoe UI, Arial, sans-serif"
MONO = "Consolas, 'Courier New', monospace"
NAVY = "#1e3a5f"
TEAL = "#0f766e"
PURPLE = "#5b3f8c"
INK = "#1f2937"
MUTED = "#6b7280"
LINE = "#374151"
RED = "#b91c1c"
PKC = "#b45309"
FKC = "#1d4ed8"


class Svg:
    def __init__(self, w, h):
        self.w, self.h, self.parts = w, h, []

    def add(self, s):
        self.parts.append(s)

    def text(self, x, y, s, size=13, fill=INK, bold=False, italic=False,
             anchor="start", font=SANS, underline=False):
        deco = ' text-decoration="underline"' if underline else ""
        self.add(f'<text x="{x}" y="{y}" font-family="{font}" font-size="{size}" '
                 f'fill="{fill}" font-weight="{"bold" if bold else "normal"}" '
                 f'font-style="{"italic" if italic else "normal"}" '
                 f'text-anchor="{anchor}"{deco}>{escape(s)}</text>')

    def rect(self, x, y, w, h, fill="#fff", stroke="none", sw=1, rx=0, dash=None):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        self.add(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" '
                 f'fill="{fill}" stroke="{stroke}" stroke-width="{sw}"{d}/>')

    def line(self, pts, stroke=LINE, sw=1.6, dash=None):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        p = " ".join(f"{x},{y}" for x, y in pts)
        self.add(f'<polyline points="{p}" fill="none" stroke="{stroke}" stroke-width="{sw}"{d}/>')

    def circle(self, x, y, r):
        self.add(f'<circle cx="{x}" cy="{y}" r="{r}" fill="#fff" stroke="{LINE}" stroke-width="1.6"/>')

    def title(self, t, sub):
        self.text(self.w / 2, 42, t, 22, bold=True, anchor="middle")
        self.text(self.w / 2, 66, sub, 13, MUTED, anchor="middle")

    def save(self, path):
        body = "".join(self.parts)
        with open(path, "w", encoding="utf-8") as f:
            f.write(f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.w}" height="{self.h}" '
                    f'viewBox="0 0 {self.w} {self.h}"><rect width="{self.w}" height="{self.h}" '
                    f'fill="#ffffff"/>{body}</svg>')


# ---------------------------------------------------------------- físico
class Table:
    """Tabla del modelo físico. cols = [(clave, nombre, tipo, ref_opcional)]."""
    HEAD, ROW = 34, 22

    def __init__(self, svg, x, y, w, name, cols, color=NAVY):
        self.x, self.y, self.w, self.cols = x, y, w, cols
        self.h = 42 + self.ROW * len(cols)
        self.names = [c[1] for c in cols]
        svg.rect(x, y, w, self.h, "#fff", color, 1.8, 5)
        svg.add(f'<path d="M{x} {y+34} V{y+5} a5 5 0 0 1 5 -5 H{x+w-5} a5 5 0 0 1 5 5 V{y+34} Z" fill="{color}"/>')
        svg.text(x + 14, y + 23, name, 15, "#fff", True, font=MONO)
        for i, c in enumerate(cols):
            key, col, typ = c[0], c[1], c[2]
            ref = c[3] if len(c) > 3 else None
            by = y + 53 + 22 * i
            if i % 2 == 1:
                svg.rect(x + 1, y + 38 + 22 * i, w - 2, 22, "#f3f4f6")
            kc = PKC if "PK" in key else (FKC if "FK" in key else MUTED)
            svg.text(x + 12, by, key, 11, kc, True, font=MONO)
            svg.text(x + 64, by, col, 13, INK, "PK" in key, font=MONO)
            if ref:
                svg.text(x + 64 + len(col) * 7.2 + 8, by, f"→ {ref}", 11, FKC, font=MONO)
            svg.text(x + w - 12, by, typ, 12, MUTED, anchor="end", font=MONO)

    def ry(self, col):
        return self.y + 49 + 22 * self.names.index(col)

    @property
    def r(self): return self.x + self.w

    @property
    def b(self): return self.y + self.h

    @property
    def cx(self): return self.x + self.w / 2


def marker(svg, px, py, dx, dy, kind):
    """Pata de gallo en (px,py); (dx,dy) apunta desde la tabla hacia la línea."""
    nx, ny = -dy, dx
    at = lambda d: (px + dx * d, py + dy * d)

    def bar(d):
        cx, cy = at(d)
        svg.line([(cx + nx * 8, cy + ny * 8), (cx - nx * 8, cy - ny * 8)])

    def circ(d):
        cx, cy = at(d)
        svg.circle(cx, cy, 5)

    if "many" in kind:
        tx, ty = at(14)
        svg.line([(px + nx * 8, py + ny * 8), (tx, ty), (px - nx * 8, py - ny * 8)])
        svg.line([(px, py), (tx, ty)])
        circ(20) if kind == "zero_many" else bar(20)
    elif kind == "one":
        bar(8); bar(14)
    elif kind == "zero_one":
        bar(8); circ(19)


def rel(svg, pts, start, end):
    """Polilínea ortogonal con marcadores en ambos extremos."""
    svg.line(pts)
    for (p, q), kind in (((pts[0], pts[1]), start), ((pts[-1], pts[-2]), end)):
        dx, dy = q[0] - p[0], q[1] - p[1]
        n = (dx * dx + dy * dy) ** .5
        marker(svg, p[0], p[1], dx / n, dy / n, kind)


def physical_legend(svg, x, y, extra=()):
    svg.text(x, y, "Convenciones", 13, bold=True)
    lines = ["PK clave primaria · FK clave foránea · UK única",
             "NN NOT NULL · DF valor por defecto",
             "timestamptz = timestamp with time zone", *extra]
    for i, l in enumerate(lines):
        svg.text(x, y + 22 + 16 * i, l, 12)
    yy = y + 22 + 16 * len(lines) + 14
    for i, (k, lbl) in enumerate((("one", "uno y solo uno"), ("zero_one", "cero o uno"),
                                  ("zero_many", "cero o muchos"))):
        bx = x + i * 170
        svg.line([(bx, yy), (bx + 40, yy)])
        marker(svg, bx, yy, 1, 0, k)
        svg.text(bx + 50, yy + 4, lbl, 12)


# ---------------------------------------------------------------- E-R
class Entity:
    def __init__(self, svg, x, y, w, name, attrs, color=NAVY):
        self.x, self.y, self.w = x, y, w
        self.h = 36 + 10 + 24 * len(attrs) + 6
        svg.rect(x, y, w, self.h, "#fff", color, 2, 6)
        svg.add(f'<path d="M{x} {y+36} V{y+6} a6 6 0 0 1 6 -6 H{x+w-6} a6 6 0 0 1 6 6 V{y+36} Z" fill="{color}"/>')
        svg.text(x + w / 2, y + 24, name, 15, "#fff", True, anchor="middle")
        for i, a in enumerate(attrs):
            svg.text(x + 18, y + 36 + 26 + 24 * i, a, 14, INK, i == 0, underline=(i == 0))

    @property
    def r(self): return self.x + self.w

    @property
    def b(self): return self.y + self.h

    @property
    def cx(self): return self.x + self.w / 2


def diamond(svg, cx, cy, label, w=140, h=64):
    svg.add(f'<polygon points="{cx-w/2},{cy} {cx},{cy-h/2} {cx+w/2},{cy} {cx},{cy+h/2}" '
            f'fill="#f8fafc" stroke="{LINE}" stroke-width="1.6"/>')
    svg.text(cx, cy + 5, label, 13, bold=True, anchor="middle")


def card(svg, x, y, s, anchor="middle"):
    svg.text(x, y, s, 14, RED, True, anchor=anchor)


def er_legend(svg, x, y, groups):
    svg.text(x, y, "Convenciones", 13, bold=True)
    svg.text(x, y + 22, "id_xxx subrayado → identificador (UUID)", 12)
    svg.text(x, y + 40, "Rombo = relación · rojo = cardinalidad", 12)
    svg.text(x, y + 58, "0..1 = participación opcional", 12)
    for i, (color, lbl) in enumerate(groups):
        svg.rect(x + i * 150, y + 74, 16, 16, color)
        svg.text(x + i * 150 + 24, y + 87, lbl, 12)


def note(svg, x, y, w, title, lines, h=None):
    h = h or 40 + 20 * len(lines)
    svg.rect(x, y, w, h, "#fffbeb", "#d97706", 1.4, 4, "6 4")
    svg.text(x + 16, y + 26, title, 13, "#92400e", True)
    for i, l in enumerate(lines):
        it = l.startswith("_")
        svg.text(x + 16, y + 48 + 20 * i, l.strip("_"), 12, MUTED if it else INK, italic=it)
    return h
