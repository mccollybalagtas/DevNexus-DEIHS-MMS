#!/usr/bin/env python3
"""Build the single, high-level DEIHS MMS system flowchart.

The sheet is intentionally simple: one main path from login to request
closure, three Yes/No decisions, two short correction loops and one
rejection branch trivially simple enough for a non-technical reader.

    python3 build_system_flowchart.py
"""
from __future__ import annotations

import re
import subprocess
import textwrap
from pathlib import Path
from xml.sax.saxutils import escape

from flowlib import KIND, _legend_symbol, dot_document, e, n

OUT = Path(__file__).resolve().parent
STEM = "DEIHS_MMS_System_Flowchart"

# A4 portrait at 200 drawing units per inch.
W, H = 1654, 2339
PT = 200.0 / 72.0  # drawing units per typographic point

# Palette - forest / emerald to match the defense presentation.
NAVY = "#0B2E26"
GREEN = "#065F46"
GREEN_2 = "#047857"
MINT = "#D1FAE5"
INK = "#111827"
MUTED = "#4B5563"
RULE = "#CBD5E1"
PANEL = "#F8FAFC"

# Extra semantic kinds used only by this sheet.
KIND["retry"] = ("#FEF2F2", "#DC2626")
KIND["reject"] = ("#FEE2E2", "#B91C1C")
KIND["record"] = ("#F1F5F9", "#475569")


def txt(x, y, s, size=16, weight="normal", fill=INK, anchor="start",
        family="Liberation Sans", style="normal", spacing=None):
    extra = f' letter-spacing="{spacing}"' if spacing else ""
    return (
        f'<text x="{x}" y="{y}" font-family="{family}" font-size="{size}" '
        f'font-weight="{weight}" font-style="{style}" fill="{fill}" '
        f'text-anchor="{anchor}"{extra}>{escape(s)}</text>'
    )


def flow_body() -> str:
    """The generalized end-to-end request flow."""
    lines = [
        # ---- main path -------------------------------------------------
        n("start", "START", kind="terminator", width="2.10", height="0.46"),
        n("login", "Log In", "Username and password", "All users",
          kind="io", width="3.25", height="0.64"),
        n("valid", "Login valid?", kind="decision", width="2.70", height="0.72"),
        n("err", "Show Error", "Ask the user to try again", "System",
          kind="retry", width="2.15", height="0.62"),
        n("dash", "Open Dashboard", "Role-based menu and alerts", "All users",
          kind="process", width="3.25", height="0.62"),
        n("details", "Enter Request Details", "Location, problem and photo", "Requester",
          kind="io", width="3.25", height="0.66"),
        n("complete", "Details complete?", kind="decision", width="2.80", height="0.72"),
        n("fix", "Ask for Missing Details", "Highlight the required fields", "System",
          kind="retry", width="2.35", height="0.62"),
        n("submit", "Submit for Review", "Notify the Maintenance Head", "System / Head",
          kind="process", width="3.25", height="0.62"),
        n("approved", "Request approved?", kind="decision", width="2.85", height="0.72"),
        n("reject", "Reject and Notify", "Give a reason to the requester", "Maintenance Head",
          kind="reject", width="2.45", height="0.66"),
        n("endrej", "END \u2014 Rejected", kind="end", width="2.35", height="0.46"),
        n("work", "Assign and Perform Work", "Personnel fix the issue; update status, parts and cost",
          "Head / Personnel", kind="process", width="3.25", height="0.68"),
        n("close", "Complete, Close and Record", "Confirm the work; update reports and audit trail",
          "Head / System", kind="process", width="3.35", height="0.68"),
        n("endok", "END \u2014 Completed", kind="end", width="2.45", height="0.46"),
        "",
        # ---- edges -----------------------------------------------------
        e("start", "login"),
        e("login", "valid"),
        e("valid", "err", "No", constraint="false", fontcolor="#B91C1C"),
        e("err", "login", "", style="dashed", constraint="false",
          color="#B91C1C", fontcolor="#B91C1C"),
        e("valid", "dash", "Yes", fontcolor="#047857"),
        e("dash", "details"),
        e("details", "complete"),
        e("complete", "fix", "No", constraint="false", fontcolor="#B91C1C"),
        e("fix", "details", "", style="dashed", constraint="false",
          color="#B91C1C"),
        e("complete", "submit", "Yes", fontcolor="#047857"),
        e("submit", "approved"),
        e("approved", "reject", "No", constraint="false", fontcolor="#B91C1C"),
        e("reject", "endrej", fontcolor="#B91C1C"),
        e("approved", "work", "Yes", fontcolor="#047857"),
        e("work", "close"),
        e("close", "endok"),
        "",
        # ---- alignment -------------------------------------------------
        "  {rank=same; valid; err;}",
        "  {rank=same; complete; fix;}",
        "  {rank=same; approved; reject;}",
        "  {rank=same; work; endrej;}",
    ]
    return "\n".join(lines)


