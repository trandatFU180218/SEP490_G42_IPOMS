import { ItemLookupPage } from '@/domains/production/pages/ItemLookupPage'
import { DefectHistory } from '@/domains/quality/components/DefectHistory'
import { QcOrderSpecs } from '../components/QcOrderSpecs'

/**
 * UC-QC-03 View Order Item Detail: JOB detail, then every specification of the pair as on the Lab Leader's order detail
 * (user 29/11) and the defect reports, read-only.
 */
export function QcItemDetailPage() {
  return <ItemLookupPage renderExtra={job => <>
    <QcOrderSpecs orderId={job.orderId} itemId={job.itemId} />
    <DefectHistory jobId={job.id} />
  </>} />
}
