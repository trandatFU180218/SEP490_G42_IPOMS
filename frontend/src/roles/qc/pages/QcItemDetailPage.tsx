import { ItemLookupPage } from '@/domains/production/pages/ItemLookupPage'
import { DefectHistory } from '@/domains/quality/components/DefectHistory'

/** UC-QC-03 View Order Item Detail: JOB detail plus its defect reports, read-only. */
export function QcItemDetailPage() {
  return <ItemLookupPage renderExtra={job => <DefectHistory jobId={job.id} />} />
}
