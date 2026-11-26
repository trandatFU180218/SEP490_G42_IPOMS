"""Build a draw.io file (one page per sequence) from Report 4 PlantUML sequence diagrams.

The shapes copy IPOMS_seq_3.2.drawio: umlLifeline (actor / boundary / control / participant), activation bars as
children of their lifeline, umlFrame for the sd frame and for alt / opt / loop / break / ref, dashed separator lines
with a title box, notes, found messages and replies at the frame edge, self-calls. Labels are HTML, so < > & are
escaped.

Supported PlantUML subset (what the Report 4 sequences use): mainframe, actor/boundary/control/participant ... as X,
A -> B : text, A --> B : text, [-> B, [<-- B, activate X, deactivate X, alt/opt/loop/break <cond>, else <cond>,
end, note right of X : text (\\n for a new line), note right of X ... end note, ref over A, B : text, == title ==.

Usage: python docs/report4/tools/puml_seq_to_drawio.py <out.drawio> "<page name>" <seq.puml> ["<page>" <seq.puml> ...]
"""
import html
import re
import sys
import xml.etree.ElementTree as ET

FONT = 'fontFamily=Arial;fontSize=11;'
FILL = 'fillColor=#7FD0F5;strokeColor=#1B1B1B;'
LIFELINE = ('shape=umlLifeline;{p}verticalAlign=top;spacingTop=36;labelPosition=center;whiteSpace=nowrap;'
            'perimeter=lifelinePerimeter;html=1;container=1;dropTarget=0;collapsible=0;recursiveResize=0;'
            'outlineConnect=0;portConstraint=eastwest;size=40;' + FILL + FONT)
PARTICIPANT = ('shape=umlLifeline;whiteSpace=wrap;perimeter=lifelinePerimeter;html=1;container=1;dropTarget=0;'
               'collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;size=40;' + FILL + FONT)
ACTIVATION = ('html=1;points=[];perimeter=orthogonalPerimeter;outlineConnect=0;targetShapes=umlLifeline;'
              'portConstraint=eastwest;' + FILL)
FRAME = ('shape=umlFrame;whiteSpace=nowrap;html=1;width={w};height={h};boundedLbl=1;verticalAlign=middle;align=left;'
         'spacingLeft=6;fontStyle=1;' + FONT + 'fillColor={fill};strokeColor=#1B1B1B;')
COND = 'text;html=1;align=left;verticalAlign=middle;whiteSpace=nowrap;fontStyle=1;' + FONT
REF_TEXT = 'text;html=1;align=center;verticalAlign=middle;whiteSpace=wrap;' + FONT
NOTE = 'shape=note;whiteSpace=wrap;html=1;size=10;align=left;spacingLeft=6;verticalAlign=middle;' + FILL + FONT
CALL = 'html=1;verticalAlign=bottom;endArrow=block;endFill=1;' + FONT + 'strokeColor=#1B1B1B;labelBackgroundColor=none;'
SELF = ('html=1;align=left;spacingLeft=4;verticalAlign=middle;endArrow=block;endFill=1;' + FONT +
        'strokeColor=#1B1B1B;labelBackgroundColor=none;')
RET = ('html=1;verticalAlign=bottom;endArrow=open;endFill=0;dashed=1;' + FONT +
       'strokeColor=#1B1B1B;labelBackgroundColor=none;')
SEP_LINE = 'endArrow=none;html=1;strokeColor=#999999;dashed=1;dashPattern=8 4;'
SEP_BOX = 'rounded=0;whiteSpace=nowrap;html=1;fontStyle=1;' + FONT + 'fillColor=#FFFFFF;strokeColor=#999999;'
ELSE_LINE = 'endArrow=none;dashed=1;html=1;strokeColor=#1B1B1B;'
GATE_X = 30
esc = lambda s: html.escape(s, quote=False)


def text_width(s, per_char=6.4):
    return int(len(s) * per_char) + 20


