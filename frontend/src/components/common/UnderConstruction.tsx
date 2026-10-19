import { PageHeader } from './PageHeader'
import { EmptyState } from './EmptyState'

/** Placeholder body for feature pages that are routed but not implemented yet. */
export function UnderConstruction({ title, description }: { title: string; description?: string }) {
  return (
    <>
      <PageHeader title={title} description={description} />
      <EmptyState title="Chức năng đang được phát triển" description="Trang này sẽ được hoàn thiện trong sprint tới." />
    </>
  )
}
