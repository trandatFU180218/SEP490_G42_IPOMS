"""Build the two halves of class diagram 3.1 (Report 4, Set 3) as draw.io files from class_3.1.puml.

Each figure lists its rows top-down (boundary, controller, main service, other services / components, repositories
wrapped into rows of at most MAX_ROW px, entities). Every puml link whose two ends are both in the figure is drawn.
Boxes are as wide as their longest line (Arial metrics). Edges are orthogonal: they leave a box side, run in a lane of
the channel between two rows, cross a row only through a gap between boxes (corridor), and enter the other box, so no
segment crosses a box. Entity relations run in lanes under the entity row. Styles copy class_3.1.drawio.

Usage: python docs/report4/tools/split_class_drawio.py <class_3.1.puml> <out_dir>
Writes class_3.1a_delivery.drawio and class_3.1b_payment.drawio, then checks that every class, method and link of
the puml is in at least one figure.
"""
import html
import math
import pathlib
import re
import sys

PUML, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
MAX_WIDTH = 2200          # page width limit asked for Word
MARGIN = 40
MAX_ROW = MAX_WIDTH - 2 * MARGIN - 220   # room left for corridors widening the gaps
GAP = 40                  # base gap between boxes in a row
ENTITY_GAP = 140          # gap between entity boxes (room for multiplicity labels)
CHAR_W = 7.2              # draw.io export: Helvetica/Arial 12 px is about 7.2 px per character
BOLD_W = 7.9              # bold class names
PAD = 20                  # left + right padding of a box
LABEL_ROOM = 45           # entity box width per relation end attached to it (labels side by side)
SLOT = 12                 # distance between parallel vertical segments in a corridor
LANE = 12                 # distance between parallel horizontal lanes in a channel
MIN_CHANNEL = 70

FIGURES = [
    ('class_3.1a_delivery.drawio', '3.1a Class Diagram – Delivery', [
        ['IPOMS'], ['DeliveryController'], ['DeliveryService'],
        ('wrap', ['FileStorageService', 'CodeGeneratorService', 'WarrantyTicketService', 'OrderStateMachineService',
                  'PrepaymentAllocationService'], GAP),
        ('wrap', ['JobLensRepository', 'OrderItemRepository', 'DeliveryItemRepository', 'DeliveryRepository',
                  'AttachmentRepository', 'WarrantyTicketRepository', 'WarrantyRequestRepository',
                  'OrderStatusHistoryRepository', 'RxOrderRepository'], GAP),
        ('wrap', ['JobLens', 'ProductionJob', 'OrderItem', 'DeliveryItem', 'Delivery', 'Attachment', 'WarrantyTicket',
                  'WarrantyRequest', 'OrderStatusHistory', 'RxOrder'], ENTITY_GAP),
    ]),
    ('class_3.1b_payment.drawio', '3.1b Class Diagram – Payment', [
        ['IPOMS'], ['PaymentRequestController'], ['PaymentRequestService'],
        ('wrap', ['FileStorageService', 'CodeGeneratorService', 'ExcelExporter', 'PaymentCancellationAudit',
                  'CreditCalculationService', 'PrepaymentAllocationService'], GAP),
        ('wrap', ['AttachmentRepository', 'PaymentRequestRepository', 'PaymentAllocationRepository',
                  'RxOrderRepository', 'DealerRepository', 'CreditRequestRepository'], GAP),
        ('wrap', ['Attachment', 'PaymentRequest', 'PaymentAllocation', 'RxOrder', 'Dealer', 'CreditRequest'],
         ENTITY_GAP),
    ]),
]

# ---------------------------------------------------------------- styles (as class_3.1.drawio)
FILL = 'fillColor=#7FD0F5;strokeColor=#1B1B1B;'
PLAIN = 'rounded=0;whiteSpace=wrap;html=1;' + FILL + 'fontSize=11;fontFamily=Arial;verticalAlign=middle;'
SWIM = ('swimlane;html=1;fontStyle=0;align=center;verticalAlign=top;childLayout=stackLayout;horizontal=1;startSize=38;'
        'horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginBottom=0;'
        'fillColor=#7FD0F5;swimlaneFillColor=#7FD0F5;strokeColor=#1B1B1B;fontSize=11;fontFamily=Arial;')
