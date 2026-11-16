import { Button } from '@heroui/react'
import { ImagePlus, X } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ORDER_PHOTO_ACCEPT, ORDER_PHOTO_MAX, ORDER_PHOTO_MAX_BYTES } from '@/constants/orderRules'

/**
 * Product photos of an RX order (UC-DE-01 step 7, optional). The order keeps the file names (photoNames); the previews of
 * the photos picked in this session live in the form. TODO(BE): no upload endpoint yet (BE THIẾU FIELD photoNames), the
 * files are not sent; a saved draft shows the names only.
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
    <div className="flex flex-wrap items-start gap-3">
      {names.map(name => <figure key={name} className="order-photo">
        {previews[name] ? <img src={previews[name]} alt={name} /> : <span className="order-photo__name">{name}</span>}
        <button type="button" className="order-photo__remove" aria-label={t('form.photos.remove', { name })} onClick={() => onRemove(name)}>
          <X size={12} aria-hidden="true" />
        </button>
        <figcaption>{name}</figcaption>
      </figure>)}
      {names.length < ORDER_PHOTO_MAX && <Button variant="outline" className="order-photo order-photo--add" onPress={() => input.current?.click()}>
        <ImagePlus size={22} aria-hidden="true" /><span>{t('form.photos.add')}</span>
      </Button>}
    </div>
    <p className="text-xs text-muted">{t('form.photos.hint', { max: ORDER_PHOTO_MAX, size: sizeMb })}</p>
    {error && <p id={errorId} role="alert" className="text-sm text-danger">{error}</p>}
  </div>
}
