"""Rebuild the demo data of IPOMS for one demo date.

Usage (repo root, Docker running):  python docs/db/tools/build_demo_data.py --demo-date 2027-01-15

Writes docs/db/ipoms-data-demo.sql (load it after ipoms-schema-full.sql) and docs/demo-scenarios.md (the records of each
demo flow). With --out-dir both go to that folder instead, so another date can be tried without touching the repo.

Steps, all on a disposable MySQL 8.4 container (removed at the end):
  1. docker/init-db/01.. (schema, seeds, migrations), staging/demo2-service-rules.sql, staging/demo3-rx-lens-catalog.sql
     (services, 3.844 RX lenses), the data part of ipoms-data-demo7.sql (service catalogue, photochromic rules) and
     staging/demo4-blank-catalog.sql (blanks + lens -> blank conversions). No order comes from these files.
  2. tools/demo_data_generator.py: accounts, dealers, orders, production, QC, deliveries, warranty, payments, requests,
     all dated from --demo-date. Only lenses with a compatible blank are used.
  3. dump: the fixed catalogue rows of defect_group, defect_code, production_step go into ipoms-schema-full.sql (only
     written when they changed); every other row goes into ipoms-data-demo.sql.
  4. check: a fresh schema from ipoms-schema-full.sql + ipoms-data-demo.sql must equal the built DB, and no date may be
     later than the last moment of the data, except planned dates.
The same date always gives the same files.
"""
import argparse
import json
import re
import subprocess
import sys
import tempfile
import time
from collections import Counter
from datetime import date, datetime, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DB = ROOT / 'docs' / 'db'
TOOLS = DB / 'tools'
C = 'ipoms-demo-build'          # container name; the demo date is added
# Session clock of every build statement: older than the first order of any demo date, and fixed so the catalogue rows and
# ipoms-schema-full.sql do not change with the demo date.
BUILD_DATE = date(2026, 7, 1)
CLOCK = f"SET timestamp = UNIX_TIMESTAMP('{BUILD_DATE} 08:00:00')"
FIXED = ['code_sequence', 'defect_code', 'defect_group', 'order_status', 'production_stage', 'production_step',
         'reason_category', 'role']
RENAMED = ['defect_group', 'defect_code', 'production_step']   # changed by init-db 13
PLANNED = ['rx_order.requested_date', 'rx_order.expected_date', 'rx_order.expected_blank_date', 'price_list.effective_from']
DUMP = ['--no-create-info', '--skip-triggers', '--complete-insert', '--skip-extended-insert', '--skip-comments',
        '--skip-add-locks', '--skip-disable-keys', '--no-tablespaces', '--set-gtid-purged=OFF', '--skip-tz-utc',
        '--default-character-set=utf8mb4']
POOL = """SELECT JSON_OBJECT('id', lp.id, 'type', lt.code, 'design', lp.lens_design_id, 'idx', lp.refractive_index_id,
 'ar', c.has_ar_coat, 'photo', COALESCE(cf.is_photochromic, 0), 'pair', lp.retail_price_pair, 'piece', lp.retail_price_piece,
 'blanks', JSON_ARRAYAGG(JSON_ARRAY(b.id, b.base, b.dia, b.add_power)))
FROM lens_product lp JOIN lens_type lt ON lt.id = lp.lens_type_id JOIN coating c ON c.id = lp.coating_id
LEFT JOIN color_feature cf ON cf.id = lp.color_feature_id
JOIN lens_blank_conversion x ON x.lens_product_id = lp.id JOIN catalog_import ci ON ci.id = x.catalog_import_id AND ci.is_current = 1
JOIN blank b ON b.id = x.blank_id AND b.base IS NOT NULL AND b.dia IS NOT NULL AND b.blank_code <> ''
WHERE lp.status = 'ACTIVE' AND lp.retail_price_pair <= 12000000 GROUP BY lp.id ORDER BY lp.id"""


def sh(args, stdin=None, check=True):
    res = subprocess.run(args, input=stdin, capture_output=True)
    err = '\n'.join(l for l in res.stderr.decode('utf8', 'replace').splitlines() if 'Using a password' not in l).strip()
    if check and (res.returncode or 'ERROR' in err):
        raise SystemExit(f"failed: {' '.join(map(str, args[:6]))}\n{err}")
    return res.stdout.decode('utf8')