TEXT = ('text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=top;spacingLeft=4;spacingRight=4;'
        'overflow=hidden;rotatable=0;whiteSpace=nowrap;fontSize=10;fontFamily=Arial;')
# Edges are stored as polylines through their computed right-angle corners (no edgeStyle): draw.io then draws exactly
# the route checked here instead of re-routing it with its own orthogonal connector.
EDGE = 'rounded=0;html=1;fontSize=10;fontFamily=Arial;strokeColor=#1B1B1B;'
END = {'association': 'endArrow=none;', 'use': 'dashed=1;endArrow=open;endFill=0;endSize=10;',
       'composition': 'endArrow=diamondThin;endFill=1;endSize=14;'}
LABEL = 'edgeLabel;html=1;resizable=0;fontSize=10;fontFamily=Arial;labelBackgroundColor=none;verticalAlign=middle;'

# Arial advance widths (1/1000 em), ASCII 32..126.
ARIAL = [278, 278, 355, 556, 556, 889, 667, 191, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556, 556, 556, 556,
         556, 556, 556, 556, 278, 278, 584, 584, 584, 556, 1015, 667, 667, 722, 722, 667, 611, 778, 722, 278, 500, 667,
         556, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 278, 278, 278, 469, 556, 333, 556,
         556, 500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556, 556, 556, 333, 500, 278, 556, 500, 722,
         500, 500, 500, 334, 260, 334, 584]


def text_width(s, size, bold=False):
    w = sum(ARIAL[ord(ch) - 32] if 32 <= ord(ch) <= 126 else 1000 for ch in s) * size / 1000
    return w * (1.1 if bold else 1.0)


# ---------------------------------------------------------------- puml
src = open(PUML, encoding='utf-8').read()
CLASSES = {}
for kind, name, stereo, body in re.findall(r'^(class|interface)\s+(\w+)\s*(<<\w+>>)?\s*(\{\n.*?^\})?', src, re.S | re.M):
    methods = [l.strip() for l in body.splitlines() if re.match(r'\s*[+-]\w+\(', l)] if body else []
    CLASSES[name] = {'stereo': stereo.strip('<>') if stereo else None, 'methods': methods}
LINKS = []
for a, ma, op, mb, b in re.findall(r'^(\w+)\s+(?:"([^"]*)"\s*)?([-.*]+>?)\s*(?:"([^"]*)"\s*)?(\w+)', src, re.M):
    kind = 'use' if '..>' in op else 'composition' if '*' in op else 'association'
    LINKS.append((kind, a, ma, b, mb))


ENTITY_ENDS = {}
for _kind, _a, _ma, _b, _mb in LINKS:
    if _kind != 'use' and CLASSES.get(_a, {}).get('stereo', 1) is None and CLASSES.get(_b, {}).get('stereo', 1) is None:
        for _n in (_a, _b):
            ENTITY_ENDS[_n] = ENTITY_ENDS.get(_n, 0) + 1


def fit(chars, per_char):
    """Box width for a line of text as draw.io exports it (12 px font), rounded up to 10 px."""
    return math.ceil((chars * per_char + PAD) / 10) * 10


def box_size(name):
    info = CLASSES[name]
    if info['stereo'] == 'boundary':
        return max(90, fit(len('«boundary»'), CHAR_W)), 38
    if info['stereo'] is None:                       # entity: the name, and room for the multiplicity labels
        return max(fit(len(name), BOLD_W), (ENTITY_ENDS.get(name, 0) + 1) * LABEL_ROOM), 28
    width = max([fit(len(name), BOLD_W), fit(len(info['stereo']) + 2, CHAR_W)]
                + [fit(len(m), CHAR_W) for m in info['methods']])
    n = len(info['methods'])
    return width, 38 + (16 * n + 8 if n else 0)


