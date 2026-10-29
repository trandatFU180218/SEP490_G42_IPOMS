import { Factory } from 'lucide-react'
import { useTranslation } from 'react-i18next'

/** Shared identity for authentication layouts; independent of auth feature implementation. */
export function AuthBrand({ compact = false }: { compact?: boolean }) {
  const { t } = useTranslation('auth')
  return (
    <div className="flex min-w-0 items-center gap-3">
      <span className={`flex size-10 shrink-0 items-center justify-center rounded-lg border ${compact ? 'border-slate-200 bg-white text-primary' : 'border-white/20 bg-white/10 text-white'}`}>
        <Factory size={21} strokeWidth={1.6} aria-hidden="true" />
      </span>
      <div className="min-w-0">
        <p className={`text-sm font-semibold tracking-wide ${compact ? 'text-foreground' : 'text-white'}`}>{t('brand')}</p>
        <p className={`mt-1 max-w-80 text-[10px] leading-relaxed ${compact ? 'text-muted-foreground' : 'text-slate-300'}`}>{t('brandDescription')}</p>
      </div>
    </div>
  )
}
