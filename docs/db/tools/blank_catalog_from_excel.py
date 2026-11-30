"""Blank list (FILE-05) and lens -> blank conversions of IPOMS, read from the lookup workbook, as one SQL script.

Usage: python blank_catalog_from_excel.py "<TRA CUU TRONG RX VA PHOI.xlsx.xlsm>" <out.sql>   (needs openpyxl)

Sources in the workbook:
  - sheet 'DS PHÔI'       : the blanks (code, name, Dia, Base, ADD, Brand, Design, index, material, colour, feature).
  - sheet 'DS THÀNH PHẨM' : the finished RX lenses, the same rows as staging/demo3-rx-lens-catalog.sql.
  - sheet 'TRA CỨU TRÒNG RX': two pivot tables filtered by the shared slicers CHIẾT SUẤT, VẬT LIỆU, MÀU SẮC and Tính năng.
    Those four fields are the link between a finished lens and its blanks; the workbook holds no explicit pair list.

Conversion rule (one row per compatible lens / blank pair):
  - same index, material, colour and feature (case and spaces ignored; empty matches empty);
  - lens type SV and FF PRO (free-form progressive, surfaced from a single vision blank) -> blanks without Design (SV);
    BF -> blanks whose Design (FT / RT) equals the lens design.
  Lenses without any compatible blank get no conversion (TK UVCARE, LTN, index 1.70, some colour / feature pairs).

The output runs on a DB that already has the RX catalogue (demo3). Like BlankImportServiceImpl.persistVersion it opens
a new current BLANK import version, then adds the blanks and conversions under that version. Running it again changes
nothing: the version is matched by its file name, blanks and conversions by their unique keys.
"""
import re
import sys
from decimal import Decimal

import openpyxl

FILE_NAME = 'TRA CUU TRONG RX VA PHOI.xlsx.xlsm'
# Index names of the workbook -> refractive_index.name of the DB (same mapping as demo3).
INDEX = {'1.50': '1.50', '1.53': '1.53 Trivex', '1.56': '1.56', '1.60': '1.60 MR-8', '1.60 PMX': '1.60 PMX',
         '1.67': '1.67 MR-7', '1.70': '1.70', '1.74': '1.74 MR-10'}
NO_CODE = {'', 'KO CÓ MÃ', 'CHUA CÓ MÃ', 'CHƯA CÓ MÃ'}


def text(v):
    return '' if v is None else str(v).strip()


def norm(v):
    return text(v).upper() or None


def q(v):
    if v is None:
        return 'NULL'
    if isinstance(v, (int, Decimal)):
        return str(v)
    return "'" + str(v).replace("'", "''") + "'"


def base_of(v):
    """'400' -> 4.00, '50DX' -> 0.50, '00' -> 0.00, '3.50' -> 3.50 (the sheet writes the base in hundredths)."""
    s = text(v)
    if '.' in s:
        return Decimal(s).quantize(Decimal('0.01'))
    digits = re.match(r'\d+', s)
    if not digits:
        raise SystemExit(f'base not readable: {v!r}')
    return (Decimal(digits.group(0)) / 100).quantize(Decimal('0.01'))


def dia_of(v):
    """'70/28' (FT segment 28) -> 70, '75SFX' / '75 EXT' -> 75."""
    digits = re.match(r'\d+', text(v))
    if not digits:
        raise SystemExit(f'dia not readable: {v!r}')
    return int(digits.group(0))


def add_of(v):
    s = text(v)
    return Decimal(s).quantize(Decimal('0.01')) if s else None


def rows(wb, name):
    it = wb[name].iter_rows(values_only=True)
    head = next(it)
    return [dict(zip(head, r)) for r in it if any(c is not None for c in r)]


