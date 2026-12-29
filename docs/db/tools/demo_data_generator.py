"""Generate the transactional demo data of IPOMS for one demo date.

Usage: python demo_data_generator.py --demo-date YYYY-MM-DD --pool lens-pool.jsonl --files demo-files.json
                                     --sql out.sql --scenarios scenarios.json

Called by build_demo_data.py, which loads the output on a DB holding the catalogue (init-db + demo2 / demo3 / demo7 /
demo4 blanks) and no order. Everything is simulated first, in working time, then the codes are numbered in time order.

Dates, all from DEMO_DATE:
- history covers the 4 calendar months before the month of DEMO_DATE, plus that month up to the last moment;
- the last moment is 17:30 of the day before DEMO_DATE, so the data never runs ahead of a demo held early in the
  morning. When DEMO_DATE is the 1st, the month would be empty: a night shift 00:10-07:00 of that day is used instead;
- when DEMO_DATE is in the first 7 days of a month, Sundays of that month are working days, for the same reason;
- only planned dates may be later than DEMO_DATE: requested / expected / expected blank dates, payment due dates and
  the effective date of the draft price list.

The BE code is the reference of the rules: totals (RxOrderServiceImpl), holds (RxOrderHoldPolicy), stages and QC gates
(WorkerStationServiceImpl, QcGatePolicy), rework / remake (LabDispositionServiceImpl), first delivery and debt
(DeliveryServiceImpl), FIFO allocation (PaymentRequestServiceImpl), "-BH" orders (FreeWarrantyOrderBuilder).
"""
import argparse
import json
import random
import re
from collections import Counter, defaultdict
from datetime import date, datetime, time, timedelta
from decimal import ROUND_HALF_UP, Decimal
from pathlib import Path

D = Decimal
SEED_TRIES = 60

STATUS = dict(DRAFT=1, PENDING=2, RETURNED=3, RECEIVED=4, WAITING_BLANK=5, READY_FOR_PRODUCTION=7, IN_PROCESS=8,
              READY_TO_DELIVERY=9, ON_DELIVERING=10, SUCCESS_DELIVERY=11, FAIL_DELIVERY=12, CANCELLED=14)
USER = dict(admin=1, director=2, accountant=3, sales=4, cs=5, lablead=6, qc=7, worker=8, dealer=9, branch=10)
EMP_SALES, EMP_QC, EMP_WORKER = 4, 7, 8
WORKERS = [8, 9, 10, 11, 12]
INSPECTORS = [7, 13]
STD_MINUTES = {1: 63, 2: 11, 3: 300, 4: 90, 5: 3}
MAX_DISCOUNT = D(65)
SVC = {1: 300000, 2: 1500000, 3: 550000, 5: 1000000, 8: 275000, 9: 500000}
# technical_limit rows without design: (sph min, sph max, cyl min, |sph| + |cyl| max)
LIMIT = {('SV', 1): (-10, 6, -6, 10), ('SV', 2): (-10, 6, -6, 10), ('SV', 3): (-12, 6, -6, 12), ('SV', 4): (-13, 10, -6, 13),
         ('SV', 6): (-16, 8, -6, 16), ('PAL', 1): (-10, 6, -6, 10), ('PAL', 2): (-10, 6, -6, 10),
         ('PAL', 3): (-10, 6, -6, 10), ('PAL', 4): (-12, 8, -6, 12), ('PAL', 6): (-14, 9, -6, 14),
         ('BF', 1): (-6, 4, -4, 6), ('BF', 2): (-8, 6, -4, 8), ('BF', 3): (-8, 6, -4, 8), ('BF', 4): (-8, 6, -4, 8)}
CUSTOMERS = ['Nguyễn Minh Khôi', 'Trần Bảo Ngọc', 'Lê Hoàng Phúc', 'Phạm Khánh Linh', 'Vũ Đức Anh', 'Đặng Thu Trang',
             'Bùi Gia Huy', 'Hoàng Yến Nhi', 'Ngô Quang Vinh', 'Đỗ Mai Phương', 'Hồ Thanh Tùng', 'Dương Ngọc Hân',
             'Lý Tuấn Kiệt', 'Phan Thảo Vy', 'Trịnh Công Sơn Hà', 'Mai Hồng Nhung']
STAFF = ['Thu Hà', 'Quốc Bảo', 'Minh Thư', 'Anh Tú']
RETURN_REASONS = ['Kích thước gọng chưa khớp với PD, đề nghị đại lý kiểm tra lại', 'PD nhìn xa hai mắt chênh nhiều, đề nghị đo lại',
                  'Trục loạn mắt phải chưa rõ trong ảnh đơn kính']


class Late(Exception):
    """The simulated flow would pass the last moment, a target time or the opening of a scenario."""


class Coverage(Exception):
    """A seed did not give every screen its data."""


class Raw(str):
    """SQL expression written as is."""


class Text:
    """Text holding a value of another row that is only known after numbering."""

    def __init__(self, prefix, row, column):
        self.prefix, self.row, self.column = prefix, row, column


class Draft:
    """rx_order.setup_draft, in the shape the Lab Setup screen saves."""

    def __init__(self, order, number, t, by):
        self.order, self.number, self.t, self.by = order, number, t, by

    def text(self):
        o, blank = self.order, self.order.c['blank']
        number = self.number['job_no'] if isinstance(self.number, Row) else self.number
        item = dict(itemId=o.item['id'], jobNumber=number, blankId=blank[0], base=float(blank[1]), baseChangeReason='',
                    dia=float(blank[2]), diaSpecial=False, diaReason='')
        return json.dumps(dict(stageIds=o.c['route'], items=[item], savedAt=self.t.isoformat(), savedBy=self.by), ensure_ascii=False)


class Row(dict):
    def __init__(self, table, t, cols):
        super().__init__(cols)
        self.table, self.t = table, t

    __hash__ = object.__hash__

    def __eq__(self, other):
        return self is other


# --------------------------------------------------------------------------------------------- calendar
class Calendar:
    def __init__(self, demo):
        self.demo = demo
        self.month = demo.replace(day=1)
        self.last = (datetime.combine(demo, time(7, 0)) if demo.day == 1
                     else datetime.combine(demo - timedelta(days=1), time(17, 30)))
        self.prev = (self.month - timedelta(days=1)).replace(day=1)
        start = self.month
        for _ in range(4):
            start = (start - timedelta(days=1)).replace(day=1)
        self.start = start

    def hours(self, d):
        if d > self.demo or (d == self.demo and self.demo.day != 1):
            return None
        if d == self.demo:
            return datetime.combine(d, time(0, 10)), datetime.combine(d, time(7, 0))
        early = d >= self.month and self.demo.day <= 7
        if d.weekday() == 6 and not early:
            return None
        return datetime.combine(d, time(8, 0)), datetime.combine(d, time(17, 30))

    def fit(self, t, minutes=0):
        """First moment from t on when `minutes` of work fit before closing."""
        d = t.date()
        while d <= self.demo:
            h = self.hours(d)
            if h:
                begin = max(t, h[0])
                if begin + timedelta(minutes=minutes) <= h[1]:
                    return begin
            d += timedelta(days=1)
        raise Late()

    def back(self, t, minutes):
        """Working time `minutes` before t."""
        d, left = t.date(), minutes
        while True:
            h = self.hours(d)
            if h:
                end = min(t, h[1])
                room = (end - h[0]).total_seconds() / 60
                if room > 0:
                    if room >= left:
                        return end - timedelta(minutes=left)
                    left -= room
            d -= timedelta(days=1)

    def days(self, a, b):
        out, d = [], a
        while d <= b:
            if self.hours(d):
                out.append(d)
            d += timedelta(days=1)
        return out


