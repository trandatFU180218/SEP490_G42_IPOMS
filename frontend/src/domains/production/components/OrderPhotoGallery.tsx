import { useQuery } from '@tanstack/react-query'
import { useEffect, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { orderApi } from '@/domains/order/api/orderApi'
import type { OrderPhotoRef } from '@/types/production'

/** One photo: loaded through the API (authenticated), so it cannot be a plain <img src>. Falls back to the file name. */
function OrderPhoto({ orderId, photo }: { orderId: number; photo: OrderPhotoRef }) {
  const { t } = useTranslation('production')
  const file = useQuery({
    queryKey: QUERY_KEYS.production.orderPhoto(orderId, photo.id),
    queryFn: () => orderApi.getPhoto(orderId, photo.id),
    staleTime: Infinity,
    retry: false,
  })
  const url = useMemo(() => (file.data ? URL.createObjectURL(file.data) : null), [file.data])
  useEffect(() => () => { if (url) URL.revokeObjectURL(url) }, [url])

  return <figure className="order-photo">
    {url
      ? <a href={url} target="_blank" rel="noreferrer"><img src={url} alt={photo.fileName} /></a>
      : <span className="order-photo__name" title={file.isError ? t('setup.photoUnavailable', { name: photo.fileName }) : undefined}>{photo.fileName}</span>}
    <figcaption>{photo.fileName}</figcaption>
  </figure>
}

/**
 * Product photos of an RX order (attachment.rx_order_id, V12), read only for the factory (UC-LL-01). Opening a photo shows
 * it full size in a new tab. TODO(BE): GET /rx-orders/{id}/photos/{photoId} does not allow LAB_LEADER / QC yet.
 */
export function OrderPhotoGallery({ orderId, photos }: { orderId: number; photos: readonly OrderPhotoRef[] }) {
  const { t } = useTranslation('production')
  if (!photos.length) return <span>-</span>
  return <div className="flex flex-wrap items-start gap-3" aria-label={t('setup.photos')}>
    {photos.map(photo => <OrderPhoto key={photo.id} orderId={orderId} photo={photo} />)}
  </div>
}
