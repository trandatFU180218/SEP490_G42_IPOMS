import { useTranslation } from 'react-i18next'
import { BrandLogo } from './BrandLogo'

/** Product identity with the original Zenoptic brand asset. */
export function AuthBrand({ compact = false }: { compact?: boolean }) {
  const { t } = useTranslation('auth')
  return <div className="flex min-w-0 items-center gap-3">
    <BrandLogo brand="zenoptic" className={compact ? "w-[72px] shrink-0 sm:w-20" : "w-24 shrink-0 sm:w-28"} />
    <div className="min-w-0 border-l border-brand/20 pl-3">
      <p className="font-heading text-base font-semibold leading-6 tracking-[-0.03em]">IPOMS</p>
      {!compact && <p className="mt-0.5 text-[10px] leading-4 text-muted-foreground">{t('brandDescription')}</p>}
    </div>
  </div>
}
