import { BrandLogo } from './BrandLogo'

/** Logo-only identity for authentication cards. */
export function AuthBrand({ compact = false }: { compact?: boolean }) {
  return <div className="flex min-w-0 justify-center">
    <BrandLogo brand="zenoptic" removeWhite className={compact ? 'w-[72px] shrink-0 sm:w-20' : 'w-24 shrink-0 sm:w-28'} />
  </div>
}