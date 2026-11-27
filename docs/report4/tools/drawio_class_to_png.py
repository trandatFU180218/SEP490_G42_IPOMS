"""Render a Report 4 class-diagram draw.io file (first page) to PNG without draw.io installed.

Builds an HTML page from the stored geometry (boxes, swimlane titles and method lists, entity boxes, orthogonal edges
through their waypoints, <<use>> arrows, multiplicity labels) and screenshots it with headless Chrome / Edge.
Shapes and waypoints come from the file as is, so the PNG shows the same layout as draw.io (fonts may differ slightly).

Usage: python docs/report4/tools/drawio_class_to_png.py <class.drawio> <out.png> [browser.exe]
"""
import html
import os
import pathlib
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

BROWSERS = [r'C:\Program Files\Google\Chrome\Application\chrome.exe',
            r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe']
src, out = sys.argv[1], sys.argv[2]
browser = sys.argv[3] if len(sys.argv) > 3 else next(b for b in BROWSERS if os.path.exists(b))

root = ET.parse(src).getroot()
cells = {c.get('id'): c for c in root.iter('mxCell')}


def style_of(cell):
    return dict(kv.split('=', 1) for kv in (cell.get('style') or '').split(';') if '=' in kv)


def geom(cell):
    g = cell.find('mxGeometry')
    return {k: float(g.get(k, 0)) for k in ('x', 'y', 'width', 'height')}


boxes, parts, max_x, max_y = {}, [], 0.0, 0.0
for cid, c in cells.items():
    if c.get('vertex') != '1' or c.get('parent') != '1':
        continue
    g = geom(c)
    boxes[cid] = g
    max_x, max_y = max(max_x, g['x'] + g['width']), max(max_y, g['y'] + g['height'])
    st = c.get('style') or ''
    title = c.get('value') or ''
    if st.startswith('swimlane'):
        start = float(style_of(c).get('startSize', 38))
        methods = ''.join(ch.get('value') or '' for ch in cells.values() if ch.get('parent') == cid)
        parts.append(
            f'<div class="box" style="left:{g["x"]}px;top:{g["y"]}px;width:{g["width"]}px;height:{g["height"]}px">'
            f'<div class="head" style="height:{start}px">{title}</div><div class="body">{methods}</div></div>')
    else:
        parts.append(f'<div class="box ent" style="left:{g["x"]}px;top:{g["y"]}px;width:{g["width"]}px;'
                     f'height:{g["height"]}px">{title}</div>')


def anchor(cid, fx, fy):
    b = boxes[cid]
    return b['x'] + b['width'] * fx, b['y'] + b['height'] * fy


lines = []
for cid, c in cells.items():
    if c.get('edge') != '1':
        continue
    st = style_of(c)
    a = anchor(c.get('source'), float(st.get('exitX', 0.5)), float(st.get('exitY', 1)))
    b = anchor(c.get('target'), float(st.get('entryX', 0.5)), float(st.get('entryY', 0)))
    way = [(float(p.get('x')), float(p.get('y'))) for p in c.find('mxGeometry').iter('mxPoint') if p.get('as') is None]
    pts = [a]
    for q in way + [b]:
        last = pts[-1]
        if last[0] != q[0] and last[1] != q[1]:      # orthogonal elbow: leave the box vertically first
            pts.append((last[0], q[1]) if len(pts) == 1 else (q[0], last[1]))
        pts.append(q)
    d = 'M ' + ' L '.join(f'{x} {y}' for x, y in pts)
    dashed = ' stroke-dasharray="6 4"' if st.get('dashed') == '1' else ''
    marker = ' marker-end="url(#open)"' if st.get('endArrow') == 'open' else ''
    lines.append(f'<path d="{d}" fill="none" stroke="#1B1B1B" stroke-width="1"{dashed}{marker}/>')
    if c.get('value'):
        (x1, y1), (x2, y2) = pts[-2], pts[-1]
        lines.append(f'<text x="{(x1 + x2) / 2 + 6}" y="{(y1 + y2) / 2 + 4}" class="lbl">{html.escape(c.get("value"))}</text>')
    for lab in (x for x in cells.values() if x.get('parent') == cid):
        gx = float(lab.find('mxGeometry').get('x', 0))
        off = lab.find('mxGeometry').find('mxPoint')
        ox, oy = (float(off.get('x')), float(off.get('y'))) if off is not None else (0, 0)
        px, py = pts[0] if gx < 0 else pts[-1]
        if gx > 0 and pts[-1][1] < pts[-2][1]:
            oy = -oy + 4   # label at a bottom entry: above the line end, below the box
        lines.append(f'<text x="{px + ox}" y="{py + oy}" class="lbl">{html.escape(lab.get("value") or "")}</text>')

W, H = int(max_x + 60), int(max_y + 140)
page = f'''<!doctype html><html><head><meta charset="utf-8"><style>
body{{margin:0;background:#fff;font-family:Arial,sans-serif}}
.box{{position:absolute;box-sizing:border-box;border:1px solid #1B1B1B;background:#7FD0F5;font-size:11px}}
.head{{text-align:center;padding-top:4px;border-bottom:1px solid #1B1B1B;box-sizing:border-box}}
.body{{font-size:10px;padding:4px;white-space:nowrap;line-height:16px}}
.ent{{display:flex;align-items:center;justify-content:center}}
svg{{position:absolute;left:0;top:0}} .lbl{{font:10px Arial}}
</style></head><body>
<svg width="{W}" height="{H}"><defs><marker id="open" markerWidth="10" markerHeight="10" refX="9" refY="5" orient="auto">
<path d="M0 0 L9 5 L0 10" fill="none" stroke="#1B1B1B"/></marker></defs>{"".join(lines)}</svg>
{"".join(parts)}</body></html>'''
with tempfile.NamedTemporaryFile('w', suffix='.html', delete=False, encoding='utf-8') as f:
    f.write(page)
subprocess.run([browser, '--headless=new', '--disable-gpu', '--hide-scrollbars', f'--window-size={W},{H}',
                f'--screenshot={pathlib.Path(out).resolve()}', pathlib.Path(f.name).resolve().as_uri()],
               check=True, capture_output=True, timeout=120)
os.unlink(f.name)
print(f'wrote {out} ({W}x{H})')
