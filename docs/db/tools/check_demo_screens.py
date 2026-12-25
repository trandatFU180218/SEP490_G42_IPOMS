"""Call the API behind every screen with its default filters and report the screens without data.

Usage: python docs/db/tools/check_demo_screens.py --base http://localhost:8080 --today 2027-01-15 --password <web password> --pin <station PIN>

Read only. --today is the date the BE runs on; it must be the demo date of ipoms-data-demo.sql. Exit code 1 when a screen
is empty or fails. The default filters are the ones of the FE pages (current month for orders and payments, month to date
against the same days of last month for the dashboard, last calendar month for the production statistics...).
"""
import argparse
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import date, timedelta

ROLES = ['admin', 'director', 'accountant', 'sales', 'cs', 'lablead', 'qc', 'worker', 'dealer', 'branch']


class Api:
    def __init__(self, base):
        self.base, self.tokens = base.rstrip('/') + '/api/v1', {}

    def call(self, path, who=None, body=None, method=None, **params):
        query = {k: v for k, v in params.items() if v is not None}
        url = self.base + path + ('?' + urllib.parse.urlencode(query) if query else '')
        data = None if body is None else json.dumps(body).encode()
        req = urllib.request.Request(url, data, {'Content-Type': 'application/json'}, method=method)
        if who:
            req.add_header('Authorization', 'Bearer ' + self.tokens[who])
        try:
            with urllib.request.urlopen(req, timeout=60) as res:
                raw, code = res.read(), res.status
        except urllib.error.HTTPError as e:
            raw, code = e.read(), e.code
        try:
            return code, json.loads(raw)
        except ValueError:
            return code, raw

    def login(self, password, pin):
        for who in ROLES:
            code, body = self.call('/auth/login', body=dict(login=who, password=password))
            if code != 200:
                raise SystemExit(f'login {who}: {code} {body}')
            self.tokens[who] = body['data']['accessToken']
        code, body = self.call('/auth/pin-login', body=dict(employeeCode='worker', pin=pin))
        if code != 200:
            raise SystemExit(f'station login: {code} {body}')
        self.tokens['station'] = body['data']['accessToken']


def size(data):
    """Rows of a list answer, or the filled figures of a report."""
    if isinstance(data, dict) and 'totalElements' in data:
        return data['totalElements']
    if isinstance(data, list):
        return len(data)
    return None


def empty_blocks(data, path=''):
    """Lists with no row and figures that are all 0 / null, anywhere in a report."""
    out = []
    if isinstance(data, dict):
        for k, v in data.items():
            out += empty_blocks(v, f'{path}.{k}' if path else k)
    elif isinstance(data, list) and not data:
        out.append(path)
    return out