# ---------------------------------------------------------------- layout + routing
def build(rows_spec):
    rows, row_gap = [], []
    for spec in rows_spec:
        if isinstance(spec, tuple):                  # ('wrap', names, gap): as many rows as the width needs
            _, names, gap = spec
            row, width = [], 0
            for name in names:
                w = box_size(name)[0]
                if row and width + gap + w > MAX_ROW:
                    rows.append(row)
                    row_gap.append(gap)
                    row, width = [], 0
                row.append(name)
                width += (gap if width else 0) + w
            rows.append(row)
            row_gap.append(gap)
        else:
            rows.append(list(spec))
            row_gap.append(GAP)
    members = {n: r for r, row in enumerate(rows) for n in row}
    links = [l for l in LINKS if l[1] in members and l[3] in members]
    size = {n: box_size(n) for n in members}
    entity_row = len(rows) - 1

    def place(gaps):
        """x of every box from the gap widths of each row (gaps[r][k] = gap before box k, k = 0 left, len = right)."""
        xs, widths = {}, []
        for r, row in enumerate(rows):
            widths.append(sum(size[n][0] for n in row) + sum(gaps[r][1:len(row)]) + gaps[r][0] + gaps[r][len(row)])
        page = max(widths) + 2 * MARGIN
        for r, row in enumerate(rows):
            x = round((page - widths[r]) / 2 + gaps[r][0])
            for k, n in enumerate(row):
                xs[n] = x
                x += size[n][0] + gaps[r][k + 1]
        return xs, page

    def gap_span(r, k, xs):
        row = rows[r]
        left = xs[row[k - 1]] + size[row[k - 1]][0] if k > 0 else xs[row[0]] - gaps[r][0]
        right = xs[row[k]] if k < len(row) else xs[row[-1]] + size[row[-1]][0] + gaps[r][len(row)]
        return left, right

    # Edges as (link, upper, lower) or same-row; corridor gap per crossed row chosen on a first placement.
    gaps = [[0] + [row_gap[r]] * (len(row) - 1) + [0] for r, row in enumerate(rows)]
    xs, page = place(gaps)
    # Barycenter ordering of the rows under the main service (fewer crossings): each box moves towards the mean
    # centre of the boxes it is linked to; rows keep their members.
    neighbours = {n: [] for n in members}
    for _, a, _, b, _ in links:
        neighbours[a].append(b)
        neighbours[b].append(a)
    for _ in range(8):
        for r in range(3, len(rows)):
            centre = {n: xs[n] + size[n][0] / 2 for n in members}
            rows[r].sort(key=lambda n: (sum(centre[m] for m in neighbours[n]) / len(neighbours[n])
                                        if neighbours[n] else centre[n]))
            xs, page = place(gaps)
    edges = []
    for link in links:
        kind, a, ma, b, mb = link
        ra, rb = members[a], members[b]
        if kind == 'composition':                   # a = whole, b = part: line from the part, diamond at the whole
            src_n, src_m, dst_n, dst_m = b, mb, a, ma
        else:
            src_n, src_m, dst_n, dst_m = a, ma, b, mb
        e = {'kind': kind, 'src': src_n, 'dst': dst_n, 'src_m': src_m, 'dst_m': dst_m}
        if ra == rb:
            e['mode'] = 'below' if ra == entity_row else 'above'
        else:
            e['mode'] = 'down'
            up, low = (a, b) if ra < rb else (b, a)
            e['up'], e['low'] = up, low
            target = xs[low] + size[low][0] / 2
            current = xs[up] + size[up][0] / 2
            e['corridors'] = []
            for r in range(members[up] + 1, members[low]):
                options = range(len(rows[r]) + 1)
                best = min(options, key=lambda k: abs(sum(gap_span(r, k, xs)) / 2 - target)
                           + 0.5 * abs(sum(gap_span(r, k, xs)) / 2 - current))
                e['corridors'].append((r, best))
                current = sum(gap_span(r, best, xs)) / 2
        edges.append(e)
    # widen gaps for the corridors, then place again
    count = {}
    for e in edges:
        for rk in e.get('corridors', []):
            count[rk] = count.get(rk, 0) + 1
    for (r, k), n in count.items():
        need = 2 * 24 + 16 * n                      # room for the slots and for moving one aside
        gaps[r][k] = max(gaps[r][k], need)
    xs, page = place(gaps)
    slot_used = {}
    for e in edges:
        e['corridor_x'], e['corridor_span'] = [], []
        for r, k in e.get('corridors', []):
            left, right = gap_span(r, k, xs)
            e['corridor_span'].append((left, right))
            n = count[(r, k)]
            i = slot_used.get((r, k), 0)
            slot_used[(r, k)] = i + 1
            e['corridor_x'].append(round((left + right) / 2 + (i - (n - 1) / 2) * SLOT))

    # attachment points: per box side, spread the edges sorted by where they go next
    sides = {}

    def attach(name, side, e, toward):
        sides.setdefault((name, side), []).append((toward, id(e), e))

    for e in edges:
        if e['mode'] == 'down':
            nxt = e['corridor_x'][0] if e['corridor_x'] else xs[e['low']] + size[e['low']][0] / 2
            prv = e['corridor_x'][-1] if e['corridor_x'] else xs[e['up']] + size[e['up']][0] / 2
            attach(e['up'], 'bottom', e, nxt)
            attach(e['low'], 'top', e, prv)
        else:
            side = 'top' if e['mode'] == 'above' else 'bottom'
            for me, other in ((e['src'], e['dst']), (e['dst'], e['src'])):
                attach(me, side, e, xs[other] + size[other][0] / 2)
    point = {}
    for (name, side), lst in sides.items():
        lst.sort(key=lambda t: (t[0], t[1]))
        n = len(lst)
        for i, (_, _, e) in enumerate(lst):
            point[(id(e), name)] = (i + 1) / (n + 1)

    # whole-pixel attachment points, so the exit / entry point and the first / last waypoint share x exactly
    for key, frac in list(point.items()):
        name = key[1]
        point[key] = (round(xs[name] + size[name][0] * frac) - xs[name]) / size[name][0]

    def ax(name, e):
        return round(xs[name] + size[name][0] * point[(id(e), name)])

    # channels: index c = channel above row c (c = 0 .. len(rows)); horizontal segments → lanes
    segs = {}
    for e in edges:
        if e['mode'] == 'down':
            r0, r1 = members[e['up']], members[e['low']]
            path_x = [ax(e['up'], e)] + e['corridor_x'] + [ax(e['low'], e)]
            e['h'] = []
            for i, c in enumerate(range(r0 + 1, r1 + 1)):
                seg = (min(path_x[i], path_x[i + 1]), max(path_x[i], path_x[i + 1]))
                e['h'].append(c)
                segs.setdefault(c, []).append((seg, e, i))
            e['path_x'] = path_x
        else:
            c = members[e['src']] if e['mode'] == 'above' else len(rows)
            pa, pb = ax(e['src'], e), ax(e['dst'], e)
            e['h'] = [c]
            e['path_x'] = [pa, pb]
            segs.setdefault(c, []).append(((min(pa, pb), max(pa, pb)), e, 0))
    lanes_of = {}
    for c, lst in segs.items():
        lanes = []                                   # each lane: list of intervals
        for (lo, hi), e, i in sorted(lst, key=lambda t: (t[0][1] - t[0][0], t[0][0])):
            for li, lane in enumerate(lanes):
                if all(hi + 16 < l0 or lo > h0 + 16 for l0, h0 in lane):
                    lane.append((lo, hi))
                    e.setdefault('lane', {})[i] = li
                    break
            else:
                lanes.append([(lo, hi)])
                e.setdefault('lane', {})[i] = len(lanes) - 1
        lanes_of[c] = len(lanes)
    # y of rows from channel heights
    ys, y = [], MARGIN
    for r, row in enumerate(rows):
        if r > 0:
            y += max(MIN_CHANNEL, (lanes_of.get(r, 0) + 1) * LANE + 24)
        ys.append(y)
        y += max(size[n][1] for n in row)
    bottom_lanes = lanes_of.get(len(rows), 0)
    page_h = y + (bottom_lanes + 1) * LANE + 30 + MARGIN
    row_bottom = [ys[r] + max(size[n][1] for n in rows[r]) for r in range(len(rows))]

    def lane_y(c, li, total):
        if c == len(rows):
            return row_bottom[-1] + 18 + li * LANE
        top, bot = row_bottom[c - 1], ys[c]
        start = (top + bot) / 2 - (total - 1) * LANE / 2
        return round(start + li * LANE)

    def make_points():
        for e in edges:
            pts = []
            for i, c in enumerate(e['h']):
                ly = lane_y(c, e['lane'][i], lanes_of[c])
                pts += [(e['path_x'][i], ly), (e['path_x'][i + 1], ly)]
            e['points'] = pts

    def verticals(e):
        out = []
        if e['mode'] == 'down':
            ends = ((e['up'], 'bottom'), (e['low'], 'top'))
        else:
            side = 'top' if e['mode'] == 'above' else 'bottom'
            ends = ((e['src'], side), (e['dst'], side))
        edge_y = [ys[members[n]] + (size[n][1] if sd == 'bottom' else 0) for n, sd in ends]
        # vertical k of the route runs at path_x[k]: k = 0 leaves the first box, 1..n-2 cross a row through a
        # corridor, n-1 enters the second box
        last = len(e['path_x']) - 1
        lanes = [e['points'][2 * i][1] for i in range(len(e['h']))]
        for k in range(last + 1):
            y_from = edge_y[0] if k == 0 else lanes[k - 1]
            y_to = edge_y[1] if k == last else lanes[k]
            out.append((e['path_x'][k], min(y_from, y_to), max(y_from, y_to), k, 0 < k < last))
        return out

    # Verticals closer than 8 px to another edge's vertical: move the corridor inside its gap, or else the
    # attachment point along its box side.
    def clashes(e, v, x, allv):
        return any(o is not e and abs(w[0] - x) < 8 and min(v[2], w[2]) - max(v[1], w[1]) > 1 for o, w in allv)

    def bounds(e, v):
        k = v[3]
        if v[4]:                                     # corridor: stay inside its gap, 10 px from the boxes
            left, right = e['corridor_span'][k - 1]
            return left + 10, right - 10
        ends = (e['up'], e['low']) if e['mode'] == 'down' else (e['src'], e['dst'])
        name = ends[0] if k == 0 else ends[-1]
        return xs[name] + 6, xs[name] + size[name][0] - 6

    make_points()
    stuck = set()
    for _ in range(300):
        allv = [(e, v) for e in edges for v in verticals(e) if v[2] - v[1] > 0]
        target = next(((e, v) for e, v in allv if (id(e), v[3]) not in stuck and clashes(e, v, v[0], allv)), None)
        if target is None:
            break
        e, v = target
        lo, hi = bounds(e, v)
        options = [v[0] + d * s for d in range(8, 200, 4) for s in (1, -1)]
        new_x = next((x for x in options if lo <= x <= hi and not clashes(e, v, x, allv)), None)
        if new_x is None:                            # no room here: let the other vertical of the pair move
            stuck.add((id(e), v[3]))
            continue
        k = v[3]
        if v[4]:
            e['corridor_x'][k - 1] = new_x
        else:
            ends = (e['up'], e['low']) if e['mode'] == 'down' else (e['src'], e['dst'])
            name = ends[0] if k == 0 else ends[-1]
            point[(id(e), name)] = (new_x - xs[name]) / size[name][0]
        e['path_x'][k] = new_x
        make_points()
    return rows, members, xs, ys, size, edges, page, page_h, point


