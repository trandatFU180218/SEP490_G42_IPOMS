import { Button } from '@heroui/react'
import { Check } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { usePalette } from '@/hooks/usePalette'
import { PALETTES } from '@/styles/palettes'

export function PalettePicker() {
  const { t } = useTranslation('profile')
  const { palette, setPalette } = usePalette()
  return <div className="border-b border-border py-8">
    <h3 id="palette-label" className="text-sm">{t('palette')}</h3>
    <p id="palette-help" className="mt-2 max-w-xl text-sm leading-6 text-muted-foreground">{t('paletteHelp')}</p>
    <div role="group" aria-labelledby="palette-label" aria-describedby="palette-help" className="mt-5 grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
      {PALETTES.map(item => <Button key={item.id} variant="outline" aria-pressed={palette === item.id}
        aria-label={item.name} onPress={() => setPalette(item.id)}
        className={`h-auto min-h-24 w-full justify-start gap-4 whitespace-normal px-4 py-4 text-left ${palette === item.id ? 'border-primary bg-cyan-soft ring-1 ring-primary' : 'bg-surface'}`}>
        <span aria-hidden="true" className="flex shrink-0 -space-x-1">{[item.base, item.primary, item.highlight].map(color => <span key={color} className="size-6 rounded-full border border-black/10" style={{ backgroundColor: color }} />)}</span>
        <span className="min-w-0 flex-1"><span className="block text-sm font-semibold">{item.name}</span><span className="mt-1 block text-xs font-normal leading-5 text-muted-foreground">{t(`palettes.${item.id}`)}</span></span>
        {palette === item.id && <span aria-hidden="true" className="flex size-6 shrink-0 items-center justify-center rounded-sm bg-primary text-highlight"><Check size={16} /></span>}
      </Button>)}
    </div>
    <p role="status" aria-live="polite" className="mt-4 text-xs leading-5 text-muted-foreground">{t('paletteSelected', { name: PALETTES.find(item => item.id === palette)?.name })}</p>
  </div>
}
