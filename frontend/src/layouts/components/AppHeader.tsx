import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import { useTranslation } from 'react-i18next'
import { BrandLogo } from '@/components/common/BrandLogo'
import { ROUTES } from '@/constants/routes'
import { UserMenu } from './UserMenu'

export function AppHeader({ children, onHomeNavigate, navigation }: { children?: ReactNode; onHomeNavigate?: () => void; navigation?: ReactNode }) {
  const { t } = useTranslation()
  return <header className="workspace-header sticky top-0 z-30 shrink-0 text-foreground">
    <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-3 px-4 sm:px-6 lg:grid-cols-[auto_minmax(0,1fr)_auto] lg:gap-x-6 lg:px-8">
      <div className="col-start-1 row-start-1 flex h-16 min-w-0 items-center gap-3">{children}
        <NavLink to={ROUTES.HOME} aria-label={t('home')} onClick={onHomeNavigate} className="flex h-14 shrink-0 items-center rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand"><BrandLogo brand="zenoptic" removeWhite className="w-[88px]" /></NavLink>
      </div>
      {navigation && <div className="col-span-2 row-start-2 min-w-0 border-t border-border/70 lg:col-span-1 lg:col-start-2 lg:row-start-1 lg:border-0">
        {navigation}
      </div>}
      <div className="col-start-2 row-start-1 justify-self-end lg:col-start-3"><UserMenu /></div>
    </div>
  </header>
}
