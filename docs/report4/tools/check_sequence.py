"""Checklist (brief §2.2, §6) for a Report 4 sequence diagram.

1. A Database lifeline exists; every message to Database is a short SQL text (SELECT/INSERT/UPDATE/DELETE,
   at most 70 characters) sent by a repository; no message comes back from Database.
2. Nested numbering as in the brief: n.k needs its parent n (sent to the lifeline that now sends n.k) and the
   previous sibling n.(k-1); a return n.k goes back to the receiver of n (or, at the top level, to the sender of n).
   Numbers inside a break are scoped to the break (the flow stops there), so they may be reused after it;
   the branches of an alt exclude each other, so each branch numbers from the state before the alt.
3. Lifelines and called methods match the class diagram; JpaRepository methods (save, findById, ...) are listed
   apart because the brief keeps inherited methods off the class diagram.
4. Every "ref" names an interaction by name: some sequence in docs/report4 (a .puml "mainframe sd <name>" or a
   draw.io frame "sd <name>") has exactly that name. Section numbers are not used (they move).
5. No self-call of a method that is not public on the class diagram; branches that answer an error to the actor
   (AppException / 409) are break fragments, not alt/opt.
6. Rendering is checked separately with plantuml -checkonly.

Usage: python docs/report4/tools/check_sequence.py <sequence.puml> <class.puml>
"""
import pathlib
import re
import sys

seq_path, cls_path = sys.argv[1], sys.argv[2]
seq = open(seq_path, encoding='utf-8').read()
cls_text = open(cls_path, encoding='utf-8').read()
REPORT4 = pathlib.Path(seq_path).resolve().parents[2]          # docs/report4
INHERITED = {'save', 'saveAndFlush', 'findById', 'findAll', 'flush', 'getReferenceById', 'delete'}
SQL = re.compile(r'^(SELECT|INSERT|UPDATE|DELETE)\b')
ACTORS = {'CS/Lab', 'IPOMS', 'Sales', 'Accountant', 'Dealer', 'Branch', 'Database'}

public, private = {}, {}
for name, body in re.findall(r'^(?:class|interface)\s+(\w+)[^\n{]*\{\n(.*?)^\}', cls_text, re.S | re.M):
    public[name] = set(re.findall(r'^\s*\+(\w+)\(', body, re.M))
    private[name] = set(re.findall(r'^\s*-(\w+)\(', body, re.M))
for name in re.findall(r'^(?:class|interface)\s+(\w+)', cls_text, re.M):
    public.setdefault(name, set())
    private.setdefault(name, set())

problems, inherited = [], []
alias = {al: label.strip('"') for _, label, al in
         re.findall(r'^(actor|boundary|control|participant|database)\s+("?[^"\n]+?"?)\s+as\s+(\w+)', seq, re.M)}
if 'Database' not in alias.values():
    problems.append('no Database lifeline')
for label in alias.values():
    if label not in ACTORS and label not in public:
        problems.append(f'lifeline {label} is not on the class diagram')

msg = re.compile(r'^\s*(\w+)\s+(-->|->)\s+(\w+)\s*:\s*([\d.]+):\s*(.*)$')
gate_in = re.compile(r'^\s*\[(-->|->)\s*(\w+)\s*:\s*([\d.]+):\s*(.*)$')      # found message:  [-> X
gate_out = re.compile(r'^\s*\[<(--|-)\s*(\w+)\s*:\s*([\d.]+):\s*(.*)$')      # reply to caller: [<-- X


def parse(raw):
    m = msg.match(raw)
    if m:
        return m.groups()
    m = gate_in.match(raw)
    if m:
        return '[', m.group(1), m.group(2), m.group(3), m.group(4)
    m = gate_out.match(raw)
    if m:
        return m.group(2), m.group(1) + '>', '[', m.group(3), m.group(4)
    return None
