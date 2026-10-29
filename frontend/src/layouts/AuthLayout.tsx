import { useTranslation } from 'react-i18next'
import { Outlet } from 'react-router'
import { AuthBrand } from '@/components/common/AuthBrand'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'

/** Flat, minimal split layout shared by all pre-authentication screens. */
export function AuthLayout() {
  const { t } = useTranslation('auth')
  return <div className="flex min-h-svh bg-white text-foreground">
    <aside className="hidden w-[45%] shrink-0 flex-col border-r border-border bg-[#e7f1ed] px-10 py-9 lg:flex xl:px-14" aria-label={t('design.introduction')}>
      <AuthBrand compact />
      <div className="my-auto max-w-[370px] py-20">
        <p className="mb-5 text-[11px] font-medium tracking-[0.14em] text-muted-foreground">{t('design.eyebrow')}</p>
        <h2 className="whitespace-pre-line text-[40px] font-semibold leading-[1.22] tracking-[-0.035em] text-foreground">{t('design.title')}</h2>
        <p className="mt-6 text-sm leading-7 text-muted-foreground">{t('design.description')}</p>
      </div>
      <p className="border-t border-[#cdded7] pt-5 text-[11px] text-muted-foreground">{t('footer')}</p>
    </aside>
    <main className="flex min-h-svh min-w-0 flex-1 flex-col">
      <header className="flex items-start justify-between gap-4 px-5 py-6 sm:px-10 lg:justify-end lg:px-12">
        <div className="lg:hidden"><AuthBrand compact /></div><LanguageSwitcher />
      </header>
      <div className="flex flex-1 items-center justify-center px-6 py-8 sm:px-10 lg:px-12">
        <section className="w-full max-w-[400px]"><Outlet /></section>
      </div>
      <footer className="px-6 py-6 text-center text-[11px] leading-5 text-muted-foreground">{t('design.footer')}</footer>
    </main>
  </div>
}
