import { useId, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FileThumbnails } from '@/components/common/FileThumbnails'
import { ORDER_PHOTO_ACCEPT, ORDER_PHOTO_MAX, ORDER_PHOTO_MAX_BYTES } from '@/constants/orderRules'

/**
 * Product photos of an RX order (UC-DE-01 step 7, optional). The form uploads the new files when the draft is saved or
 * submitted (POST /rx-orders/{id}/photos, drafts only); saved photos are shown from GET /rx-orders/{id}/photos/{photoId}.
 */
export function RxOrderPhotos({ names, previews, onAdd, onRemove }: {
  names: string[]
  /** File name → object URL of a photo picked in this session. */
  previews: Record<string, string>
  onAdd: (files: File[]) => void
  onRemove: (name: string) => void
}) {
  const { t } = useTranslation('orders')
  const input = useRef<HTMLInputElement>(null)
  const errorId = useId()
  const [error, setError] = useState<string | null>(null)
  const sizeMb = Math.round(ORDER_PHOTO_MAX_BYTES / 1024 / 1024)

  const add = (list: FileList | null) => {
    const files = [...(list ?? [])].filter(file => !names.includes(file.name))
    if (input.current) input.current.value = ''
    if (!files.length) return
    if (files.some(file => !ORDER_PHOTO_ACCEPT.split(',').includes(file.type) || file.size > ORDER_PHOTO_MAX_BYTES)) {
      setError(t('form.photos.invalid', { size: sizeMb })); return
    }
    if (names.length + files.length > ORDER_PHOTO_MAX) { setError(t('form.photos.tooMany', { max: ORDER_PHOTO_MAX })); return }
    setError(null)
    onAdd(files)
  }

  return <div className="grid gap-3">
    <input ref={input} type="file" accept={ORDER_PHOTO_ACCEPT} multiple hidden aria-label={t('form.photos.add')}
      aria-describedby={error ? errorId : undefined} onChange={event => add(event.target.files)} />
    <FileThumbnails items={names.map(name => ({ key: name, name, src: previews[name] ?? null, kind: 'image' as const }))}
      onRemove={index => onRemove(names[index])} removeLabel={name => t('form.photos.remove', { name })}
      addLabel={t('form.photos.add')} onAdd={() => input.current?.click()} canAdd={names.length < ORDER_PHOTO_MAX} />
    <p className="text-xs text-muted">{t('form.photos.hint', { max: ORDER_PHOTO_MAX, size: sizeMb })}</p>
    {error && <p id={errorId} role="alert" className="text-sm text-danger">{error}</p>}
  </div>
}