def esc(s):
    return html.escape(s, quote=True)


def write(file_name, title, rows_spec):
    rows, members, xs, ys, size, edges, page, page_h, point = build(rows_spec)
    cells = ['<mxCell id="0" />', '<mxCell id="1" parent="0" />']
    ids = {}
    for i, n in enumerate(n for row in rows for n in row):
        cid = f'c{i}'
        ids[n] = cid
        info = CLASSES[n]
        w, h = size[n]
        x, y = xs[n], ys[members[n]]
        geo = f'<mxGeometry x="{x:g}" y="{y:g}" width="{w}" height="{h}" as="geometry" />'
        if info['stereo'] == 'boundary':
            cells.append(f'<mxCell id="{cid}" value="{esc("«boundary»<br><b>" + n + "</b>")}" style="{PLAIN}" vertex="1" parent="1">{geo}</mxCell>')
        elif info['stereo'] is None:
            cells.append(f'<mxCell id="{cid}" value="{esc("<b>" + n + "</b>")}" style="{PLAIN}" vertex="1" parent="1">{geo}</mxCell>')
        else:
            cells.append(f'<mxCell id="{cid}" value="{esc("«" + info["stereo"] + "»<br><b>" + n + "</b>")}" style="{SWIM}" vertex="1" parent="1">{geo}</mxCell>')
            if info['methods']:
                body = '<br>'.join(html.escape(m, quote=False) for m in info['methods'])
                cells.append(f'<mxCell id="{cid}b" value="{esc(body)}" style="{TEXT}" vertex="1" parent="{cid}">'
                             f'<mxGeometry y="38" width="{w}" height="{h - 38}" as="geometry" /></mxCell>')
    for i, e in enumerate(edges):
        eid = f'e{i}'
        if e['mode'] == 'down':
            s, t = (e['up'], e['low']) if e['src'] == e['up'] else (e['low'], e['up'])
        else:
            s, t = e['src'], e['dst']
        pts = list(e['points']) if s == e.get('up', e['src']) else list(reversed(e['points']))

        def anchor(name, which):
            fx = point[(id(e), name)]
            if e['mode'] == 'down':
                fy = 1 if name == e['up'] else 0
            else:
                fy = 0 if e['mode'] == 'above' else 1
            return f'{which}X={fx:.6f};{which}Y={fy};{which}Dx=0;{which}Dy=0;{which}Perimeter=0;'

        style = EDGE + anchor(s, 'exit') + anchor(t, 'entry') + END[e['kind']]
        value = '«use»' if e['kind'] == 'use' else ''
        clean = []
        for q in pts:                                 # drop repeated and collinear middle points
            if clean and clean[-1] == q:
                continue
            if len(clean) >= 2 and (clean[-2][0] == clean[-1][0] == q[0] or clean[-2][1] == clean[-1][1] == q[1]):
                clean[-1] = q
                continue
            clean.append(q)
        arr = ''.join(f'<mxPoint x="{x:g}" y="{y:g}" />' for x, y in clean)
        cells.append(f'<mxCell id="{eid}" value="{esc(value)}" style="{style}" edge="1" parent="1" source="{ids[s]}" target="{ids[t]}">'
                     f'<mxGeometry relative="1" as="geometry"><Array as="points">{arr}</Array></mxGeometry></mxCell>')
        labels = ((-1, e['src_m'] if s == e['src'] else e['dst_m']), (1, e['dst_m'] if s == e['src'] else e['src_m']))
        for end, text in labels:
            if not text:
                continue
            node = s if end == -1 else t
            at_bottom = (e['mode'] == 'below') or (e['mode'] == 'down' and node == e['up'])
            dy = 10 if at_bottom else -10
            cells.append(f'<mxCell id="{eid}m{end + 1}" value="{esc(text)}" style="{LABEL}align=left;" vertex="1" connectable="0" parent="{eid}">'
                         f'<mxGeometry x="{end}" relative="1" as="geometry"><mxPoint x="4" y="{dy}" as="offset" /></mxGeometry></mxCell>')
    W, H = int(math.ceil(page)), int(math.ceil(page_h))
    doc = (f'<mxfile host="app.diagrams.net"><diagram id="{file_name.split(".drawio")[0]}" name="{esc(title)}">'
           f'<mxGraphModel dx="1600" dy="900" grid="1" gridSize="10" guides="1" tooltips="1" connect="1" arrows="1" '
           f'fold="1" page="1" pageScale="1" pageWidth="{W}" pageHeight="{H}" math="0" shadow="0"><root>'
           + ''.join(cells) + '</root></mxGraphModel></diagram></mxfile>')
    (OUT / file_name).write_text(doc, encoding='utf-8')
    print(f'wrote {OUT / file_name}: {sum(len(r) for r in rows)} classes, {len(edges)} links, {len(rows)} rows, {W}x{H} px')
    return W, {n for row in rows for n in row}, {(e['kind'], frozenset((e['src'], e['dst']))) for e in edges}


covered_classes, covered_links, problems = set(), set(), []
for file_name, title, spec in FIGURES:
    width, classes, links = write(file_name, title, spec)
    if width > MAX_WIDTH:
        problems.append(f'{file_name} is {width} px wide (> {MAX_WIDTH})')
    covered_classes |= classes
    covered_links |= links
all_links = {(k, frozenset((a, b))) for k, a, _, b, _ in LINKS}
problems += [f'class not drawn: {n}' for n in sorted(set(CLASSES) - covered_classes)]
problems += [f'link not drawn: {k} {sorted(e)}' for k, e in sorted(all_links - covered_links, key=str)]
for p in problems:
    print('PROBLEM', p)
print(f'coverage: {len(covered_classes)}/{len(CLASSES)} classes, {len(covered_links)}/{len(all_links)} links; '
      f'problems: {len(problems)}')
