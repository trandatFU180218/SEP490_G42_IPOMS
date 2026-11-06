import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import { useTranslation } from 'react-i18next'
import { BrandLogo } from '@/components/common/BrandLogo'
import { ROUTES } from '@/constants/routes'
import { UserMenu } from './UserMenu'

export function AppHeader({ children, onHomeNavigate }: { children?: ReactNode; onHomeNavigate?: () => void }) {
  const { t } = useTranslation()
  return <header className="workspace-header sticky top-0 z-30 flex h-16 shrink-0 items-center justify-between gap-3 px-4 text-foreground sm:px-6 lg:px-8">
    <div className="flex min-w-0 items-center gap-3">{children}
      <NavLink to={ROUTES.HOME} aria-label={t('home')} onClick={onHomeNavigate} className="flex h-14 shrink-0 items-center rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand"><BrandLogo brand="zenoptic" removeWhite className="w-[88px]" /></NavLink>
    </div>
    <UserMenu />
  </header>
}
