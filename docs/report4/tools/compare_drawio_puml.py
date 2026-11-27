"""Compare a draw.io class diagram with its PlantUML source (Report 4).

Checks: class names, the method lines of each class (same text and order), links (kind + ends),
solid links without arrow head, orthogonal edges, overlapping class boxes.

Usage: python docs/report4/tools/compare_drawio_puml.py <diagram.drawio> <diagram.puml>
"""
import html
import re
import sys
import xml.etree.ElementTree as ET
from itertools import combinations


def puml_side(text):
    classes = set(re.findall(r'^(?:class|interface)\s+(\w+)', text, re.M))
    methods = {c: [] for c in classes}
    for cls, body in re.findall(r'^(?:class|interface)\s+(\w+)[^\n{]*\{\n(.*?)^\}', text, re.S | re.M):
        methods[cls] = [l.strip() for l in body.strip().splitlines() if re.match(r'\s*[+-]\w+\(', l)]
    links = set()
    for a, op, b in re.findall(r'^(\w+)\s+(?:"[^"]*"\s*)?([-.*<|>o]+)\s*(?:"[^"]*"\s*)?(\w+)', text, re.M):
        kind = 'realization' if '|' in op else 'use' if '..>' in op else 'composition' if '*' in op else 'association'
        links.add((kind, frozenset((a, b))))
    return classes, methods, links


def drawio_side(path):
    root = ET.parse(path).getroot().find('.//root')
    # A cell value is HTML: split on <br>, drop tags, then decode entities such as &lt; once.
    lines_of = lambda v: [html.unescape(re.sub(r'<[^>]+>', ' ', l)).strip()
                          for l in re.split(r'<br\s*/?>', v or '')]
    names, methods, boxes, links, style_problems = {}, {}, {}, set(), []
    for c in root:
        if c.get('vertex') == '1' and c.get('parent') == '1':
            name = ' '.join(lines_of(c.get('value'))).split()[-1]
            names[c.get('id')] = name
            g = c.find('mxGeometry')
            boxes[name] = tuple(float(g.get(k)) for k in ('x', 'y', 'width', 'height'))
    for c in root:
        if c.get('vertex') == '1' and c.get('parent') in names:
            methods.setdefault(names[c.get('parent')], []).extend(l for l in lines_of(c.get('value')) if l)
    for c in root:
        if c.get('edge') != '1':
            continue
        st = c.get('style')
        if 'dashed=1' in st and 'endArrow=block' in st:
            kind = 'realization'
        elif 'dashed=1' in st:
            kind = 'use'
        elif 'diamondThin' in st:
            kind = 'composition'
        else:
            kind = 'association'
            if 'endArrow=none' not in st:
                style_problems.append(f'arrow head on solid link {c.get("id")}')
        # orthogonal: draw.io's orthogonal connector, or a polyline through right-angle waypoints (no edgeStyle;
        # check_drawio_edges.py reports any diagonal segment)
        polyline = 'edgeStyle' not in st and c.find('.//Array') is not None
        if 'orthogonalEdgeStyle' not in st and not polyline:
            style_problems.append(f'not orthogonal {c.get("id")}')
        links.add((kind, frozenset((names[c.get('source')], names[c.get('target')]))))
    return set(names.values()), methods, links, boxes, style_problems


def main(drawio_path, puml_path):
    p_classes, p_methods, p_links = puml_side(open(puml_path, encoding='utf-8').read())
    d_classes, d_methods, d_links, boxes, problems = drawio_side(drawio_path)
    problems = list(problems)
    problems += [f'missing class {n}' for n in sorted(p_classes - d_classes)]
    problems += [f'extra class {n}' for n in sorted(d_classes - p_classes)]
    for cls in sorted(p_classes & d_classes):
        if p_methods.get(cls, []) != d_methods.get(cls, []):
            problems.append(f'methods differ in {cls}:\n  puml  : {p_methods.get(cls)}\n  drawio: {d_methods.get(cls)}')
    problems += [f'missing link {k} {sorted(e)}' for k, e in sorted(p_links - d_links, key=str)]
    problems += [f'extra link {k} {sorted(e)}' for k, e in sorted(d_links - p_links, key=str)]
    for a, b in combinations(boxes, 2):
        ax, ay, aw, ah = boxes[a]
        bx, by, bw, bh = boxes[b]
        if ax < bx + bw and bx < ax + aw and ay < by + bh and by < ay + ah:
            problems.append(f'overlap {a} / {b}')
    for p in problems:
        print('PROBLEM', p)
    n_methods = sum(len(v) for v in d_methods.values())
    print(f'drawio: {len(d_classes)} classes, {n_methods} methods, {len(d_links)} links '
          f'(puml: {len(p_classes)} classes, {sum(len(v) for v in p_methods.values())} methods, {len(p_links)} links); '
          f'problems: {len(problems)}')
    return 1 if problems else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1], sys.argv[2]))
