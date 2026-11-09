import { useId } from 'react'
import { useTranslation } from 'react-i18next'

/** Use the original PNGs. The viewBox trims only their surrounding blank margins. */
export function BrandLogo({ brand, className = '', onDark = false, removeWhite = false, withoutSlogan = false }: { brand: 'zenoptic' | 'vnoptictech'; className?: string; onDark?: boolean; removeWhite?: boolean; withoutSlogan?: boolean }) {
  const zenoptic = brand === 'zenoptic'
  const matteId = useId().replaceAll(':', '')
  return <svg overflow="hidden" viewBox={zenoptic ? withoutSlogan ? '145 60 215 172' : '60 50 400 225' : '10 8 212 94'} role="img"
    aria-label={zenoptic ? 'ZENOPTIC' : 'VNOPTICTECH'} className={`block ${removeWhite ? '' : onDark ? 'grayscale invert mix-blend-screen' : 'mix-blend-multiply'} ${className}`}>
    {removeWhite && <defs><filter id={matteId} colorInterpolationFilters="sRGB"><feColorMatrix type="matrix" values="1 0 0 0 0  0 1 0 0 0  0 0 1 0 0  -1 0 0 1 0" /></filter></defs>}
    <g filter={removeWhite ? `url(#${matteId})` : undefined}>
      <image href={`/Image/${brand}.png`} width={zenoptic ? 521 : 233} height={zenoptic ? 340 : 106} />
    </g>
  </svg>
}

export function ManufacturerBrand({ compact = false, size = 'md', onDark = false }: { compact?: boolean; size?: 'sm' | 'md'; onDark?: boolean }) {
  const { t } = useTranslation('auth')
  return <div className={`flex items-center gap-4 ${compact ? 'flex-col items-start gap-2' : ''}`}>
    <span className={`text-[11px] ${onDark ? 'text-sidebar-foreground/75' : 'text-muted-foreground'}`}>{t('design.producedBy')}</span>
    <BrandLogo brand="vnoptictech" onDark={onDark} className={size === 'sm' ? 'w-24' : compact ? 'w-28' : 'w-32'} />
  </div>
}
