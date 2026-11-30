"""Build docs/db/ipoms-data-demo4.sql: the upgrade of a member DB built from the old file set to the current demo data.

Usage (repo root, Docker running, openpyxl installed):  python docs/db/tools/build_demo4.py

The old file set (before the demo files were merged on 30/11/2026) was: ipoms-schema-full.sql + ipoms-data-demo.sql
(Review 1.1 demo) + ipoms-data-demo2.sql + ipoms-data-demo3.sql. demo4 adds on top of it:
  1. docker/init-db/13: Vietnamese names of the seeded defect groups / codes / production steps;
  2. tools/dashboard_demo_generator.py: 3 dealers with branches, 4 workers, QC02, 15 demo blanks and 50 orders
     (Aug-Nov 2026) with JOB / QC / defects / delivery / warranty / payments, the same rows as ipoms-data-demo.sql;
  3. tools/blank_catalog_from_excel.py: the blank list and lens -> blank conversions of the lookup workbook.

Steps, all on a disposable MySQL 8.4 container (removed at the end):
  a. rebuild the member DB from the old file set (taken from git at OLD_SET) and docs/db/staging demo2 / demo3;
  b. run the generator on it, write ipoms-data-demo4.sql, load it;
  c. check: every table except the blank import of step 3 equals ipoms-schema-full.sql + ipoms-data-demo.sql.
"""
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_demo_data as b  # noqa: E402  (same container helpers and dump options)
import blank_catalog_from_excel  # noqa: E402

OLD_SET = '35ae750^'          # last commit with the old file set
WORKBOOK = b.DB / 'TRA CUU TRONG RX VA PHOI.xlsx.xlsm'
OUT = b.DB / 'ipoms-data-demo4.sql'
BLANK_TABLES = ['brand', 'catalog_import', 'blank', 'lens_blank_conversion']


def git_show(path):
    return subprocess.run(['git', 'show', f'{OLD_SET}:{path}'], cwd=b.ROOT, capture_output=True, check=True).stdout


def load(sql_bytes, db='ipoms'):
    args = ['docker', 'exec', '-i', b.C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4',
            '--init-command', b.CLOCK]
    b.sh(args + ([db] if db else []), stdin=sql_bytes)


def inserts(db, *tables, ignore=()):
    lines = b.dump(db, *tables, *[f'--ignore-table={db}.{t}' for t in ignore]).splitlines()
    return sorted(l.replace(f'`{db}`', '`ipoms`') for l in lines if l.startswith('INSERT INTO'))


def main():
    b.sh(['docker', 'rm', '-f', b.C], check=False)
    b.sh(['docker', 'run', '-d', '--name', b.C, '-e', 'MYSQL_ROOT_PASSWORD=tmp', '-e', 'TZ=Asia/Ho_Chi_Minh', 'mysql:8.4',
          '--default-time-zone=+07:00', '--character-set-server=utf8mb4', '--collation-server=utf8mb4_0900_ai_ci'])
    try:
        for _ in range(60):
            if subprocess.run(['docker', 'exec', b.C, 'mysql', '-uroot', '-ptmp', '-e', 'select 1'],
                              capture_output=True).returncode == 0:
                break
            b.time.sleep(3)
        print('a. member DB from the old file set')
        load(git_show('docs/db/ipoms-schema-full.sql'), db=None)
        load(git_show('docs/db/ipoms-data-demo.sql'))
        load((b.DB / 'staging' / 'demo2-service-rules.sql').read_bytes())
        load((b.DB / 'staging' / 'demo3-rx-lens-catalog.sql').read_bytes())

        print('b. demo4')
        tmp = Path(tempfile.mkdtemp(prefix='ipoms-demo4-'))
        pool = b.sh(['docker', 'exec', b.C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4', '-N', 'ipoms',
                     '-e', "SELECT lp.daisy_code, lt.code, ri.name, c.has_ar_coat, lp.retail_price_pair FROM lens_product lp "
                     "JOIN lens_type lt ON lt.id=lp.lens_type_id JOIN refractive_index ri ON ri.id=lp.refractive_index_id "
                     "JOIN coating c ON c.id=lp.coating_id WHERE lp.status='ACTIVE' AND lp.retail_price_pair IS NOT NULL "
                     "ORDER BY lp.daisy_code"])
        (tmp / 'lens-pool.tsv').write_text(pool.replace('\r', ''), encoding='utf8')
        b.sh([sys.executable, str(b.DB / 'tools' / 'dashboard_demo_generator.py'), str(tmp / 'lens-pool.tsv'),
              str(tmp / 'dashboard.sql')])
        blank_catalog_from_excel.main(str(WORKBOOK), str(tmp / 'blanks.sql'))
        names = (b.ROOT / 'docker' / 'init-db' / '13-vietnamese-seed-names.sql').read_text(encoding='utf8')
        names = '\n'.join(l for l in names.splitlines() if not l.startswith('USE '))
        (tmp / 'names.sql').write_text(names, encoding='utf8')
        write_demo4(names, (tmp / 'dashboard.sql').read_text(encoding='utf8'), (tmp / 'blanks.sql').read_text(encoding='utf8'))
        load(OUT.read_bytes())

        print('c. check against ipoms-schema-full.sql + ipoms-data-demo.sql')
        b.mysql(sql='DROP DATABASE IF EXISTS ipoms_check', db=None)
        schema = (b.DB / 'ipoms-schema-full.sql').read_text(encoding='utf8').replace('`ipoms`', '`ipoms_check`')
        load(schema.encode('utf8'), db=None)
        load((b.DB / 'ipoms-data-demo.sql').read_bytes(), db='ipoms_check')
        skip = ['code_sequence'] + BLANK_TABLES
        got, want = inserts('ipoms', ignore=skip), inserts('ipoms_check', ignore=skip)
        # Rows of the old file set carry the time that set was built (28/11) where the current set has BUILD_TIME;
        # only those build stamps may differ.
        stamp = re.compile(r"'(2026-11-2[89] \d\d:\d\d:\d\d|" + b.BUILD_TIME + r")'")
        if got != want:
            only = lambda rows, other: sorted(set(rows) - set(other))
            g, w = [stamp.sub("'T'", r) for r in only(got, want)], [stamp.sub("'T'", r) for r in only(want, got)]
            if sorted(g) != sorted(w):
                diff = sorted(set(g) ^ set(w))
                tables = Counter(re.match(r'INSERT INTO `(\w+)`', r).group(1) for r in diff)
                raise SystemExit(f'{len(diff)} rows differ beyond build stamps {dict(tables)}, first:\n' + '\n'.join(diff[:6]))
            print(f'   {len(g)} rows of the old file set differ only by their build time stamp')
        # Blank tables: the current demo rows must be there unchanged, plus the workbook import.
        old = {stamp.sub("'T'", r) for r in inserts('ipoms_check', *BLANK_TABLES)}
        new = {stamp.sub("'T'", r) for r in inserts('ipoms', *BLANK_TABLES)}
        if not old <= new:
            raise SystemExit(f'blank tables lost rows: {sorted(old - new)[:6]}')
        print(f'OK: {len(got)} rows equal to ipoms-data-demo.sql, +{len(new - old)} rows of the blank import')
        load((tmp / 'names.sql').read_bytes())                    # parts 1 and 3 again: nothing changes
        load((tmp / 'blanks.sql').read_bytes())
        if inserts('ipoms', 'defect_group', 'defect_code', 'production_step') != \
                inserts('ipoms_check', 'defect_group', 'defect_code', 'production_step'):
            raise SystemExit('a second run of the seed names changed them')
        if {stamp.sub("'T'", r) for r in inserts('ipoms', *BLANK_TABLES)} != new:
            raise SystemExit('a second run of the blank part changed the blank tables')
    finally:
        b.sh(['docker', 'rm', '-f', b.C], check=False)


