import { matchPath, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useAuth } from '@/hooks/useAuth'
import { modulesFor } from '@/roles'
import { UnderConstruction } from '@/components/common/UnderConstruction'

/** Honest destination for Report 3 navigation whose feature UI is not implemented yet. */
export function NavigationPage() {
  const { pathname } = useLocation(); const { t } = useTranslation('navigation')
  const { user } = useAuth()
  const screens = modulesFor(user?.roles).flatMap(module => module.screens)
  // A static path wins over a pattern (/dealers/verification is not /dealers/:dealerId), like the router does.
  const screen = screens.find(entry => entry.path === pathname) ?? screens.find(entry => matchPath({ path: entry.path, end: true }, pathname))
  return <UnderConstruction title={t(screen?.titleKey ?? screen?.nav?.labelKey ?? 'sidebar')} description={t('planned')} />
}
