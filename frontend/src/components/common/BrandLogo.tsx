import { useTranslation } from 'react-i18next'

/** Use the original PNGs. The viewBox trims only their surrounding blank margins. */
export function BrandLogo({ brand, className = '' }: { brand: 'zenoptic' | 'vnoptictech'; className?: string }) {
  const zenoptic = brand === 'zenoptic'
  return <svg viewBox={zenoptic ? '60 50 400 225' : '10 8 212 94'} role="img"
    aria-label={zenoptic ? 'ZENOPTIC' : 'VNOPTICTECH'} className={`block mix-blend-multiply ${className}`}>
    <image href={`/Image/${brand}.png`} width={zenoptic ? 521 : 233} height={zenoptic ? 340 : 106} />
  </svg>
}

export function ManufacturerBrand({ compact = false, size = 'md' }: { compact?: boolean; size?: 'sm' | 'md' }) {
  const { t } = useTranslation('auth')
  return <div className={`flex items-center gap-4 ${compact ? 'flex-col items-start gap-2' : ''}`}>
    <span className="text-[11px] text-muted-foreground">{t('design.producedBy')}</span>
    <BrandLogo brand="vnoptictech" className={size === 'sm' ? 'w-24' : compact ? 'w-28' : 'w-32'} />
  </div>
}