def write_demo4(names, dashboard, blanks):
    header = """-- =====================================================================================
-- IPOMS – DEMO 4: NÂNG DB CỦA THÀNH VIÊN LÊN BỘ DỮ LIỆU DEMO HIỆN TẠI + DỮ LIỆU PHÔI
-- Sinh bởi    : python docs/db/tools/build_demo4.py (đừng sửa tay; sửa nguồn rồi chạy lại)
-- Chạy trên   : DB đã dựng bằng bộ file cũ: ipoms-schema-full.sql + ipoms-data-demo.sql (bản Review 1.1, trước 30/11/2026)
--               + ipoms-data-demo2.sql + ipoms-data-demo3.sql. KHÔNG chạy sau bộ 2 file mới (đã có phần 1–2).
-- Nội dung    : 1. Tên tiếng Việt cho nhóm lỗi, mã lỗi, công đoạn (docker/init-db/13; chạy lại không đổi gì).
--               2. Dữ liệu dashboard / thống kê: 3 đại lý + chi nhánh, 4 worker, QC02, 15 phôi demo, 50 đơn RX 08–11/2026
--                  đủ trạng thái, JOB / công đoạn / QC / lỗi / làm lại, giao hàng, bảo hành, phiếu thanh toán, công nợ.
--                  Giống hệt phần tương ứng trong ipoms-data-demo.sql. CHỈ CHẠY MỘT LẦN (lần 2 lỗi trùng username).
--               3. Phôi từ docs/db/TRA CUU TRONG RX VA PHOI.xlsx.xlsm: 1 phiên bản nhập BLANK mới (hiện hành), danh sách phôi
--                  và bảng tròng -> phôi (chạy lại không đổi gì).
-- Đăng nhập   : dealer_hcm, branch_hcm1, branch_hcm2, dealer_dn, branch_dn1, dealer_hp dùng chung mật khẩu với 'dealer';
--               worker W02–W05 dùng PIN của 'worker'. File không chứa mật khẩu.
-- Mã đơn      : đơn mới dùng mã 2608-…, 2609-…, 2610-… và 2611-101 trở lên; DB đã có đơn tự tạo trùng mã đó sẽ báo lỗi.
-- Chỉ dùng    : DB dev / staging / demo. KHÔNG nạp vào production. Sao lưu DB trước khi chạy.
-- Cách nạp    : mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo4.sql
-- =====================================================================================

SET NAMES utf8mb4;
SET time_zone = '+07:00';
-- Đồng hồ phiên như lúc sinh ipoms-data-demo.sql, để NOW() / giá trị mặc định trùng bộ demo; trả lại ở cuối file.
SET timestamp = UNIX_TIMESTAMP('""" + b.BUILD_TIME + """');

-- ================================================================ 1. Vietnamese seed names (docker/init-db/13)
"""
    footer = "\nSET timestamp = DEFAULT;\n"
    OUT.write_text(header + names.strip() + '\n\n-- ================================================================ 2. dashboard demo\n'
                   + dashboard.strip() + '\n\n-- ================================================================ 3. blanks\n'
                   + 'START TRANSACTION;\n' + blanks.strip() + '\nCOMMIT;\n' + footer, encoding='utf8', newline='\n')


if __name__ == '__main__':
    main()
