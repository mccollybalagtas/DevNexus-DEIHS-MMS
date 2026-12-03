"""Professional flowchart sheet builder for the DEIHS MMS.

Renders a Graphviz diagram body, then composes it onto an A3 drawing sheet
with a border, header, legend and engineering title block.  Output is vector
PDF plus a 300-dpi PNG.
"""
from __future__ import annotations

import base64
import re
import subprocess
import textwrap
from pathlib import Path
from xml.sax.saxutils import escape

# --------------------------------------------------------------------------
# Sheet geometry (A3 at 200 units/inch)
# --------------------------------------------------------------------------
A3_LANDSCAPE = (3308, 2339)
A3_PORTRAIT = (2339, 3308)

# Palette
NAVY = "#1F3864"
NAVY_2 = "#2E4F7A"
INK = "#111827"
MUTED = "#4B5563"
LINE = "#374151"
GRID = "#9CA3AF"
PAPER = "#FFFFFF"
PANEL = "#F8FAFC"

KIND = {
    "terminator": ("#DCFCE7", "#166534"),
    "process": ("#EAF1FB", "#1F4E79"),
    "service": ("#E0F2FE", "#0369A1"),
    "decision": ("#FFF2CC", "#B7791F"),
    "io": ("#EDE7F6", "#6B46C1"),
    "db": ("#E5E7EB", "#374151"),
    "doc": ("#FEF9C3", "#A16207"),
    "offpage": ("#FCE7F3", "#9D174D"),
    "connector": ("#FFFFFF", "#374151"),
    "end": ("#FEE2E2", "#991B1B"),
    "note": ("#F3F4F6", "#9CA3AF"),
    "manual": ("#FFEDD5", "#9A3412"),
    "state": ("#EAF1FB", "#1F4E79"),
    "final": ("#FEE2E2", "#991B1B"),
    "point": ("#111827", "#111827"),
}


def html_label(title: str, sub: str | None = None, tag: str | None = None) -> str:
    """Graphviz HTML-like label: bold title, optional sub-lines and role tag.

    A newline (or ``|``) inside ``sub`` becomes an HTML line break so module
    boxes can list their functions compactly.
    """
    out = []
    if title:
        out.append(f"<B>{escape(title.replace(chr(10), ' '))}</B>")
    if sub:
        lines = [ln.strip() for ln in sub.replace("|", "\n").split("\n") if ln.strip()]
        for ln in lines:
            out.append(f'<BR/><FONT POINT-SIZE="9">{escape(ln)}</FONT>')
    if tag:
        out.append(
            f'<BR/><FONT POINT-SIZE="8" COLOR="#4B5563">{escape(tag)}</FONT>'
        )
    return "<" + "".join(out) + ">"


def n(
    node_id: str,
    title: str,
    sub: str | None = None,
    tag: str | None = None,
    kind: str = "process",
    **attrs,
) -> str:
    """Return a DOT node statement."""
    fill, border = KIND.get(kind, KIND["process"])
    parts = [
        f'label={html_label(title, sub, tag)}',
        f'fillcolor="{fill}"',
        f'color="{border}"',
    ]
    if kind == "terminator":
        parts += ['shape=box', 'style="rounded,filled"', 'peripheries=1']
    elif kind == "service":
        parts += ['shape=box', 'style="filled"', 'peripheries=2']
    elif kind == "decision":
        if "width" not in attrs:
            attrs["width"] = f"{max(2.3, min(3.6, len(title) * 0.15)):.2f}"
        if "height" not in attrs:
            attrs["height"] = "0.95"
        parts += ['shape=diamond', 'style="filled"', 'margin="0.02,0.02"']
    elif kind == "io":
        parts += ['shape=parallelogram', 'style="filled"']
    elif kind == "db":
        parts += ['shape=cylinder', 'style="filled"', 'margin="0.10,0.06"']
    elif kind == "doc":
        parts += ['shape=document', 'style="filled"']
    elif kind == "offpage":
        parts += ['shape=invhouse', 'style="filled"', 'margin="0.10,0.10"']
    elif kind == "connector":
        parts += ['shape=circle', 'style="filled"', 'fixedsize=true', 'width=0.42', 'height=0.42']
    elif kind == "end":
        parts += ['shape=box', 'style="rounded,filled"', 'peripheries=1']
    elif kind == "note":
        parts += ['shape=note', 'style="filled"']
    elif kind == "manual":
        parts += ['shape=box', 'style="filled"']
    elif kind == "state":
        parts += ['shape=box', 'style="rounded,filled"', 'margin="0.22,0.12"']
    elif kind == "final":
        parts += ['shape=doublecircle', 'style="filled"', 'width=0.46', 'height=0.46', 'fixedsize=true']
    elif kind == "point":
        parts += ['shape=circle', 'style="filled"', 'width=0.22', 'height=0.22', 'fixedsize=true', 'label=""']
    else:
        parts += ['shape=box', 'style="rounded,filled"']
    for k, v in attrs.items():
        parts.append(f'{k}="{v}"')
    return f'  "{node_id}" [{", ".join(parts)}];'


