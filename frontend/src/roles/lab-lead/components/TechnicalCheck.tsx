import { useTranslation } from 'react-i18next'
import type { ProductionSetupItemResponse } from '@/types/production'
import { overLimitEyes } from '@/domains/production/utils/technicalLimit'

/** GBR-LL-06: │SPH│ + │CYL│ of each eye against the machine limit of the lens type × index; a warning, not a block. */
export function TechnicalCheck({ item }: { item: ProductionSetupItemResponse | undefined }) {
  const { t } = useTranslation('production')
  if (!item) return null
  // MSG-CM-29: chưa có giới hạn kỹ thuật cho loại tròng × chiết suất thì không kết luận "trong giới hạn"; Lab cần xem xét.
  if (item.technicalLimit == null) return <p className="mb-3 text-sm font-medium text-warning-text">{t('orderDetail.noTechnicalLimit')}</p>
  const overLimit = overLimitEyes(item)
  if (!overLimit.length) return <p className="mb-3 text-sm font-medium text-success-text">{t('orderDetail.feasible')}</p>
  return <div className="mb-3 grid gap-1 text-sm text-warning-text">
    <span className="font-medium">{t('orderDetail.overLimit')}</span>
    <span>{overLimit.map(eye => t('setup.overLimit.message', { eye: eye.eye, value: eye.value.toFixed(2), limit: eye.limit.toFixed(2) })).join(' ')}</span>
  </div>
}