def main(src, dst):
    wb = openpyxl.load_workbook(src, read_only=True, data_only=True)
    lenses, sheet_blanks = rows(wb, 'DS THÀNH PHẨM'), rows(wb, 'DS PHÔI')

    blanks, seen, dropped, generated = [], set(), 0, 0
    for b in sheet_blanks:
        btype = norm(b['Design']) or 'SV'
        rec = dict(code=text(b['Mã hàng']), brand=text(b['Brand']), index=INDEX[text(b['Chiết suất'])],
                   material=text(b['Vật liệu']).upper(), base=base_of(b['Base']), dia=dia_of(b['Dia']),
                   add=add_of(b['ADD']), type=btype,
                   key=(norm(b['Chiết suất']), norm(b['Vật liệu']), norm(b['MÀU SẮC']),
                        norm(b['LỚP PHỦ/TÍNH NĂNG BỔ SUNG'])))
        if btype != 'SV' and rec['add'] is None:
            raise SystemExit(f'{btype} blank without ADD: {b}')
        ident = tuple(text(b[k]) for k in b if k != 'Mã hàng')   # raw sheet values: '70SFX' and '70' stay apart
        if rec['code'].upper() in NO_CODE:
            if ident in seen:          # the same uncoded row written twice in the sheet
                dropped += 1
                continue
            generated += 1
            rec['code'] = f'PHOI-{generated:04d}'
        seen.add(ident)
        blanks.append(rec)
    codes = [b['code'] for b in blanks]
    if len(set(c.upper() for c in codes)) != len(codes):
        raise SystemExit('duplicate blank code')

    by_key = {}
    for b in blanks:
        by_key.setdefault(b['key'], []).append(b)
    pairs, mapped = [], 0
    for lens in lenses:
        ltype = text(lens['LOẠI TRÒNG']).upper()
        wanted = {'SV': {'SV'}, 'FF PRO': {'SV'}, 'BF': {norm(lens['Design'])}}[ltype]
        key = (norm(lens['CHIẾT SUẤT']), norm(lens['VẬT LIỆU']), norm(lens['MÀU SẮC']), norm(lens['Tính năng']))
        found = [b for b in by_key.get(key, []) if b['type'] in wanted]
        mapped += bool(found)
        pairs += [(text(lens['MÃ PHẦN MỀM DAISY']), b['code']) for b in found]

    brands = sorted({b['brand'] for b in blanks})
    out = [f"""-- ================================================================ blanks (FILE-05) and lens -> blank conversions
-- Generated by docs/db/tools/blank_catalog_from_excel.py from docs/db/{FILE_NAME}.
-- {len(blanks)} blanks ({generated} without a code in the sheet get PHOI-nnnn, {dropped} repeated uncoded rows skipped),
-- {len(pairs)} conversions for {mapped} of {len(lenses)} RX lenses. Lenses without a compatible blank in the sheet get none.
-- Rule: same index + material + colour + feature; SV / FF PRO lenses -> SV blanks, BF lenses -> FT / RT blanks of their design.
-- Opens a new current BLANK import version (as the FILE-05 import does); running it again changes nothing.""",
           "INSERT INTO brand (name) SELECT v.name FROM (" +
           ' UNION ALL '.join(f"SELECT {q(n)} AS name" for n in brands) +
           ") AS v WHERE NOT EXISTS (SELECT 1 FROM brand AS b WHERE b.name = v.name);",
           f"SET @blank_file = {q(FILE_NAME)};",
           "SET @blank_import = (SELECT id FROM catalog_import WHERE import_type = 'BLANK' AND file_name = @blank_file);",
           "UPDATE catalog_import SET is_current = 0 WHERE import_type = 'BLANK' AND is_current = 1 AND @blank_import IS NULL;",
           "INSERT INTO catalog_import (import_type, version_no, file_name, row_count, rows_changed, is_current, imported_by, imported_at)\n"
           f"SELECT 'BLANK', COALESCE(MAX(version_no), 0) + 1, @blank_file, {len(blanks) + len(pairs)}, {len(blanks) + len(pairs)}, 1, 1, NOW()\n"
           "FROM catalog_import WHERE import_type = 'BLANK' HAVING @blank_import IS NULL;",
           "SET @blank_import = (SELECT id FROM catalog_import WHERE import_type = 'BLANK' AND file_name = @blank_file);",
           "",
           "CREATE TEMPORARY TABLE demo4_blank (\n    blank_code VARCHAR(30) PRIMARY KEY, brand_name VARCHAR(100) NOT NULL,\n"
           "    index_name VARCHAR(30) NOT NULL, material_name VARCHAR(100) NOT NULL, base DECIMAL(4,2), dia SMALLINT,\n"
           "    add_power DECIMAL(4,2), blank_type VARCHAR(10) NOT NULL\n) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"]
    for i in range(0, len(blanks), 250):
        out.append("INSERT INTO demo4_blank VALUES\n" + ',\n'.join(
            f"    ({q(b['code'])}, {q(b['brand'])}, {q(b['index'])}, {q(b['material'])}, {b['base']}, {b['dia']}, "
            f"{q(b['add'])}, {q(b['type'])})" for b in blanks[i:i + 250]) + ';')
    out.append("""INSERT INTO blank (catalog_import_id, blank_code, brand_id, refractive_index_id, lens_material_id, base, dia, add_power, blank_type)
SELECT @blank_import, d.blank_code, br.id, ri.id, m.id, d.base, d.dia, d.add_power, d.blank_type
FROM demo4_blank AS d
JOIN brand AS br ON br.name = d.brand_name
JOIN refractive_index AS ri ON ri.name = d.index_name
JOIN lens_material AS m ON m.name = d.material_name
WHERE NOT EXISTS (SELECT 1 FROM blank AS x WHERE x.catalog_import_id = @blank_import AND x.blank_code = d.blank_code)
ORDER BY d.blank_code;""")
    out.append("\nCREATE TEMPORARY TABLE demo4_conversion (\n    daisy_code VARCHAR(30) NOT NULL, blank_code VARCHAR(30) NOT NULL,\n"
               "    PRIMARY KEY (daisy_code, blank_code)\n) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;")
    for i in range(0, len(pairs), 500):
        out.append("INSERT INTO demo4_conversion VALUES\n" + ',\n'.join(
            f"    ({q(d)}, {q(c)})" for d, c in pairs[i:i + 500]) + ';')
    out.append("""INSERT INTO lens_blank_conversion (catalog_import_id, lens_product_id, blank_id)
SELECT @blank_import, lp.id, bl.id
FROM demo4_conversion AS c
JOIN lens_product AS lp ON lp.daisy_code = c.daisy_code
JOIN blank AS bl ON bl.catalog_import_id = @blank_import AND bl.blank_code = c.blank_code
WHERE NOT EXISTS (SELECT 1 FROM lens_blank_conversion AS x
                  WHERE x.catalog_import_id = @blank_import AND x.lens_product_id = lp.id AND x.blank_id = bl.id)
ORDER BY lp.daisy_code, bl.blank_code;
DROP TEMPORARY TABLE demo4_conversion;
DROP TEMPORARY TABLE demo4_blank;""")
    with open(dst, 'w', encoding='utf8', newline='\n') as fh:
        fh.write('\n'.join(out) + '\n')
    print(f'{len(blanks)} blanks ({generated} generated codes, {dropped} skipped), {len(pairs)} conversions, '
          f'{mapped}/{len(lenses)} lenses mapped')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