def e(a: str, b: str, label: str | None = None, **attrs) -> str:
    """Return a DOT edge statement.

    Labels use ``xlabel`` so they remain legible when ``splines=ortho`` is in
    force (Graphviz cannot place ordinary edge labels on orthogonal routes).
    """
    parts = []
    if label:
        parts.append(f'xlabel="{escape(label)}"')
    for k, v in attrs.items():
        parts.append(f'{k}="{v}"')
    return f'  "{a}" -> "{b}" [{", ".join(parts)}];'


def dot_document(body: str, rankdir: str = "TB", nodesep: float = 0.42,
                 ranksep: float = 0.48, fontsize: int = 11,
                 splines: str = "ortho") -> str:
    return textwrap.dedent(
        f"""
        digraph flow {{
          graph [rankdir={rankdir}, splines={splines}, nodesep={nodesep}, ranksep={ranksep},
                 pad=0.15, bgcolor="transparent", fontname="Liberation Sans",
                 newrank=true];
          node  [fontname="Liberation Sans", fontsize={fontsize}, margin="0.16,0.09",
                 penwidth=1.35, style="rounded,filled", fillcolor="#EAF1FB",
                 color="#1F4E79", fontcolor="#111827"];
          edge  [fontname="Liberation Sans", fontsize=9.5, color="#374151",
                 fontcolor="#111827", arrowsize=0.75, penwidth=1.25];

        {body}
        }}
        """
    )


# --------------------------------------------------------------------------
# SVG chrome
# --------------------------------------------------------------------------
def _txt(x, y, s, size=16, weight="normal", fill=INK, anchor="start",
         family="Liberation Sans", style="normal", spacing=None):
    extra = f' letter-spacing="{spacing}"' if spacing else ""
    return (
        f'<text x="{x}" y="{y}" font-family="{family}" font-size="{size}" '
        f'font-weight="{weight}" font-style="{style}" fill="{fill}" '
        f'text-anchor="{anchor}"{extra}>{escape(s)}</text>'
    )


