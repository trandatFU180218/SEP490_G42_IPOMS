import { BrandLogo } from '@/components/common/BrandLogo'
import { useTranslation } from 'react-i18next'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { Outlet } from 'react-router'
import { UserMenu } from './components/UserMenu'

/**
 * Full-screen layout for worker / QC stations on shop-floor tablets:
 * no sidebar, large touch targets, focus on scanning lens-pair barcodes.
 */
export function StationLayout() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-svh flex-col bg-background">
      <header className="flex h-14 items-center justify-between border-b bg-sidebar px-4 text-sidebar-foreground sm:px-6">
        <div className="flex items-center gap-2 text-lg font-semibold">
          <BrandLogo brand="zenoptic" onDark className="w-20 shrink-0" />
          <span className="hidden font-heading text-sm sm:inline">{t('station')}</span>
        </div>
        <div className="flex items-center gap-3 [&_p]:text-sidebar-foreground">
          <LanguageSwitcher />
          <UserMenu />
        </div>
      </header>
      <main className="flex flex-1 flex-col p-4 text-base sm:p-6">
        <Outlet />
      </main>
    </div>
  )
}
