import { useTranslation } from 'react-i18next'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { Menu } from 'lucide-react'
import { useState } from 'react'
import { Outlet } from 'react-router'
import { Button } from '@heroui/react'
import { Sidebar } from './components/Sidebar'
import { UserMenu } from './components/UserMenu'

/** Office pages: sidebar navigation + header + content. */
export function MainLayout() {
  const { t } = useTranslation()
  const [mobileOpen, setMobileOpen] = useState(false)

  return (
    <div className="flex min-h-svh bg-background">
      <div className="sticky top-0 hidden h-svh lg:block">
        <Sidebar />
      </div>

      {mobileOpen && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div className="absolute inset-0 bg-black/50" onClick={() => setMobileOpen(false)} />
          <div className="relative h-full w-60">
            <Sidebar onNavigate={() => setMobileOpen(false)} />
          </div>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-4 border-b border-primary-foreground/15 bg-primary text-primary-foreground px-4 sm:px-6">
          <Button
            variant="ghost" isIconOnly
            className="text-primary-foreground hover:bg-background/10 lg:hidden"
            onPress={() => setMobileOpen(true)}
            aria-label={t('openMenu')}
          >
            <Menu />
          </Button>
          <div className="flex-1" />
          <LanguageSwitcher />
          <UserMenu />
        </header>
        <main className="min-w-0 flex-1 px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