def _legend_symbol(kind: str, x: float, y: float, scale: float = 1.0) -> str:
    """Draw a small legend glyph whose box is ~70x40 units at scale 1."""
    fill, border = KIND.get(kind, KIND["process"])
    w, h = 74 * scale, 38 * scale
    stroke = f'stroke="{border}" stroke-width="{1.6*scale}"'
    if kind == "terminator":
        return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{h/2}" '
                f'fill="{fill}" {stroke}/>')
    if kind == "process":
        return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{fill}" {stroke}/>'
    if kind == "service":
        return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{fill}" {stroke}/>'
                f'<rect x="{x+5*scale}" y="{y+5*scale}" width="{w-10*scale}" '
                f'height="{h-10*scale}" fill="none" {stroke}/>')
    if kind == "decision":
        return (f'<polygon points="{x+w/2},{y} {x+w},{y+h/2} {x+w/2},{y+h} {x},{y+h/2}" '
                f'fill="{fill}" {stroke}/>')
    if kind == "io":
        return (f'<polygon points="{x+14*scale},{y} {x+w},{y} {x+w-14*scale},{y+h} {x},{y+h}" '
                f'fill="{fill}" {stroke}/>')
    if kind == "db":
        return (f'<path d="M {x} {y+8*scale} A {w/2} {8*scale} 0 0 0 {x+w} {y+8*scale} '
                f'L {x+w} {y+h-8*scale} A {w/2} {8*scale} 0 0 0 {x} {y+h-8*scale} Z" '
                f'fill="{fill}" {stroke}/>'
                f'<path d="M {x} {y+8*scale} A {w/2} {8*scale} 0 0 1 {x+w} {y+8*scale}" '
                f'fill="none" {stroke}/>')
    if kind == "doc":
        return (f'<path d="M {x} {y} L {x+w} {y} L {x+w} {y+h-10*scale} '
                f'Q {x+w*0.75} {y+h+4*scale} {x+w/2} {y+h-6*scale} '
                f'Q {x+w*0.25} {y+h-16*scale} {x} {y+h-4*scale} Z" '
                f'fill="{fill}" {stroke}/>')
    if kind == "connector":
        return (f'<circle cx="{x+w/2}" cy="{y+h/2}" r="{min(w,h)/2-2*scale}" '
                f'fill="{fill}" {stroke}/>' + _txt(x+w/2, y+h/2+5*scale, "A", 13*scale,
                                                   "bold", INK, "middle"))
    if kind == "offpage":
        return (f'<polygon points="{x},{y} {x+w},{y} {x+w},{y+h*0.62} '
                f'{x+w/2},{y+h} {x},{y+h*0.62}" fill="{fill}" {stroke}/>')
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{fill}" {stroke}/>'


def _legend(x: float, y: float, w: float, h: float) -> str:
    out = [f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{PANEL}" '
           f'stroke="{NAVY}" stroke-width="2"/>']
    out.append(f'<rect x="{x}" y="{y}" width="{w}" height="34" fill="{NAVY}"/>')
    out.append(_txt(x + 14, y + 23, "LEGEND — STANDARD FLOWCHART SYMBOLS", 14,
                    "bold", "#FFFFFF"))
    items = [
        ("terminator", "Terminator (Start / End)"),
        ("process", "Process / Action"),
        ("decision", "Decision (Yes / No)"),
        ("io", "Input / Output (I/O)"),
        ("db", "Database / Data Store"),
        ("doc", "Document / Report"),
        ("connector", "On-page Connector"),
        ("offpage", "Off-page Connector"),
    ]
    col_w = (w - 30) / 4
    row_h = (h - 44) / 2
    for i, (kind, label) in enumerate(items):
        col, row = i % 4, i // 4
        cx = x + 14 + col * col_w
        cy = y + 46 + row * row_h
        out.append(_legend_symbol(kind, cx, cy, 0.62))
        out.append(_txt(cx + 58, cy + 25, label, 11.5, "normal", INK))
    return "".join(out)


