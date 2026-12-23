"""Rebuild docs/db/ipoms-schema-full.sql (fixed catalogue rows) and docs/db/ipoms-data-demo.sql from the real scripts.

Usage (repo root, Docker running):  python docs/db/tools/build_demo_data.py

Steps, all on a disposable MySQL 8.4 container (removed at the end):
  1. docker/init-db/01..12
  2. docs/db/staging/review-1.1-demo.sql (Review 1.1 orders; it checks the English step names of init-db 12, so it runs before 13)
  3. docker/init-db/13.. (13: Vietnamese names of defect groups / codes / steps; 14..21: later migrations, 21 fills the
     standard minutes of the steps)
  4. docs/db/staging/demo2-service-rules.sql, docs/db/staging/demo3-rx-lens-catalog.sql (services, 3.844 RX lenses),
     then the data part of docs/db/ipoms-data-demo7.sql (service catalogue, photochromic colours and rules; its schema
     part is already done by init-db 20)
  5. tools/dashboard_demo_generator.py (50 orders Aug-Nov 2026 for the dashboards and statistics), then
     docs/db/staging/demo4-blank-catalog.sql (blank list + lens -> blank conversions, made by blank_catalog_from_excel.py;
     after the generator so the ids of its demo blanks stay the same as in ipoms-data-demo4.sql)
  5b. rows added after the migrations get what the migrations give older rows: init-db 17 again (std_minutes_applied of
     completed runs from the step minutes; is_flagged unchanged) and lab_disposition.eye from its defect report.
  6. dump: the fixed catalogue rows of defect_group, defect_code, production_step go into ipoms-schema-full.sql;
     every other row goes into ipoms-data-demo.sql (code_sequence as REPLACE so new codes skip the demo codes)
  7. check: a fresh schema from ipoms-schema-full.sql + ipoms-data-demo.sql must equal the built DB.
"""
import re
import subprocess
import sys
import tempfile
import time
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DB = ROOT / 'docs' / 'db'
C = 'ipoms-demo-build'
FIXED = ['code_sequence', 'defect_code', 'defect_group', 'order_status', 'production_stage', 'production_step',
         'reason_category', 'role']
RENAMED = ['defect_group', 'defect_code', 'production_step']   # changed by init-db 13
# Session clock of every build statement, so NOW() / CURRENT_TIMESTAMP and the daily code periods are the same on
# every rebuild and the dumps only change when the sources change. The demo "today" of the generator is 09:00.
BUILD_TIME = '2026-11-30 08:00:00'
CLOCK = f"SET timestamp = UNIX_TIMESTAMP('{BUILD_TIME}')"
DUMP = ['--no-create-info', '--skip-triggers', '--complete-insert', '--skip-extended-insert', '--skip-comments',
        '--skip-add-locks', '--skip-disable-keys', '--no-tablespaces', '--set-gtid-purged=OFF', '--skip-tz-utc',
        '--default-character-set=utf8mb4']


def sh(args, stdin=None, check=True):
    res = subprocess.run(args, input=stdin, capture_output=True)
    err = res.stderr.decode('utf8', 'replace').replace('mysql: [Warning] Using a password on the command line interface can be insecure.', '').strip()
    err = '\n'.join(l for l in err.splitlines() if 'Using a password' not in l)
    if check and (res.returncode or 'ERROR' in err):
        raise SystemExit(f"failed: {' '.join(map(str, args[:6]))}\n{err}")
    return res.stdout.decode('utf8')


def mysql(sql_file=None, db='ipoms', sql=None, extra=()):
    args = ['docker', 'exec', '-i', C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4',
            '--init-command', CLOCK, *extra]
    if db:
        args.append(db)
    if sql:
        args += ['-e', sql]
    print('  >>', sql_file.name if sql_file else sql[:60])
    return sh(args, stdin=sql_file.read_bytes() if sql_file else None)


def dump(*args):
    return sh(['docker', 'exec', C, 'mysqldump', '-uroot', '-ptmp', *DUMP, *args])


def counts(db):
    sql = (f"SET SESSION group_concat_max_len=1000000; SELECT group_concat(concat('select ''',table_name,''' t, count(*) n "
           f"from `',table_name,'`') separator ' union all ') INTO @q FROM information_schema.tables WHERE table_schema='{db}' "
           f"AND table_type='BASE TABLE'; PREPARE s FROM @q; EXECUTE s;")
    rows = sh(['docker', 'exec', C, 'mysql', '-uroot', '-ptmp', '-N', db, '-e', sql])
    return sorted(l for l in rows.splitlines() if l and not l.endswith('\t0'))