def build_page(diagram, page_id, seq_text):
    model = ET.SubElement(diagram, 'mxGraphModel', dx='1600', dy='900', grid='1', gridSize='10', guides='1',
                          tooltips='1', connect='1', arrows='1', fold='1', page='1', pageScale='1',
                          pageWidth='1000', pageHeight='1000', math='0', shadow='0')
    root = ET.SubElement(model, 'root')
    ET.SubElement(root, 'mxCell', id='0')
    ET.SubElement(root, 'mxCell', id='1', parent='0')
    counter = [0]

    def new_id():
        counter[0] += 1
        return f'{page_id}_{counter[0]}'

    def vertex(value, style, x, y, w, h, parent='1'):
        c = ET.SubElement(root, 'mxCell', id=new_id(), value=value, style=style, vertex='1', parent=parent)
        ET.SubElement(c, 'mxGeometry', {'x': str(int(x)), 'y': str(int(y)), 'width': str(int(w)),
                                         'height': str(int(h)), 'as': 'geometry'})
        return c

    def edge(value, style, x1, y1, x2, y2, points=()):
        c = ET.SubElement(root, 'mxCell', id=new_id(), value=value, style=style, edge='1', parent='1')
        g = ET.SubElement(c, 'mxGeometry', {'relative': '1', 'as': 'geometry'})
        ET.SubElement(g, 'mxPoint', {'x': str(int(x1)), 'y': str(int(y1)), 'as': 'sourcePoint'})
        ET.SubElement(g, 'mxPoint', {'x': str(int(x2)), 'y': str(int(y2)), 'as': 'targetPoint'})
        if points:
            arr = ET.SubElement(g, 'Array', {'as': 'points'})
            for px, py in points:
                ET.SubElement(arr, 'mxPoint', {'x': str(int(px)), 'y': str(int(py))})
        return c

    lines = seq_text.splitlines()
    title = next((m.group(1) for l in lines for m in [re.match(r'^mainframe\s+(.+)$', l)] if m), '')
    # ---- lifelines
    parts = re.findall(r'^(actor|boundary|control|participant)\s+("?[^"\n]+?"?)\s+as\s+(\w+)', seq_text, re.M)
    x = 50
    life = {}
    for kind, label, alias in parts:
        label = label.strip('"')
        w = {'actor': 40, 'boundary': 50, 'control': 50}.get(kind, max(76, text_width(label)))
        gap = 110 if kind in ('actor', 'boundary', 'control') else 40
        if label == 'Database':
            x += 60
        life[alias] = {'label': label, 'kind': kind, 'x': x, 'w': w, 'cx': x + w / 2, 'cell': None,
                       'open': [], 'bars': []}
        x += w + gap
    right_edge = x
    # ---- walk the body
    y = 110
    last_y = {a: None for a in life}
    stack = []                       # open fragments
    pending = []                     # drawn after lifelines exist (keeps z-order: frames behind messages)
    body = iter(range(len(lines)))
    msg_re = re.compile(r'^\s*(\w+)\s+(-->|->)\s+(\w+)\s*:\s*(.*)$')
    gate_in = re.compile(r'^\s*\[(-->|->)\s*(\w+)\s*:\s*(.*)$')
    gate_out = re.compile(r'^\s*\[<(--|-)\s*(\w+)\s*:\s*(.*)$')

    def extend(x1, x2):
        for f in stack:
            f['min'] = min(f['min'], x1)
            f['max'] = max(f['max'], x2)

    def side(alias, toward_x):
        cx = life[alias]['cx']
        if life[alias]['kind'] == 'actor':
            return cx
        return cx + 5 if toward_x > cx else cx - 5

    i = -1
    while i + 1 < len(lines):
        i += 1
        raw = lines[i]
        line = raw.strip()
        if not line or line.startswith("'") or line.startswith('@') or line.startswith('skinparam') \
                or line.startswith('mainframe') or re.match(r'^(actor|boundary|control|participant)\s', line) \
                or line in ('}',) or re.match(r'^\w+\s+#', line) or line.endswith('{'):
            continue
        m = re.match(r'^==\s*(.+?)\s*==$', line)
        if m:
            pending.append(('sep', m.group(1), y + 9))
            y += 38
            continue
        m = re.match(r'^(alt|opt|loop|break)\s*(.*)$', line)
        if m:
            stack.append({'kind': m.group(1), 'cond': m.group(2), 'top': y, 'min': 10 ** 6, 'max': 0, 'elses': []})
            y += 30
            continue
        m = re.match(r'^else\s*(.*)$', line)
        if m and stack:
            stack[-1]['elses'].append((y, m.group(1)))
            y += 26
            continue
        if line == 'end' and stack:
            f = stack.pop()
            f['bottom'] = y + 2
            pending.append(('frame', f))
            if stack:
                stack[-1]['min'] = min(stack[-1]['min'], f['min'] - 12)
                stack[-1]['max'] = max(stack[-1]['max'], f['max'] + 12)
            y += 16
            continue
        m = re.match(r'^(activate|deactivate)\s+(\w+)$', line)
        if m:
            a = m.group(2)
            ref_y = last_y[a] if last_y[a] is not None else y
            if m.group(1) == 'activate':
                life[a]['open'].append(ref_y)
            elif life[a]['open']:
                life[a]['bars'].append((life[a]['open'].pop(), ref_y))
            continue
        m = re.match(r'^note\s+right\s+of\s+(\w+)\s*:\s*(.+)$', line)
        if m or re.match(r'^note\s+right\s+of\s+(\w+)\s*$', line):
            if m:
                who, text_lines = m.group(1), m.group(2).split('\\n')
            else:
                who = re.match(r'^note\s+right\s+of\s+(\w+)', line).group(1)
                text_lines = []
                while i + 1 < len(lines) and lines[i + 1].strip() != 'end note':
                    i += 1
                    text_lines.append(lines[i].strip())
                i += 1
            h = 14 * len(text_lines) + 12
            w = max(text_width(t) for t in text_lines) + 10
            nx = life[who]['cx'] + 12
            pending.append(('note', '<br>'.join(esc(t) for t in text_lines), nx, y, w, h))
            extend(nx, nx + w)
            y += h + 10
            continue
        m = re.match(r'^ref\s+over\s+([\w\s,]+?)\s*:\s*(.+)$', line)
        if m:
            names = [n.strip() for n in m.group(1).split(',')]
            x1 = min(life[n]['cx'] for n in names) - 40
            x2 = max(life[n]['cx'] for n in names) + 40
            pending.append(('ref', m.group(2), x1, y, x2 - x1))
            extend(x1, x2)
            y += 56
            continue
        g_in, g_out, mm = gate_in.match(raw), gate_out.match(raw), msg_re.match(raw)
        if g_in:
            arrow, dst, label = g_in.groups()
            x1, x2 = GATE_X, side(dst, GATE_X - 100)
            pending.append(('msg', label, x1, y, x2, arrow))
            last_y[dst] = y
            extend(x1, x2)
        elif g_out:
            dash, src, label = g_out.groups()
            x1, x2 = side(src, GATE_X - 100), GATE_X
            pending.append(('msg', label, x1, y, x2, dash + '>'))
            last_y[src] = y
            extend(x2, x1)
        elif mm:
            src, arrow, dst, label = mm.groups()
            if src == dst:
                sx = life[src]['cx'] + 5
                pending.append(('self', label, sx, y))
                last_y[src] = y + 20
                extend(sx, sx + 40 + text_width(label))
                y += 12
            else:
                x1 = side(src, life[dst]['cx'])
                x2 = side(dst, life[src]['cx'])
                pending.append(('msg', label, x1, y, x2, arrow))
                last_y[src] = last_y[dst] = y
                extend(min(x1, x2), max(x1, x2))
        else:
            continue
        y += 28
    end_y = y + 10
    for a in life:
        while life[a]['open']:
            life[a]['bars'].append((life[a]['open'].pop(), end_y - 10))
    # ---- draw: frame, lifelines, activations, fragments, messages
    width = max(right_edge, max([p[2] + p[4] for p in pending if p[0] == 'ref'] or [0])) + 20
    height = end_y - 50 + 20
    vertex(esc(title), FRAME.format(w=text_width(title, 6.8) + 20, h=22, fill='none').replace(
        'whiteSpace=nowrap', 'whiteSpace=nowrap'), 20, 20, width - 20, height + 40)
    for a, l in life.items():
        style = (LIFELINE.format(p=f'participant=uml{l["kind"].capitalize()};') if l['kind'] != 'participant'
                 else PARTICIPANT)
        l['cell'] = vertex(esc(l['label']), style, l['x'], 50, l['w'], height)
        for y1, y2 in sorted(l['bars']):
            vertex('', ACTIVATION, l['w'] / 2 - 5, y1 - 50, 10, max(y2 - y1, 20), l['cell'].get('id'))
    for p in pending:
        kind = p[0]
        if kind == 'frame':
            f = p[1]
            left = max(24, f['min'] - 30)
            right = min(width + 4, f['max'] + 30)
            vertex(f['kind'], FRAME.format(w=text_width(f['kind'], 7.5) + 10, h=20, fill='none'),
                   left, f['top'], right - left, f['bottom'] - f['top'])
            if f['cond']:
                vertex(esc('[' + f['cond'] + ']'), COND, left + text_width(f['kind'], 7.5) + 18, f['top'],
                       text_width('[' + f['cond'] + ']', 6.8), 20)
            for ey, cond in f['elses']:
                edge('', ELSE_LINE, left, ey, right, ey)
                if cond:
                    vertex(esc('[' + cond + ']'), COND, left + 8, ey + 2, text_width('[' + cond + ']', 6.8), 20)
        elif kind == 'sep':
            _, label, sy = p
            edge('', SEP_LINE, 24, sy, width - 8, sy)
            bw = text_width(label, 7)
            vertex(esc(label), SEP_BOX, width / 2 - bw / 2, sy - 9, bw, 18)
        elif kind == 'note':
            _, value, nx, ny, w, h = p
            vertex(value, NOTE, nx, ny, w, h)
        elif kind == 'ref':
            _, label, rx, ry, rw = p
            vertex('ref', FRAME.format(w=40, h=18, fill='#FFFFFF'), rx, ry, rw, 44)
            vertex(esc(label), REF_TEXT, rx + 40, ry + 16, rw - 50, 24)
        elif kind == 'self':
            _, label, sx, sy = p
            edge(esc(label), SELF, sx, sy, sx, sy + 20, points=[(sx + 40, sy), (sx + 40, sy + 20)])
        elif kind == 'msg':
            _, label, x1, my, x2, arrow = p
            edge(esc(label), RET if arrow.startswith('--') else CALL, x1, my, x2, my)
    model.set('pageWidth', str(int(width + 40)))
    model.set('pageHeight', str(int(height + 100)))


def main(args):
    out, pairs = args[0], args[1:]
    mxfile = ET.Element('mxfile', host='app.diagrams.net')
    for n, (page, path) in enumerate(zip(pairs[::2], pairs[1::2])):
        diagram = ET.SubElement(mxfile, 'diagram', id=f'seq{n}', name=page)
        build_page(diagram, f'g{n}', open(path, encoding='utf-8').read())
    ET.ElementTree(mxfile).write(out, encoding='utf-8')
    print(f'wrote {out}: {len(pairs) // 2} page(s)')


if __name__ == '__main__':
    main(sys.argv[1:])
