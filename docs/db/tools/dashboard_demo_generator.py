"""Generate the dashboard / statistics demo data of IPOMS as one SQL script.

HISTORY: source of the old fixed-date demo set, still read by build_demo4.py. New data: demo_data_generator.py.

Usage: python dashboard_demo_generator.py <lens-pool.tsv> <out.sql>

The pool file lists ACTIVE lens products (daisy_code, lens type, index name, AR flag, pair price), one per line,
exported by build-demo-db.sh from a DB that already has the Review 1.1 demo and the RX catalogue (demo3).
The output runs on that DB. It adds 3 dealers with branches, 4 workers and a second QC inspector, extra blanks,
50 RX orders from August to November 2026 across every main status, their production JOBs, stage runs, QC results,
defects with rework / remake, shipments, warranty tickets and requests, and payment requests with FIFO allocation.
The random seed is fixed, so the same pool gives the same SQL.

Business rules followed (BE code is the reference):
- order totals: line_total = lens price x quantity; retail_total adds the services; total rounds HALF_UP (RxOrderServiceImpl).
- delivered_date and payment_term_days are set when the first shipment leaves (DeliveryServiceImpl.onFirstDelivery).
- QC1 follows Surface; QC2 follows the last coating stage (AR Coat, or Hard Coat when the route has no AR).
- a rework resets the stage run in place with is_rework = 1 (LabDispositionServiceImpl); a remake opens attempt 2.
- revenue counts SUCCESS_DELIVERY orders by the first SUCCESS shipment (AnalyticsRepository).
- debt = delivered orders minus allocations of CONFIRMED payments, allocated oldest order first (CreditCalculationServiceImpl).
"""
import csv
import random
import sys
from datetime import datetime, timedelta
from decimal import Decimal, ROUND_HALF_UP

SEED = 20261130
rnd = random.Random(SEED)
out = []


def emit(sql):
    out.append(sql)


def q(v):
    """SQL literal."""
    if v is None:
        return 'NULL'
    if isinstance(v, bool):
        return '1' if v else '0'
    if isinstance(v, (int, Decimal)):
        return str(v)
    if isinstance(v, float):
        return repr(v)
    if isinstance(v, datetime):
        if v > TODAY:
            raise SystemExit(f"generated timestamp {v} is after {TODAY}: tighten the order windows")
        return "'" + v.strftime('%Y-%m-%d %H:%M:%S') + "'"
    return "'" + str(v).replace("'", "''") + "'"


def ts(t):
    return t.replace(second=0, microsecond=0)


def step(lo, hi, unit=Decimal('0.25')):
    """Random multiple of `unit` between lo and hi (inclusive)."""
    n_lo, n_hi = int(Decimal(str(lo)) / unit), int(Decimal(str(hi)) / unit)
    return Decimal(rnd.randint(n_lo, n_hi)) * unit


def work_time(t):
    """Move a timestamp into factory hours (08:00-17:30), skipping Sundays."""
    while True:
        if t.weekday() == 6:
            t = (t + timedelta(days=1)).replace(hour=8, minute=0)
            continue
        if t.hour < 8:
            t = t.replace(hour=8, minute=rnd.randint(0, 20))
        if t.hour > 17 or (t.hour == 17 and t.minute > 30):
            t = (t + timedelta(days=1)).replace(hour=8, minute=rnd.randint(0, 30))
            continue
        return ts(t)


# ------------------------------------------------------------------ fixed references of the baseline
USER = dict(admin=1, director=2, accountant=3, sales=4, cs=5, lablead=6, qc=7, worker=8, dealer=9, branch=10)
EMP_SALES, EMP_QC, EMP_WORKER = 4, 7, 8
STATUS = dict(DRAFT=1, PENDING=2, RETURNED=3, RECEIVED=4, WAITING_BLANK=5, READY_FOR_PRODUCTION=7, IN_PROCESS=8,
              READY_TO_DELIVERY=9, ON_DELIVERING=10, SUCCESS_DELIVERY=11, FAIL_DELIVERY=12, CANCELLED=14)
# Defect code / group ids (seed): 5 Surface, 6 Hard coat, 7 AR coat, 3 Wrong order entry, 8 Other.
SERVICE = dict(tint_solid=1, mirror=2, tint_gradient=3, prism=5, over_limit=8, urgent=9)
SERVICE_PRICE = {1: (300000, 'PAIR'), 2: (1500000, 'PAIR'), 3: (550000, 'PAIR'), 5: (1000000, 'PAIR'),
                 8: (275000, 'PIECE'), 9: (500000, 'PAIR')}
# Technical limit (sph_min) per lens type and index, from the seeded technical_limit rows without design.
SPH_MIN = {('SV', '1.56'): -12, ('SV', '1.60 MR-8'): -13, ('SV', '1.67 MR-7'): -16, ('SV', '1.74 MR-10'): -20,
           ('PAL', '1.56'): -10, ('PAL', '1.60 MR-8'): -12, ('PAL', '1.67 MR-7'): -14, ('BF', '1.56'): -8}

TODAY = datetime(2026, 11, 30, 9, 0)

# ------------------------------------------------------------------ catalogue pool
pool = {}
with open(sys.argv[1], encoding='utf8') as fh:
    for code, ltype, idx, ar, price in csv.reader(fh, delimiter='\t'):
        if (ltype, idx) in SPH_MIN:
            pool.setdefault((ltype, idx), []).append((code, int(ar), int(Decimal(price))))
for key in pool:
    pool[key].sort()

# ------------------------------------------------------------------ master data
emit("""-- ================================================================ master data
-- 3 dealers (head office + branch accounts reuse the password hash of the baseline 'dealer' account),
-- 4 station workers and 1 QC inspector without web accounts (PIN hash of the baseline 'worker').""")
emit("SET @pwd = (SELECT password_hash FROM user_account WHERE id = 9);")
emit("SET @pin = (SELECT pin_hash FROM employee WHERE id = 8);")
emit("SET @role_dealer = (SELECT id FROM role WHERE code = 'DEALER');")
emit("SET @role_branch = (SELECT id FROM role WHERE code = 'BRANCH');")