def mysql(script, db='ipoms', extra=()):
    return sh(['docker', 'exec', '-i', C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4', '--init-command', CLOCK,
               *extra, *([db] if db else [])], stdin=script if isinstance(script, bytes) else script.encode('utf8'))


def rows(sql, db='ipoms'):
    return mysql(sql, db, ('-N', '-r')).replace('\r', '').splitlines()


def dump(*args):
    return sh(['docker', 'exec', C, 'mysqldump', '-uroot', '-ptmp', *DUMP, *args])


def inserts(db):
    return [l for l in dump(db, *[f'--ignore-table={db}.{t}' for t in FIXED]).splitlines() if l.startswith('INSERT INTO')]


def counts(db):
    tables = rows(f"SELECT table_name FROM information_schema.tables WHERE table_schema = '{db}' AND table_type = 'BASE TABLE'", db)
    return rows(' UNION ALL '.join(f"SELECT '{t}', COUNT(*) FROM `{t}`" for t in sorted(tables)) + ';', db)


def late_dates(limit):
    """Date columns holding a value after `limit`, planned dates aside."""
    columns = [l.split('\t') for l in rows("SELECT table_name, column_name FROM information_schema.columns WHERE table_schema = 'ipoms' "
                                           "AND data_type IN ('date', 'datetime', 'timestamp') AND generation_expression = ''")]
    checks = [f"SELECT '{t}.{c}', COUNT(*), MAX(`{c}`) FROM `{t}` WHERE `{c}` > '{limit}'" for t, c in columns
              if f'{t}.{c}' not in PLANNED]
    return [l for l in rows('SELECT * FROM (' + ' UNION ALL '.join(checks) + ') x (a, n, m) WHERE n > 0;')]


def start_mysql():
    sh(['docker', 'rm', '-f', C], check=False)
    sh(['docker', 'run', '-d', '--name', C, '-e', 'MYSQL_ROOT_PASSWORD=tmp', '-e', 'TZ=Asia/Ho_Chi_Minh', 'mysql:8.4',
        '--default-time-zone=+07:00', '--character-set-server=utf8mb4', '--collation-server=utf8mb4_0900_ai_ci'])
    for _ in range(90):
        # Over TCP: the temporary server of the image's first start listens on the socket only.
        if subprocess.run(['docker', 'exec', C, 'mysql', '-h127.0.0.1', '-uroot', '-ptmp', '-e', 'select 1'], capture_output=True).returncode == 0:
            return
        time.sleep(1)
    raise SystemExit('MySQL did not start')


def parse():
    ap = argparse.ArgumentParser(description='Rebuild the demo data for one demo date.')
    ap.add_argument('--demo-date', required=True, type=date.fromisoformat, metavar='YYYY-MM-DD', help='day of the demo')
    ap.add_argument('--out-dir', type=Path, help='write the two files here instead of docs/db and docs')
    a = ap.parse_args()
    if a.demo_date < BUILD_DATE + timedelta(days=150):
        ap.error(f'the demo date must be {BUILD_DATE + timedelta(days=150)} or later')
    return a


