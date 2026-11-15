import { useTranslation } from 'react-i18next'
import { PageHeader } from './PageHeader'
import { EmptyState } from './EmptyState'

/** Placeholder body for feature pages that are routed but not implemented yet. */
export function UnderConstruction({ title, description }: { title: string; description?: string }) {
  const { t } = useTranslation()
  return (
    <>
      <PageHeader title={title} description={description} />
      <EmptyState appearance="plain" title={t('underConstruction')} description={t('underConstructionDescription')} />
    </>
  )
}