DEALERS = [
    # var, code, name, tax, phone, contact, limit, term, discount, created
    dict(var='d1', code='DLR-HN-001', branches=[('b11', 'CN-01')], term=30, discount=Decimal('10.00'),
         ho_user=str(USER['dealer']), weight=34),
    dict(var='d2', code='DLR-HCM-002', name='Kính mắt Sài Gòn Việt', tax='0312345678', phone='0283822001',
         email='hcm@demo.example.invalid', contact='Trần Minh Quân', address='12 Lê Lợi, Quận 1, TP. Hồ Chí Minh',
         limit=80000000, term=45, discount=Decimal('8.00'), weight=30,
         branches=[('b21', 'CN-01', 'Chi nhánh Quận 3', '45 Võ Văn Tần, Quận 3, TP. Hồ Chí Minh', 'Lê Thu Hà', '0283822011'),
                   ('b22', 'CN-02', 'Chi nhánh Thủ Đức', '8 Võ Văn Ngân, TP. Thủ Đức', 'Phạm Gia Bảo', '0283822012')]),
    dict(var='d3', code='DLR-DN-003', name='Mắt kính Đà Nẵng Xanh', tax='0401234567', phone='0236381001',
         email='dn@demo.example.invalid', contact='Nguyễn Hoài Nam', address='90 Bạch Đằng, Hải Châu, Đà Nẵng',
         limit=60000000, term=30, discount=Decimal('12.00'), weight=22,
         branches=[('b31', 'CN-01', 'Chi nhánh Sơn Trà', '15 Ngô Quyền, Sơn Trà, Đà Nẵng', 'Võ Thị Mai', '0236381011')]),
    dict(var='d4', code='DLR-HP-004', name='Kính thuốc Hải Phòng', tax='0201234567', phone='0225374001',
         email='hp@demo.example.invalid', contact='Đặng Văn Long', address='5 Điện Biên Phủ, Ngô Quyền, Hải Phòng',
         limit=30000000, term=15, discount=Decimal('5.00'), weight=14, branches=[]),
]
created = datetime(2026, 7, 15, 9, 0)
for i, d in enumerate(DEALERS[1:], start=2):
    user = d['code'].split('-')[1].lower()
    emit(f"INSERT INTO user_account (username, password_hash, email, phone, status, created_by, created_at, updated_at) "
         f"VALUES ({q('dealer_' + user)}, @pwd, {q(d['email'])}, {q(d['phone'])}, 'ACTIVE', 1, {q(created)}, {q(created)});")
    emit(f"SET @u_{d['var']} = LAST_INSERT_ID();")
    emit(f"INSERT INTO user_role (user_id, role_id, assigned_by, assigned_at) VALUES (@u_{d['var']}, @role_dealer, 1, {q(created)});")
    emit(f"INSERT INTO dealer (dealer_code, code_status, name, tax_code, address, phone, email, contact_person, "
         f"default_discount_pct, credit_limit, payment_term_days, status, head_office_user_id, created_by, created_at, updated_at) "
         f"VALUES ({q(d['code'])}, 'VERIFIED', {q(d['name'])}, {q(d['tax'])}, {q(d['address'])}, {q(d['phone'])}, "
         f"{q(d['email'])}, {q(d['contact'])}, {d['discount']}, {d['limit']}, {d['term']}, 'ACTIVE', @u_{d['var']}, 4, "
         f"{q(created)}, {q(created)});")
    emit(f"SET @{d['var']} = LAST_INSERT_ID();")
    emit(f"INSERT INTO sales_assignment (dealer_id, sales_employee_id, start_at, reason, assigned_by) "
         f"VALUES (@{d['var']}, {EMP_SALES}, {q(created)}, 'Giao Sales phụ trách khi tạo đại lý', 1);")
    d['ho_user'] = f"@u_{d['var']}"
    branches = []
    for n, (bvar, bcode, bname, baddr, recv, bphone) in enumerate(d['branches'], start=1):
        emit(f"INSERT INTO user_account (username, password_hash, email, phone, status, created_by, created_at, updated_at) "
             f"VALUES ({q('branch_' + user + str(n))}, @pwd, {q(bvar + '@demo.example.invalid')}, {q(bphone)}, 'ACTIVE', 1, "
             f"{q(created)}, {q(created)});")
        emit(f"SET @u_{bvar} = LAST_INSERT_ID();")
        emit(f"INSERT INTO user_role (user_id, role_id, assigned_by, assigned_at) VALUES (@u_{bvar}, @role_branch, 1, {q(created)});")
        emit(f"INSERT INTO branch (dealer_id, branch_code, name, address, receiver_name, phone, email, user_id, status, "
             f"created_by, created_at, updated_at) VALUES (@{d['var']}, {q(bcode)}, {q(bname)}, {q(baddr)}, {q(recv)}, "
             f"{q(bphone)}, {q(bvar + '@demo.example.invalid')}, @u_{bvar}, 'ACTIVE', 4, {q(created)}, {q(created)});")
        emit(f"SET @{bvar} = LAST_INSERT_ID();")
        branches.append((f"@{bvar}", bcode, f"@u_{bvar}"))
    d['branches'] = branches
    d['dealer_id'] = f"@{d['var']}"
DEALERS[0].update(dealer_id='1', branches=[('1', 'CN-01', str(USER['branch']))])

WORKERS = [str(EMP_WORKER)]
for code, name in [('W02', 'Nguyễn Văn Hùng'), ('W03', 'Trần Thị Lan'), ('W04', 'Lê Quốc Việt'), ('W05', 'Phạm Thu Trang')]:
    emit(f"INSERT INTO employee (employee_code, full_name, department, position, pin_hash, status, created_by, created_at, updated_at) "
         f"VALUES ({q(code)}, {q(name)}, 'PRODUCTION', 'Công nhân', @pin, 'ACTIVE', 1, {q(created)}, {q(created)});")
    emit(f"SET @w_{code} = LAST_INSERT_ID();")
    WORKERS.append(f"@w_{code}")
emit(f"INSERT INTO employee (employee_code, full_name, department, position, status, created_by, created_at, updated_at) "
     f"VALUES ('QC02', 'Hoàng Minh Châu', 'QUALITY', 'Nhân viên QC', 'ACTIVE', 1, {q(created)}, {q(created)});")
emit("SET @qc2 = LAST_INSERT_ID();")
INSPECTORS = [str(EMP_QC), '@qc2']

