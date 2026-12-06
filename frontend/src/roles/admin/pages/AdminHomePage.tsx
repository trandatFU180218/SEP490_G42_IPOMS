import { Button } from '@heroui/react'
import { BriefcaseBusiness, CircleDollarSign, KeyRound, Users } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { ROUTES } from '@/constants/routes'
import { useEmployees, useRoles, useUserAccounts } from '@/domains/account/hooks/useAccountAdmin'
import { usePriceLists } from '@/domains/catalog/hooks/useCatalogAdmin'

/** Modules of the System Admin (demo "Administration"), in menu order. */
const MODULES = [
  { key: 'users', path: ROUTES.USERS, source: 'UC-SA-02…05' },
  { key: 'roles', path: '/roles', source: 'UC-SA-01' },
  { key: 'employees', path: '/employees', source: 'UC-SA-06' },
  { key: 'products', path: '/catalog/products', source: 'UC-SA-11, 12' },
  { key: 'blanks', path: '/catalog/blanks', source: 'UC-SA-14' },
  { key: 'prices', path: ROUTES.PRICE_LISTS, source: 'UC-SA-07, 08' },
  { key: 'limits', path: '/catalog/technical-limits', source: 'UC-SA-09' },
  { key: 'services', path: '/catalog/additional-services', source: 'UC-SA-10' },
  { key: 'stages', path: '/production/configuration', source: 'UC-SA-15' },
  { key: 'defects', path: '/quality/defect-codes', source: 'UC-SA-16' },
  { key: 'settings', path: '/settings', source: 'UC-SA-13' },
] as const

/** Administration overview: real counts (totals of the list endpoints) and an entry to each module. */
export function AdminHomePage() {
  const { t } = useTranslation('admin')
  const navigate = useNavigate()
  const users = useUserAccounts({ page: 0, size: 1 })
  const employees = useEmployees({ page: 0, size: 1 })
  const roles = useRoles({ page: 0, size: 1 })
  const prices = usePriceLists({ page: 0, size: 1 })
  return (
    <>
      <PageHeader title={t('home.title')} description={t('home.description')} />
      <StatStrip label={t('home.summary')}>
        <StatTile
          label={t('home.accounts')}
          value={users.data?.totalElements}
          icon={Users}
          hint={t('home.accountsHint')}
          onPress={() => navigate(ROUTES.USERS)}
        />
        <StatTile
          label={t('home.employees')}
          value={employees.data?.totalElements}
          icon={BriefcaseBusiness}
          hint={t('home.employeesHint')}
          onPress={() => navigate('/employees')}
        />
        <StatTile
          label={t('home.roles')}
          value={roles.data?.totalElements}
          icon={KeyRound}
          hint={t('home.rolesHint')}
          onPress={() => navigate('/roles')}
        />
        <StatTile
          label={t('home.priceVersions')}
          value={prices.data?.totalElements}
          icon={CircleDollarSign}
          hint={t('home.priceVersionsHint')}
          onPress={() => navigate(ROUTES.PRICE_LISTS)}
        />
      </StatStrip>
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {MODULES.map(module => (
          <Section
            key={module.key}
            title={t(`home.modules.${module.key}.title`)}
            description={module.source}
            actions={
              <Button size="sm" variant="outline" onPress={() => navigate(module.path)}>
                {t('home.open')}
              </Button>
            }
          >
            <p className="text-sm text-muted">{t(`home.modules.${module.key}.description`)}</p>
          </Section>
        ))}
      </div>
    </>
  )
}
