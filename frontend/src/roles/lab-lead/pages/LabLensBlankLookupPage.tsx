import { LensBlankLookupPage } from '@/domains/catalog/pages/LensBlankLookupPage'

/** UC-DR-09 for the Lab Leader: the shared lookup without the retail price (file 00 §2, factory roles never see prices). */
export function LabLensBlankLookupPage() {
  return <LensBlankLookupPage showPrice={false} />
}
