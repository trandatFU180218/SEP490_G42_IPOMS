import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import { useTranslation } from 'react-i18next'
import { BrandLogo } from '@/components/common/BrandLogo'
import { ROUTES } from '@/constants/routes'
import { UserMenu } from './UserMenu'

export function AppHeader({ children, onHomeNavigate }: { children?: ReactNode; onHomeNavigate?: () => void }) {
  const { t } = useTranslation()
  return <header className="sticky top-0 z-30 flex h-16 shrink-0 items-center justify-between gap-3 border-b border-input bg-card px-4 text-primary sm:px-6 lg:px-8">
    <div className="flex min-w-0 items-center gap-3">{children}<NavLink to={ROUTES.HOME} aria-label={t('home')} onClick={onHomeNavigate} className="flex h-14 items-center rounded-md px-1 outline-none focus-visible:ring-2 focus-visible:ring-highlight"><BrandLogo brand="zenoptic" className="w-[88px] shrink-0" /></NavLink></div>
    <UserMenu />
  </header>
}