def main():
    global C
    a = parse()
    C = f'{C}-{a.demo_date:%Y%m%d}'
    commit = source_commit()    # before this script rewrites ipoms-schema-full.sql
    start_mysql()
    try:
        print('1. schema, seeds, catalogue')
        files = sorted((ROOT / 'docker' / 'init-db').glob('*.sql'))
        files += [DB / 'staging' / 'demo2-service-rules.sql', DB / 'staging' / 'demo3-rx-lens-catalog.sql', DB / 'ipoms-data-demo7.sql',
                  DB / 'staging' / 'demo4-blank-catalog.sql']
        mysql(b'\nUSE ipoms;\n'.join(f.read_bytes() for f in files), db=None)

        print(f'2. demo records for {a.demo_date}')
        tmp = Path(tempfile.mkdtemp(prefix='ipoms-demo-'))
        (tmp / 'pool.jsonl').write_text('\n'.join(rows('SET SESSION group_concat_max_len = 1000000; ' + POOL + ';')), encoding='utf8')
        print(sh([sys.executable, '-I', '-X', 'utf8', str(TOOLS / 'demo_data_generator.py'), '--demo-date', str(a.demo_date),
                  '--pool', str(tmp / 'pool.jsonl'), '--files', str(DB / 'demo-files' / 'index.json'), '--sql', str(tmp / 'demo.sql'),
                  '--scenarios', str(tmp / 'scenarios.json')]).rstrip())
        mysql((tmp / 'demo.sql').read_bytes())
        info = json.loads((tmp / 'scenarios.json').read_text(encoding='utf8'))
        late = late_dates(info['last_moment'])
        if late:
            raise SystemExit('dates after the last moment of the data:\n' + '\n'.join(late))

        print('3. dump')
        schema = update_schema()
        data = inserts('ipoms')
        seqs = [l for l in dump('--replace', 'ipoms', 'code_sequence').splitlines() if l.startswith('REPLACE INTO')]
        target = a.out_dir or DB
        target.mkdir(parents=True, exist_ok=True)
        write_demo(target / 'ipoms-data-demo.sql', data, seqs, commit, info)

        print('4. check on a fresh schema')
        mysql(schema.replace('`ipoms`', '`ipoms_check`'), db=None)
        mysql((target / 'ipoms-data-demo.sql').read_bytes(), 'ipoms_check')
        built, loaded = counts('ipoms'), counts('ipoms_check')
        if built != loaded:
            raise SystemExit('row counts differ between the built DB and schema-full + data-demo:\n  built only: '
                             f'{sorted(set(built) - set(loaded))}\n  loaded only: {sorted(set(loaded) - set(built))}')
        if sorted(inserts('ipoms_check')) != sorted(data):
            raise SystemExit('round trip of ipoms-data-demo.sql differs')
        write_scenarios((a.out_dir or ROOT / 'docs') / 'demo-scenarios.md', info)
        if a.out_dir:
            (a.out_dir / 'demo-scenarios.json').write_text(json.dumps(info, ensure_ascii=False, indent=1), encoding='utf8')
        print(f'OK: {len(data)} INSERT + {len(seqs)} REPLACE, round trip identical')
    finally:
        sh(['docker', 'rm', '-f', C], check=False)


def update_schema():
    """schema-full with the fixed catalogue rows renamed by the migrations, in its compact form."""
    renamed = [l for l in dump('ipoms', *RENAMED).splitlines() if l.startswith('INSERT INTO')]
    path = DB / 'ipoms-schema-full.sql'
    before = schema = path.read_text(encoding='utf8')
    for table in RENAMED:
        new = [re.sub(r'^INSERT INTO `(\w+)` \([^)]*\) VALUES', r'INSERT INTO `\1` VALUES', r)
               for r in renamed if r.startswith(f'INSERT INTO `{table}`')]
        old = [l for l in schema.splitlines() if l.startswith(f'INSERT INTO `{table}`')]
        if len(old) != len(new):
            raise SystemExit(f'{table}: {len(old)} rows in schema-full, {len(new)} in DB')
        schema = schema.replace('\n'.join(old), '\n'.join(new))
    if schema != before:
        path.write_text(schema, encoding='utf8', newline='\n')
    return schema


def write_scenarios(path, info):
    """Fill docs/demo-scenarios.md: {{name.n.field}} is the n-th record of a scenario group, {{name}} a value."""
    text = (TOOLS / 'demo-scenarios.template.md').read_text(encoding='utf8')

    def value(match):
        parts = match.group(1).split('.')
        if len(parts) == 1:
            return str(info[parts[0]])
        if parts[0] == 'dealer':
            return f"{info['dealers'][parts[1]][parts[2]]:,}".replace(',', '.')
        return str(info['scenarios'][parts[0]][int(parts[1]) - 1][parts[2]])
    path.write_text(re.sub(r'\{\{([\w.-]+)\}\}', value, text), encoding='utf8', newline='\n')


