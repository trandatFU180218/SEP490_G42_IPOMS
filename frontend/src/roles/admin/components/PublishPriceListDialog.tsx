import { Alert } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { PriceListResponse } from '@/types/catalog'
import { formatDate } from '@/utils/format'
import { usePublishPriceList } from '@/domains/catalog/hooks/useCatalogAdmin'

/**
 * Publish Price List Version (UC-SA-08 steps 4–7): confirmation naming the version and its effective date; the server
 * checks Draft status, the date, missing prices and conflicts. A future date keeps the current prices until then.
 */
export function PublishPriceListDialog({
  priceList,
  onClose,
  onPublished,
}: {
  priceList: PriceListResponse
  onClose: () => void
  onPublished?: () => void
}) {
  const { t } = useTranslation('admin')
  const errorMessage = useApiErrorMessage()
  const publish = usePublishPriceList()
  return (
    <ConfirmDialog
      open
      busy={publish.isPending}
      title={t('prices.publishTitle')}
      confirmLabel={t('prices.publish')}
      cancelLabel={t('cancel')}
      onClose={onClose}
      message={t('prices.publishMessage', { code: priceList.versionCode, date: formatDate(priceList.effectiveFrom) })}
      onConfirm={() =>
        publish.mutate(
          { id: priceList.id, version: priceList.version },
          {
            onSuccess: () => {
              notify('success', t('prices.publishedDone'))
              onPublished?.()
              onClose()
            },
            onError: error => {
              notify('danger', errorMessage(error))
              onClose()
            },
          },
        )
      }
    >
      {(priceList.missingPriceCount > 0 || !priceList.effectiveFrom) && (
        <Alert status="warning">
          <Alert.Indicator />
          <Alert.Content>
            <Alert.Description>
              {!priceList.effectiveFrom ? t('prices.needDate') : t('prices.missingBlocks', { count: priceList.missingPriceCount })}
            </Alert.Description>
          </Alert.Content>
        </Alert>
      )}
    </ConfirmDialog>
  )
}
