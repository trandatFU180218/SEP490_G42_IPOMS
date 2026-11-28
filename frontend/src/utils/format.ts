import { parseFactoryDateTime } from '@/constants/dateRules'
const LOCALE = 'vi-VN'
const TIME_ZONE = 'Asia/Ho_Chi_Minh'

const dateFormatter = new Intl.DateTimeFormat(LOCALE, {
  timeZone: TIME_ZONE,
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
})

const dateTimeFormatter = new Intl.DateTimeFormat(LOCALE, {
  timeZone: TIME_ZONE,
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
})

const timeFormatter = new Intl.DateTimeFormat(LOCALE, {
  timeZone: TIME_ZONE,
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})

const currencyFormatter = new Intl.NumberFormat(LOCALE, {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
})

const numberFormatter = new Intl.NumberFormat(LOCALE)

function toDate(value: string | number | Date | null | undefined): Date | null {
  if (value === null || value === undefined || value === '') return null
  // DB V11 DATETIME has no zone and is Vietnam time (constants/dateRules.ts).
  const date = parseFactoryDateTime(value)
  return Number.isNaN(date.getTime()) ? null : date
}

/** "2026-10-19T08:30:00" -> "19/10/2026" */
export function formatDate(value: string | number | Date | null | undefined, fallback = '-'): string {
  const date = toDate(value)
  return date ? dateFormatter.format(date) : fallback
}

/** "2026-10-19T08:30:00" -> "19/10/2026, 08:30" */
export function formatDateTime(value: string | number | Date | null | undefined, fallback = '-'): string {
  const date = toDate(value)
  return date ? dateTimeFormatter.format(date) : fallback
}

/** "2026-10-19T08:30:00" -> "08:30" */
export function formatTime(value: string | number | Date | null | undefined, fallback = '-'): string {
  const date = toDate(value)
  return date ? timeFormatter.format(date) : fallback
}

/** 1250000 -> "1.250.000 ₫" */
export function formatCurrency(value: number | null | undefined, fallback = '-'): string {
  return value === null || value === undefined ? fallback : currencyFormatter.format(value)
}

/** 1250000 -> "1.250.000" */
export function formatNumber(value: number | null | undefined, fallback = '-'): string {
  return value === null || value === undefined ? fallback : numberFormatter.format(value)
}

/** 12.345 -> "12,35%" */
export function formatPercent(value: number | null | undefined, digits = 2, fallback = '-'): string {
  if (value === null || value === undefined) return fallback
  return `${value.toLocaleString(LOCALE, { maximumFractionDigits: digits })}%`
}

/** Lens power, GBR-CM-13: -4.5 -> "-4.50", 1 -> "+1.00", 0 -> "0.00". */
export function formatDiopter(value: number | null | undefined, fallback = '-'): string {
  if (value === null || value === undefined) return fallback
  return `${value > 0 ? '+' : ''}${value.toFixed(2)}`
}
