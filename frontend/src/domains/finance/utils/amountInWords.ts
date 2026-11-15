/**
 * Amount in words for payment screens (UC-DE-10: "Amount and amount in words"). VND has no decimals (GBR-CM-22), so only
 * whole numbers up to 999 999 999 999 999 are read; anything else returns ''.
 */
const VI_DIGITS = ['không', 'một', 'hai', 'ba', 'bốn', 'năm', 'sáu', 'bảy', 'tám', 'chín']
const VI_UNITS = ['', ' nghìn', ' triệu', ' tỷ', ' nghìn tỷ']

/** Reads 0-999 in Vietnamese; `full` = a higher group exists, so leading zeros are read ("không trăm linh năm"). */
function viTriple(value: number, full: boolean): string {
  const hundred = Math.floor(value / 100), ten = Math.floor((value % 100) / 10), unit = value % 10
  const parts: string[] = []
  if (hundred > 0 || full) parts.push(`${VI_DIGITS[hundred]} trăm`)
  if (ten === 0 && unit > 0 && (hundred > 0 || full)) parts.push('linh')
  if (ten === 1) parts.push('mười')
  else if (ten > 1) parts.push(`${VI_DIGITS[ten]} mươi`)
  if (unit > 0) {
    if (unit === 1 && ten > 1) parts.push('mốt')
    else if (unit === 5 && ten > 0) parts.push('lăm')
    else if (unit === 4 && ten > 1) parts.push('tư')
    else parts.push(VI_DIGITS[unit])
  }
  return parts.join(' ')
}

function vi(amount: number): string {
  if (amount === 0) return 'Không đồng'
  const groups: number[] = []
  for (let rest = amount; rest > 0; rest = Math.floor(rest / 1000)) groups.push(rest % 1000)
  const words = groups.map((group, index) => ({ group, index })).reverse()
    .filter(({ group }) => group > 0)
    .map(({ group, index }) => viTriple(group, index < groups.length - 1) + VI_UNITS[index])
  const text = words.join(' ').replace(/\s+/g, ' ').trim()
  return `${text.charAt(0).toUpperCase()}${text.slice(1)} đồng`
}

const EN_SMALL = ['zero', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten', 'eleven', 'twelve', 'thirteen',
  'fourteen', 'fifteen', 'sixteen', 'seventeen', 'eighteen', 'nineteen']
const EN_TENS = ['', '', 'twenty', 'thirty', 'forty', 'fifty', 'sixty', 'seventy', 'eighty', 'ninety']
const EN_UNITS = ['', ' thousand', ' million', ' billion', ' trillion']

function enTriple(value: number): string {
  const hundred = Math.floor(value / 100), rest = value % 100
  const parts: string[] = []
  if (hundred) parts.push(`${EN_SMALL[hundred]} hundred`)
  if (rest) parts.push(rest < 20 ? EN_SMALL[rest] : `${EN_TENS[Math.floor(rest / 10)]}${rest % 10 ? `-${EN_SMALL[rest % 10]}` : ''}`)
  return parts.join(' and ')
}

function en(amount: number): string {
  if (amount === 0) return 'Zero dong'
  const groups: number[] = []
  for (let rest = amount; rest > 0; rest = Math.floor(rest / 1000)) groups.push(rest % 1000)
  const text = groups.map((group, index) => group ? enTriple(group) + EN_UNITS[index] : '').reverse().filter(Boolean).join(' ')
  return `${text.charAt(0).toUpperCase()}${text.slice(1)} dong`
}

export function amountInWords(amount: number, language: string): string {
  if (!Number.isInteger(amount) || amount < 0 || amount > 999_999_999_999_999) return ''
  return language === 'en' ? en(amount) : vi(amount)
}