def _title_block(x: float, y: float, w: float, h: float, sheet_title: str,
                 sheet_no: int, total: int) -> str:
    out = [f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{PAPER}" '
           f'stroke="{NAVY}" stroke-width="2.5"/>']
    rows = [h * 0.24, h * 0.24, h * 0.24, h * 0.28]
    yy = y
    for r in rows:
        out.append(f'<line x1="{x}" y1="{yy+r}" x2="{x+w}" y2="{yy+r}" '
                   f'stroke="{NAVY}" stroke-width="1"/>')
        yy += r
    # vertical separators per row
    out.append(f'<line x1="{x+w*0.18}" y1="{y}" x2="{x+w*0.18}" y2="{y+h}" stroke="{NAVY}" stroke-width="1"/>')
    out.append(f'<line x1="{x+w*0.62}" y1="{y}" x2="{x+w*0.62}" y2="{y+h}" stroke="{NAVY}" stroke-width="1"/>')
    out.append(f'<line x1="{x+w*0.78}" y1="{y+h*0.72}" x2="{x+w*0.78}" y2="{y+h}" stroke="{NAVY}" stroke-width="1"/>')
    out.append(f'<line x1="{x+w*0.89}" y1="{y+h*0.72}" x2="{x+w*0.89}" y2="{y+h}" stroke="{NAVY}" stroke-width="1"/>')
    out.append(f'<line x1="{x+w*0.62}" y1="{y+h*0.48}" x2="{x+w}" y2="{y+h*0.48}" stroke="{NAVY}" stroke-width="1"/>')

    def cell(cx, cy, label, value, lsize=10.5, vsize=13.5):
        return (_txt(cx + 8, cy + 15, label, lsize, "bold", MUTED) +
                _txt(cx + 8, cy + 34, value, vsize, "normal", INK))

    out.append(cell(x, y, "PROJECT", "DEIHS Maintenance Management System"))
    out.append(cell(x + w * 0.62, y, "SHEET", f"{sheet_no:02d} of {total:02d}", 10.5, 15))
    out.append(cell(x, y + rows[0], "SHEET TITLE", sheet_title, 10.5, 14.5))
    out.append(cell(x + w * 0.62, y + rows[0], "DRAWING NO.", "DEIHS-MMS-FC-"
                    f"{sheet_no:02d}", 10.5, 13.5))
    out.append(cell(x, y + rows[0] + rows[1], "DRAWN BY", "Balagtas Mc. Colly T. (Lead Developer)", 10.5, 12.5))
    out.append(cell(x + w * 0.62, y + rows[0] + rows[1], "CHECKED BY", "________________________", 10.5, 12.5))
    y4 = y + rows[0] + rows[1] + rows[2]
    out.append(cell(x, y4, "SCALE", "NTS", 10, 12.5))
    out.append(cell(x + w * 0.18, y4, "REVISION", "1.0", 10, 12.5))
    out.append(cell(x + w * 0.30, y4, "DATE", "December 2026", 10, 12.5))
    out.append(cell(x + w * 0.62, y4, "APPROVED BY", "________________________", 10, 12.5))
    out.append(cell(x + w * 0.78, y4, "SHEET", f"{sheet_no:02d}/{total:02d}", 10, 12.5))
    out.append(cell(x + w * 0.89, y4, "REV", "1.0", 10, 12.5))
    return "".join(out)


def _chrome(w: int, h: int, sheet_title: str, sheet_no: int, total: int,
            orientation: str) -> tuple[str, tuple[float, float, float, float]]:
    """Return (svg chrome, content rect)."""
    out = [f'<rect x="0" y="0" width="{w}" height="{h}" fill="{PAPER}"/>']
    # double border
    out.append(f'<rect x="30" y="30" width="{w-60}" height="{h-60}" fill="none" stroke="{NAVY}" stroke-width="4"/>')
    out.append(f'<rect x="42" y="42" width="{w-84}" height="{h-84}" fill="none" stroke="{NAVY}" stroke-width="1.2"/>')

    # header band
    hx, hy, hw, hh = 54, 54, w - 108, 104
    out.append(f'<rect x="{hx}" y="{hy}" width="{hw}" height="{hh}" fill="{NAVY}"/>')
    out.append(_txt(hx + 22, hy + 38, "DEIHS MAINTENANCE MANAGEMENT SYSTEM", 27, "bold", "#FFFFFF"))
    out.append(_txt(hx + 22, hy + 70, f"Formal System Flowchart  •  {sheet_title}", 18, "normal", "#D9E2F3"))
    out.append(_txt(hx + hw - 22, hy + 38, f"SHEET {sheet_no:02d} / {total:02d}", 24, "bold", "#FFFFFF", "end"))
    out.append(_txt(hx + hw - 22, hy + 70, "Dasmariñas East Integrated High School", 14, "normal", "#D9E2F3", "end"))

    # footer chrome
    legend_w = 1540 if orientation == "landscape" else 1180
    block_w = 1080 if orientation == "landscape" else 1000
    bottom_y = h - 54 - 232
    legend_x = 54
    block_x = w - 54 - block_w
    out.append(_legend(legend_x, bottom_y, legend_w, 232))
    out.append(_title_block(block_x, bottom_y, block_w, 232, sheet_title, sheet_no, total))
    out.append(_txt(54, h - 40, "DEIHS-MMS-FC  •  Revision 1.0  •  December 2026  •  Prepared for system defense",
                    10.5, "normal", MUTED))
    out.append(_txt(w - 54, h - 40, "Print at A3 (297 × 420 mm) • Do not scale below 100%",
                    10.5, "normal", MUTED, "end"))

    content = (54, 172, w - 108, bottom_y - 172 - 14)
    return "".join(out), content


