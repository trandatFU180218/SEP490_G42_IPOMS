"""Compare one page of a draw.io sequence diagram with a PlantUML sequence (Report 4).

Compared in order: lifelines, numbered messages (number, text, solid/dashed), separators, fragment
kinds with their conditions, notes and ref texts.
draw.io labels are compared as draw.io shows them: with html=1 a label is HTML, so an unescaped "<JobLens>"
is a tag and disappears (write &amp;lt;JobLens&amp;gt; in the XML to show it).

Usage: python docs/report4/tools/compare_seq_drawio_puml.py <file.drawio> "<page name>" <sequence.puml>
"""
import html
import re
import sys
import xml.etree.ElementTree as ET

drawio_path, page, puml_path = sys.argv[1:4]
norm = lambda s: ' '.join(s.replace('–', '-').split())


def drawio_items():
    diagram = next(d for d in ET.parse(drawio_path).getroot().iter('diagram') if d.get('name') == page)
    text = lambda v: norm(html.unescape(re.sub(r'<[^>]+>', ' ', re.sub(r'<br\s*/?>', ' ', v or ''))))
    lifelines, msgs, seps, frags, notes, refs, titles = [], [], [], [], [], [], []
    cells = list(diagram.iter('mxCell'))
    for c in cells:
        g = c.find('mxGeometry')
        st, val = c.get('style') or '', text(c.get('value'))
        if g is None:
            continue
        y = float(g.get('y') or 0)
        if c.get('edge') == '1' and re.match(r'[\d.]+:', val):
            ys = [float(p.get('y')) for p in g.iter('mxPoint') if p.get('y')]
            msgs.append((min(ys) if ys else y, val, 'dashed' if 'dashed=1' in st else 'solid'))
        elif 'shape=umlLifeline' in st and val:
            lifelines.append((float(g.get('x')), val))
        elif st.startswith('rounded=0') and val:
            seps.append((y, val))
        elif 'umlFrame' in st and val in ('alt', 'opt', 'loop', 'break'):
            frags.append((y, val))
        elif 'umlFrame' in st and val.startswith('sd '):
            titles.append((y, val))
        elif st.startswith('text') and val.startswith('['):
            frags.append((y + 0.1, val.strip('[]')))
        elif 'shape=note' in st:
            notes.append((y, val))
        elif st.startswith('text') and val:          # text inside a ref frame
            refs.append((y, val))
    srt = lambda xs: [v[1:] if len(v) > 2 else v[1] for v in sorted(xs)]
    return ([n for _, n in sorted(lifelines)], srt(msgs), srt(seps), srt(frags), srt(notes), srt(refs),
            srt(titles))


def puml_items():
    s = open(puml_path, encoding='utf-8').read()
    alias = re.findall(r'^(?:actor|boundary|control|participant|database)\s+"?([^"\n]+?)"?\s+as\s+\w+', s, re.M)
    # A -> B, found message [-> B, reply to the caller [<-- B
    arrows = r'^\s*(?:\w+\s+(-->|->)\s+\w+|\[(-->|->)\s*\w+|\[<(--|-)\s*\w+)\s*:\s*([\d.]+:.*)$'
    msgs = [(norm(t), 'dashed' if '--' in (a1 + a2 + a3) else 'solid')
            for a1, a2, a3, t in re.findall(arrows, s, re.M)]
    titles = [norm(t) for t in re.findall(r'^mainframe\s+(sd .+)$', s, re.M)]
    seps = [norm(t) for t in re.findall(r'^[ \t]*==[ \t]*(.+?)[ \t]*==', s, re.M)]
    frags = []
    for kind, cond in re.findall(r'^[ \t]*(alt|opt|loop|break|else)\b[ \t]*(.*)$', s, re.M):
        if kind != 'else':
            frags.append(kind)
        if cond:
            frags.append(norm(cond))
    notes = [norm(n.replace('\\n', ' ')) for n in re.findall(r'note \w+ of \w+\s*:\s*(.+)$', s, re.M)]
    notes += [norm(' '.join(b.split())) for b in re.findall(r'note \w+ of \w+\n(.*?)\n\s*end note', s, re.S)]
    refs = [norm(r) for r in re.findall(r'^\s*ref over [^:]+:\s*(.+)$', s, re.M)]
    return alias, msgs, seps, frags, notes, refs, titles


d_life, d_msgs, d_seps, d_frags, d_notes, d_refs, d_titles = drawio_items()
p_life, p_msgs, p_seps, p_frags, p_notes, p_refs, p_titles = puml_items()
problems = 0
for name, a, b in (('sd title', d_titles, p_titles),
                   ('lifelines', d_life, p_life), ('messages', d_msgs, p_msgs), ('separators', d_seps, p_seps),
                   ('fragments', d_frags, p_frags), ('notes', sorted(d_notes), sorted(p_notes)),
                   ('refs', d_refs, p_refs)):
    if a != b:
        problems += 1
        print(f'DIFF {name}')
        for i in range(max(len(a), len(b))):
            x = a[i] if i < len(a) else '-'
            y = b[i] if i < len(b) else '-'
            if x != y:
                print(f'   drawio: {x}\n   puml  : {y}')
print(f'drawio page "{page}": {len(d_life)} lifelines, {len(d_msgs)} messages; '
      f'puml: {len(p_life)} lifelines, {len(p_msgs)} messages; differences: {problems}')
sys.exit(1 if problems else 0)
