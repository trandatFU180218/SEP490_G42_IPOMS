// Builds docs/code-map.md from roles/<role>/routes.ts and the status lines of domains/*/api/*.ts (no hand-written list).
// Run: node docs/tools/code-map.cjs (from anywhere; it works from the repository root).
const fs = require('fs'); const path = require('path')
process.chdir(path.resolve(__dirname, '../..'))
const SRC = 'frontend/src'; const OUT = 'docs/code-map.md'
const read = f => fs.readFileSync(f, 'utf8').replace(/\r\n/g, '\n')
const rel = f => '../' + f.replace(/\\/g, '/')
const link = (f, line) => `[${f.replace(/^frontend\/src\//, '')}${line ? ':' + line : ''}](${rel(f)}${line ? '#L' + line : ''})`
const lineOf = (text, index) => text.slice(0, index).split('\n').length

// ROUTES constants
const ROUTES = Object.fromEntries([...read(`${SRC}/constants/routes.ts`).matchAll(/^\s+([A-Z_]+):\s*'([^']+)'/gm)].map(m => [m[1], m[2]]))
// Navigation labels (vi)
const NAV = JSON.parse(fs.readFileSync(`${SRC}/locales/vi/navigation.json`, 'utf8'))
const label = key => key?.split('.').reduce((o, k) => o?.[k], NAV) ?? key
// Shared screen loaders: domains/*/screens.ts
const LOADERS = {}
for (const d of fs.readdirSync(`${SRC}/domains`)) {
  const f = `${SRC}/domains/${d}/screens.ts`; if (!fs.existsSync(f)) continue
  for (const m of read(f).matchAll(/export const (\w+) = \(\) => import\('\.\/(pages|components)\/(\w+)'\)/g)) LOADERS[m[1]] = `${SRC}/domains/${d}/${m[2]}/${m[3]}.tsx`
}
const fileOf = (loadText, roleDir, roleText) => {
  let m = loadText.match(/import\('\.\/(pages|components)\/(\w+)'\)/); if (m) return `${roleDir}/${m[1]}/${m[2]}.tsx`
  m = loadText.match(/import\('@\/([^']+)'\)/); if (m) return `${SRC}/${m[1]}.tsx`
  m = loadText.match(/^\s*(\w+)\s*$/) || loadText.match(/load:\s*(\w+)/); const name = m?.[1]
  if (name && LOADERS[name]) return LOADERS[name]
  if (name) { const local = roleText.match(new RegExp(`const ${name} = \\(\\) => import\\('\\./(pages|components)/(\\w+)'\\)`)); if (local) return `${roleDir}/${local[1]}/${local[2]}.tsx` }
  return null
}
const ROLE_NAMES = { admin: 'System Admin', director: 'Giám đốc', accountant: 'Kế toán', sales: 'Sales', cs: 'CS / Lab', 'lab-lead': 'Trưởng Lab',
  qc: 'QC', worker: 'Công nhân (trạm)', dealer: 'Đại lý / Chi nhánh', common: 'Dùng chung mọi vai trò', public: 'Chưa đăng nhập' }
const ORDER = ['dealer', 'sales', 'cs', 'lab-lead', 'qc', 'worker', 'accountant', 'director', 'admin', 'common', 'public']

const ucIndex = {}
const addUc = (src, entry) => { for (const uc of new Set((src ?? '').match(/\b(UC-[A-Z]{2}-\d{2}|AC-\d{2}|GBR-[A-Z]{2}-\d{2})\b/g) ?? [])) (ucIndex[uc] ??= []).push(entry) }

let md = '# Bản đồ code FE (sinh tự động)\n\n'
md += 'Sinh từ `frontend/src/roles/<vai trò>/routes.ts` và dòng chú thích trên mỗi hàm `frontend/src/domains/<nghiệp vụ>/api/*.ts`. '
md += 'Đừng sửa tay: sửa code rồi chạy `node docs/tools/code-map.cjs`. Bấm vào tên file để mở đúng dòng.\n\n'
md += '## Tìm code nhanh\n\n'
md += '| Hội đồng hỏi | Mở ở đâu |\n|---|---|\n'
md += '| "Màn X nằm ở file nào?" | Mục **Màn hình theo vai trò** bên dưới; nguồn là `roles/<vai trò>/routes.ts` |\n'
md += '| "Gọi API Y ở đâu?" | Mục **API theo nghiệp vụ**; mỗi endpoint đúng một hàm trong `domains/<nghiệp vụ>/api/` |\n'
md += '| "UC / luật Z làm ở đâu?" | Mục **Tra theo mã UC**, hoặc tìm mã (ví dụ `UC-DE-01`, `GBR-CM-19`) trong VS Code (Ctrl+Shift+F) |\n'
md += '| "Gọi API rồi dữ liệu đi đâu?" | `api/` gọi BE → `mappers/` đổi dữ liệu BE sang kiểu FE → `hooks/` (TanStack Query) → `pages/` / `components/` hiển thị |\n\n'
md += 'Thứ tự phụ thuộc (lint kiểm tra): `app → layouts → roles → domains → components, hooks, services, types, utils, constants`. '
md += 'Màn chỉ một vai trò dùng nằm ở `roles/<vai trò>/pages`; màn nhiều vai trò dùng chung nằm ở `domains/<nghiệp vụ>/pages`.\n\n'

md += '## Màn hình theo vai trò\n\n'
let screenCount = 0
for (const role of ORDER) {
  const roleDir = `${SRC}/roles/${role}`; const f = `${roleDir}/routes.ts`; if (!fs.existsSync(f)) continue
  const text = read(f); const starts = [...text.matchAll(/\{\s*path:/g)].map(m => m.index)
  const rows = []
  starts.forEach((start, k) => {
    const chunk = text.slice(start, starts[k + 1] ?? text.length)
    const p = chunk.match(/path:\s*(ROUTES\.(\w+)|'([^']+)')/); const routePath = p?.[2] ? ROUTES[p[2]] ?? p[2] : p?.[3]
    const load = chunk.match(/load:\s*([^,}\n]+(?:\([^)]*\)[^,}\n]*)?)/)?.[1] ?? ''
    const file = fileOf(load, roleDir, text)
    const nav = chunk.match(/labelKey:\s*'([^']+)'/)?.[1]; const title = chunk.match(/titleKey:\s*'([^']+)'/)?.[1]
    const source = chunk.match(/source:\s*'([^']+)'/)?.[1] ?? ''
    const line = lineOf(text, start)
    const name = label(nav ?? title) ?? '-'
    rows.push(`| \`${routePath}\` | ${nav ? '**' + name + '**' : name + ' _(mở từ màn khác)_'} | ${source || '-'} | ${file ? link(file) : load.trim() ? '`' + load.trim().slice(0, 40) + '`' : '_chưa có màn_'} | ${link(f, line)} |`)
    addUc(source, `${ROLE_NAMES[role]}: \`${routePath}\` ${name}`)
    screenCount++
  })
  md += `### ${ROLE_NAMES[role] ?? role} (\`roles/${role}\`)\n\n| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |\n|---|---|---|---|---|\n${rows.join('\n')}\n\n`
}