def source_commit():
    head = sh(['git', '-C', str(ROOT), 'rev-parse', '--short', 'HEAD']).strip()
    dirty = sh(['git', '-C', str(ROOT), 'status', '--porcelain', '--', 'docker/init-db', 'docs/db/staging', 'docs/db/tools',
                'docs/db/ipoms-schema-full.sql', 'docs/db/ipoms-data-demo7.sql', 'docs/db/demo-files']).strip()
    return head + (' (có thay đổi chưa commit trong nguồn)' if dirty else '')


def write_demo(path, data, seqs, commit, info):
    per_table = Counter(re.match(r'INSERT INTO `(\w+)`', l).group(1) for l in data)
    listing = '\n'.join(f'--   {t:<28} {n:>5}' for t, n in sorted(per_table.items()))
    demo, last = date.fromisoformat(info['demo_date']), datetime.fromisoformat(info['last_moment'])
    header = f"""-- =====================================================================================
-- IPOMS – DỮ LIỆU DEMO ĐẦY ĐỦ – chạy SAU ipoms-schema-full.sql (2 file là đủ dựng DB demo)
-- NGÀY DEMO   : {demo:%d/%m/%Y}. Demo ngày khác thì sinh lại:
--               python docs/db/tools/build_demo_data.py --demo-date {demo}
-- Từ commit   : {commit}. Đừng sửa tay; sửa nguồn rồi chạy lại.
-- Nguồn       : docker/init-db/*.sql, docs/db/staging/demo2-service-rules.sql, demo3-rx-lens-catalog.sql,
--               demo4-blank-catalog.sql, phần dữ liệu của docs/db/ipoms-data-demo7.sql, docs/db/tools/demo_data_generator.py
-- Schema      : nạp vào ipoms-schema-full.sql cùng commit là đủ, KHÔNG chạy thêm migration nào.
-- Nội dung    : {info['orders']} đơn RX, {info['jobs']} JOB, từ {date.fromisoformat(info['start']):%d/%m/%Y} tới {last:%H:%M %d/%m/%Y}; không có mốc thời gian nào sau đó,
--               trừ ngày hẹn giao, ngày hẹn phôi, hạn thanh toán và ngày hiệu lực của bảng giá nháp.
--               Bản ghi dùng cho từng luồng demo: docs/demo-scenarios.md (sinh cùng lệnh).
-- Ảnh         : docs/db/demo-files/demo/*.png (tự vẽ), chép thư mục demo vào UPLOAD_DIR của BE; xem docs/db/README.md.
-- Tài khoản nhận tiền FACTORY_BANK_* là giá trị DEMO, không phải tài khoản thật.
-- Đăng nhập   : giữ nguyên tên đăng nhập; tài khoản đại lý / chi nhánh dùng chung mật khẩu với 'dealer', worker mới dùng PIN
--               của 'worker'. File không chứa mật khẩu, chỉ có hash BCrypt có sẵn trong docker/init-db/01-init.sql.
-- Chỉ dùng    : DB dev / staging / demo. KHÔNG nạp vào production.
-- Không gồm   : 8 bảng danh mục cố định đã có trong ipoms-schema-full.sql; code_sequence được thay toàn bộ ở cuối file.
-- Cách nạp    : mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo.sql
-- Số dòng ({len(data)} INSERT, {len(seqs)} REPLACE code_sequence):
{listing}
-- =====================================================================================

SET NAMES utf8mb4;
SET time_zone = '+07:00';
SET FOREIGN_KEY_CHECKS = 0;
SET UNIQUE_CHECKS = 0;
START TRANSACTION;

"""
    footer = "\nCOMMIT;\nSET UNIQUE_CHECKS = 1;\nSET FOREIGN_KEY_CHECKS = 1;\n"
    body = ('\n'.join(data) + '\n\n-- Bộ đếm mã sau khi nạp demo: thay toàn bộ dòng của ipoms-schema-full.sql\n'
            '-- (bộ đếm theo ngày AR / HC ở đó mang ngày sinh file schema).\nDELETE FROM code_sequence;\n'
            + '\n'.join(seqs) + '\n')
    path.write_text(header + body + footer, encoding='utf8', newline='\n')


if __name__ == '__main__':
    main()
