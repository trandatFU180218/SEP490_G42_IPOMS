export const PALETTES = [
  { id: 'cobalt', name: 'Cobalt Ice', base: '#F3F6FC', primary: '#173B70', highlight: '#60A5FA', link: '#235BC0' },
  { id: 'ocean', name: 'Ocean', base: '#F0F4F8', primary: '#0A2540', highlight: '#00D2FF', link: '#2563EB' },
  { id: 'forest', name: 'Forest', base: '#F4F7F6', primary: '#1B3B36', highlight: '#2BE6A3', link: '#21695B' },
  { id: 'graphite', name: 'Graphite', base: '#F4F5F7', primary: '#181E29', highlight: '#A3E635', link: '#465B77' },
  { id: 'teal', name: 'Teal Mist', base: '#F1F7F7', primary: '#164E52', highlight: '#22D3C5', link: '#176F76' },
  { id: 'sage', name: 'Sage & Amber', base: '#F0F3EF', primary: '#233831', highlight: '#FF9F29', link: '#32664C' },
  { id: 'indigo', name: 'Indigo Silver', base: '#F4F5FA', primary: '#30365B', highlight: '#A5B4FC', link: '#505AA0' },
] as const
export type PaletteId = typeof PALETTES[number]['id']
export const DEFAULT_PALETTE: PaletteId = 'cobalt'
export function isPaletteId(value: unknown): value is PaletteId {
  return PALETTES.some(palette => palette.id === value)
}

function mix(first: string, second: string, weight: number) {
  const channels = [1, 3, 5].map(offset => Math.round(
    parseInt(first.slice(offset, offset + 2), 16) * (1 - weight) + parseInt(second.slice(offset, offset + 2), 16) * weight,
  ).toString(16).padStart(2, '0'))
  return '#' + channels.join('')
}

/** Derive surfaces and readable supporting colours; semantic status colours stay fixed. */
export function paletteTokens(id: PaletteId): Record<string, string> {
  const palette = PALETTES.find(item => item.id === id) ?? PALETTES.find(item => item.id === DEFAULT_PALETTE)!
  const { base, primary, highlight, link } = palette
  const soft = mix(base, primary, .09)
  const muted = mix(primary, base, .12)
  const border = mix(base, primary, .18)
  const tokens: Record<string, string> = {
    brand: primary, highlight, ink: primary, background: base, foreground: primary,
    surface: mix(base, '#FFFFFF', .55), 'surface-foreground': primary,
    ice: soft, 'cyan-soft': mix(base, highlight, .14), steel: mix(primary, base, .36),
    'surface-secondary': soft, 'surface-secondary-foreground': primary,
    'surface-tertiary': mix(base, primary, .12), 'surface-tertiary-foreground': primary,
    overlay: base, 'overlay-foreground': primary, accent: primary, 'accent-foreground': '#FFFFFF',
    'accent-hover': mix(primary, '#FFFFFF', .08), 'accent-soft': soft, 'accent-soft-foreground': primary,
    default: soft, 'default-foreground': primary, muted,
    'field-background': base, 'field-foreground': primary, 'field-placeholder': muted,
    'field-border': border, 'field-border-active': primary, 'field-border-focus': primary,
    'field-border-hover': mix(base, primary, .42), 'field-focus': base,
    border, separator: border, focus: primary, link, neutral: border,
    secondary: soft, 'secondary-foreground': primary, 'muted-foreground': muted, input: border,
    'primary-foreground': '#FFFFFF',
    sidebar: primary, 'sidebar-foreground': '#FFFFFF',
    'sidebar-muted': mix(primary, '#FFFFFF', .76),
    'sidebar-border': mix(primary, '#FFFFFF', .22),
    'sidebar-accent': mix(primary, '#FFFFFF', .08),
    'sidebar-selected': mix(primary, highlight, .12),

  }
  // Preserve the original Ocean option.
  if (id === 'ocean') Object.assign(tokens, {
    surface: '#F8FAFC', ice: '#E2EEF7', 'cyan-soft': '#DDF7FC', steel: '#58738D',
    'surface-secondary': '#E2EEF7', 'surface-tertiary': '#DCE7F0', 'accent-hover': '#163B5D',
    'accent-soft': '#DCE7F0', default: '#DCE7F0', muted: '#4A627A',
    'field-placeholder': '#4A627A', 'field-border': '#CCD8E4', 'field-border-hover': '#91A9BF',
    border: '#C5D3E0', separator: '#C5D3E0', neutral: '#CCD8E4', secondary: '#DCE7F0',
    'muted-foreground': '#4A627A', input: '#CCD8E4',
  })
  return tokens
}
