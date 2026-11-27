"""List draw.io edges whose orthogonal route (exit point, waypoints, entry point) crosses a class box
other than its own source and target. Edges without waypoints are routed by draw.io and are skipped.

Usage: python docs/report4/tools/check_drawio_edges.py <diagram.drawio>
"""
import re
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot().find('.//root')
boxes = {}
for c in root:
    if c.get('vertex') == '1' and c.get('parent') == '1':
        g = c.find('mxGeometry')
        boxes[c.get('id')] = tuple(float(g.get(k)) for k in ('x', 'y', 'width', 'height'))


def anchor(box, style, prefix):
    x, y, w, h = box
    fx = float(re.search(prefix + r'X=([\d.]+)', style).group(1))
    fy = float(re.search(prefix + r'Y=([\d.]+)', style).group(1))
    return x + fx * w, y + fy * h


def crosses(p, q, box):
    x, y, w, h = box
    (x1, y1), (x2, y2) = p, q
    lo_x, hi_x, lo_y, hi_y = min(x1, x2), max(x1, x2), min(y1, y2), max(y1, y2)
    return lo_x < x + w - 1 and hi_x > x + 1 and lo_y < y + h - 1 and hi_y > y + 1


bad = 0
for c in root:
    if c.get('edge') != '1':
        continue
    pts = [(float(p.get('x')), float(p.get('y'))) for p in c.iter('mxPoint') if p.get('as') is None]
    if not pts or 'exitX' not in c.get('style'):
        continue
    src, tgt = c.get('source'), c.get('target')
    path = [anchor(boxes[src], c.get('style'), 'exit')] + pts + [anchor(boxes[tgt], c.get('style'), 'entry')]
    for p, q in zip(path, path[1:]):
        if abs(p[0] - q[0]) > 0.01 and abs(p[1] - q[1]) > 0.01:
            bad += 1
            print(f'edge {c.get("id")} ({src}->{tgt}) has a diagonal segment {p} -> {q}')
        for bid, box in boxes.items():
            if bid not in (src, tgt) and crosses(p, q, box):
                bad += 1
                print(f'edge {c.get("id")} ({src}->{tgt}) crosses box {bid}')
print(f'edges crossing boxes: {bad}')