def main():
    commit = source_commit()   # before this script rewrites ipoms-schema-full.sql
    sh(['docker', 'rm', '-f', C], check=False)
    sh(['docker', 'run', '-d', '--name', C, '-e', 'MYSQL_ROOT_PASSWORD=tmp', '-e', 'TZ=Asia/Ho_Chi_Minh', 'mysql:8.4',
        '--default-time-zone=+07:00', '--character-set-server=utf8mb4', '--collation-server=utf8mb4_0900_ai_ci'])
    try:
        for _ in range(60):
            if subprocess.run(['docker', 'exec', C, 'mysql', '-uroot', '-ptmp', '-e', 'select 1'], capture_output=True).returncode == 0:
                break
            time.sleep(3)
        print('1. init-db 01..12')
        init = ROOT / 'docker' / 'init-db'
        mysql(init / '01-init.sql', db=None)
        for f in sorted(init.glob('*.sql')):
            if '02' <= f.name[:2] <= '12':
                mysql(f)
        print('2. Review 1.1 demo')
        demo = (DB / 'staging' / 'review-1.1-demo.sql').read_bytes()
        sh(['docker', 'exec', '-i', C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4', '--init-command',
            CLOCK + ", @IPOMS_DEMO_ENV = 'STAGING'", 'ipoms'], stdin=demo)
        print('3. init-db 13..')
        for f in sorted(init.glob('*.sql')):
            if f.name[:2] >= '13':
                mysql(f)
        print('4. services + RX catalogue')
        mysql(DB / 'staging' / 'demo2-service-rules.sql')
        mysql(DB / 'staging' / 'demo3-rx-lens-catalog.sql')
        mysql(DB / 'ipoms-data-demo7.sql')
        print('5. dashboard demo')
        pool = sh(['docker', 'exec', C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4', '-N', 'ipoms', '-e',
                   "SELECT lp.daisy_code, lt.code, ri.name, c.has_ar_coat, lp.retail_price_pair FROM lens_product lp "
                   "JOIN lens_type lt ON lt.id=lp.lens_type_id JOIN refractive_index ri ON ri.id=lp.refractive_index_id "
                   "JOIN coating c ON c.id=lp.coating_id WHERE lp.status='ACTIVE' AND lp.retail_price_pair IS NOT NULL "
                   "ORDER BY lp.daisy_code"])
        tmp = Path(tempfile.mkdtemp(prefix='ipoms-demo-'))
        (tmp / 'lens-pool.tsv').write_text(pool.replace('\r', ''), encoding='utf8')
        sh([sys.executable, '-I', str(DB / 'tools' / 'dashboard_demo_generator.py'), str(tmp / 'lens-pool.tsv'),
            str(tmp / 'dashboard-demo.sql')])
        mysql(tmp / 'dashboard-demo.sql')
        mysql(DB / 'staging' / 'demo4-blank-catalog.sql')
        print('5b. migration values for the rows added after the migrations')
        mysql(init / '17-stage-execution-std-minutes-applied.sql')
        mysql(sql="UPDATE lab_disposition ld JOIN defect_report dr ON dr.id = ld.defect_report_id "
                  "SET ld.eye = UPPER(TRIM(dr.eye)) WHERE UPPER(TRIM(dr.eye)) IN ('R', 'L', 'BOTH')")

        print('6. dump')
        renamed = [l for l in dump('ipoms', *RENAMED).splitlines() if l.startswith('INSERT INTO')]
        schema = (DB / 'ipoms-schema-full.sql').read_text(encoding='utf8')
        for table in RENAMED:
            # schema-full keeps the compact form: INSERT INTO `t` VALUES (...);
            rows = [re.sub(r'^INSERT INTO `(\w+)` \([^)]*\) VALUES', r'INSERT INTO `\1` VALUES', r)
                    for r in renamed if r.startswith(f'INSERT INTO `{table}`')]
            old = [l for l in schema.splitlines() if l.startswith(f'INSERT INTO `{table}`')]
            if len(old) != len(rows):
                raise SystemExit(f'{table}: {len(old)} rows in schema-full, {len(rows)} in DB')
            schema = schema.replace('\n'.join(old), '\n'.join(rows))
        
        (DB / 'ipoms-schema-full.sql').write_text(schema, encoding='utf8', newline='\n')

        data = [l for l in dump('ipoms', *[f'--ignore-table=ipoms.{t}' for t in FIXED]).splitlines() if l.startswith('INSERT INTO')]
        seqs = [l for l in dump('--replace', 'ipoms', 'code_sequence').splitlines() if l.startswith('REPLACE INTO')]
        write_demo(data, seqs, commit)

        print('7. check on a fresh schema')
        mysql(sql='DROP DATABASE IF EXISTS ipoms_check', db=None)
        check_schema = schema.replace('`ipoms`', '`ipoms_check`')
        sh(['docker', 'exec', '-i', C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4'],
           stdin=check_schema.encode('utf8'))
        sh(['docker', 'exec', '-i', C, 'mysql', '-uroot', '-ptmp', '--default-character-set=utf8mb4', 'ipoms_check'],
           stdin=(DB / 'ipoms-data-demo.sql').read_bytes())
        built, loaded = counts('ipoms'), counts('ipoms_check')
        if built != loaded:
            raise SystemExit('row counts differ between the built DB and schema-full + data-demo:\n  built only: '
                             f'{sorted(set(built) - set(loaded))}\n  loaded only: {sorted(set(loaded) - set(built))}')
        again = [l for l in dump('ipoms_check', *[f'--ignore-table=ipoms_check.{t}' for t in FIXED]).splitlines()
                 if l.startswith('INSERT INTO')]
        if sorted(again) != sorted(data):
            raise SystemExit('round trip of ipoms-data-demo.sql differs')
        print(f'OK: {len(data)} INSERT + {len(seqs)} REPLACE, round trip identical')
    finally:
        sh(['docker', 'rm', '-f', C], check=False)


def source_commit():
    head = sh(['git', '-C', str(ROOT), 'rev-parse', '--short', 'HEAD']).strip()
    dirty = sh(['git', '-C', str(ROOT), 'status', '--porcelain', '--', 'docker/init-db', 'docs/db/staging', 'docs/db/tools',
                'docs/db/ipoms-schema-full.sql', 'docs/db/ipoms-data-demo7.sql']).strip()
    return head + (' (có thay đổi chưa commit trong nguồn)' if dirty else '')


def write_demo(rows, seqs, commit):
    per_table = Counter(re.match(r'INSERT INTO `(\w+)`', l).group(1) for l in rows)
    listing = '\n'.join(f'--   {t:<28} {n:>5}' for t, n in sorted(per_table.items()))
    header = f"""-- =====================================================================================
-- IPOMS – DỮ LIỆU DEMO ĐẦY ĐỦ – chạy SAU ipoms-schema-full.sql (2 file là đủ dựng DB demo)
-- Sinh bởi    : python docs/db/tools/build_demo_data.py (đừng sửa tay; sửa nguồn rồi chạy lại)
-- Từ commit   : {commit}, lệnh: python docs/db/tools/build_demo_data.py
-- Nguồn       : docker/init-db/01..21, docs/db/staging/review-1.1-demo.sql,
--               docs/db/staging/demo2-service-rules.sql, docs/db/staging/demo3-rx-lens-catalog.sql,
--               phần dữ liệu của docs/db/ipoms-data-demo7.sql (dịch vụ, màu đổi màu, luật dịch vụ),
--               docs/db/tools/dashboard_demo_generator.py (seed cố định), docs/db/staging/demo4-blank-catalog.sql
-- Schema      : nạp vào ipoms-schema-full.sql cùng commit là đủ, KHÔNG chạy thêm migration nào. Dữ liệu cũ:
--               stage_execution.eye = BOTH, lab_disposition_id = NULL; lab_disposition.eye theo mắt của báo cáo lỗi;
--               std_minutes_applied của các lần đã hoàn thành theo phút của bước (init-db 21); is_flagged giữ nguyên.
-- Nội dung    : 10 tài khoản role mẫu, 4 đại lý / 4 chi nhánh, 5 worker + 2 QC, danh mục 3.844 tròng RX và luật dịch vụ,
--               63 đơn RX (13 đơn Review 1.1 + 50 đơn 08–11/2026) đủ trạng thái, JOB / công đoạn / QC / lỗi / làm lại,
--               giao hàng, phiếu và yêu cầu bảo hành, phiếu thanh toán + phân bổ công nợ (có đơn quá hạn),
--               danh mục phôi từ file Excel tra cứu tròng RX và phôi (870 phôi, tròng -> phôi cho 1.557 tròng RX).
--               Đủ số liệu cho Dashboard Director, Thống kê sản xuất, Thống kê worker, Công nợ / thanh toán.
-- Đăng nhập   : tài khoản mới (dealer_hcm, branch_hcm1, …) dùng chung mật khẩu với tài khoản 'dealer'; worker mới dùng
--               PIN của 'worker'. File không chứa mật khẩu, chỉ có hash BCrypt có sẵn trong docker/init-db/01-init.sql.
-- Chỉ dùng    : DB dev / staging / demo. KHÔNG nạp vào production.
-- Không gồm   : 8 bảng danh mục cố định đã có trong ipoms-schema-full.sql; code_sequence được thay toàn bộ ở cuối file.
-- Cách nạp    : mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo.sql
-- Số dòng ({len(rows)} INSERT, {len(seqs)} REPLACE code_sequence):
{listing}
-- =====================================================================================

SET NAMES utf8mb4;
SET time_zone = '+07:00';
SET FOREIGN_KEY_CHECKS = 0;
SET UNIQUE_CHECKS = 0;
START TRANSACTION;

"""
    footer = "\nCOMMIT;\nSET UNIQUE_CHECKS = 1;\nSET FOREIGN_KEY_CHECKS = 1;\n"
    body = ('\n'.join(rows) + '\n\n-- Bộ đếm mã sau khi nạp demo: thay toàn bộ dòng của ipoms-schema-full.sql\n'
            '-- (bộ đếm theo ngày AR / HC ở đó mang ngày sinh file schema).\nDELETE FROM code_sequence;\n'
            + '\n'.join(seqs) + '\n')
    (DB / 'ipoms-data-demo.sql').write_text(header + body + footer, encoding='utf8', newline='\n')


if __name__ == '__main__':
    main()