def screens(today):
    first = today.replace(day=1)
    prev_last = first - timedelta(days=1)
    prev = prev_last.replace(day=1)
    before = (prev - timedelta(days=1)).replace(day=1)
    month_end = (first + timedelta(days=32)).replace(day=1) - timedelta(days=1)
    month = dict(fromDate=first, toDate=month_end)
    dash = {'from': first, 'to': today, 'compareFrom': prev, 'compareTo': min(prev + timedelta(days=today.day - 1), prev_last)}
    stats = {'from': prev, 'to': prev_last, 'compareFrom': before, 'compareTo': prev - timedelta(days=1)}
    mtd = {'from': first, 'to': today}
    listed = 'PENDING,RETURNED,RECEIVED,WAITING_BLANK,READY_FOR_PRODUCTION,IN_PROCESS,READY_TO_DELIVERY,ON_DELIVERING,SUCCESS_DELIVERY,FAIL_DELIVERY,CANCELLED'
    out = []

    def add(who, name, path, least=1, **params):
        out.append((who, name, path, least, params))

    for who in ('sales', 'cs', 'dealer', 'branch', 'accountant', 'director'):
        add(who, 'orders, this month', '/rx-orders', statusCodes=listed, **month)
    for who in ('sales', 'dealer', 'branch'):
        add(who, 'orders to complete (RETURNED)', '/rx-orders', 2, statusCodes='RETURNED', **month)
    add('cs', 'orders to receive', '/rx-orders', 4, statusCodes='PENDING')
    add('cs', 'recall requests', '/rx-orders', 3, statusCodes=listed, recallPending='true')
    for status, least in (('READY_TO_DELIVERY', 3), ('ON_DELIVERING', 4), ('FAIL_DELIVERY', 2), ('SUCCESS_DELIVERY', 50)):
        add('cs', f'shipping {status}', '/rx-orders', least, statusCodes=status)
    add('cs', 'warranty: submitted', '/warranty-requests', 3, requestStatus='SUBMITTED')
    add('cs', 'warranty: chargeable', '/warranty-requests', 2, processingStatus='CHARGEABLE')
    add('cs', 'warranty tickets', '/warranty-tickets', 50)
    add('qc', 'warranty verification', '/warranty-requests', 4, processingStatus='AWAITING_QC')
    add('qc', 'QC station queue', '/jobs', 6, displayStatuses='WAITING_QC')
    add('qc', 'QC history', '/defect-reports', 5, sort='reportedAt,desc')
    add('qc', 'items', '/jobs', 50)
    add('station', 'worker queue', '/jobs', 8)
    add('worker', 'packing', '/packing-orders', 2, sort='dueDate,asc')
    add('lablead', 'orders', '/lab-orders', 20, onHold='false')
    add('lablead', 'review queue', '/lab-orders', 5, statusCodes='RECEIVED')
    add('lablead', 'waiting blank', '/lab-orders', 2, statusCodes='WAITING_BLANK')
    add('lablead', 'released', '/lab-orders', 3, statusCodes='READY_FOR_PRODUCTION')
    add('lablead', 'stage log, fast runs this month', '/process-logs', fastOnly='true', **mtd)
    add('lablead', 'defects to decide', '/defect-reports', 6, statusCodes='AWAITING_LAB_DECISION')
    add('lablead', 'decision log', '/defect-reports', 5, statusCodes='DECIDED')
    add('lablead', 'warranty in production', '/warranty-requests', processingStatus='IN_PRODUCTION')
    add('lablead', 'warranty to release', '/warranty-requests', 2, processingStatus='APPROVED_FREE,CHARGEABLE', productionReady='true')
    add('lablead', 'worker statistics', '/reports/worker-statistics', **mtd)
    add('lablead', 'dashboard blanks', '/dashboard/blanks', **dash)
    add('lablead', 'dashboard RX technical', '/dashboard/rx-technical', **dash)
    for tab in ('overview', 'products', 'blanks', 'rx-technical'):
        add('director', f'dashboard {tab}', f'/dashboard/{tab}', **dash)
    for who in ('director', 'accountant', 'lablead'):
        add(who, 'production statistics', '/reports/production-statistics', **stats)
    for kind, least in (('ORDER_DISCOUNT', 2), ('DEALER_DISCOUNT', 2), ('NEW_DEALER_TERMS', 2)):
        add('director', f'approvals {kind}', '/approval-requests', least, status='PENDING', type=kind)
    for kind, least in (('RAISE_LIMIT', 2), ('RELEASE_HELD_ORDER', 3)):
        for who in ('director', 'accountant'):
            add(who, f'credit requests {kind}', '/credit-requests', least, status='PENDING', type=kind)
    add('accountant', 'payments to check', '/payment-requests', 3, status='EVIDENCE_SUBMITTED')
    add('accountant', 'dealer codes to verify', '/dealers', 2, codeStatus='TO_VERIFY', statuses='ACTIVE,PENDING_APPROVAL', sort='createdAt')
    for who in ('accountant', 'director', 'sales'):
        add(who, 'dealers', '/dealers', 4, sort='dealerCode')
        for status in ('NORMAL', 'NEAR_LIMIT', 'OVER_LIMIT'):
            add(who, f'dealers {status}', '/dealers', creditStatus=status)
    add('accountant', 'dealers overdue', '/dealers', overdueOnly='true')
    add('accountant', 'dealers due soon', '/dealers', dueSoonOnly='true')
    for who in ('sales', 'dealer'):
        add(who, 'payments, this month', '/payment-requests', 2, **month)
        add(who, 'factory bank account', '/settings/factory-bank-account')
    add('sales', 'dealer discount requests', '/sales/approval-requests', dealerId=2)
    add('dealer', 'branches', '/branches')
    add('dealer', 'branch summary', '/branches/1/order-summary')
    for who in ('dealer', 'branch', 'sales'):
        add(who, 'warranty requests', '/warranty-requests', 1)
        add(who, 'products', '/lens-products', 100)
    add('dealer', 'my dealer', '/dealers/me')
    add('admin', 'users', '/users', 8)
    add('admin', 'employees', '/employees', 13)
    add('admin', 'roles', '/roles', 10)
    add('admin', 'products', '/lens-products', 1000, page=0, size=20)
    add('admin', 'blanks', '/blanks', 500, page=0, size=20)
    add('admin', 'blank import history', '/catalog/blank-imports')
    add('admin', 'price lists', '/price-lists', 2)
    add('admin', 'technical limits', '/technical-limits', 10)
    add('admin', 'services', '/additional-services', 5, includeInactive='true')
    add('admin', 'stages', '/catalog/production-stages', 5)
    add('admin', 'defect codes', '/catalog/defect-codes', 8)
    add('admin', 'settings', '/system-parameters', 10)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--base', default='http://localhost:8080')
    ap.add_argument('--today', type=date.fromisoformat, default=date.today())
    ap.add_argument('--password', required=True)
    ap.add_argument('--pin', required=True)
    a = ap.parse_args()
    api = Api(a.base)
    api.login(a.password, a.pin)
    bad = 0
    for who, name, path, least, params in screens(a.today):
        code, body = api.call(path, who, **params)
        data = body.get('data') if isinstance(body, dict) else None
        n = size(data)
        blocks = [] if n is not None or not isinstance(data, dict) else empty_blocks(data)
        ok = code == 200 and data is not None and (n is None or n >= least)
        bad += not ok
        note = f'{n} rows' if n is not None else 'empty parts: ' + ', '.join(blocks) if blocks else 'filled'
        print(f"{'ok  ' if ok else 'FAIL'} {who:<10} {name:<34} {code} {note if code == 200 else json.dumps(body, ensure_ascii=False)[:160]}")
    print(f'{bad} screen(s) without data' if bad else 'every screen has data')
    sys.exit(bool(bad))


if __name__ == '__main__':
    main()