def legend(x: float, y: float, w: float, h: float) -> str:
    out = [
        f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="{PANEL}" '
        f'stroke="{RULE}" stroke-width="1.4"/>',
        txt(x + 22, y + 28, "HOW TO READ THIS CHART", 9 * PT, "bold", GREEN_2),
        txt(x + 430, y + 28,
            "Read from top to bottom.  Diamonds are Yes/No decisions.  "
            "Dashed arrows show a correction or retry.",
            8.5 * PT, "normal", MUTED),
    ]
    items = [
        ("terminator", "Start / End"),
        ("process", "Process"),
        ("decision", "Decision"),
        ("io", "Input / Output"),
        ("retry", "Correction"),
    ]
    cell = w / len(items)
    for i, (kind, label) in enumerate(items):
        cx = x + i * cell + 22
        cy = y + 44
        if kind == "retry":
            out.append(
                f'<line x1="{cx}" y1="{cy+13}" x2="{cx+48}" y2="{cy+13}" '
                f'stroke="#B91C1C" stroke-width="2.2" stroke-dasharray="6 4"/>'
            )
            out.append(
                f'<polygon points="{cx+48},{cy+13} {cx+39},{cy+8} {cx+39},{cy+18}" '
                f'fill="#B91C1C"/>'
            )
        else:
            out.append(_legend_symbol(kind, cx, cy, 0.66))
        out.append(txt(cx + 58, cy + 20, label, 9 * PT, "normal", INK))
    return "".join(out)


def chrome() -> str:
    out = [f'<rect x="0" y="0" width="{W}" height="{H}" fill="#FFFFFF"/>']

    # slim outer frame
    out.append(
        f'<rect x="52" y="52" width="{W-104}" height="{H-104}" rx="18" '
        f'fill="none" stroke="#D7E3DD" stroke-width="2"/>'
    )

    # header
    hx, hy, hw, hh = 72, 72, W - 144, 176
    out.append(f'<rect x="{hx}" y="{hy}" width="{hw}" height="{hh}" rx="14" fill="{NAVY}"/>')
    out.append(f'<rect x="{hx}" y="{hy}" width="14" height="{hh}" rx="7" fill="#10B981"/>')
    out.append(txt(hx + 42, hy + 26, "DASMARIÑAS EAST INTEGRATED HIGH SCHOOL", 8 * PT,
                   "bold", "#A7F3D0", spacing="1.3"))
    out.append(txt(hx + 42, hy + 84, "DEIHS Maintenance Management System", 18 * PT,
                   "bold", "#FFFFFF"))
    out.append(txt(hx + 42, hy + 122,
                   "System Flowchart \u2014 How a Maintenance Request Moves Through the System",
                   9.5 * PT, "normal", MINT))
    out.append(txt(hx + 42, hy + 154,
                   "One request, from login to closure \u2014 facilities, schedules, parts and reports support each step.",
                   8 * PT, "normal", "#6EE7B7"))
    out.append(txt(hx + hw - 34, hy + 40, "FIGURE 1", 9 * PT, "bold", "#A7F3D0", "end",
                   spacing="1.2"))
    out.append(txt(hx + hw - 34, hy + 78, "System Flow", 13 * PT, "bold", "#FFFFFF", "end"))
    out.append(txt(hx + hw - 34, hy + 110, "Revision 1.0", 8.5 * PT, "normal", MINT,
                   "end"))

    # footer
    out.append(f'<line x1="72" y1="{H-92}" x2="{W-72}" y2="{H-92}" stroke="{RULE}" stroke-width="1.2"/>')
    out.append(txt(72, H - 58,
                   "Prepared by Balagtas Mc. Colly T.  \u2022  DEIHS Maintenance Management System",
                   8.5 * PT, "normal", MUTED))
    out.append(txt(W - 72, H - 58, "Page 1 of 1", 8.5 * PT, "normal", MUTED, "end"))
    return "".join(out)


