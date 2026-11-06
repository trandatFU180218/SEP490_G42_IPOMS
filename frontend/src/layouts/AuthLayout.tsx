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
      <aside className="hidden flex-col bg-primary text-primary-foreground px-8 py-8 lg:flex xl:px-12 2xl:px-16" aria-label={t('design.introduction')}>
        <div className="flex items-center gap-4 border-b border-primary-foreground/15 pb-5">
          <div className="flex h-20 w-32 shrink-0 flex-col items-center justify-center gap-1.5 px-2 py-2">
            <BrandLogo brand="zenoptic" onDark className="w-[72px]" />
            <div className="flex w-full items-center justify-center gap-1">
              <span className="whitespace-nowrap text-[8px] leading-none text-primary-foreground/75">{t('design.producedBy')}</span>
              <BrandLogo brand="vnoptictech" onDark className="w-9 shrink-0" />
            </div>
          </div>
          <div className="min-w-0">
            <p className="font-heading text-xl text-primary-foreground font-semibold tracking-tight">IPOMS</p>
            <p className="mt-1 text-[13px] leading-5 text-primary-foreground/80">{t('design.systemLabel')}</p>
          </div>
        </div>
        <div className="my-auto w-full py-8">
          <p className="mb-5 flex items-center gap-3 text-[10px] font-medium uppercase tracking-[0.18em] text-highlight">
            <span className="h-px w-8 bg-highlight/70" />{t('design.opticalLabel')}
          </p>
          <h2 className="whitespace-pre-line text-primary-foreground text-[34px] font-semibold leading-[1.2] tracking-[-0.04em] xl:text-[40px] 2xl:text-[46px]">{t('design.title')}</h2>
          <p className="mt-5 max-w-[460px] text-sm leading-7 text-primary-foreground/75">{t('design.description')}</p>
          <div className="mt-8 overflow-hidden rounded-lg border border-primary-foreground/15 bg-background/5">
            <OpticalVisual />
            <div className="grid grid-cols-3 border-t border-primary-foreground/15 bg-background/5 px-5 py-4 text-[13px] text-primary-foreground/85">
              <span className="flex items-center gap-2"><ClipboardList size={15} className="shrink-0 text-highlight" aria-hidden="true" />{t('design.orders')}</span>
              <span className="flex items-center justify-center gap-2"><Factory size={15} className="shrink-0 text-highlight" aria-hidden="true" />{t('design.production')}</span>
              <span className="flex items-center justify-end gap-2"><ShieldCheck size={15} className="shrink-0 text-highlight" aria-hidden="true" />{t('design.quality')}</span>
            </div>
          </div>
        </div>
        <p className="border-t border-primary-foreground/15 pt-5 text-xs text-primary-foreground/75">{t('design.footer')}</p>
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
