import { Button } from '@heroui/react'
import { Menu } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink } from 'react-router'
import { BrandLogo } from '@/components/common/BrandLogo'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { ROUTES } from '@/constants/routes'
import { Breadcrumb } from './Breadcrumb'
import { UserMenu } from './UserMenu'

/**
 * Glass bar above the content: menu button (phones / tablets), brand when there is no sidebar (Dealer),
 * breadcrumb of the current screen, language and account.
 */
export function Topbar({ onOpenMenu, showBrand, children }: { onOpenMenu?: () => void; showBrand?: boolean; children?: ReactNode }) {
  const { t } = useTranslation()
  return <header className="app-topbar glass">
    {onOpenMenu && <Button variant="ghost" isIconOnly className="-ms-2 size-10 min-w-10" onPress={onOpenMenu} aria-label={t('openMenu')} aria-controls="mobile-sidebar">
      <Menu size={20} aria-hidden="true" />
    </Button>}
    {showBrand && <NavLink to={ROUTES.HOME} aria-label={t('home')} className="flex shrink-0 items-center rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand">
      <BrandLogo brand="zenoptic" removeWhite className="w-[84px]" />
    </NavLink>}
    <div className="min-w-0 flex-1"><Breadcrumb /></div>
    {children}
    <div className="hidden sm:block"><LanguageSwitcher /></div>
    <UserMenu />
  </header>
}