# --------------------------------------------------------------------------------------------- generator
class Demo:
    def __init__(self, demo, pool, files, seed):
        self.cal = Calendar(demo)
        self.r = random.Random(seed)
        self.rows, self.orders, self.scn, self.batches = [], [], {}, []
        self.files = files
        self.tx = None
        self.pick_pool(pool)
        self.masters()

    # ---- rows
    def add(self, table, t, **cols):
        row = Row(table, t, cols)
        (self.rows if self.tx is None else self.tx).append(row)
        return row

    def attach(self, t, owner, target, kind, by):
        f = self.r.choice(self.files[kind])
        return self.add('attachment', t, file_url=f['key'], file_name=f['name'], mime_type='image/png', file_size=f['size'],
                        uploaded_by=by, uploaded_at=t, **{owner: target})

    # ---- catalogue
    def pick_pool(self, pool):
        """A small range of best sellers per type and index, so the product dashboards have a ranking."""
        chosen = defaultdict(list)
        self.premium = []
        for lens in pool:
            key = (lens['type'], lens['idx'])
            if key not in LIMIT or lens['design'] == 2 or lens['design'] is None:
                continue
            if 800000 <= lens['pair'] <= (4300000 if key == ('PAL', 4) else 3300000):
                chosen[key].append(lens)
            elif lens['pair'] >= 9000000 and lens['type'] == 'PAL':
                self.premium.append(lens)
        pick = random.Random(42)
        self.lenses = {}
        for key, lenses in sorted(chosen.items()):
            ar = [x for x in lenses if x['ar'] and not x['photo']]
            plain = [x for x in lenses if not x['ar'] and not x['photo']]
            photo = [x for x in lenses if x['photo']]
            self.lenses[key] = (pick.sample(ar, min(4, len(ar))) + pick.sample(plain, min(2, len(plain)))
                                + pick.sample(photo, min(1, len(photo))))
        self.premium = pick.sample(self.premium, 4)
        # One design sold a lot this month, with defects: it raises the defect alert of the Director overview.
        self.hero = next(x for x in self.lenses['PAL', 3] if x['ar'] and not x['photo'])

    def lens(self, want):
        if want.get('premium'):
            return self.r.choice(self.premium)
        if want.get('hero'):
            return self.hero
        ltype = want.get('type') or self.r.choices(['SV', 'PAL', 'BF'], [55, 33, 12])[0]
        keys = [k for k in self.lenses if k[0] == ltype and self.lenses[k]]
        if 'ar' in want:
            keys = [k for k in keys if any(x['ar'] == want['ar'] for x in self.lenses[k])]
        key = self.r.choices(keys, [{1: 1, 2: 2, 3: 4, 4: 5, 6: 3}[k[1]] for k in keys])[0]
        options = [x for x in self.lenses[key] if ('ar' not in want or x['ar'] == want['ar'])
                   and (not want.get('plain') or not x['photo'])]
        if not options:
            return self.lens(want)
        return self.r.choices(options, [1 / (i + 1) for i in range(len(options))])[0]

    def step(self, lo, hi, unit='0.25'):
        u = D(unit)
        return D(self.r.randint(int(D(str(lo)) / u), int(D(str(hi)) / u))) * u

    # ---- master data
    def masters(self):
        cal, r = self.cal, self.r
        t0 = datetime.combine(cal.start, time(9, 0)) - timedelta(days=45)
        self.t0 = t0
        self.dealers = {}
        specs = [
            dict(id=1, key='d1', code='DLR-HN-001', term=30, disc=10, ho=9, branches=[(1, 'CN-01', 10)]),
            dict(id=2, key='d2', code='DLR-HCM-002', term=45, disc=8, ho=11, branches=[(2, 'CN-01', 12), (3, 'CN-02', 13)]),
            dict(id=3, key='d3', code='DLR-DN-003', term=30, disc=12, ho=14, branches=[(4, 'CN-01', 15)]),
            dict(id=4, key='d4', code='DLR-HP-004', term=15, disc=5, ho=16, branches=[])]
        info = {2: ('Kính mắt Demo Sài Gòn', '0000000002', '0000000021', 'hcm', 'Demo Liên hệ HCM', 'Địa chỉ demo số 2, TP. Hồ Chí Minh'),
                3: ('Mắt kính Demo Đà Nẵng', '0000000003', '0000000031', 'dn', 'Demo Liên hệ DN', 'Địa chỉ demo số 3, Đà Nẵng'),
                4: ('Kính thuốc Demo Hải Phòng', '0000000004', '0000000041', 'hp', 'Demo Liên hệ HP', 'Địa chỉ demo số 4, Hải Phòng')}
        users = {11: ('dealer_hcm', 1), 12: ('branch_hcm1', 2), 13: ('branch_hcm2', 2), 14: ('dealer_dn', 1),
                 15: ('branch_dn1', 2), 16: ('dealer_hp', 1)}
        for uid, (name, role) in users.items():
            self.user(uid, name, role, t0, f'00000001{uid}')
        for d in specs:
            d['disc'] = D(d['disc'])
            self.dealers[d['key']] = d
            if d['id'] == 1:
                continue
            name, tax, phone, mail, contact, address = info[d['id']]
            d['row'] = self.add('dealer', t0, id=d['id'], dealer_code=d['code'], code_status='VERIFIED', name=name, tax_code=tax,
                                address=address, phone=phone, email=f'{mail}@demo.example.invalid', contact_person=contact,
                                default_discount_pct=d['disc'], credit_limit=None, payment_term_days=d['term'], status='ACTIVE',
                                head_office_user_id=d['ho'], created_by=4, created_at=t0, updated_at=t0, verified_by=3,
                                verified_at=t0 + timedelta(hours=5))
            self.add('sales_assignment', t0, id=d['id'], dealer_id=d['id'], sales_employee_id=EMP_SALES, start_at=t0,
                     reason='Giao Sales phụ trách khi tạo đại lý', assigned_by=4)
        names = {2: (2, 'CN-01', 'Chi nhánh Demo Quận 3', 12), 3: (2, 'CN-02', 'Chi nhánh Demo Thủ Đức', 13),
                 4: (3, 'CN-01', 'Chi nhánh Demo Sơn Trà', 15)}
        for bid, (did, code, name, uid) in names.items():
            self.add('branch', t0, id=bid, dealer_id=did, branch_code=code, name=name, address=f'Địa chỉ demo chi nhánh {bid}',
                     receiver_name=f'Demo Người nhận {bid}', phone=f'000000005{bid}', email=f'branch{bid}@demo.example.invalid',
                     user_id=uid, status='ACTIVE', created_by=4, created_at=t0, updated_at=t0)
        for eid, code, name in [(9, 'W02', 'Demo Worker 02'), (10, 'W03', 'Demo Worker 03'), (11, 'W04', 'Demo Worker 04'),
                                (12, 'W05', 'Demo Worker 05'), (13, 'QC02', 'Demo QC 02')]:
            qc = code.startswith('QC')
            self.add('employee', t0, id=eid, employee_code=code, full_name=name, department='QUALITY' if qc else 'PRODUCTION',
                     position='QC Inspector' if qc else 'Technician', pin_hash=None if qc else Raw('@pin'), status='ACTIVE',
                     created_by=1, created_at=t0, updated_at=t0)

    def user(self, uid, name, role, t, phone, by=1, status='ACTIVE'):
        self.add('user_account', t, id=uid, username=name, password_hash=Raw('@pwd'), email=f"{str(name).lower()}@demo.example.invalid"
                 if isinstance(name, str) else name, phone=phone, status=status, created_by=by, created_at=t, updated_at=t)
        self.add('user_role', t, user_id=uid, role_id=role, assigned_by=by, assigned_at=t)

    # ---- order content
    def design(self, **s):
        """Fixed content of an order: who ordered, lens, prescription, services, price."""
        r = self.r
        dealer = self.dealers[s.get('dealer') or r.choices(['d1', 'd2', 'd3', 'd4'], [38, 27, 21, 14])[0]]
        source = s.get('source')
        if source is None:
            source = r.choices(['DEALER', 'BRANCH', 'SALES'], [45, 33 if dealer['branches'] else 0, 22])[0]
        # A dealer with branches always names the receiving branch (RxOrderHeaderResolver).
        branch = r.choice(dealer['branches']) if dealer['branches'] else None
        creator = branch[2] if source == 'BRANCH' else USER['sales'] if source == 'SALES' else dealer['ho']
        lens = s.get('lens') or self.lens(s)
        over = s.get('over', False)
        lo, hi, cyl_lo, total = LIMIT[(lens['type'], lens['idx'])]
        sides = [s['single']] if s.get('single') else ['R', 'L']
        myopic, high = r.random() < 0.8, r.random() < 0.2 and lens['idx'] in (4, 6)
        blank_add = None
        if lens['type'] == 'BF':
            blank_add = D(str(r.choice(sorted({b[3] for b in lens['blanks'] if 1 <= b[3] <= 2.75}))))
        add = blank_add if blank_add is not None else self.step(1, 2.75) if lens['type'] == 'PAL' else None
        eyes = []
        for side in sides:
            while True:
                sph = (-self.step(6, 8.5) if high else -self.step(0.25, 5) if myopic else self.step(0.5, 3))
                cyl = -self.step(0, 2.25) if r.random() < 0.75 else D(0)
                if over and side == sides[0]:
                    sph, cyl = D(lo) - self.step(0.25, 1), D(0)
                    break
                if lo <= sph <= hi and cyl >= cyl_lo and abs(sph) + abs(cyl) <= total:
                    break
            eye = dict(side=side, sph=sph, cyl=cyl, axis=r.randint(1, 180) if cyl else None, add_power=add,
                       pd_far=D(r.randint(58, 67)) / 2, pd_near=None, fitting_height=D(r.randint(32, 42)) / 2 if add else None,
                       over_limit=1 if over and side == sides[0] else 0)
            if s.get('prism') and side == sides[0]:
                eye['prism'] = self.step(0.5, 3, '0.5')
                eye[r.choice(['prism_base_in', 'prism_base_out', 'prism_base_up', 'prism_base_down'])] = eye['prism']
            eyes.append(eye)
        mean = sum(e['sph'] + e['cyl'] / 2 for e in eyes) / len(eyes)
        wanted = float(max(D('0.5'), min(D(8), D(4) + mean / 2)))
        blanks = [b for b in lens['blanks'] if blank_add is None or D(str(b[3])) == blank_add]
        blank = min(blanks, key=lambda b: (abs(b[1] - wanted), b[0]))
        services, tint = [], {}
        roll = r.random()
        if lens['type'] == 'SV' and not lens['photo'] and len(eyes) == 2 and (s.get('tint') or roll < 0.12):
            kind = r.choice(['SOLID', 'GRADIENT'])
            tint = dict(tint_type=kind, tint_color=r.choice(['Xám khói', 'Nâu trà', 'Xanh rêu']), tint_density=r.choice([35, 50, 75]))
            services.append((1 if kind == 'SOLID' else 3, 1))
        if s.get('prism'):
            services.append((5, 1))
        if over:
            services.append((8, 1))
        urgent = s.get('urgent', r.random() < 0.1)
        price = lens['pair'] if len(eyes) == 2 else lens['piece']
        retail = price + sum(SVC[k] * q for k, q in services) + (SVC[9] if urgent else 0)
        disc = D(str(s['disc'])) if 'disc' in s else dealer['disc']
        amount = int((D(retail) * (100 - disc) / 100).quantize(D(1), rounding=ROUND_HALF_UP))
        return dict(dealer=dealer, source=source, branch=branch, creator=creator, lens=lens, eyes=eyes, blank=blank, tint=tint,
                    services=services, urgent=urgent, price=price, retail=retail, disc=disc, total=amount, over=over,
                    customer=r.choice(CUSTOMERS), phone=f'0900000{r.randint(100, 999)}', staff=r.choice(STAFF),
                    route=[1, 2, 3, 4, 5] if lens['ar'] else [1, 2, 3, 5], frame=r.choice(['FULL_RIM', 'NYLON', 'DRILLED']),
                    frame_abc=(D(r.randint(48, 56)), D(r.randint(30, 40)), D(r.randint(15, 19))))

    # ---- order flow
    def order_rows(self, c, t, **extra):
        by_sales = c['source'] == 'SALES'
        o = self.add('rx_order', t, order_code=None, dealer_id=c['dealer']['id'], branch_id=c['branch'][0] if c['branch'] else None,
                     created_by=c['creator'], order_source=c['source'], sales_employee_id=EMP_SALES if by_sales else None,
                     store_staff_name=c['staff'], customer_name=c['customer'], customer_phone=c['phone'], order_status_id=None,
                     is_urgent=int(c['urgent']), requested_date=(t + timedelta(days=5)).date(),
                     expected_date=(t + timedelta(days=5 if c['urgent'] else 7)).date(), discount_input='PERCENT',
                     discount_pct=c['disc'], retail_total=c['retail'], discount_amount=c['retail'] - c['total'],
                     total_amount=c['total'], over_limit_flag=int(c['over']), submitted_at=t, updated_at=t)
        o.update(extra)
        a, b, d = c['frame_abc']
        item = self.add('order_item', t, rx_order_id=o, line_no=1, lens_product_id=c['lens']['id'],
                        pair_type='PAIR' if len(c['eyes']) == 2 else 'SINGLE', quantity=1, unit_price=c['price'], line_total=c['price'],
                        corridor_mm=14 if c['lens']['type'] == 'PAL' else None, frame_type=c['frame'], frame_a=a, frame_b=b, frame_d=d,
                        **c['tint'])
        eyes = {}
        for e in c['eyes']:
            eyes[e['side']] = self.add('order_eye', t, order_item_id=item, **e)
        for svc, qty in c['services']:
            self.add('order_item_service', t, order_item_id=item, additional_service_id=svc, quantity=qty,
                     unit_price=0 if c.get('free') else SVC[svc])
        if c['urgent'] and not c.get('free'):
            self.add('rx_order_service', t, rx_order_id=o, additional_service_id=9, unit_price=SVC[9])
        o.c, o.item, o.eyes, o.hist, o.jobs, o.shipped, o.delivered, o.ms = c, item, eyes, [], [], None, None, {}
        o.job, o.sort, o.held, o.original = None, t, [], None
        return o

    def move(self, o, status, t, by, reason=None):
        prev = o.hist[-1][0] if o.hist else None
        self.add('order_status_history', t, rx_order_id=o, from_status_id=STATUS[prev] if prev else None,
                 to_status_id=STATUS[status], changed_by=by, changed_at=t, reason=reason)
        o.hist.append((status, t))
        o['order_status_id'], o['updated_at'] = STATUS[status], t

    def gap(self, t, lo, hi, minutes=0):
        return self.cal.fit(t + timedelta(minutes=self.r.randint(lo, hi)), minutes)

    def run(self, o, job, stage, t, eye='BOTH', disposition=None, start_only=False, fast=False, stop=None, worker=None):
        """One stage run: returns (row, completion time)."""
        r = self.r
        std = STD_MINUTES[stage]
        if fast:
            dur = {1: r.randint(18, 28), 2: r.randint(3, 5), 4: r.randint(30, 42), 5: 1}.get(stage, std)
        else:
            dur = {1: r.randint(48, 78), 2: r.randint(8, 15), 3: r.randint(280, 320), 4: r.randint(80, 105), 5: r.randint(2, 5)}[stage]
        batch = None
        if stage in (3, 4):
            batch = self.batch(stage, t, dur, start_only)
            begin, end, worker = batch.begin, batch.end, batch['worker_id']
        else:
            begin = self.gap(t, 5, 45, 0 if start_only else dur)
            end = begin + timedelta(minutes=dur)
            worker = worker or r.choice(WORKERS)
        row = next((x for x in job.runs if x['stage_id'] == stage and x['status'] == 'NOT_STARTED'
                    and x['lab_disposition_id'] is disposition and x['eye'] == eye), None)
        row.update(status='IN_PROCESS', worker_id=worker, started_at=begin, coating_batch_id=batch)
        if o.hist[-1][0] == 'READY_FOR_PRODUCTION':
            self.move(o, 'IN_PROCESS', begin, USER['worker'] if worker == EMP_WORKER else None, 'First stage started')
        if start_only:
            return row, begin
        if stop:
            row.update(status='STOPPED', stop_reason=stop, ng_qty=2 if eye == 'BOTH' and len(o.eyes) == 2 else 1, completed_at=end)
            return row, end
        row.update(status='FINISHED', completed_at=end, ng_qty=0, std_minutes_applied=std,
                   is_flagged=int((end - begin).total_seconds() < std * 30))
        return row, end

    def batch(self, stage, t, dur, open_batch):
        """Coating runs share a batch when one of the same stage starts within three hours."""
        r = self.r
        if not open_batch:
            for b in self.batches:
                if b['stage_id'] == stage and b.end and t <= b.begin <= t + timedelta(hours=3) and b.size < 5:
                    b.size += 1
                    return b
        begin = self.gap(t, 10, 60, 0 if open_batch else dur)
        end = begin + timedelta(minutes=dur)
        if open_batch:
            for b in self.batches:
                if b['stage_id'] == stage and not b.end and b.size < 3 and b.begin >= t:
                    b.size += 1
                    return b
            end = None
        b = self.add('coating_batch', begin, batch_code=None, stage_id=stage, worker_id=EMP_WORKER if open_batch else r.choice(WORKERS),
                     started_at=begin, completed_at=end)
        b.begin, b.end, b.size = begin, end, 1
        self.tx_batches.append(b)
        return b

    def new_job(self, o, t, attempt=1, kind='ORIGINAL', parent=None, sides=None, claim=None, number=None):
        sides = sides or list(o.eyes)
        job = self.add('production_job', t, order_item_id=o.item, job_no=number, attempt_no=attempt, attempt_type=kind,
                       parent_job_id=parent, warranty_request_id=claim, job_active=1, status='ACTIVE',
                       approved_by=USER['lablead'], approved_at=t)
        job.lenses = {s: self.add('job_lens', t, production_job_id=job, order_eye_id=o.eyes[s], blank_id=o.c['blank'][0],
                                  lens_status='IN_PRODUCTION') for s in sides}
        eye = 'BOTH' if len(sides) == len(o.eyes) else sides[0]
        job.eye, job.runs, job.o = eye, [], o
        for seq, stage in enumerate(o.c['route'], start=1):
            job.runs.append(self.stage_row(job, t, stage, seq, eye))
        o.jobs.append(job)
        o.job = job
        return job

    def stage_row(self, job, t, stage, seq, eye, disposition=None):
        return self.add('stage_execution', t, production_job_id=job, stage_id=stage, seq=seq, eye=eye, status='NOT_STARTED',
                        is_rework=int(disposition is not None), lab_disposition_id=disposition, worker_id=None, coating_batch_id=None,
                        started_at=None, completed_at=None, ng_qty=0, stop_reason=None, is_flagged=0, std_minutes_applied=None)

    def inspect(self, o, job, checkpoint, t, sides, fail=None):
        inspector, result = self.r.choice(INSPECTORS), None
        for side in sides:
            e = o.eyes[side]
            bad = side == fail
            row = self.add('qc_inspection', t, job_lens_id=job.lenses[side], checkpoint=checkpoint, result='FAIL' if bad else 'PASS',
                           measured_sph=e['sph'] + (D('0.25') if bad else D(self.r.randint(-3, 3)) / 100),
                           measured_cyl=e['cyl'], measured_axis=e['axis'], remarks='Sai lệch ngoài dung sai' if bad else None,
                           inspected_by=inspector, inspected_at=t)
            job.lenses[side]['lens_status'] = ('FAIL_' if bad else 'PASS_') + checkpoint[2]
            if bad:
                result = row
        return result, inspector

    def report(self, o, job, t, source, eye, stage, code, text, inspection=None, reporter=None, advice=None):
        worker = next((x['worker_id'] for x in job.runs if x['stage_id'] == stage and x['worker_id']), EMP_WORKER)
        rep = self.add('defect_report', t, production_job_id=job, eye=eye, qc_inspection_id=inspection, source=source,
                       qc_recommendation=advice, defect_code_id=code, description=text, responsible_stage_id=stage,
                       responsible_worker_id=worker, reported_by=reporter, reported_at=t)
        self.attach(t, 'defect_report_id', rep, 'defect', USER['qc'] if source == 'QC' else USER['worker'])
        job['status'] = 'STOPPED'
        return rep

    def decide(self, o, job, rep, t, decision, eye, back=None):
        """Lab Leader decision; returns (job to go on with, disposition)."""
        t = self.gap(t, 20, 90)
        reason = 'Gia công lại theo đúng thông số đơn' if decision == 'REWORK' else 'Lỗi không sửa được, làm lại tròng mới'
        disp = self.add('lab_disposition', t, defect_report_id=rep, decision=decision, eye=eye, return_stage_id=back,
                        remake_job_id=None, reason=reason, decided_by=USER['lablead'], decided_at=t)
        sides = list(o.eyes) if eye == 'BOTH' else [eye]
        o.ms['decided'] = t
        if decision == 'REWORK':
            job['status'] = 'ACTIVE'
            touched = max(x['seq'] for x in job.runs if x['status'] != 'NOT_STARTED')
            for seq, stage in enumerate(o.c['route'], start=1):
                if stage >= back and seq <= touched:
                    job.runs.append(self.stage_row(job, t, stage, seq, eye, disp))
            for s in sides:
                job.lenses[s]['lens_status'] = 'REWORK'
            return job, disp, t
        for s in sides:
            job.lenses[s]['lens_status'] = 'REMADE'
        others = [s for s in job.lenses if s not in sides]
        if others and any(job.lenses[s]['lens_status'] != 'PASS_2' for s in others):
            raise ValueError('a remake that keeps its parent JOB open is not simulated')
        job['job_active'] = 0
        new = self.new_job(o, t, attempt=job['attempt_no'] + 1, kind='REMAKE', parent=job, sides=sides)
        disp['remake_job_id'] = new
        return new, disp, t

    def produce(self, o, t, stop, defect=None, fast=0.07):
        """Production of a released order up to milestone `stop`; returns True when it stopped."""
        r = self.r
        job, disp, eye = o.job, None, o.job.eye
        bad = r.choice(list(o.eyes))
        kind, _, phase = (defect or '').partition(':')      # phase: open / decided / redo, or empty for a finished defect
        coat = 4 if 4 in o.c['route'] else 3
        armed = not kind                                    # a stop counts only after the defect of the order is decided

        def halt(name):
            return armed and stop == name

        def waiting(name, sides):
            for s in sides:
                job.lenses[s]['lens_status'] = name

        def after(rep, decision, side, back=None):
            nonlocal job, disp, eye, t, armed
            if phase == 'open':
                return True
            armed = True
            job, disp, t = self.decide(o, job, rep, t, decision, side, back)
            eye = side if decision == 'REWORK' else job.eye
            return phase == 'decided'

        def surface(first):
            """Stages 1-2 then QC1 of the current eye(s)."""
            nonlocal t, disp, eye
            for stage in ((1, 2) if first else (2,)):
                if halt(f's{stage}'):
                    row, t = self.run(o, job, stage, t, eye, disp, start_only=True, worker=EMP_WORKER)
                    return True
                if first and stage == 2 and kind == 'WORKER_REWORK' and disp is None:
                    row, t = self.run(o, job, 2, t, eye, disp, stop='Lỗi khi gia công: xước bề mặt')
                    waiting('FAIL_1', job.lenses)
                    rep = self.report(o, job, t, 'WORKER', 'BOTH' if len(o.eyes) == 2 else bad, 2, 5, 'Xước bề mặt khi khắc laser',
                                      reporter=row['worker_id'])
                    if after(rep, 'REWORK', rep['eye'], 2):
                        return True
                    if stop == 's2':
                        self.run(o, job, 2, t, eye, disp, start_only=True, worker=EMP_WORKER)
                        return True
                    row, t = self.run(o, job, 2, t, eye, disp)
                    disp, eye = None, job.eye
                    continue
                if first and stage == 1 and kind == 'WORKER_REMAKE' and disp is None:
                    row, t = self.run(o, job, 1, t, eye, disp, stop='Lỗi khi gia công: mẻ cạnh phôi')
                    waiting('FAIL_1', job.lenses)
                    rep = self.report(o, job, t, 'WORKER', 'BOTH' if len(o.eyes) == 2 else bad, 1, 4, 'Phôi mẻ cạnh khi kẹp máy',
                                      reporter=row['worker_id'])
                    if after(rep, 'REMAKE', rep['eye']):
                        return True
                    disp = None
                    if stop == 's1':
                        self.run(o, job, 1, t, eye, start_only=True, worker=EMP_WORKER)
                        return True
                    row, t = self.run(o, job, 1, t, eye)
                    continue
                row, t = self.run(o, job, stage, t, eye, disp, fast=r.random() < fast)
                if stage == 1 and halt('s1e'):
                    return True
            return False

        if surface(True):
            return True
        sides = list(job.lenses)
        waiting('WAITING_QC1', sides)
        if halt('s2e'):
            return True
        t = self.gap(t, 10, 60)
        if kind == 'QC1_REWORK':
            insp, qc = self.inspect(o, job, 'QC1', t, sides, bad)
            rep = self.report(o, job, t, 'QC', bad, 2, 5, 'Độ cầu lệch ngoài dung sai sau gia công bề mặt', insp, qc, 'REWORK')
            if after(rep, 'REWORK', bad, 2):
                return True
            if surface(False):
                return True
            waiting('WAITING_QC1', [bad])
            if halt('s2e'):
                return True
            t = self.gap(t, 10, 60)
            sides, disp, eye = [bad], None, o.job.eye
        self.inspect(o, job, 'QC1', t, sides)
        if halt('qc1'):
            return True
        sides = list(job.lenses)
        for stage in (3, 4):
            if stage not in o.c['route']:
                continue
            if halt(f's{stage}'):
                self.run(o, job, stage, t, eye, disp, start_only=True)
                return True
            row, t = self.run(o, job, stage, t, eye, disp)
            if stage != coat and halt(f's{stage}e'):
                return True
        waiting('WAITING_QC2', sides)
        if halt('coated'):
            return True
        t = self.gap(t, 15, 60)
        if kind == 'QC2_REWORK':
            insp, qc = self.inspect(o, job, 'QC2', t, sides, bad)
            rep = self.report(o, job, t, 'QC', bad, 3, 6, 'Lớp phủ cứng có bụi, cần phủ lại', insp, qc, 'REWORK')
            if after(rep, 'REWORK', bad, 3):
                return True
            row, t = self.run(o, job, 3, t, bad, disp)
            waiting('WAITING_QC2', [bad])
            t = self.gap(t, 15, 60)
            sides, disp, eye = [bad], None, o.job.eye
        elif kind == 'QC2_REMAKE':
            insp, qc = self.inspect(o, job, 'QC2', t, sides, bad)
            rep = self.report(o, job, t, 'QC', bad, 4, 7, 'Bong lớp phủ chống phản quang ở rìa tròng', insp, qc, 'REMAKE')
            if after(rep, 'REMAKE', bad):
                return True
            return self.produce(o, t, stop, None, 0)
        self.inspect(o, job, 'QC2', t, sides)
        if halt('qc2'):
            return True
        if halt('s5'):
            self.run(o, job, 5, t, job.eye, start_only=True, worker=EMP_WORKER)
            return True
        row, t = self.run(o, job, 5, t, job.eye, fast=r.random() < fast)
        if halt('s5e'):
            return True
        t = self.gap(t, 3, 20)
        for j in o.jobs:
            for lens in j.lenses.values():
                if lens['lens_status'] == 'PASS_2':
                    lens['lens_status'] = 'READY_TO_DELIVERY'
            if j['job_active']:
                j['status'] = 'COMPLETED'
        self.move(o, 'READY_TO_DELIVERY', t, USER['worker'], 'Packing completed, ready for delivery')
        o.ms['ready'] = t
        return stop == 'ready'

    def route_rows(self, o, t, by):
        for stage in o.c['route']:
            self.add('rx_order_stage', t, rx_order_id=o, stage_id=stage, set_by=by, set_at=t)

    def release(self, o, t, claim=None, parent=None):
        c = o.c
        for e in o.eyes.values():
            e.update(base=D(str(c['blank'][1])), dia=c['blank'][2])
        if not c.get('free'):
            self.route_rows(o, t, USER['lablead'])
        job = self.new_job(o, t, kind='WARRANTY_REMAKE' if claim else 'ORIGINAL', claim=claim, parent=parent)
        o['setup_draft'] = Draft(o, job, t, 'Demo LABLEAD')
        o['expected_blank_date'] = None
        self.move(o, 'READY_FOR_PRODUCTION', t, USER['lablead'], 'Released to production')
        if claim:
            claim.update(processing_status='IN_PRODUCTION', released_by=USER['lablead'], released_at=t)

    def flow(self, c, submit, stop, defect=None, ship_at=None, done_at=None, claim=None, parent=None, **opt):
        """One order from submission to `stop`. Raises Late when it cannot end in time."""
        r = self.r
        o = self.order_rows(c, submit, warranty_request_id=claim, **opt.get('header', {}))
        t = submit
        if c.get('free'):
            self.move(o, 'RECEIVED', t, USER['qc'])
            self.route_rows(o, t, USER['qc'])
            recent = (t.date() - parent['approved_at'].date()).days <= 30
            o['setup_draft'] = Draft(o, parent if recent else '', t, 'qc')
            if stop == 'received':
                return o
            return self.after_receipt(o, t, stop, defect, ship_at, done_at, claim, parent, opt)
        self.move(o, 'PENDING', submit, c['creator'])
        if stop == 'pending':
            return o
        if opt.get('hold'):
            t = opt['hold'](o, t)
        t = self.gap(t, 20, 150)
        if stop == 'returned':
            self.move(o, 'RETURNED', t, USER['cs'], r.choice(RETURN_REASONS))
            return o
        self.move(o, 'RECEIVED', t, USER['cs'])
        if stop == 'received':
            return o
        return self.after_receipt(o, t, stop, defect, ship_at, done_at, claim, parent, opt)

    def after_receipt(self, o, t, stop, defect, ship_at, done_at, claim, parent, opt):
        cal, r, c = self.cal, self.r, o.c
        t = self.gap(t, 30, 240)
        if stop == 'waiting_blank':
            self.move(o, 'WAITING_BLANK', t, USER['lablead'], 'Hết phôi đúng độ cong, đang đặt nhà cung cấp')
            o['expected_blank_date'] = cal.demo + timedelta(days=r.randint(2, 4))
            return o
        if stop == 'cannot_produce':
            self.add('cannot_produce_report', t, rx_order_id=o, order_item_id=o.item, reason_category_id=opt['reason'][0],
                     explanation=opt['reason'][1], suggestion=opt['reason'][2], created_by=USER['lablead'], created_at=t)
            return o
        if stop in ('recalled', 'cancelled'):
            row = self.add('recall_request', t, rx_order_id=o, reason='Khách đổi sang chiết suất khác', status='APPROVED',
                           requested_by=c['creator'], requested_at=t)
            t = self.gap(t, 20, 120)
            row.update(decided_by=USER['cs'], decided_at=t)
            self.move(o, 'RETURNED', t, USER['cs'], row['reason'])
            if stop == 'cancelled':
                t = self.gap(t, 60, 400)
                self.move(o, 'CANCELLED', t, c['creator'], 'Khách không lấy kính nữa')
                o['close_reason'] = 'Khách không lấy kính nữa'
            return o
        self.release(o, t, claim, parent)
        if stop == 'released':
            return o
        if self.produce(o, t, stop, defect):
            return o
        self.ship(o, o.ms['ready'], stop, ship_at, done_at, opt.get('retry'))
        return o

    def ship(self, o, t, stop, ship_at=None, done_at=None, retry=False):
        r, c = self.r, o.c
        t = self.gap(t, 40, 240)
        if ship_at:
            if t > ship_at:
                raise Late()
            t = ship_at
        while True:
            d = self.add('delivery', t, shipment_no=None, delivery_method='SHIPPER', shipper_name=r.choice(['Demo Express', 'Demo Logistics']),
                         waybill_no=f'DEMO{r.randint(100000, 999999)}', status='ON_DELIVERING', created_by=USER['cs'], shipped_at=t,
                         updated_at=t)
            self.add('delivery_item', t, delivery_id=d, order_item_id=o.item, pair_qty=1)
            self.move(o, 'ON_DELIVERING', t, USER['cs'], Text('Shipment dispatched: ', d, 'shipment_no'))
            if not o.shipped:
                o.shipped = t
                o['delivered_date'] = t
                o['payment_term_days'] = c['dealer']['term']
            if stop == 'shipping':
                return
            t = self.gap(t, 240, 700)
            if stop == 'failed' or retry:
                why = 'Người nhận đi vắng, hẹn giao lại'
                d.update(status='FAILED', fail_reason=why, confirmed_by=USER['cs'], updated_at=t)
                self.move(o, 'FAIL_DELIVERY', t, USER['cs'], why)
                if stop == 'failed':
                    return
                retry, t = False, self.gap(t, 60, 300)
                continue
            break
        if done_at:
            if t > done_at:
                raise Late()
            t = done_at
        d.update(status='SUCCESS', delivered_at=t, confirmed_by=USER['cs'], updated_at=t)
        self.attach(t, 'delivery_id', d, 'delivery', USER['cs'])
        for j in o.jobs:
            for lens in j.lenses.values():
                if lens['lens_status'] == 'READY_TO_DELIVERY':
                    lens['lens_status'] = 'DELIVERED'
        self.move(o, 'SUCCESS_DELIVERY', t, USER['cs'], 'Giao hàng thành công')
        o.delivered = t
        claim = o['warranty_request_id']
        if claim:
            claim.update(processing_status='CLOSED', closed_at=t, close_reason='Warranty remake delivered')
        else:
            self.add('warranty_ticket', t, ticket_code=None, rx_order_id=o, source='AUTO', created_by=None, created_at=t)

    # ---- transactions and searches
    def attempt(self, fn):
        self.tx, self.tx_batches = [], []
        try:
            out = fn()
        except Late:
            for b in self.batches:
                b.size = b.keep
            self.tx, self.tx_batches = None, []
            return None
        self.rows += self.tx
        self.batches += self.tx_batches
        for b in self.batches:
            b.keep = b.size
        self.tx = None
        return out

    def latest(self, build, until=None, first=0, step=40, tries=300):
        """Run build(submit) with the latest submission that still ends before `until`."""
        until = until or self.cal.last
        for n in range(tries):
            submit = self.cal.back(until, first + n * step + self.r.randint(1, step))
            out = self.attempt(lambda: build(submit.replace(second=0, microsecond=0)))
            if out is not None:
                return out
        raise Coverage('no submission time fits')

    def live(self, name, stop, first=0, defect=None, until=None, opt=None, **spec):
        """A scenario order that stops at `stop` as late as possible; recorded under `name`."""
        c = self.design(**spec)
        o = self.latest(lambda s: self.flow(c, s, stop, defect, **(opt or {})), until, first)
        self.orders.append(o)
        self.scn.setdefault(name, []).append(o)
        return o

    def past(self, when, shipped=False, defect=None, retry=False, **spec):
        """A delivered order whose delivery (or first shipment) happens exactly at `when`."""
        c = self.design(**spec)
        times = dict(ship_at=when) if shipped else dict(done_at=when)
        for n in range(200):
            submit = self.cal.back(when, 700 + n * 45).replace(second=0, microsecond=0)
            o = self.attempt(lambda: self.flow(c, submit, 'delivered', defect, retry=retry, **times))
            if o is not None:
                self.orders.append(o)
                return o
        raise Coverage('no submission time fits')

    def moment(self, d):
        a, b = self.cal.hours(d)
        return a + timedelta(minutes=self.r.randint(40, int((b - a).total_seconds() / 60) - 30))

    # ---- history of delivered orders
    def history(self):
        cal, r = self.cal, self.r
        plan = []
        month, n = cal.start, 0
        sizes = [20, 24, 28, 32]
        while month < cal.month:
            end = (month + timedelta(days=32)).replace(day=1) - timedelta(days=1)
            days = cal.days(month + timedelta(days=9 if n == 0 else 0), end)
            plan += [self.moment(r.choice(days)) for _ in range(sizes[n])]
            month, n = end + timedelta(days=1), n + 1
        window = cal.days(cal.month, cal.last.date())
        plan += [self.moment(r.choice(window)) for _ in range(max(13, round(1.3 * len(window))))]
        same_days = cal.days(cal.prev, cal.prev + timedelta(days=cal.demo.day - 1))
        plan += [self.moment(r.choice(same_days)) for _ in range(max(0, min(8, 4 * len(same_days)) - sum(1 for t in plan if t.date() in same_days)))]
        defects = ['QC1_REWORK', 'QC2_REMAKE', None, 'WORKER_REWORK', None, 'QC2_REWORK', None, 'WORKER_REMAKE', None]
        for i, when in enumerate(sorted(plan)):
            defect = defects[(i // 3) % len(defects)] if i % 3 == 1 else None
            spec = dict(ar=1) if defect == 'QC2_REMAKE' else dict(ar=0) if defect == 'QC2_REWORK' else {}
            if (cal.last - when).days < 14:
                spec['dealer'] = r.choices(['d1', 'd2', 'd4'], [45, 32, 23])[0]
            if defect is None and i % 17 == 5:
                spec['single'] = r.choice(['R', 'L'])
            if i % 23 == 7 and not defect:
                spec.update(type='SV', plain=True, over=True)
            if i % 19 == 3:
                spec['prism'] = True
            self.past(when, defect=defect, retry=i % 21 == 9, **spec)
        # Debts of every age: shipped so that the term is passed, ends within 5 days, or is still open.
        today = cal.demo
        for key, ages in (('d1', (33, 32, 28, 27)), ('d2', (43, 42)), ('d3', (36, 34, 27))):
            for age in ages:
                d = today - timedelta(days=age)
                while not cal.hours(d) or (key == 'd1' and age in (28, 27) and (today - d).days < 26):
                    d -= timedelta(days=1)
                self.past(self.moment(d), shipped=True, dealer=key)
        for reason in range(2):
            self.live('cancelled', 'cancelled', first=9000 + 12000 * reason)
        self.scn.pop('cancelled')

    # ---- waiting work of each role
    def scenarios(self):
        live = self.live
        for i, spec in enumerate([dict(dealer='d1', source='DEALER'), dict(dealer='d1', source='BRANCH'), dict(dealer='d2', source='BRANCH'),
                                  dict(dealer='d4', source='DEALER')]):
            live('cs_receive', 'pending', 30 + 60 * i, **spec)
        for i in range(2):
            live('cs_return', 'pending', 200 + 60 * i, dealer='d1', source=['DEALER', 'SALES'][i])
        for i in range(2):
            live('dealer_recall', 'pending', 60 + 90 * i, dealer='d1', source='DEALER')
            live('branch_recall', 'pending', 80 + 90 * i, dealer='d1', source='BRANCH')
            live('dealer_returned', 'returned', 90 + 200 * i, dealer='d1', source='DEALER')
            live('branch_returned', 'returned', 120 + 200 * i, dealer='d1', source='BRANCH')
            live('sales_returned', 'returned', 100 + 200 * i, dealer='d1', source='SALES')
        for stop, spec in (('pending', dict(source='DEALER')), ('received', dict(source='BRANCH')), ('released', dict(source='DEALER')),
                           ('released', dict(source='BRANCH'))):
            o = live('cs_recall', stop, 120, dealer='d1', **spec)
            t = self.latest_step(o.hist[-1][1], 90)
            self.add('recall_request', t, rx_order_id=o, reason='Khách muốn đổi sang tròng đa tròng', status='PENDING',
                     requested_by=o.c['creator'], requested_at=t)
        reasons = [(1, 'Đường kính phôi yêu cầu vượt khả năng máy phay hiện có của xưởng.', 'Đổi sang gọng nhỏ hơn hoặc tròng 1.67'),
                   (2, 'Độ cong phôi hiện có không phù hợp với độ khúc xạ của đơn này.', 'Đề nghị đổi chiết suất cao hơn')]
        for i, reason in enumerate(reasons):
            live('cs_cannot', 'cannot_produce', 60 + 100 * i, dealer=['d1', 'd4'][i], opt=dict(reason=reason))
        for i in range(6):
            live('lab_release', 'received', 40 + 60 * i, dealer=['d1', 'd1', 'd4', 'd1', 'd2', 'd1'][i], prism=i in (1, 3))
        for i in range(2):
            live('lab_blank', 'waiting_blank', 100 + 300 * i, dealer='d1')
        for i in range(2):
            live('lab_qc1', 'x', 60 + 90 * i, 'QC1_REWORK:open', dealer='d1')
            live('lab_qc2', 'x', 60 + 90 * i, 'QC2_REMAKE:open', dealer=['d1', 'd2'][i], ar=1)
            live('lab_worker', 'x', 60 + 90 * i, ['WORKER_REWORK:open', 'WORKER_REMAKE:open'][i], dealer='d1')
        for i in range(3):
            live('worker_start', 'released', 40 + 60 * i, dealer='d1', prism=i == 1)
        for name, stop, count, ar in (('worker_s1', 's1', 2, None), ('worker_wait_s2', 's1e', 2, None), ('worker_s2', 's2', 2, None),
                                      ('qc1', 's2e', 4, None), ('worker_wait_s3', 'qc1', 3, None), ('worker_s3', 's3', 2, None),
                                      ('worker_wait_s4', 's3e', 3, 1), ('worker_s4', 's4', 2, 1), ('qc2', 'coated', 4, None),
                                      ('worker_wait_s5', 'qc2', 2, None), ('worker_s5', 's5', 2, None), ('packing', 's5e', 3, None),
                                      ('cs_ship', 'ready', 4, None)):
            for i in range(count):
                spec = dict(hero=True) if name in ('worker_wait_s5', 'worker_s5', 'packing', 'cs_ship') else {} if ar is None else dict(ar=ar)
                live(name, stop, 10 + 45 * i, dealer=self.r.choice(['d1', 'd1', 'd1', 'd4']), **spec)
        live('worker_rework', 'x', 20, 'QC1_REWORK:decided', dealer='d1', hero=True)
        live('worker_rework', 'x', 60, 'WORKER_REWORK:decided', dealer='d1', hero=True)
        live('worker_remake', 'x', 20, 'WORKER_REMAKE:decided', dealer='d1', hero=True)
        live('worker_remake', 'x', 60, 'QC2_REMAKE:decided', dealer='d1', ar=1)
        live('redo_qc1', 's2e', 10, 'QC1_REWORK', dealer='d1')
        for i in range(4):
            live('cs_deliver', 'shipping', 20 + 100 * i, dealer=['d1', 'd1', 'd4', 'd2'][i])
        for i in range(2):
            live('cs_failed', 'failed', 20 + 100 * i, dealer='d1')

    def latest_step(self, t, minutes):
        """A moment after t, at most `minutes` later, never after the last moment."""
        room = (self.cal.last - t).total_seconds() / 60
        if room <= 0:
            return self.cal.last
        try:
            return min(self.cal.fit(t + timedelta(minutes=self.r.randint(5, minutes))), self.cal.last)
        except Late:
            return self.cal.last

    # ---- holds
    def holds(self):
        """Orders waiting for the Director (discount) and for the Accountant (credit), and one approved of each kind."""
        for i, pct in enumerate((68, 70, 72, 67)):
            o = self.live('dir_order_discount', 'pending', 60 + 150 * i, dealer=['d1', 'd1', 'd4', 'd1'][i], source='SALES', disc=pct)
            why = ['Khách đoàn 40 người, đại lý đề nghị giá riêng', 'Bù đơn giao trễ tháng trước', 'Đơn mẫu trưng bày tại cửa hàng',
                   'Khách quen mua lại, đại lý xin giá như lần trước'][i]
            o.update(hold_discount=1, hold_reason=why)
            self.scn['dir_order_discount'][i] = self.approval('ORDER_DISCOUNT', o.sort, why, D(pct), rx_order_id=o)
            o.held = [(o.sort, None)]

        def approved_discount(o, t):
            why = 'Chương trình khai trương cửa hàng, giảm giá một lần'
            row = self.approval('ORDER_DISCOUNT', t, why, D(68), rx_order_id=o)
            done = self.gap(t, 60, 300)
            row.update(status='APPROVED', decided_by=USER['director'], decided_at=done, decision_note='Đồng ý, chỉ áp dụng đơn này')
            o['hold_reason'] = why
            o.held = [(t, done)]
            return done

        c = self.design(dealer='d1', source='SALES', disc=68)
        self.orders.append(self.latest(lambda s: self.flow(c, s, 'delivered', hold=approved_discount), first=9000))

        # Dealer 3: the last normal order was released above its limit, the next ones wait.
        def approved_credit(o, t):
            row = self.credit_request('RELEASE_HELD_ORDER', o.c['dealer'], t, order=o)
            done = self.gap(t, 60, 200)
            row.update(status='APPROVED', decided_by=USER['accountant'], decided_at=done, decision_note='Đại lý cam kết thanh toán trong tuần')
            o.held = [(t, done)]
            return done

        base = max(o.sort for o in self.orders if o.c['dealer']['key'] == 'd3')
        c = self.design(dealer='d3', source='DEALER', premium=True)
        x = self.latest(lambda s: self.flow(c, s, 'qc1', hold=approved_credit) if s > base else self.stop_search(), first=1500, tries=60)
        self.orders.append(x)
        self.released_over = x
        for i in range(4):
            c = self.design(dealer='d3', source=['DEALER', 'BRANCH', 'SALES', 'DEALER'][i])
            o = self.latest(lambda s: self.flow(c, s, 'pending') if s > x.held[0][1] else self.stop_search(), first=40 + 110 * i, tries=60)
            self.orders.append(o)
            o['hold_credit'] = 1
            o.held = [(o.sort, None)]
            self.scn.setdefault('acc_release', []).append(self.credit_request('RELEASE_HELD_ORDER', o.c['dealer'], o.sort, order=o))

    def stop_search(self):
        raise Coverage('no room for this order')

    def approval(self, kind, t, reason, value, **owner):
        return self.add('approval_request', t, request_code=None, request_type=kind, requested_value=value, permitted_value=MAX_DISCOUNT,
                        reason=reason, status='PENDING', requested_by=USER['sales'], requested_at=t, **owner)

    def credit_request(self, kind, dealer, t, order=None, **cols):
        row = self.add('credit_request', t, request_code=None, dealer_id=dealer['id'], rx_order_id=order, request_type=kind,
                       status='PENDING', requested_by=None if order else USER['sales'], requested_at=t, **cols)
        row.dealer, row.order = dealer, order
        return row

    # ---- warranty
    def warranty(self):
        cal, r = self.cal, self.r
        done = [o for o in self.orders if o.delivered and len(o.eyes) == 2 and o['total_amount'] > 0]
        used = set()

        def base(key, before, sources=None, age=None):
            options = [o for o in done if id(o) not in used and o.c['dealer']['key'] == key and o.delivered < before - timedelta(days=6)
                       and (not sources or o.c['source'] in sources)
                       and (not age or age[0] <= (cal.demo - o.jobs[0]['approved_at'].date()).days <= age[1])]
            if not options:
                raise Coverage(f'no delivered order of {key} for a warranty request')
            o = r.choice(options[-14:])
            used.add(id(o))
            return o

        texts = [(7, 'Lớp phủ chống phản quang bong ở mép tròng sau một thời gian dùng'), (6, 'Bề mặt tròng rạn chân chim, khách không va đập'),
                 (5, 'Khách nhìn méo hình ở vùng nhìn gần, đã kiểm tra lại gọng'), (8, 'Tròng ố màu nhẹ ở vùng trung tâm')]

        def claim(name, state, first, key='d1', sources=None, until=None, eye=None, step=60, after=None, age=None):
            until = until or cal.last
            o = base(key, until, sources, age)
            group, text = r.choice(texts)
            side = eye or r.choice(['R', 'L', 'BOTH'])

            def build(t):
                if after and t < after:
                    raise Coverage('no room for this warranty request')
                w = self.add('warranty_request', t, request_code=None, order_item_id=o.item, eye=side, defect_group_id=group, description=text,
                             old_lens_status='NOT_SENT' if state in ('submitted', 'cancelled', 'rejected_cs') else 'WILL_BE_SENT',
                             request_status='SUBMITTED', requested_by=o.c['creator'], requested_at=t)
                w.o, w.bh = o, None
                self.attach(t, 'warranty_request_id', w, 'warranty', o.c['creator'])
                return self.claim_flow(w, state, t, quick=after is not None) or w

            w = self.latest(build, until, first, step)
            self.scn.setdefault(name, []).append(w)
            if w.bh:
                self.orders.append(w.bh)
            return w

        first = datetime.combine(cal.month, time(0, 0))
        # History: closed free and chargeable reworks, refusals.
        middle = datetime.combine(cal.month - timedelta(days=6), time(17, 0))
        claim('h', 'free_closed', 600, 'd1', until=middle)
        claim('h', 'free_closed', 900, 'd2', until=middle)
        claim('h', 'free_closed', 300, 'd1', until=datetime.combine(cal.prev - timedelta(days=3), time(17, 0)))
        claim('h', 'charge_closed', 300, 'd1', until=middle)
        claim('h', 'rejected_qc', 200, 'd1', until=middle)
        claim('h', 'rejected_cs', 100, 'd2', until=middle)
        claim('h', 'cancelled', 100, 'd1', until=middle)
        claim('h', 'charge_production', 60, 'd1')
        early = cal.days(cal.prev, cal.prev + timedelta(days=cal.demo.day - 1))[-1]
        claim('h', 'free_closed', 0, 'd1', until=datetime.combine(early + timedelta(days=9), time(17, 0)))
        # Waiting work.
        for i, src in enumerate((['DEALER'], ['BRANCH'], ['SALES'], ['DEALER'])):
            claim('cs_claim', 'submitted', 30 + 80 * i, 'd1', src)
        for i in range(6):
            claim('qc_claim', 'received_lens' if i < 4 else 'awaiting', 30 + 50 * i, ['d1', 'd2', 'd1', 'd4', 'd1', 'd2'][i],
                  eye=['R', 'BOTH', 'L', 'R', 'L', 'R'][i])
        for i in range(2):
            claim('cs_lens', 'lens', 60 + 80 * i, 'd1')
            claim('cs_charge', 'chargeable', 60 + 80 * i, ['d1', 'd4'][i], eye=['BOTH', 'R'][i])
            # Within 30 days of the original JOB its number is kept, later the Lab Leader enters a new one: one of each,
            # away from the limit so the answer is the same some days around the demo.
            claim('lab_free', 'free_received', 30 + 60 * i, 'd1', eye=['L', 'BOTH'][i], after=first, age=[(0, 24), (36, 90)][i])

    def claim_flow(self, w, state, t, quick=False):
        o, pace = w.o, 5 if quick else 1
        if state == 'submitted':
            return
        if state == 'cancelled':
            t = self.gap(t, 30, 200)
            w.update(request_status='CANCELLED', closed_at=t, close_reason='Khách đã đồng ý dùng tiếp')
            return
        t = self.gap(t, 20 // pace, 120 // pace)
        if state == 'rejected_cs':
            w.update(request_status='REJECTED_BY_CS', cs_reject_reason='Tròng vỡ do rơi, không thuộc phạm vi bảo hành', received_by=USER['cs'],
                     received_at=t, closed_at=t)
            return
        w.update(request_status='ACCEPTED', processing_status='AWAITING_QC', received_by=USER['cs'], received_at=t)
        if state == 'awaiting':
            return
        if state == 'lens':
            t = self.gap(t, 20, 120)
            w.update(old_lens_status='WAITING_RETURN', physical_lens_reason='Ảnh chưa đủ rõ, cần đo lại tròng cũ',
                     physical_lens_requested_by=USER['qc'], physical_lens_requested_at=t)
            return
        t = self.gap(t, 60 // pace, 300 // pace)
        w.update(old_lens_status='RECEIVED_AT_LAB', old_lens_received_by=USER['cs'], old_lens_received_at=t)
        if state == 'received_lens':
            return
        t = self.gap(t, 30 // pace, 200 // pace)
        free, rejected = state.startswith('free'), state == 'rejected_qc'
        w.update(processing_status='APPROVED_FREE' if free else 'REJECTED' if rejected else 'CHARGEABLE',
                 warranty_result='FREE' if free else 'REJECTED' if rejected else 'CHARGEABLE', qc_by=EMP_QC, qc_at=t, agreed_with_lab_leader=1,
                 fault_attribution='FACTORY' if free else 'CUSTOMER_USE',
                 qc_conclusion='Lỗi lớp phủ từ sản xuất, làm lại miễn phí' if free else 'Tròng xước do lau khô nhiều lần, lỗi sử dụng')
        if rejected:
            w.update(closed_at=t, close_reason='Lỗi do người dùng, đại lý không đồng ý làm lại có phí')
            return
        if state == 'chargeable':
            return
        c = dict(o.c)
        sides = ['R', 'L'] if w['eye'] == 'BOTH' else [w['eye']]
        c['eyes'] = [dict(e) for e in o.c['eyes'] if e['side'] in sides]
        c.update(urgent=False, creator=USER['qc'] if free else USER['cs'])
        header = dict(requested_date=None)
        if free:
            c.update(free=True, price=0, retail=0, total=0, disc=D(0), over=False)
            header.update(expected_date=None)
        else:
            t = self.gap(t, 30, 200)
            c['price'] = c['lens']['pair'] if len(sides) == 2 else c['lens']['piece']
            c['retail'] = c['price'] + sum(SVC[k] * q for k, q in c['services'])
            c['disc'] = D(20)
            c['total'] = int((D(c['retail']) * 80 / 100).quantize(D(1), rounding=ROUND_HALF_UP))
        stop = {'free_received': 'received', 'charge_production': 'qc1'}.get(state, 'delivered')
        bh = self.flow(c, t, stop, claim=w, parent=next(j for j in o.jobs if j['attempt_type'] == 'ORIGINAL'), header=header)
        bh.original = o
        w.bh = bh

    # ---- money
    def live_orders(self, key):
        return [o for o in self.orders if o.c['dealer']['key'] == key and o['total_amount'] > 0]

    def credit(self, key, t, skip=None):
        """Debt, open orders, prepayment and overdue figures of a dealer at time t (CreditCalculationServiceImpl)."""
        debt = opened = overdue = overdue_n = 0
        for o in self.live_orders(key):
            if o is skip or o.sort > t:
                continue
            if o.shipped and o.shipped <= t:
                left = o['total_amount'] - sum(a['amount'] for a in o.paid if a.t <= t)
                debt += left
                if left > 0 and (o.shipped.date() + timedelta(days=o.c['dealer']['term'])) < t.date():
                    overdue, overdue_n = overdue + left, overdue_n + 1
                continue
            status = [s for s, at in o.hist if at <= t][-1:]
            held = any(a <= t and (b is None or t < b) for a, b in o.held)
            if status and status[0] not in ('RETURNED', 'CANCELLED') and not held:
                opened += o['total_amount']
        prepaid = sum(p['actual_amount'] - sum(a['amount'] for a in p.allocations if a.t <= t)
                      for p in self.payments if p.key == key and p['status'] == 'CONFIRMED' and p['decided_at'] <= t)
        return debt, opened, prepaid, overdue_n, overdue

    def payment(self, key, t, amount, status, **extra):
        dealer = self.dealers[key]
        p = self.add('payment_request', t, request_code=None, dealer_id=dealer['id'], request_amount=amount, transfer_content=None,
                     status=status, debt_at_creation=None, created_by=USER['sales'], created_at=t)
        p.key, p.allocations, p.dealer = key, [], dealer
        sent = None
        if status in ('EVIDENCE_SUBMITTED', 'CONFIRMED', 'REJECTED'):
            sent = self.latest_step(t, 60)
            p.update(evidence_submitted_at=sent, evidence_submitted_by=USER['sales'], transfer_date=sent.date())
            self.attach(sent, 'payment_request_id', p, 'payment', USER['sales'])
        p.update(extra)
        self.payments.append(p)
        return p, sent

    def allocate(self, p, t, room):
        for o in sorted((x for x in self.live_orders(p.key) if x.shipped and x.shipped <= t), key=lambda x: (x.shipped, x.sort)):
            left = o['total_amount'] - sum(a['amount'] for a in o.paid)
            use = min(left, room)
            if use > 0:
                a = self.add('payment_allocation', t, payment_request_id=p, rx_order_id=o, amount=use, allocated_at=t)
                o.paid.append(a)
                p.allocations.append(a)
                room -= use
        return room

    def confirmed(self, key, t, cut, partial=False, extra=0):
        """A payment made at t for every order shipped until `cut`, confirmed by the Accountant a little later."""
        due = [o for o in self.live_orders(key) if o.shipped and o.shipped <= cut]
        left = [o['total_amount'] - sum(a['amount'] for a in o.paid) for o in sorted(due, key=lambda x: (x.shipped, x.sort))]
        amount = sum(left)
        if partial and len(left) > 1:
            amount -= left[-1] * 2 // 5 // 1000 * 1000
        amount += extra
        if amount <= 0:
            return None
        p, sent = self.payment(key, t, amount, 'CONFIRMED')
        done = self.latest_step(sent, 120)
        p.update(actual_amount=amount, received_date=sent.date(), bank_ref=f'DEMOFT{self.r.randint(10 ** 7, 10 ** 8 - 1)}',
                 decided_by=USER['accountant'], decided_at=done)
        p.debt = self.credit(key, t)[0]
        p['debt_at_creation'] = p.debt
        p['status'] = 'WAITING'                             # not counted while its own allocations are made
        self.allocate(p, done, amount)
        p['status'] = 'CONFIRMED'
        return p

    def finance(self):
        cal, r = self.cal, self.r
        self.payments = []
        for o in self.orders:
            o.paid = []
        today = datetime.combine(cal.demo, time(0, 0))
        window = cal.days(cal.month, cal.last.date())
        plan = []
        stop = {'d1': (today - timedelta(days=34), cal.last), 'd2': (today - timedelta(days=45), today - timedelta(days=9)),
                'd3': (self.released_over.sort - timedelta(days=28), self.released_over.sort - timedelta(days=12)),
                'd4': (cal.last - timedelta(days=5), cal.last)}
        lag = {'d1': 22, 'd2': 20, 'd3': 16, 'd4': 9}
        for n, key in enumerate(('d1', 'd2', 'd3', 'd4')):
            t = datetime.combine(cal.start, time(14, 0)) + timedelta(days=24 + 3 * n)
            limit_cut, limit_t = stop[key]
            while t < limit_t - timedelta(days=6):
                when = cal.fit(t + timedelta(minutes=r.randint(0, 150)))
                plan.append((when, key, min(when - timedelta(days=lag[key]), limit_cut), r.random() < 0.3))
                t += timedelta(days=r.randint(11, 15))
        for key in ('d1', 'd4'):                            # one receipt confirmed inside the demo month
            plan.append((self.moment(window[0]) - timedelta(minutes=30), key, stop[key][0], False))
        for when, key, cut, partial in sorted(plan, key=lambda x: x[0]):
            last = key == 'd4' and when.date() >= cal.month
            self.confirmed(key, when, cut, partial, extra=0 if not last else 4000000)
        # Dealer 4 prepaid part: used by its shipments after that payment, oldest first.
        for p in [p for p in self.payments if p.key == 'd4' and p['status'] == 'CONFIRMED']:
            room = p['actual_amount'] - sum(a['amount'] for a in p.allocations)
            for o in sorted((x for x in self.live_orders('d4') if x.shipped and x.shipped > p['decided_at']), key=lambda x: x.shipped):
                left = o['total_amount'] - sum(a['amount'] for a in o.paid)
                if min(left, room) > 0:
                    a = self.add('payment_allocation', o.shipped, payment_request_id=p, rx_order_id=o, amount=min(left, room),
                                 allocated_at=o.shipped)
                    o.paid.append(a)
                    p.allocations.append(a)
                    room -= a['amount']

        def unpaid(key):
            out = [(o['total_amount'] - sum(a['amount'] for a in o.paid)) for o in
                   sorted((x for x in self.live_orders(key) if x.shipped), key=lambda x: (x.shipped, x.sort))]
            return [x for x in out if x > 0]

        def pending(name, key, status, amount, day, **extra):
            t = self.moment(window[max(0, len(window) - 1 - day)])
            p, sent = self.payment(key, t, amount, status, **extra)
            p['debt_at_creation'] = self.credit(key, t)[0]
            self.scn.setdefault(name, []).append(p)
            return p, sent or t

        d1, d2, d4 = unpaid('d1'), unpaid('d2'), unpaid('d4')
        if len(d1) < 5 or len(d2) < 4:
            raise Coverage('too few unpaid orders')
        pending('acc_payment', 'd1', 'EVIDENCE_SUBMITTED', d1[0], 0)
        pending('acc_payment', 'd1', 'EVIDENCE_SUBMITTED', d1[1], 1)
        pending('acc_payment', 'd2', 'EVIDENCE_SUBMITTED', d2[0], 0)
        pending('acc_payment', 'd1', 'EVIDENCE_SUBMITTED', d1[4], 1)
        pending('sales_evidence', 'd1', 'WAITING_EVIDENCE', d1[2], 0)
        pending('sales_evidence', 'd2', 'WAITING_EVIDENCE', d2[1], 1)
        for key, amount in (('d1', d1[3]), ('d2', d2[2])):
            p, sent = pending('sales_rejected', key, 'REJECTED', amount, 1)
            p.update(decided_by=USER['accountant'], decided_at=self.latest_step(sent, 90),
                     reject_reason='Số tiền trên ảnh không khớp với phiếu, đề nghị gửi lại ảnh')
        p, sent = pending('h2', 'd2', 'CANCELLED', d2[3], 2)
        p.update(cancelled_at=self.latest_step(sent, 60), cancelled_by=USER['sales'], cancel_reason='Đại lý gộp vào lần chuyển sau')
        self.limits()

    def limits(self):
        """Credit limits follow the simulated use: roomy, near, over, small."""
        cal = self.cal
        unit = 5000000
        for key, d in self.dealers.items():
            peak = 0
            for o in self.live_orders(key):
                if any(a <= o.sort for a, b in o.held if self.credit_held(o)) or o.original and o.c.get('free'):
                    continue
                debt, opened, prepaid, _, _ = self.credit(key, o.sort, skip=o)
                peak = max(peak, debt + opened - prepaid + o['total_amount'])
            debt, opened, prepaid, n, overdue = self.credit(key, cal.last)
            used = debt + opened - prepaid
            if key == 'd3':
                x = self.released_over
                before = sum(v * k for v, k in zip(self.credit(key, x.sort, skip=x)[:3], (1, 1, -1)))
                limit = (before + x['total_amount']) // unit * unit
                if limit <= max(before, peak) or used < limit:
                    raise Coverage(f'd3 limit {limit} peak {peak} used {used}')
            elif key == 'd2':
                limit = (max(peak, used * 100 // 97) // unit + 1) * unit
                if used * 100 < 82 * limit:
                    raise Coverage(f'd2 uses {used} of {limit}')
            else:
                limit = max(30000000, (max(peak, used * 17 // 10) // unit + 1) * unit)
            if limit > 500000000:
                raise Coverage(f'{key} limit {limit}')
            d['limit'], d['used'], d['figures'] = limit, used, (debt, opened, prepaid, n, overdue)
            if 'row' in d:
                d['row']['credit_limit'] = limit
        n = self.dealers['d1']['figures'][3]
        if not 1 <= n <= 7:
            raise Coverage(f'd1 has {n} overdue orders')
        for row in self.rows:
            if row.table == 'credit_request':
                self.snapshot(row)

    @staticmethod
    def credit_held(o):
        return bool(o.held) and o.c['dealer']['key'] == 'd3'

    def snapshot(self, row):
        key = row.dealer['key']
        debt, opened, prepaid, n, overdue = self.credit(key, row.t, skip=row.order)
        used = max(0, debt + opened - prepaid + (row.order['total_amount'] if row.order else 0))
        row.update(snap_credit_limit=self.dealers[key]['limit'], snap_current_debt=debt, snap_open_orders=opened, snap_credit_used=used,
                   snap_overdue_count=n, snap_overdue_amount=overdue)
        if row.order and used < self.dealers[key]['limit']:
            raise Coverage('a held order is under the limit')

    # ---- requests about dealers
    def requests(self):
        cal, r = self.cal, self.r
        for key, why in (('d2', 'Đại lý mở thêm chi nhánh, sản lượng tăng'), ('d4', 'Đại lý ký hợp đồng năm mới')):
            t = cal.back(cal.last, 200 if key == 'd2' else 700)
            row = self.credit_request('RAISE_LIMIT', self.dealers[key], t, reason=why, version=0,
                                      proposed_limit=min(500000000, self.dealers[key]['limit'] + 50000000))
            self.snapshot(row)
            self.scn.setdefault('dir_limit', []).append(row)
        for key, pct, why in (('d2', 67, 'Đại lý cam kết doanh số quý sau'), ('d4', 66, 'Đại lý mới mở rộng khu vực')):
            t = cal.back(cal.last, 260 if key == 'd2' else 800)
            row = self.approval('DEALER_DISCOUNT', t, why, D(pct), dealer_id=self.dealers[key]['id'],
                                current_discount_pct=self.dealers[key]['disc'])
            row.dealer = self.dealers[key]
            self.scn.setdefault('dir_dealer_discount', []).append(row)
        t = cal.back(cal.last, 9000)
        self.approval('DEALER_DISCOUNT', t, 'Đề nghị tăng chiết khấu theo doanh số', D(70), dealer_id=3, current_discount_pct=D(12)).update(
            status='REJECTED', decided_by=USER['director'], decided_at=self.gap(t, 60, 300), decision_note='Chưa đủ doanh số cam kết')
        for n in range(1, 5):
            waiting = n > 2
            t = cal.back(cal.last, 1500 - 300 * n)
            did, uid, code = 4 + n, 16 + n, f'TMP{n:05d}'
            self.user(uid, code, 1, t, f'00000009{uid}', by=USER['sales'], status='LOCKED' if waiting else 'ACTIVE')
            self.rows[-2]['must_change_password'] = 1
            disc = D([0, 10, 12, 68, 70][n])
            row = self.add('dealer', t, id=did, dealer_code=code, code_status='TO_VERIFY', name=f'Đại lý Demo mới {n:02d}', tax_code=f'00000001{n:02d}',
                           address=f'Địa chỉ demo số {10 + n}, Hà Nội', phone=f'00000009{uid}', email=f'{code.lower()}@demo.example.invalid',
                           contact_person=f'Demo Liên hệ {n:02d}', default_discount_pct=disc, credit_limit=5000000, payment_term_days=30,
                           status='PENDING_APPROVAL' if waiting else 'ACTIVE', head_office_user_id=uid, created_by=USER['sales'], created_at=t,
                           updated_at=t)
            self.add('sales_assignment', t, id=did, dealer_id=did, sales_employee_id=EMP_SALES, start_at=t, reason='Sales tạo đại lý',
                     assigned_by=USER['sales'])
            if waiting:
                ap = self.approval('NEW_DEALER_TERMS', t, 'Chuỗi 6 cửa hàng, cam kết sản lượng lớn', disc, dealer_id=did)
                ap.dealer = dict(code=code)
                self.scn.setdefault('dir_new_dealer', []).append(ap)
            else:
                self.scn.setdefault('acc_verify', []).append(row)

    # ---- numbering
    def number(self):
        self.rows = self.used_batches()
        seq = Counter()

        def code(kind, t, daily=False):
            period = t.strftime('%y%m%d' if daily else '%y%m')
            seq[kind, period] += 1
            return f'{period}-{seq[kind, period]:0{2 if daily else 3}d}'

        tables = defaultdict(list)
        for n, row in enumerate(self.rows):
            row.n = n
            tables[row.table].append(row)
        for rows in tables.values():
            rows.sort(key=lambda x: (x.t, x.n))
        no_id = {'user_role', 'order_item_service', 'rx_order_service', 'rx_order_stage', 'delivery_item', 'system_parameter'}
        for table, rows in tables.items():
            if table in no_id:
                continue
            if any('id' in x for x in rows):
                continue
            for i, row in enumerate(rows, start=1):
                row['id'] = i
        for o in tables['rx_order']:
            if o.original:
                continue
            c = o.c
            text = c['dealer']['code'] + (f"_{c['branch'][1]}" if c['branch'] else '') + ('-sales' if c['source'] == 'SALES' else '')
            o['order_code'] = f"{text}-{code('ORDER', o.t)}"
        for o in tables['rx_order']:
            if o.original:
                o['order_code'] = o.original['order_code'] + '-BH'
        for row in tables['production_job']:
            row['job_no'] = 'J' + code('JOB', row.t)
        for row in tables['coating_batch']:
            kind = 'HC' if row['stage_id'] == 3 else 'AR'
            row['batch_code'] = f'{kind}-{code(kind, row.t, daily=True)}'
        for table, column, kind in (('delivery', 'shipment_no', 'SH'), ('warranty_ticket', 'ticket_code', 'WT'),
                                    ('warranty_request', 'request_code', 'WR'), ('payment_request', 'request_code', 'PR'),
                                    ('credit_request', 'request_code', 'CR'), ('approval_request', 'request_code', 'AP')):
            for row in tables[table]:
                row[column] = f'{kind}-{code(kind, row.t)}'
        for p in tables['payment_request']:
            p['transfer_content'] = p['request_code'].replace('-', '') + ' ' + re.sub('[^A-Za-z0-9]', '', p.dealer['code'])
        self.tables = tables
        self.seq = {k: v for k, v in seq.items() if k[0] != 'JOB'}
        self.seq['DEALER_TMP', '0000'] = 4

    def used_batches(self):
        used = {id(x['coating_batch_id']) for x in self.rows if x.table == 'stage_execution'}
        return [x for x in self.rows if x.table != 'coating_batch' or id(x) in used]

    # ---- checks on the simulated rows
    def check(self):
        cal, t = self.cal, self.tables
        end = datetime.combine(cal.demo, time(23, 59)) if cal.demo.day == 1 else datetime.combine(cal.demo, time(0, 0))
        planned = {'requested_date', 'expected_date', 'expected_blank_date', 'effective_from'}
        for row in self.rows:
            for k, v in row.items():
                if k not in planned and isinstance(v, (datetime, date)):
                    if (v if isinstance(v, datetime) else datetime.combine(v, time(0, 0))) >= end:
                        raise ValueError(f'{row.table}.{k} = {v} is after the last moment')
        month = datetime.combine(cal.month, time(0, 0))
        prev = datetime.combine(cal.prev, time(0, 0))
        same = prev + timedelta(days=cal.demo.day)
        factory = [w for w in t['warranty_request'] if w.get('fault_attribution') == 'FACTORY']

        def count(rows, column, a, b):
            return sum(1 for x in rows if x.get(column) and a <= x[column] < b)

        need = [('delivered', [o for o in t['delivery'] if o['status'] == 'SUCCESS'], 'delivered_at', 10, 5),
                ('submitted', t['rx_order'], 'submitted_at', 10, 4),
                ('QC2 output', [q for q in t['qc_inspection'] if q['checkpoint'] == 'QC2' and q['result'] == 'PASS'], 'inspected_at', 10, 6),
                ('decided defects', t['lab_disposition'], 'decided_at', 2, 1),
                ('warranty requests', t['warranty_request'], 'requested_at', 3, 0), ('factory claims', factory, 'requested_at', 1, 0),
                ('jobs', t['production_job'], 'approved_at', 8, 4), ('payments', t['payment_request'], 'created_at', 4, 0),
                ('confirmed payments', t['payment_request'], 'decided_at', 2, 0),
                ('worker runs', t['stage_execution'], 'completed_at', 20, 10),
                ('fast runs', [x for x in t['stage_execution'] if x['is_flagged']], 'completed_at', 1, 0)]
        for name, rows, column, now, before in need:
            a, b, c = count(rows, column, month, end), count(rows, column, prev, same), count(rows, column, prev, month)
            if a < now or b < (before if cal.demo.day > 1 else 0) or c < 1:
                raise Coverage(f'{name}: {a} this month, {b} same days of last month, {c} last month')
        if count(factory, 'requested_at', prev, month) < 1:
            raise Coverage('no factory claim last month')

    # ---- SQL
    def sql(self):
        def lit(v):
            if isinstance(v, Row):
                return str(v['id'])
            if isinstance(v, Raw):
                return str(v)
            if isinstance(v, Text):
                v = v.prefix + v.row[v.column]
            if isinstance(v, Draft):
                v = v.text()
            if v is None:
                return 'NULL'
            if isinstance(v, (int, D)):
                return str(v)
            if isinstance(v, datetime):
                return v.strftime("'%Y-%m-%d %H:%M:%S'")
            if isinstance(v, date):
                return v.strftime("'%Y-%m-%d'")
            return "'" + str(v).replace('\\', '\\\\').replace("'", "''") + "'"

        out = ['SET FOREIGN_KEY_CHECKS = 0;', 'SET @pwd = (SELECT password_hash FROM user_account WHERE id = 9);',
               'SET @pin = (SELECT pin_hash FROM employee WHERE id = 8);']
        out += self.baseline(lit)
        for table, rows in self.tables.items():
            columns = list(dict.fromkeys(k for x in rows for k in x))
            # A column some rows leave out gets its default there, so rows are grouped by the columns they fill.
            groups = defaultdict(list)
            for x in rows:
                groups[tuple(k for k in columns if k in x)].append(x)
            for cols, members in groups.items():
                for i in range(0, len(members), 200):
                    values = ',\n'.join('(' + ', '.join(lit(x[k]) for k in cols) + ')' for x in members[i:i + 200])
                    out.append(f"INSERT INTO {table} ({', '.join(cols)}) VALUES\n{values};")
        now = lit(self.cal.last)
        out.append('DELETE FROM code_sequence;')
        periods = {'%y%m': ('ORDER', 'CR', 'AP', 'PR', 'WT', 'WR', 'SH'), '%y%m%d': ('HC', 'AR')}
        for fmt, kinds in periods.items():
            for kind in kinds:
                self.seq.setdefault((kind, self.cal.demo.strftime(fmt)), 0)
        rows = ', '.join(f"('{k}', '{p}', {n}, {now})" for (k, p), n in sorted(self.seq.items()))
        out.append(f'INSERT INTO code_sequence (code_type, period, last_seq, updated_at) VALUES {rows};')
        out.append('SET FOREIGN_KEY_CHECKS = 1;')
        return '\n'.join(out) + '\n'

    def baseline(self, lit):
        """Rows of init-db: demo names instead of realistic ones, dates before the demo period, demo bank account."""
        t0, d1 = lit(self.t0), self.dealers['d1']
        next_month = (self.cal.demo.replace(day=1) + timedelta(days=32)).replace(day=1)
        out = [
            "UPDATE user_account SET email = CONCAT(username, '@demo.example.invalid') WHERE id <= 10;",
            "UPDATE employee SET full_name = CONCAT('Demo ', UPPER(employee_code)) WHERE id <= 8;",
            "UPDATE employee SET phone = '0000000004' WHERE id = 4;",
            "UPDATE dealer SET name = 'Kính mắt Demo Hà Nội', tax_code = '0000000001', address = 'Địa chỉ demo số 1, Hà Nội', "
            "phone = '0000000011', email = 'dealer@demo.example.invalid', contact_person = 'Demo Liên hệ HN', "
            f"credit_limit = {d1['limit']}, created_at = {t0}, updated_at = {t0}, verified_by = 3, verified_at = {t0} WHERE id = 1;",
            "UPDATE branch SET name = 'Chi nhánh Demo Cầu Giấy', address = 'Địa chỉ demo chi nhánh 1', receiver_name = 'Demo Người nhận 1', "
            f"phone = '0000000051', email = 'branch@demo.example.invalid', created_at = {t0}, updated_at = {t0} WHERE id = 1;",
            f"UPDATE sales_assignment SET start_at = {t0} WHERE id = 1;"]
        bank = dict(FACTORY_BANK_NAME='Ngân hàng DEMO (không có thật)', FACTORY_BANK_ACCOUNT_NO='0000000000',
                    FACTORY_BANK_ACCOUNT_NAME='IPOMS DEMO - KHONG CHUYEN TIEN')
        for key, value in bank.items():
            out.append(f"UPDATE system_parameter SET param_value = {lit(value)}, updated_by = 1 WHERE param_key = '{key}';")
        lists = [(1, f"PL-{self.cal.start:%y%m}", self.cal.start, 'PUBLISHED'), (2, f'PL-{next_month:%y%m}', next_month, 'DRAFT')]
        for i, name, start, status in lists:
            made = t0 if i == 1 else lit(self.cal.back(self.cal.last, 500))
            by, at = ('1', made) if i == 1 else ('NULL', 'NULL')
            out.append('INSERT INTO price_list (id, version_code, effective_from, status, published_by, published_at, created_by, created_at, '
                       f"updated_at) VALUES ({i}, '{name}', {lit(start)}, '{status}', {by}, {at}, 1, {made}, {made});")
            # A list with a missing price cannot be published: the draft fills it by the catalogue rule, a pair = two pieces.
            pair = 'COALESCE(retail_price_pair, retail_price_piece * 2)' if status == 'DRAFT' else 'retail_price_pair'
            out.append('INSERT INTO price_list_item (price_list_id, lens_product_id, retail_price_pair, retail_price_piece) SELECT '
                       f"{i}, id, {pair}, retail_price_piece FROM lens_product WHERE status = 'ACTIVE' ORDER BY id;")
            # Publishing reads the column of the service unit (PriceListServiceImpl.applyPrices).
            out.append('INSERT INTO price_list_item (price_list_id, additional_service_id, retail_price_pair, retail_price_piece) SELECT '
                       f"{i}, id, IF(price_unit = 'PIECE', NULL, retail_price), IF(price_unit = 'PIECE', retail_price, NULL) "
                       "FROM additional_service WHERE status = 'ACTIVE' ORDER BY id;")
        return out

    # ---- scenario codes for docs/demo-scenarios.md
    def scenario_codes(self):
        out = {}
        for name, items in self.scn.items():
            codes = []
            for x in items:
                row = dict(code=x.get('order_code') or x.get('request_code') or x.get('dealer_code'), id=x['id'])
                order = x if x.table == 'rx_order' else getattr(x, 'o', None) or getattr(x, 'order', None) or x.get('rx_order_id')
                if order:
                    row['order'] = order['order_code']
                    if order.job:
                        row['job'] = order.job['job_no']
                    row['source'], row['dealer'] = order.c['source'], order.c['dealer']['code']
                if getattr(x, 'bh', None):
                    row['bh'] = x.bh['order_code']
                if isinstance(getattr(x, 'dealer', None), dict):
                    row['dealer'] = x.dealer['code']
                if x.get('request_amount'):
                    row['amount'] = int(x['request_amount'])
                codes.append(row)
            out[name] = codes
        dealers = {d['code']: dict(limit=d['limit'], used=d['used'], overdue=d['figures'][3]) for d in self.dealers.values()}
        return dict(demo_date=self.cal.demo.isoformat(), last_moment=self.cal.last.isoformat(sep=' '), start=self.cal.start.isoformat(),
                    dealers=dealers, scenarios=out, orders=len(self.tables['rx_order']), jobs=len(self.tables['production_job']))

    def build(self):
        self.history()
        self.scenarios()
        self.holds()
        self.warranty()
        self.finance()
        self.requests()
        self.number()
        self.check()
        return self


def generate(demo, pool, files):
    problems = Counter()
    for n in range(SEED_TRIES):
        try:
            return Demo(demo, pool, files, seed=int(demo.strftime('%Y%m%d')) * 100 + n).build(), n
        except (Coverage, Late) as e:
            problems[f'{type(e).__name__}: {e}'] += 1
    raise SystemExit('no seed covers every screen:\n' + '\n'.join(f'  {n}x {k}' for k, n in problems.most_common(12)))


def main():
    ap = argparse.ArgumentParser()
    for name in ('--demo-date', '--pool', '--files', '--sql', '--scenarios'):
        ap.add_argument(name, required=True)
    a = ap.parse_args()
    pool = [json.loads(line) for line in Path(a.pool).read_text(encoding='utf8').splitlines() if line.strip()]
    files = json.loads(Path(a.files).read_text(encoding='utf8'))
    demo, tries = generate(date.fromisoformat(a.demo_date), pool, files)
    Path(a.sql).write_text(demo.sql(), encoding='utf8', newline='\n')
    codes = demo.scenario_codes()
    Path(a.scenarios).write_text(json.dumps(codes, ensure_ascii=False, indent=1), encoding='utf8', newline='\n')
    print(f"{codes['orders']} orders, {codes['jobs']} JOBs, {codes['start']} .. {codes['last_moment']} (seed try {tries + 1})")
    for code, d in codes['dealers'].items():
        print(f"  {code}: used {d['used']:,} / {d['limit']:,} ({d['used'] * 100 // d['limit']}%), overdue orders {d['overdue']}")


if __name__ == '__main__':
    main()
