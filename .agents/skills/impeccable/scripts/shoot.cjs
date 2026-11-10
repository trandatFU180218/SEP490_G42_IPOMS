#!/usr/bin/env node
/*
 * Screenshots IPOMS screens per role on the mock dev server, so a design review looks at the real UI.
 *
 *   node shoot.cjs <outDir> <account>:<path>[@<width>] ...
 *   node shoot.cjs ./out lablead:/production cs:/warranties@390 public:/login
 *
 * - <account> is a username in frontend/src/data/mock-data.json (admin, director, accountant, sales, cs,
 *   lablead, qc, worker, worker2, dealer, branch) or `public` for a signed-out visit.
 * - Width defaults to 1440; use 390 for a phone. Pages are captured full height.
 * - Needs the mock server (`npm run dev:mock`) at BASE_URL (default http://localhost:5173)
 *   and puppeteer-core resolvable from the current directory (install it in a temp folder, not in the project).
 * - CHROME_PATH overrides the browser (default: Chrome, then Edge on Windows).
 * - Signs in by writing the mock session to localStorage (same keys as services/tokenStorage.ts in mock mode).
 */
const fs = require('node:fs')
const path = require('node:path')

const puppeteer = require(require.resolve('puppeteer-core', { paths: [process.cwd()] }))
const BASE_URL = process.env.BASE_URL ?? 'http://localhost:5173'
const DATA = path.resolve(__dirname, '../../../../frontend/src/data/mock-data.json')
const CHROME = process.env.CHROME_PATH ?? [
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  '/usr/bin/google-chrome',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
].find(candidate => fs.existsSync(candidate))

const [outDir, ...shots] = process.argv.slice(2)
if (!outDir || shots.length === 0) {
  console.error('Usage: node shoot.cjs <outDir> <account>:<path>[@<width>] ...')
  process.exit(1)
}
const accounts = JSON.parse(fs.readFileSync(DATA, 'utf8')).accounts
fs.mkdirSync(outDir, { recursive: true })

;(async () => {
  const browser = await puppeteer.launch({ executablePath: CHROME, headless: true })
  for (const [index, spec] of shots.entries()) {
    const match = /^([^:]+):([^@]+)(?:@(\d+))?$/.exec(spec)
    if (!match) { console.error(`Skip "${spec}": expected <account>:<path>[@<width>]`); continue }
    const [, username, route, widthText] = match
    const width = Number(widthText ?? 1440)
    const page = await browser.newPage()
    await page.setViewport({ width, height: width < 600 ? 844 : 900 })
    await page.goto(`${BASE_URL}/__seed`, { waitUntil: 'domcontentloaded' })
    await page.evaluate(() => localStorage.clear())
    if (username !== 'public') {
      const account = accounts.find(item => item.username === username)
      if (!account) { console.error(`Skip "${spec}": unknown account`); await page.close(); continue }
      const expiresAt = Date.now() + 8 * 3600_000
      await page.evaluate((a, exp) => {
        localStorage.setItem('ipoms.mock.accessToken', `mock.${a.id}.${exp}`)
        localStorage.setItem('ipoms.mock.accessTokenExpiresAt', String(exp))
        localStorage.setItem('ipoms.mock.authUser', JSON.stringify({
          id: a.id, username: a.username, fullName: a.fullName, roles: a.roles,
          dealerId: a.dealerId, branchId: a.branchId, employeeId: a.employeeId,
        }))
      }, account, expiresAt)
    }
    await page.goto(BASE_URL + route, { waitUntil: 'networkidle0' })
    await new Promise(resolve => setTimeout(resolve, 1000))
    const file = path.join(outDir, `${String(index).padStart(2, '0')}-${username}${route.replace(/[/?=&]/g, '_')}-${width}.png`)
    await page.screenshot({ path: file, fullPage: true })
    console.log(`${file}  (${page.url()})`)
    await page.close()
  }
  await browser.close()
})().catch(error => { console.error(error); process.exit(1) })