seen = {}                        # number -> (sender, receiver)
stack = []                       # open fragments: (kind, snapshot of seen, has_error)
count = 0
for raw in seq.splitlines():
    line = raw.strip()
    frag = re.match(r'^(alt|opt|loop|break|par|critical|group)\b', line)
    if frag:
        stack.append([frag.group(1), dict(seen), False, {}])
        continue
    if re.match(r'^else\b', line) and stack and stack[-1][0] == 'alt':
        # alternatives exclude each other: each branch numbers from the state before the alt
        stack[-1][3].update(seen)
        seen = dict(stack[-1][1])
        continue
    if line == 'end' and stack:
        kind, snapshot, has_error, branches = stack.pop()
        if kind == 'break':
            seen = snapshot
        else:
            seen = {**branches, **seen}
            if has_error and kind in ('alt', 'opt'):
                problems.append(f'{kind} fragment ends the flow with an error: use break')
        continue
    parsed = parse(raw)
    if not parsed:
        continue
    count += 1
    src, arrow, dst, number, text = parsed
    s_label, d_label = alias.get(src, src), alias.get(dst, dst)
    if stack and re.search(r'AppException|\b409\b', text):
        stack[-1][2] = True
    # 1. Database
    if s_label == 'Database':
        problems.append(f'{number}: return from Database')
    if d_label == 'Database':
        if arrow != '->' or not SQL.match(text) or len(text) > 70 or not s_label.endswith('Repository'):
            problems.append(f'{number}: message to Database must be a short SQL from a repository: "{text}"')
    # 2. numbering
    parts = number.split('.')
    parent = '.'.join(parts[:-1])
    k = int(parts[-1])
    if number in seen:
        problems.append(f'{number}: number used twice')
    if k > 1 and (f'{parent}.{k - 1}' if parent else str(k - 1)) not in seen:
        problems.append(f'{number}: previous sibling missing')
    if parent:
        if parent not in seen:
            problems.append(f'{number}: parent {parent} not seen')
        else:
            p_src, p_dst = seen[parent]
            if arrow == '->' and src != p_dst:
                problems.append(f'{number}: sent by {s_label}, but {parent} was received by {alias.get(p_dst, p_dst)}')
            if arrow == '-->' and dst != p_dst and not (len(parent.split('.')) == 1 and dst == p_src):
                problems.append(f'{number}: return goes to {d_label}, expected {alias.get(p_dst, p_dst)}')
    seen[number] = (src, dst)
    # 3. methods / 5. self-calls
    call = re.match(r'(\w+)\(', text)
    if arrow == '->' and call and d_label in public:
        name = call.group(1)
        if src == dst and name not in public[d_label]:
            problems.append(f'{number}: self-call of non-public {d_label}.{name}')
        elif name in public[d_label]:
            pass
        elif name in INHERITED and d_label.endswith('Repository'):
            inherited.append(f'{number} {d_label}.{name}')
        else:
            problems.append(f'{number}: {d_label}.{name} is not on the class diagram')

# 4. refs: by interaction name
norm = lambda s: ' '.join(s.split())
interactions = {}
for p in REPORT4.rglob('*.puml'):
    for name in re.findall(r'^mainframe\s+sd\s+(.+)$', p.read_text(encoding='utf-8'), re.M):
        interactions.setdefault(norm(name), []).append(p.name)
for p in REPORT4.rglob('*.drawio'):
    for name in re.findall(r'value="sd ([^"]+)"', p.read_text(encoding='utf-8')):
        interactions.setdefault(norm(name), []).append(p.name)
for ref in re.findall(r'^\s*ref over [^:]+:\s*(.+)$', seq, re.M):
    if norm(ref) not in interactions:
        problems.append(f'ref "{ref}": no sequence "sd {ref}" in docs/report4')
    else:
        print(f'ref "{ref}" -> {sorted(set(interactions[norm(ref)]))}')

for p in problems:
    print('PROBLEM', p)
print('inherited JpaRepository calls (kept off the class diagram, brief §2.1):', ', '.join(inherited) or '-')
print(f'lifelines: {len(alias)}, messages: {count}, problems: {len(problems)}')
sys.exit(1 if problems else 0)
