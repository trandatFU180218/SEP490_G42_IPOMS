/** "Nguyễn Văn Đức" -> "Nguyen Van Duc" */
export function removeVietnameseAccents(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
}

/** Case- and accent-insensitive contains, for client-side filtering. */
export function includesIgnoreAccents(text: string, keyword: string): boolean {
  const normalize = (s: string) => removeVietnameseAccents(s).toLowerCase()
  return normalize(text).includes(normalize(keyword.trim()))
}

export function truncate(value: string, maxLength: number): string {
  return value.length <= maxLength ? value : `${value.slice(0, maxLength - 1)}…`
}

/** "Nguyễn Văn Đức" -> "NĐ" (avatar initials) */
export function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean)
  if (parts.length === 0) return ''
  const first = parts[0][0]
  const last = parts.length > 1 ? parts[parts.length - 1][0] : ''
  return (first + last).toUpperCase()
}