def render() -> dict:
    dot_src = dot_document(
        flow_body(), rankdir="TB", nodesep=0.48, ranksep=0.13,
        fontsize=11.0, splines="ortho",
    )
    (OUT / f"{STEM}.dot").write_text(dot_src, encoding="utf-8")

    proc = subprocess.run(["dot", "-Tsvg"], input=dot_src.encode(), capture_output=True)
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr.decode())
    svg = proc.stdout.decode()

    m = re.search(r'<svg[^>]*width="([0-9.]+)pt"[^>]*height="([0-9.]+)pt"', svg)
    if not m:
        m = re.search(r'<svg[^>]*width="([0-9.]+)"[^>]*height="([0-9.]+)"', svg)
    bw_pt, bh_pt = float(m.group(1)), float(m.group(2))
    inner = re.search(r"<svg[^>]*>(.*)</svg>", svg, re.S).group(1)
    inner = re.sub(r"<!--.*?-->", "", inner, flags=re.S)
    # Nudge the Yes/No edge labels off their connector lines.
    inner = re.sub(r"<text([^>]*)>Yes</text>",
                   r'<text\1 dx="30">Yes</text>', inner)
    inner = re.sub(r"<text([^>]*)>No</text>",
                   r'<text\1 dy="-4">No</text>', inner)

    # Diagram window between header and legend.
    cx, cy, cw, ch = 96, 274, W - 192, 1698
    unit = 200.0 / 72.0
    bw, bh = bw_pt * unit, bh_pt * unit
    s = min(cw / bw, ch / bh, 1.0)
    tx = cx + (cw - bw * s) / 2
    ty = cy + (ch - bh * s) / 2

    svg_wrapper = (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{W/200:.4f}in" '
        f'height="{H/200:.4f}in" viewBox="0 0 {W} {H}">'
        f'{chrome()}'
        f'{legend(72, 2010, W - 144, 104)}'
        f'<g transform="translate({tx:.3f},{ty:.3f}) scale({s*unit:.6f})">{inner}</g>'
        f'</svg>'
    )
    svg_path = OUT / f"{STEM}.svg"
    svg_path.write_text(svg_wrapper, encoding="utf-8")

    subprocess.run(["rsvg-convert", "-f", "pdf", "-o", str(OUT / f"{STEM}.pdf"),
                    str(svg_path)], check=True)
    subprocess.run(["rsvg-convert", "-f", "png", "-d", "300", "-p", "300",
                    "-o", str(OUT / f"{STEM}.png"), str(svg_path)], check=True)
    return {"scale": s, "body_units": (bw, bh), "pdf": OUT / f"{STEM}.pdf",
            "png": OUT / f"{STEM}.png"}


if __name__ == "__main__":
    info = render()
    print(f"rendered {STEM}: scale={info['scale']:.3f} "
          f"body={info['body_units'][0]:.0f}x{info['body_units'][1]:.0f}u")
