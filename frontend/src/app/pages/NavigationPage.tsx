import { useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { NAV_ITEMS } from '@/layouts/navigation'
import { UnderConstruction } from '@/components/common/UnderConstruction'

/** Honest destination for Report 3 navigation whose feature UI is not implemented yet. */
export function NavigationPage() {
  const { pathname } = useLocation(); const { t } = useTranslation('navigation')
  const item = NAV_ITEMS.find(entry => entry.path === pathname)
  return <UnderConstruction title={item ? t(item.labelKey) : t('sidebar')} description={t('planned')} />
}