def render_sheet(dot_body: str, out_dir: Path, stem: str, sheet_title: str,
                 sheet_no: int, total: int, orientation: str = "landscape",
                 rankdir: str = "TB", nodesep: float = 0.42,
                 ranksep: float = 0.48, fontsize: int = 11,
                 max_scale: float = 1.15, splines: str = "ortho") -> dict:
    out_dir = Path(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    dot_src = dot_document(dot_body, rankdir=rankdir, nodesep=nodesep,
                           ranksep=ranksep, fontsize=fontsize, splines=splines)
    (out_dir / f"{stem}.dot").write_text(dot_src, encoding="utf-8")

    proc = subprocess.run(["dot", "-Tsvg"], input=dot_src.encode(), capture_output=True)
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr.decode())
    svg = proc.stdout.decode()

    m = re.search(r"<svg[^>]*width=\"([0-9.]+)pt\"[^>]*height=\"([0-9.]+)pt\"", svg)
    if not m:
        m = re.search(r"<svg[^>]*width=\"([0-9.]+)\"[^>]*height=\"([0-9.]+)\"", svg)
    bw_pt, bh_pt = float(m.group(1)), float(m.group(2))
    inner = re.search(r"<svg[^>]*>(.*)</svg>", svg, re.S).group(1)
    inner = re.sub(r"<!--.*?-->", "", inner, flags=re.S)

    W, H = A3_LANDSCAPE if orientation == "landscape" else A3_PORTRAIT
    chrome, (cx, cy, cw, ch) = _chrome(W, H, sheet_title, sheet_no, total, orientation)

    unit = 200.0 / 72.0  # SVG points -> sheet units
    bw, bh = bw_pt * unit, bh_pt * unit
    s = min(cw / bw, ch / bh, max_scale)
    tx = cx + (cw - bw * s) / 2
    ty = cy + (ch - bh * s) / 2

    wrapper = (
        f'<svg xmlns="http://www.w3.org/2000/svg" '
        f'width="{W/200:.4f}in" height="{H/200:.4f}in" '
        f'viewBox="0 0 {W} {H}">'
        f'{chrome}'
        f'<g transform="translate({tx:.3f},{ty:.3f}) scale({s*unit:.6f})">{inner}</g>'
        f'</svg>'
    )
    svg_path = out_dir / f"{stem}.svg"
    svg_path.write_text(wrapper, encoding="utf-8")

    subprocess.run(["rsvg-convert", "-f", "pdf", "-o", str(out_dir / f"{stem}.pdf"), str(svg_path)], check=True)
    subprocess.run(["rsvg-convert", "-f", "png", "-d", "300", "-p", "300",
                    "-o", str(out_dir / f"{stem}.png"), str(svg_path)], check=True)
    return {"stem": stem, "width": W, "height": H, "scale": s,
            "body_units": (bw, bh), "pdf": out_dir / f"{stem}.pdf",
            "png": out_dir / f"{stem}.png"}
