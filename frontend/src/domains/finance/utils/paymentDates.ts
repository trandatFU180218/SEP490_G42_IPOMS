import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'

const pad = (value: number) => String(value).padStart(2, '0')

/** GBR-SL-18 / GBR-DE-08: default range = created date in the current month (Vietnam time), as yyyy-MM-dd. */
export function currentMonthRange(): { from: string; to: string } {
  const [year, month] = getVietnamToday().split('-').map(Number)
  const last = new Date(year, month, 0).getDate()
  return { from: `${year}-${pad(month)}-01`, to: `${year}-${pad(month)}-${pad(last)}` }
}

/** Today in Vietnam time (yyyy-MM-dd): default transfer date and its upper limit (GBR-SL-21). */
export const vietnamToday = getVietnamToday