# Blanks: existing 1 = SV 1.56 base 4, 2 = SV 1.60 base 6, 3 = SV 1.60 base 4.
BLANKS = {('SV', '1.56', 4): '1', ('SV', '1.60 MR-8', 6): '2', ('SV', '1.60 MR-8', 4): '3'}
new_blanks = [('SV', '1.56', 2, 70, None), ('SV', '1.60 MR-8', 2, 75, None), ('SV', '1.67 MR-7', 4, 70, None),
              ('SV', '1.67 MR-7', 6, 75, None), ('SV', '1.74 MR-10', 4, 70, None)]
for idx in ('1.56', '1.60 MR-8', '1.67 MR-7'):
    for add in ('1.50', '2.00', '2.50'):
        new_blanks.append(('PAL', idx, 4, 70 if idx != '1.60 MR-8' else 75, add))
new_blanks.append(('FT', '1.56', 4, 70, '2.00'))
emit("-- Blanks by index / base / ADD so the Blanks dashboard has several families (import 1 = baseline import).")
for n, (btype, idx, base, dia, add) in enumerate(new_blanks, start=1):
    code = f"DEMO-BLK-{btype}-{idx.split()[0].replace('.', '')}-B{base}" + (f"-A{add.replace('.', '')}" if add else '')
    emit(f"INSERT INTO blank (catalog_import_id, blank_code, brand_id, refractive_index_id, lens_material_id, base, dia, add_power, blank_type) "
         f"SELECT 1, {q(code)}, 1, ri.id, (SELECT lp.lens_material_id FROM lens_product lp WHERE lp.refractive_index_id = ri.id "
         f"ORDER BY lp.id LIMIT 1), {base}, {dia}, {add or 'NULL'}, {q(btype)} FROM refractive_index ri WHERE ri.name = {q(idx)};")
    emit(f"SET @blk{n} = LAST_INSERT_ID();")
    BLANKS[(btype, idx, base) if not add else (btype, idx, add)] = f"@blk{n}"


def pick_blank(ltype, idx, sph, add):
    if ltype == 'SV':
        base = 2 if sph <= -4 else (6 if sph > 0 else 4)
        for b in (base, 4, 6, 2):
            if ('SV', idx, b) in BLANKS:
                return BLANKS[('SV', idx, b)]
    btype = 'PAL' if ltype == 'PAL' else 'FT'
    options = [k for k in BLANKS if k[0] == btype and k[1] == idx]
    best = min(options, key=lambda k: abs(Decimal(k[2]) - add))
    return BLANKS[best]


# ------------------------------------------------------------------ order plan
PLAN = (['SUCCESS_DELIVERY'] * 33 + ['ON_DELIVERING'] * 3 + ['READY_TO_DELIVERY'] * 3 + ['IN_PROCESS'] * 6
        + ['READY_FOR_PRODUCTION', 'RECEIVED', 'PENDING', 'PENDING', 'CANCELLED'])
IN_PROCESS_STEPS = ['S1', 'S2', 'WAITING_QC1', 'S3', 'WAITING_QC2', 'S5']
DEFECTS = {3: 'QC1_REWORK', 9: 'QC2_REMAKE', 14: 'WORKER_REWORK', 19: 'QC1_REWORK', 24: 'QC2_REMAKE',
           28: 'WORKER_REWORK', 31: 'QC1_REWORK', 36: 'QC2_REWORK'}