md += '## API theo nghiệp vụ\n\nTrạng thái lấy từ dòng chú thích: `KHỚP BE`, `BE THIẾU FIELD`, `BE SAI`, `BE-MISSING` (chạy bằng mock).\n\n'
let apiCount = 0
for (const d of fs.readdirSync(`${SRC}/domains`).sort()) {
  const dir = `${SRC}/domains/${d}/api`; if (!fs.existsSync(dir)) continue
  for (const file of fs.readdirSync(dir).filter(x => x.endsWith('.ts')).sort()) {
    const f = `${dir}/${file}`; const lines = read(f).split('\n'); const rows = []
    lines.forEach((l, i) => {
      const m = l.match(/^\s*\/\/\s*(GET|POST|PUT|PATCH|DELETE)\s+(\S+)\s*\|(.*)$/); if (!m) return
      let fn = null, at = i
      for (let j = i + 1; j < Math.min(lines.length, i + 12); j++) {
        if (/^\s*\/\/\s*(GET|POST|PUT|PATCH|DELETE)\s/.test(lines[j])) break
        if (/^\s*(\*|\/\/|\/\*)/.test(lines[j])) continue
        const x = lines[j].match(/^\s+(\w+):\s/) || lines[j].match(/^\s+(\w+),\s*$/) || lines[j].match(/^\s+(?:async\s+)?(\w+)\s*\(/)
          || lines[j].match(/^(?:export\s+)?(?:const|function|async function)\s+(\w+)/)
        if (x && !['if', 'return', 'await', 'for', 'while'].includes(x[1])) { fn = x[1]; at = j; break }
      }
      const parts = m[3].split('|').map(s => s.trim()); const uc = parts.length > 1 ? parts[parts.length - 1] : ''
      const status = (parts[0] ?? '').replace(/\s*\(.*$/, '').trim() || parts[0]
      rows.push(`| ${fn ? `\`${fn}\`` : '-'} | \`${m[1]} ${m[2].replace('/api/v1', '')}\` | ${status} | ${uc || '-'} | ${link(f, at + 1)} |`)
      addUc(uc, `API \`${d}.${fn ?? '?'}\` (${m[1]} ${m[2].replace('/api/v1', '')})`)
      apiCount++
    })
    if (rows.length) md += `### \`${d}\` (${file})\n\n| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |\n|---|---|---|---|---|\n${rows.join('\n')}\n\n`
  }
}

md += '## Tra theo mã UC / luật\n\n| Mã | Màn và API liên quan |\n|---|---|\n'
const key = s => s.replace(/(\d+)/g, n => n.padStart(3, '0'))
for (const uc of Object.keys(ucIndex).sort((a, b) => key(a).localeCompare(key(b)))) md += `| ${uc} | ${[...new Set(ucIndex[uc])].join('<br>')} |\n`
fs.writeFileSync(OUT, md)
console.log(`ok: ${screenCount} màn, ${apiCount} hàm API, ${Object.keys(ucIndex).length} mã UC/luật → ${OUT}`)
