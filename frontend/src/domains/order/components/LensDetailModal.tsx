import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import type { LensCatalogItem } from '@/types/order'
import { formatCurrency } from '@/utils/format'

/**
 * Detail of one lens of the catalog (Dealer / Branch, SRS III.3.3; user 19/11): retail prices first, then the attributes in the
 * order the RX form asks for them (lens type → design → vision zone, then index → material → coating → photochromic / Polar X →
 * colour). Retail prices only (GBR-CM-08); the LW name / code is not shown to dealer accounts (decision 14/11).
 */
export function LensDetailModal({ lens, onClose, onCreateOrder }: { lens: LensCatalogItem | null; onClose: () => void; onCreateOrder: () => void }) {
  const { t } = useTranslation('orders')
  if (!lens) return null
  return <AppModal open onClose={onClose} title={lens.nameDaisy} size="lg"
    footer={<>
      <Button variant="outline" onPress={onClose}>{t('catalog.detail.close')}</Button>
      <Button variant="primary" onPress={onCreateOrder}>{t('list.create')}</Button>
    </>}>
    <div className="grid gap-6">
      <div className="lens-prices" role="group" aria-label={t('catalog.detail.prices')}>
        <div className="amount-hero"><span>{t('catalog.columns.pair')}</span><strong className="tabular-nums">{formatCurrency(lens.unitPricePair)}</strong></div>
        <div className="amount-hero amount-hero--secondary"><span>{t('catalog.columns.single')}</span><strong className="tabular-nums">{formatCurrency(lens.unitPriceSingle)}</strong></div>
        <p className="lens-prices__note">{t('catalog.detail.vatNote')}</p>
      </div>
      <DetailGroups columns={2}>
        <DetailGroup title={t('catalog.detail.general')}>
          <DetailRow label={t('catalog.detail.code')} numeric>{lens.daisyCode}</DetailRow>
          <DetailRow label={t('detail.product.brand')}>{lens.brand}</DetailRow>
        </DetailGroup>
        <DetailGroup title={t('detail.groups.lensConfig')}>
          <DetailRow label={t('detail.product.type')}>{lens.lensTypeName}</DetailRow>
          <DetailRow label={t('detail.product.design')}>{lens.designName}</DetailRow>
          <DetailRow label={t('form.lens.visualPriorityName')}>{lens.visualPriorityName}</DetailRow>
        </DetailGroup>
        <DetailGroup title={t('reference.material')}>
          <DetailRow label={t('detail.product.index')} numeric>{lens.refractiveIndexLabel ?? lens.refractiveIndex.toFixed(2)}</DetailRow>
          <DetailRow label={t('detail.product.material')}>{lens.materialName}</DetailRow>
          <DetailRow label={t('detail.product.coating')}>{lens.coatingName}</DetailRow>
          <DetailRow label={t('detail.product.feature')}>{lens.polarxName}</DetailRow>
          <DetailRow label={t('detail.product.color')}>{lens.colorName}</DetailRow>
        </DetailGroup>
      </DetailGroups>
    </div>
  </AppModal>
}
