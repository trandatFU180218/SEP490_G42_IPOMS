const isoDateFormatter = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' })

/** Today in the factory time zone as "YYYY-MM-DD", comparable with LocalDate strings from the backend. */
export function todayIso(): string {
  return isoDateFormatter.format(new Date())
}

export function isOverdue(date: string | null): boolean {
  return !!date && date.slice(0, 10) < todayIso()
}
