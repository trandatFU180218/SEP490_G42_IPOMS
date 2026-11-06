import { useTranslation } from 'react-i18next'
import { Outlet } from 'react-router'
import { ClipboardList, Factory, ShieldCheck } from 'lucide-react'
import { OpticalVisual } from '@/components/common/OpticalVisual'
import { BrandLogo, ManufacturerBrand } from '@/components/common/BrandLogo'
import { AuthBrand } from '@/components/common/AuthBrand'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'

/** Full-height split layout, with contained forms and no header bar. */
export function AuthLayout() {
  const { t } = useTranslation('auth')
  return (
    <div className="relative grid min-h-svh bg-background text-foreground lg:grid-cols-2">
      <div className="absolute top-2 right-6 z-20 lg:right-12"><LanguageSwitcher /></div>
      <aside className="hidden flex-col bg-secondary px-12 py-10 lg:flex xl:px-16" aria-label={t('design.introduction')}>
        <div className="flex items-center gap-3 border-b border-primary/15 pb-5">
          <div className="flex h-16 w-[84px] shrink-0 flex-col items-center justify-center gap-1.5 px-2 py-2">
            <BrandLogo brand="zenoptic" className="w-12" />
            <div className="flex w-full items-center justify-center gap-1">
              <span className="whitespace-nowrap text-[6px] leading-none text-muted-foreground">{t('design.producedBy')}</span>
              <BrandLogo brand="vnoptictech" className="w-6 shrink-0" />
            </div>
          </div>
          <div className="min-w-0">
            <p className="font-heading text-lg font-semibold tracking-tight">IPOMS</p>
            <p className="mt-1 text-xs text-muted-foreground">{t('design.systemLabel')}</p>
          </div>
        </div>
        <div className="my-auto w-full py-10">
          <p className="mb-5 flex items-center gap-3 text-[10px] font-medium uppercase tracking-[0.18em] text-primary">
            <span className="h-px w-8 bg-primary/40" />{t('design.opticalLabel')}
          </p>
          <h2 className="whitespace-pre-line text-[40px] font-semibold leading-[1.2] tracking-[-0.04em] xl:text-[46px]">{t('design.title')}</h2>
          <p className="mt-5 max-w-[460px] text-sm leading-7 text-muted-foreground">{t('design.description')}</p>
          <div className="mt-8 overflow-hidden rounded-lg border border-background/70 bg-background/35">
            <OpticalVisual />
            <div className="grid grid-cols-3 border-t border-primary/10 bg-background/35 px-5 py-4 text-xs text-primary">
              <span className="flex items-center gap-2"><ClipboardList size={15} aria-hidden="true" />{t('design.orders')}</span>
              <span className="flex items-center justify-center gap-2"><Factory size={15} aria-hidden="true" />{t('design.production')}</span>
              <span className="flex items-center justify-end gap-2"><ShieldCheck size={15} aria-hidden="true" />{t('design.quality')}</span>
            </div>
          </div>
        </div>
        <p className="border-t border-primary/15 pt-5 text-xs text-muted-foreground">{t('design.footer')}</p>
      </aside>
      <main className="flex min-w-0 items-center justify-center px-6 pt-20 pb-10 sm:px-12 lg:py-20">
        <section className="w-full max-w-[440px]">
          <div className="mb-8 lg:hidden"><AuthBrand compact /></div>
          <Outlet />
          <div className="mt-10 border-t border-border pt-6 lg:hidden"><ManufacturerBrand /></div>
        </section>
      </main>
    </div>
  )
}