start, end = datetime(2026, 8, 3, 8, 0), datetime(2026, 11, 16, 16, 0)
delivered_slots = sorted(start + timedelta(minutes=rnd.randint(0, int((end - start).total_seconds() // 60)))
                         for _ in range(33))
# Submission days in November per open status, early enough for the flow to stay before TODAY.
late = {'ON_DELIVERING': (13, 17), 'READY_TO_DELIVERY': (17, 20), 'IN_PROCESS': (23, 26),
        'READY_FOR_PRODUCTION': (27, 27), 'RECEIVED': (28, 28), 'PENDING': (28, 29)}

orders = []
for n, status in enumerate(PLAN):
    if status == 'SUCCESS_DELIVERY':
        sub = delivered_slots.pop(0)
    elif status == 'CANCELLED':
        sub = datetime(2026, 9, 16, 10, 20)
    else:
        lo, hi = late[status]
        sub = datetime(2026, 11, rnd.randint(lo, hi), rnd.randint(8, 16), rnd.choice((0, 15, 30, 45)))
    orders.append(dict(n=n, status=status, submitted=work_time(sub)))
orders.sort(key=lambda o: o['submitted'])
ip = iter(IN_PROCESS_STEPS)
for o in orders:
    if o['status'] == 'IN_PROCESS':
        o['progress'] = next(ip)

seq = {}  # (code type, period) -> last seq


def next_code(ctype, when):
    period = when.strftime('%y%m')
    # November already holds the Review 1.1 codes (orders 001-012, SH/WT/WR 901-905).
    start_at = 100 if (ctype == 'ORDER' and period == '2611') else (910 if period == '2611' else 0)
    key = (ctype, period)
    seq[key] = max(seq.get(key, start_at), start_at) + 1
    return f"{period}-{seq[key]:03d}"


def eye_values(ltype, idx, myopic, high, over):
    if over:
        sph = Decimal(SPH_MIN[(ltype, idx)]) - step(0.25, 1.0)
    elif high:
        sph = -step(6.25, 9.5)
    elif myopic:
        sph = -step(0.25, 5.75)
    else:
        sph = step(0.5, 3.5)
    cyl = -step(0, 3.5) if rnd.random() < 0.75 else Decimal('0.00')
    axis = rnd.randint(1, 180) if cyl != 0 else None
    return sph, cyl, axis


lens_choice_types = ['SV'] * 6 + ['PAL'] * 3 + ['BF']
events = []  # finance timeline per dealer
job_counter = {}
for o in orders:
    n = o['n']
    dealer = rnd.choices(DEALERS, weights=[d['weight'] for d in DEALERS])[0]
    o['dealer'] = dealer
    branch = rnd.choice(dealer['branches']) if dealer['branches'] and rnd.random() < 0.45 else None
    source = 'BRANCH' if branch else ('SALES' if rnd.random() < 0.25 else 'DEALER')
    o['created_by'] = branch[2] if branch else (str(USER['sales']) if source == 'SALES' else dealer['ho_user'])
    code = dealer['code'] + (f"_{branch[1]}" if branch else '') + ('-sales' if source == 'SALES' else '')
    o['order_code'] = f"{code}-{next_code('ORDER', o['submitted'])}"
    ltype = rnd.choice(lens_choice_types)
    idx_options = sorted({k[1] for k in pool if k[0] == ltype})
    weights = [5 if i.startswith('1.60') else 3 if i.startswith('1.56') or i.startswith('1.67') else 1 for i in idx_options]
    idx = rnd.choices(idx_options, weights=weights)[0]
    daisy, has_ar, price = rnd.choice(pool[(ltype, idx)])
    o.update(ltype=ltype, idx=idx, daisy=daisy, has_ar=has_ar, price=price)
    myopic = rnd.random() < 0.8
    high = myopic and rnd.random() < 0.18
    over = n in (6, 33) and ltype != 'BF'
    add = step(1.0, 2.75) if ltype in ('PAL', 'BF') else None
    eyes = []
    for side in ('R', 'L'):
        sph, cyl, axis = eye_values(ltype, idx, myopic, high, over and side == 'R')
        eye = dict(side=side, sph=sph, cyl=cyl, axis=axis, add=add, pd_far=Decimal(rnd.choice(range(58, 68))) / 2,
                   fh=Decimal(rnd.randint(36, 44)) / 2 if ltype != 'SV' else None, over=over and side == 'R')
        if n in (5, 17, 29, 40) and side == 'R':
            eye['prism'] = step(0.5, 4.0, Decimal('0.5'))
            eye['prism_base'] = rnd.choice(['in', 'out', 'up', 'down'])
        eye['blank'] = pick_blank(ltype, idx, sph, add)
        eyes.append(eye)
    o['eyes'] = eyes
    services = []
    o['tint'] = None
    if ltype == 'SV' and n % 7 == 2:
        kind = rnd.choice(['SOLID', 'GRADIENT'])
        o['tint'] = (kind, rnd.choice([35, 50, 75, 80]), rnd.choice(['Xám khói', 'Nâu trà', 'Xanh rêu']))
        services.append(SERVICE['tint_solid'] if kind == 'SOLID' else SERVICE['tint_gradient'])
    o['mirror'] = 'Bạc' if n == 12 else None
    if o['mirror']:
        services.append(SERVICE['mirror'])
    if any('prism' in e for e in eyes):
        services.append(SERVICE['prism'])
    o['urgent'] = n % 11 == 4
    if o['urgent']:
        services.append(SERVICE['urgent'])
    over_eyes = sum(1 for e in eyes if e['over'])
    lines = [(s, 1) for s in services] + ([(SERVICE['over_limit'], over_eyes)] if over_eyes else [])
    o['services'] = lines
    retail = price + sum(SERVICE_PRICE[s][0] * qty for s, qty in lines)
    total = int((Decimal(retail) * (100 - dealer['discount']) / 100).quantize(Decimal('1'), rounding=ROUND_HALF_UP))
    o.update(retail=retail, total=total, over_flag=over_eyes > 0)

# ------------------------------------------------------------------ write orders and production
emit("\n-- ================================================================ RX orders, production, QC, delivery")
wr_candidates = []
for o in orders:
    st, sub, dealer = o['status'], o['submitted'], o['dealer']
    hist = [('PENDING', sub, o['created_by'], 'Đại lý gửi đơn')]
    t_received = work_time(sub + timedelta(minutes=rnd.randint(30, 180)))
    t_ready = work_time(t_received + timedelta(minutes=rnd.randint(60, 300)))
    stages = [1, 2, 3] + ([4] if o['has_ar'] else []) + [5]
    runs, qc_rows, defect = [], [], DEFECTS.get(o['n']) if st in ('SUCCESS_DELIVERY', 'ON_DELIVERING', 'READY_TO_DELIVERY') else None
    finished_at = shipped = delivered = None
    if st != 'PENDING':
        hist.append(('RECEIVED', t_received, str(USER['cs']), 'CS tiếp nhận đơn'))
    if st == 'CANCELLED':
        hist.append(('CANCELLED', t_received + timedelta(hours=2), str(USER['cs']), 'Đại lý huỷ do khách đổi đơn kính'))
    if st in ('READY_FOR_PRODUCTION', 'IN_PROCESS', 'READY_TO_DELIVERY', 'ON_DELIVERING', 'SUCCESS_DELIVERY'):
        hist.append(('READY_FOR_PRODUCTION', t_ready, str(USER['lablead']), 'Lab Leader duyệt kỹ thuật, tạo JOB'))
    o['hist'] = hist
    o['delivered'] = None
    emit(f"\n-- {o['order_code']} ({st}, {o['ltype']} {o['idx']})")
    emit(f"INSERT INTO rx_order (order_code, dealer_id, branch_id, created_by, order_source, sales_employee_id, store_staff_name, "
         f"customer_name, customer_phone, order_status_id, is_urgent, requested_date, expected_date, discount_input, discount_pct, "
         f"retail_total, discount_amount, total_amount, over_limit_flag, note, submitted_at, close_reason, updated_at) VALUES ("
         f"{q(o['order_code'])}, {dealer['dealer_id']}, "
         f"{[b[0] for b in dealer['branches'] if b[2] == o['created_by']][0] if o['created_by'] in [b[2] for b in dealer['branches']] else 'NULL'}, "
         f"{o['created_by']}, {q('BRANCH' if o['created_by'] in [b[2] for b in dealer['branches']] else ('SALES' if o['created_by'] == str(USER['sales']) else 'DEALER'))}, "
         f"{EMP_SALES}, 'Nhân viên cửa hàng', {q(rnd.choice(['Khách lẻ', 'Nguyễn Văn A', 'Trần Thị B', 'Lê Văn C', 'Phạm Thị D']))}, "
         f"'09{rnd.randint(10000000, 99999999)}', {STATUS[st]}, {q(o['urgent'])}, {q(sub.strftime('%Y-%m-%d'))}, "
         f"{q((sub + timedelta(days=3 if o['urgent'] else 6)).strftime('%Y-%m-%d'))}, 'PERCENT', {dealer['discount']}, "
         f"{o['retail']}, {o['retail'] - o['total']}, {o['total']}, {q(o['over_flag'])}, NULL, {q(sub)}, "
         f"{q('Đại lý huỷ do khách đổi đơn kính') if st == 'CANCELLED' else 'NULL'}, {q(sub)});")
    emit("SET @o = LAST_INSERT_ID();")
    tint = o['tint']
    emit(f"INSERT INTO order_item (rx_order_id, line_no, lens_product_id, pair_type, quantity, unit_price, line_total, corridor_mm, "
         f"tint_type, tint_color, tint_density, mirror_color, frame_type, frame_shape, frame_a, frame_b, frame_c, frame_d) SELECT "
         f"@o, 1, id, 'PAIR', 1, {o['price']}, {o['price']}, {14 if o['ltype'] == 'PAL' else 'NULL'}, "
         f"{q(tint[0] if tint else None)}, {q(tint[2] if tint else None)}, {tint[1] if tint else 'NULL'}, {q(o['mirror'])}, "
         f"{q(rnd.choice(['FULL_RIM', 'DRILLED', 'NYLON']))}, 'Chữ nhật', {rnd.choice([50, 52, 54])}.0, {rnd.choice([34, 36, 38])}.0, "
         f"18.0, {rnd.choice([53, 55, 57])}.0 FROM lens_product WHERE daisy_code = {q(o['daisy'])};")
    emit("SET @i = LAST_INSERT_ID();")
    for s, qty in o['services']:
        emit(f"INSERT INTO order_item_service (order_item_id, additional_service_id, quantity, unit_price) "
             f"VALUES (@i, {s}, {qty}, {SERVICE_PRICE[s][0]});")
    for e in o['eyes']:
        pb = {k: None for k in ('in', 'out', 'up', 'down')}
        if 'prism' in e:
            pb[e['prism_base']] = e['prism']
        emit(f"INSERT INTO order_eye (order_item_id, side, sph, cyl, axis, add_power, pd_far, pd_near, fitting_height, prism, "
             f"prism_base_in, prism_base_out, prism_base_up, prism_base_down, over_limit) VALUES (@i, {q(e['side'])}, {e['sph']}, "
             f"{e['cyl']}, {q(e['axis'])}, {q(e['add'])}, {e['pd_far']}, {q(e['pd_far'] - Decimal('1.5') if e['add'] else None)}, "
             f"{q(e['fh'])}, {q(e.get('prism'))}, {q(pb['in'])}, {q(pb['out'])}, {q(pb['up'])}, {q(pb['down'])}, {q(e['over'])});")
        emit(f"SET @e{e['side']} = LAST_INSERT_ID();")

    if st in ('IN_PROCESS', 'READY_TO_DELIVERY', 'ON_DELIVERING', 'SUCCESS_DELIVERY'):
        period = t_ready.strftime('%y%m')
        job_counter[period] = job_counter.get(period, 0) + 1
        job_no = f"J{period}-{job_counter[period]:03d}"
        last_coat = 4 if o['has_ar'] else 3
        progress = o.get('progress', 'DONE')
        stop_after = {'S1': (1, 'IN_PROCESS'), 'S2': (2, 'IN_PROCESS'), 'WAITING_QC1': (2, 'WAIT'),
                      'S3': (3, 'IN_PROCESS'), 'WAITING_QC2': (last_coat, 'WAIT'), 'S5': (5, 'IN_PROCESS'),
                      'DONE': (5, 'DONE')}[progress]

        def run_job(job_var, approved, remake=False):
            """Insert stage runs + QC for one JOB; returns (finish time, final lens status, defect info).

            A JOB that stops early (stage in process, or waiting for QC) still gets NOT_STARTED rows for the later stages.
            A rework keeps one row per stage: the failed run is replaced in place by the rework run (is_rework = 1).
            """
            t = work_time(approved + timedelta(minutes=rnd.randint(20, 120)))
            lens_status, info, halted = 'IN_PRODUCTION', None, False
            kind = None if remake else defect
            for seq_no, stage in enumerate(stages, start=1):
                if halted:
                    emit(f"INSERT INTO stage_execution (production_job_id, stage_id, seq, status) "
                         f"VALUES ({job_var}, {stage}, {seq_no}, 'NOT_STARTED');")
                    continue
                worker = rnd.choice(WORKERS)
                dur = {1: (15, 35), 2: (50, 140), 3: (90, 200), 4: (50, 110), 5: (15, 35)}[stage]
                flagged = rnd.random() < 0.06
                started = t
                done = work_time(started + timedelta(minutes=rnd.randint(3, 8) if flagged else rnd.randint(*dur)))
                in_process = stage == stop_after[0] and stop_after[1] == 'IN_PROCESS'
                rework_stage = {'QC1_REWORK': 2, 'WORKER_REWORK': 3, 'QC2_REWORK': last_coat}.get(kind)
                rework = stage == rework_stage
                if rework:
                    # First run found faulty (by QC after it, or by the worker at the station); Lab Leader decides REWORK,
                    # then the same row is run again.
                    found = work_time(done + timedelta(minutes=rnd.randint(10, 40)))
                    info = dict(stage=stage, worker=worker, eye=rnd.choice(['R', 'L']), at=found, kind=kind)
                    started = work_time(found + timedelta(minutes=rnd.randint(120, 240)))
                    done = work_time(started + timedelta(minutes=rnd.randint(*dur)))
                    flagged = False
                emit(f"INSERT INTO stage_execution (production_job_id, stage_id, seq, status, is_rework, worker_id, started_at, "
                     f"completed_at, ng_qty, is_flagged) VALUES ({job_var}, {stage}, {seq_no}, "
                     f"{q('IN_PROCESS' if in_process else 'FINISHED')}, {q(rework)}, {worker}, {q(started)}, "
                     f"{'NULL' if in_process else q(done)}, {1 if rework and kind == 'WORKER_REWORK' else 0}, "
                     f"{q(flagged and not in_process)});")
                if in_process:
                    lens_status, halted = ('PASS_2' if stage == 5 else 'PASS_1' if stage > 2 else 'IN_PRODUCTION'), True
                    continue
                t = work_time(done + timedelta(minutes=rnd.randint(10, 240)))
                for checkpoint, gate in (('QC1', 2), ('QC2', last_coat)):
                    if stage != gate:
                        continue
                    if stop_after == (gate, 'WAIT'):
                        lens_status, halted = 'WAITING_' + checkpoint, True
                        break
                    inspector = rnd.choice(INSPECTORS)
                    fails_here = kind in ('QC1_REWORK', 'QC2_REWORK', 'QC2_REMAKE') and \
                        checkpoint == ('QC1' if kind == 'QC1_REWORK' else 'QC2')
                    if fails_here:
                        if info is None:  # remake: found at this QC, no rework run
                            info = dict(stage=stage, worker=worker, eye=rnd.choice(['R', 'L']), at=t, kind=kind)
                        info.update(inspector=inspector, qc_at=info['at'])
                        for side in ('R', 'L'):
                            failed = side == info['eye']
                            emit(f"INSERT INTO qc_inspection (job_lens_id, checkpoint, result, remarks, inspected_by, inspected_at) "
                                 f"VALUES (@jl{side}, {q(checkpoint)}, {q('FAIL' if failed else 'PASS')}, "
                                 f"{q('Lỗi bề mặt / lớp phủ, chuyển Lab Leader xử lý' if failed else 'Đạt')}, {inspector}, {q(info['at'])});")
                            if failed:
                                emit("SET @qcfail = LAST_INSERT_ID();")
                        if kind == 'QC2_REMAKE':
                            lens_status, halted, remade_at = 'REMADE', True, t
                            break
                        # re-inspection of the reworked lens
                        emit(f"INSERT INTO qc_inspection (job_lens_id, checkpoint, result, remarks, inspected_by, inspected_at) "
                             f"VALUES (@jl{info['eye']}, {q(checkpoint)}, 'PASS', 'Đạt sau gia công lại', {inspector}, {q(t)});")
                    else:
                        for side in ('R', 'L'):
                            emit(f"INSERT INTO qc_inspection (job_lens_id, checkpoint, result, remarks, inspected_by, inspected_at) "
                                 f"VALUES (@jl{side}, {q(checkpoint)}, 'PASS', 'Đạt', {inspector}, {q(t)});")
                        lens_status = 'PASS_1' if checkpoint == 'QC1' else 'PASS_2'
                    t = work_time(t + timedelta(minutes=rnd.randint(10, 90)))
            if lens_status == 'REMADE':
                return remade_at, lens_status, info
            if halted:
                return None, lens_status, info
            return t, 'READY_TO_DELIVERY', info

        emit(f"INSERT INTO rx_order_stage (rx_order_id, stage_id, set_by, set_at) VALUES "
             + ', '.join(f"(@o, {s}, {USER['lablead']}, {q(t_ready)})" for s in stages) + ";")
        emit(f"INSERT INTO production_job (order_item_id, job_no, attempt_no, attempt_type, job_active, status, approved_by, approved_at) "
             f"VALUES (@i, {q(job_no)}, 1, 'ORIGINAL', 1, 'ACTIVE', {USER['lablead']}, {q(t_ready)});")
        emit("SET @j = LAST_INSERT_ID();")
        for side in ('R', 'L'):
            blank = [e for e in o['eyes'] if e['side'] == side][0]['blank']
            emit(f"INSERT INTO job_lens (production_job_id, order_eye_id, blank_id, lens_status) VALUES (@j, @e{side}, {blank}, 'IN_PRODUCTION');")
            emit(f"SET @jl{side} = LAST_INSERT_ID();")
        hist.append(('IN_PROCESS', work_time(t_ready + timedelta(minutes=20)), str(USER['lablead']), 'Bắt đầu sản xuất'))
        finished_at, lens_status, info = run_job('@j', t_ready)
        if info:
            code = {2: 5, 3: 6, 4: 7}[info['stage']]
            src_qc = info['kind'] != 'WORKER_REWORK'
            reported_at = info.get('qc_at', info['at'])
            emit(f"INSERT INTO defect_report (production_job_id, eye, qc_inspection_id, source, qc_recommendation, defect_code_id, "
                 f"description, responsible_stage_id, responsible_worker_id, reported_by, reported_at) VALUES (@j, {q(info['eye'])}, "
                 f"{'@qcfail' if src_qc else 'NULL'}, {q('QC' if src_qc else 'WORKER')}, "
                 f"{q(('REMAKE' if info['kind'] == 'QC2_REMAKE' else 'REWORK') if src_qc else None)}, {code}, "
                 f"{q('Phát hiện tại ' + ('QC' if src_qc else 'trạm') + ', công đoạn ' + str(info['stage']))}, {info['stage']}, "
                 f"{info['worker']}, {info.get('inspector', info['worker'])}, {q(reported_at)});")
            emit("SET @dr = LAST_INSERT_ID();")
            decided = work_time(reported_at + timedelta(minutes=rnd.randint(15, 90)))
            if info['kind'] == 'QC2_REMAKE':
                emit(f"UPDATE production_job SET job_active = 0, status = 'STOPPED' WHERE id = @j;")
                emit(f"UPDATE job_lens SET lens_status = 'REMADE' WHERE production_job_id = @j;")
                emit(f"INSERT INTO production_job (order_item_id, job_no, attempt_no, attempt_type, parent_job_id, job_active, status, "
                     f"approved_by, approved_at) VALUES (@i, {q(job_no + '-R')}, 2, 'REMAKE', @j, 1, 'ACTIVE', {USER['lablead']}, {q(decided)});")
                emit("SET @j2 = LAST_INSERT_ID();")
                emit(f"INSERT INTO lab_disposition (defect_report_id, decision, remake_job_id, reason, decided_by, decided_at) "
                     f"VALUES (@dr, 'REMAKE', @j2, 'Lỗi lớp phủ không sửa được, làm lại cặp tròng', {USER['lablead']}, {q(decided)});")
                for side in ('R', 'L'):
                    blank = [e for e in o['eyes'] if e['side'] == side][0]['blank']
                    emit(f"INSERT INTO job_lens (production_job_id, order_eye_id, blank_id, lens_status) VALUES (@j2, @e{side}, {blank}, 'IN_PRODUCTION');")
                    emit(f"SET @jl{side} = LAST_INSERT_ID();")
                finished_at, lens_status, _ = run_job('@j2', decided, remake=True)
                emit(f"UPDATE job_lens SET lens_status = {q(lens_status)} WHERE production_job_id = @j2;")
                emit(f"UPDATE production_job SET status = {q('COMPLETED' if lens_status == 'READY_TO_DELIVERY' else 'ACTIVE')} WHERE id = @j2;")
            else:
                emit(f"INSERT INTO lab_disposition (defect_report_id, decision, return_stage_id, reason, decided_by, decided_at) "
                     f"VALUES (@dr, 'REWORK', {info['stage']}, 'Gia công lại tại công đoạn phát hiện lỗi', {USER['lablead']}, {q(decided)});")
        if info is None or info['kind'] != 'QC2_REMAKE':
            emit(f"UPDATE job_lens SET lens_status = {q(lens_status)} WHERE production_job_id = @j;")
            emit(f"UPDATE production_job SET status = {q('COMPLETED' if lens_status == 'READY_TO_DELIVERY' else 'ACTIVE')} WHERE id = @j;")
    if st in ('READY_TO_DELIVERY', 'ON_DELIVERING', 'SUCCESS_DELIVERY'):
        hist.append(('READY_TO_DELIVERY', finished_at, str(USER['lablead']), 'Đóng gói xong, chờ giao'))
    if st in ('ON_DELIVERING', 'SUCCESS_DELIVERY'):
        shipped = work_time(finished_at + timedelta(minutes=rnd.randint(60, 1500)))
        if st == 'ON_DELIVERING':
            shipped = max(shipped, datetime(2026, 11, 26, 9, 0))
        delivered = work_time(shipped + timedelta(minutes=rnd.randint(240, 1800))) if st == 'SUCCESS_DELIVERY' else None
        sh = 'SH-' + next_code('SH', shipped)
        emit(f"INSERT INTO delivery (shipment_no, delivery_method, shipper_name, waybill_no, status, created_by, shipped_at, "
             f"delivered_at, confirmed_by, updated_at) VALUES ({q(sh)}, 'SHIPPER', {q(rnd.choice(['Giao Hàng Nhanh', 'Viettel Post', 'J&T Express']))}, "
             f"{q('VD' + str(rnd.randint(10**8, 10**9 - 1)))}, {q('SUCCESS' if delivered else 'ON_DELIVERING')}, {USER['cs']}, {q(shipped)}, "
             f"{q(delivered)}, {USER['cs'] if delivered else 'NULL'}, {q(delivered or shipped)});")
        emit("INSERT INTO delivery_item (delivery_id, order_item_id, pair_qty) VALUES (LAST_INSERT_ID(), @i, 1);")
        emit(f"UPDATE rx_order SET delivered_date = {q(shipped)}, payment_term_days = {dealer['term']} WHERE id = @o;")
        hist.append(('ON_DELIVERING', shipped, str(USER['cs']), 'Xuất hàng: ' + sh))
        o['delivered'] = shipped
        events.append((shipped, 'delivery', o))
        if delivered:
            hist.append(('SUCCESS_DELIVERY', delivered, str(USER['cs']), 'Giao hàng thành công'))
            wt = 'WT-' + next_code('WT', delivered)
            emit(f"INSERT INTO warranty_ticket (ticket_code, rx_order_id, source, created_at) VALUES ({q(wt)}, @o, 'AUTO', {q(delivered)});")
            emit(f"SET @item_{o['n']} = @i;")
            wr_candidates.append((o, delivered))
    prev = None
    for code, when, who, reason in hist:
        emit(f"INSERT INTO order_status_history (rx_order_id, from_status_id, to_status_id, changed_by, changed_at, reason) "
             f"VALUES (@o, {STATUS[prev] if prev else 'NULL'}, {STATUS[code]}, {who}, {q(when)}, {q(reason)});")
        prev = code
    emit(f"UPDATE rx_order SET updated_at = {q(hist[-1][1])} WHERE id = @o;")

# ------------------------------------------------------------------ warranty requests
emit("\n-- ================================================================ warranty requests")
picks = [c for c in wr_candidates if c[1] >= datetime(2026, 9, 1)]
picks = [picks[i] for i in (1, 4, 8, 12, 15, 18)]
scenarios = [
    ('SUBMITTED', None, None, 7, 'Lớp AR bong nhẹ ở mép tròng'),
    ('REJECTED_BY_CS', None, None, 8, 'Tròng trầy sau 2 tháng sử dụng'),
    ('ACCEPTED', 'AWAITING_QC', None, 6, 'Lớp phủ cứng nứt chân chim'),
    ('ACCEPTED', 'APPROVED_FREE', 'FREE', 7, 'Lớp AR đổi màu không đều giữa hai mắt'),
    ('ACCEPTED', 'REJECTED', 'REJECTED', 8, 'Khách báo nhìn mờ, QC đo đúng thông số'),
    ('ACCEPTED', 'CLOSED', 'FREE', 5, 'Bọt khí trong tròng, đã bảo hành xong'),
]
for (o, delivered), (rstatus, pstatus, result, group, desc) in zip(picks, scenarios):
    req = work_time(delivered + timedelta(days=rnd.randint(8, 25), hours=rnd.randint(0, 6)))
    req = min(req, datetime(2026, 11, 28, 15, 0))
    code = 'WR-' + next_code('WR', req)
    recv = work_time(req + timedelta(minutes=rnd.randint(30, 300))) if rstatus != 'SUBMITTED' else None
    qc_at = work_time(recv + timedelta(hours=rnd.randint(4, 30))) if result else None
    closed = work_time(qc_at + timedelta(days=2)) if pstatus in ('REJECTED', 'CLOSED') else None
    emit(f"INSERT INTO warranty_request (request_code, order_item_id, eye, defect_group_id, description, old_lens_status, request_status, "
         f"processing_status, warranty_result, cs_reject_reason, qc_conclusion, fault_attribution, qc_by, qc_at, requested_by, "
         f"requested_at, received_by, received_at, closed_at, close_reason) VALUES ({q(code)}, @item_{o['n']}, {q(rnd.choice(['R', 'L']))}, "
         f"{group}, {q(desc)}, {q('RECEIVED_AT_LAB' if result else ('WAITING_RETURN' if pstatus else 'NOT_SENT'))}, {q(rstatus)}, "
         f"{q(pstatus)}, {q(result)}, {q('Lỗi do sử dụng, ngoài phạm vi bảo hành' if rstatus == 'REJECTED_BY_CS' else None)}, "
         f"{q(None if not result else ('Lỗi thuộc phạm vi bảo hành' if result == 'FREE' else 'Không phát hiện lỗi sản phẩm'))}, "
         f"{q(None if not result else ('FACTORY' if result == 'FREE' else 'CUSTOMER'))}, {EMP_QC if result else 'NULL'}, {q(qc_at)}, "
         f"{o['created_by']}, {q(req)}, {USER['cs'] if recv else 'NULL'}, {q(recv)}, {q(closed)}, "
         f"{q({'REJECTED': 'QC từ chối bảo hành', 'CLOSED': 'Đã giao tròng bảo hành'}.get(pstatus))});")

# ------------------------------------------------------------------ payments (FIFO allocation like the BE)
emit("\n-- ================================================================ payment requests and allocations")
PAY_PLAN = {
    'd1': [(datetime(2026, 9, 12, 10), 'CONFIRMED', 0.9), (datetime(2026, 10, 14, 10), 'CONFIRMED', 0.8),
           (datetime(2026, 11, 13, 10), 'CONFIRMED', 0.5), (datetime(2026, 11, 26, 14), 'EVIDENCE_SUBMITTED', 0.6)],
    'd2': [(datetime(2026, 9, 25, 9), 'CONFIRMED', 1.0), (datetime(2026, 10, 28, 9), 'REJECTED', 0.6),
           (datetime(2026, 11, 4, 9), 'CONFIRMED', 0.6), (datetime(2026, 11, 27, 9), 'WAITING_EVIDENCE', 0.5)],
    'd3': [(datetime(2026, 10, 6, 15), 'CONFIRMED', 1.0), (datetime(2026, 11, 20, 15), 'CANCELLED', 0.5)],
    'd4': [],
}
pay_events = []
for d in DEALERS:
    for when, status, share in PAY_PLAN[d['var']]:
        pay_events.append((when, 'payment', (d, status, share)))
timeline = sorted(events + pay_events, key=lambda e: (e[0], 0 if e[1] == 'delivery' else 1))
open_debt = {d['var']: [] for d in DEALERS}   # [order, remaining]
prepaid = {d['var']: [] for d in DEALERS}     # [payment var, available]
pr_n = 0
for when, kind, payload in timeline:
    if kind == 'delivery':
        o = payload
        key = o['dealer']['var']
        remaining = o['total']
        for slot in prepaid[key]:
            if remaining == 0:
                break
            take = min(slot[1], remaining)
            if take:
                emit(f"INSERT INTO payment_allocation (payment_request_id, rx_order_id, amount, allocated_at) "
                     f"SELECT {slot[0]}, id, {take}, {q(when)} FROM rx_order WHERE order_code = {q(o['order_code'])};")
                slot[1] -= take
                remaining -= take
        if remaining:
            open_debt[key].append([o, remaining])
        continue
    d, status, share = payload
    key = d['var']
    debt = sum(r for _, r in open_debt[key])
    if debt <= 0:
        continue
    amount = max(1000, int((Decimal(debt) * Decimal(str(share)) / 1000).quantize(Decimal('1'), rounding=ROUND_HALF_UP)) * 1000)
    amount = min(amount, debt) if status == 'CONFIRMED' else amount
    pr_n += 1
    code = 'PR-' + next_code('PR', when)
    var = f"@pr{pr_n}"
    transfer = code.replace('-', '') + ' ' + d['code'].replace('-', '')
    evidence = work_time(when + timedelta(hours=rnd.randint(2, 30))) if status != 'WAITING_EVIDENCE' and status != 'CANCELLED' else None
    decided = work_time(evidence + timedelta(hours=rnd.randint(1, 20))) if status in ('CONFIRMED', 'REJECTED') else None
    cancelled = when + timedelta(days=1) if status == 'CANCELLED' else None
    emit(f"INSERT INTO payment_request (request_code, dealer_id, request_amount, transfer_content, note, status, debt_at_creation, "
         f"evidence_submitted_at, evidence_submitted_by, actual_amount, received_date, bank_ref, transfer_date, created_by, created_at, "
         f"decided_by, decided_at, reject_reason, cancelled_at, cancelled_by, cancel_reason) VALUES ({q(code)}, {d['dealer_id']}, {amount}, "
         f"{q(transfer)}, 'Thanh toán công nợ theo kỳ', {q(status)}, {debt}, {q(evidence)}, {USER['sales'] if evidence else 'NULL'}, "
         f"{amount if status == 'CONFIRMED' else 'NULL'}, {q(decided.strftime('%Y-%m-%d')) if status == 'CONFIRMED' else 'NULL'}, "
         f"{q('FT' + decided.strftime('%y%m%d') + f'{pr_n:02d}' + str(rnd.randint(100, 999))) if status == 'CONFIRMED' else 'NULL'}, "
         f"{q(evidence.strftime('%Y-%m-%d')) if status == 'CONFIRMED' else 'NULL'}, {USER['sales']}, {q(when)}, "
         f"{USER['accountant'] if decided else 'NULL'}, {q(decided)}, "
         f"{q('Số tiền trên chứng từ không khớp sao kê') if status == 'REJECTED' else 'NULL'}, {q(cancelled)}, "
         f"{USER['sales'] if cancelled else 'NULL'}, {q('Đại lý chuyển khoản gộp vào kỳ sau') if cancelled else 'NULL'});")
    emit(f"SET {var} = LAST_INSERT_ID();")
    if status != 'CONFIRMED':
        continue
    left = amount
    for slot in open_debt[key]:
        if left == 0:
            break
        take = min(slot[1], left)
        if take:
            emit(f"INSERT INTO payment_allocation (payment_request_id, rx_order_id, amount, allocated_at) "
                 f"SELECT {var}, id, {take}, {q(decided)} FROM rx_order WHERE order_code = {q(slot[0]['order_code'])};")
            slot[1] -= take
            left -= take
    open_debt[key] = [s for s in open_debt[key] if s[1] > 0]
    if left:
        prepaid[key].append([var, left])

# ------------------------------------------------------------------ code sequences
emit("\n-- ================================================================ keep code generators ahead of the demo codes")
for (ctype, period), last in sorted(seq.items()):
    emit(f"INSERT INTO code_sequence (code_type, period, last_seq) VALUES ({q(ctype)}, {q(period)}, {last}) "
         f"ON DUPLICATE KEY UPDATE last_seq = GREATEST(last_seq, VALUES(last_seq));")

header = f"""-- IPOMS dashboard / statistics demo data, generated by docs/db/tools/dashboard_demo_generator.py (seed {SEED}).
-- Runs after the Review 1.1 demo and staging/demo3-rx-lens-catalog.sql. Do not edit by hand: change the generator and rebuild.
SET NAMES utf8mb4;
SET time_zone = '+07:00';
START TRANSACTION;
"""
with open(sys.argv[2], 'w', encoding='utf8', newline='\n') as fh:
    fh.write(header + '\n'.join(out) + '\nCOMMIT;\n')
print(f"orders={len(orders)} statements={len(out)}")
