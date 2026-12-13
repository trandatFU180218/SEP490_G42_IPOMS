import { useQuery } from '@tanstack/react-query'
import { useEffect, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { defectApi } from '../api/defectApi'

interface DefectPhotoRef { id: number; fileName: string }

/** One photo, loaded with the token (so not a plain <img src>). Falls back to the file name when it cannot be read. */
function DefectPhoto({ reportId, photo }: { reportId: number; photo: DefectPhotoRef }) {
  const { t } = useTranslation('production')
  const file = useQuery({
    queryKey: QUERY_KEYS.production.defectPhoto(reportId, photo.id),
    queryFn: () => defectApi.getPhoto(reportId, photo.id),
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

/** Photos of a defect report (UC-QC-04, UC-LL-04); a photo opens full size in a new tab. */
export function DefectPhotoGallery({ reportId, photos }: { reportId: number; photos: readonly DefectPhotoRef[] }) {
  const { t } = useTranslation('quality')
  if (!photos.length) return null
  return <div className="flex flex-wrap items-start gap-3" aria-label={t('disposition.fields.photos')}>
    {photos.map(photo => <DefectPhoto key={photo.id} reportId={reportId} photo={photo} />)}
  </div>
}
