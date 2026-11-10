import { Button } from '@heroui/react'
import { ImagePlus, PlayCircle, X } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { WarrantyMedia } from '@/types/warranty'
import { MEDIA_ACCEPT, MEDIA_MAX_BYTES } from '../constants/warrantyPolicy'

export type NewMedia = { type: WarrantyMedia['type']; url: string; name: string }

function readFile(file: File): Promise<NewMedia> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve({ type: file.type.startsWith('video/') ? 'VIDEO' : 'IMAGE', url: String(reader.result), name: file.name })
    reader.onerror = () => reject(reader.error)
    reader.readAsDataURL(file)
  })
}

/** Adds photos / videos to a warranty request (UC-CS-06). Invalid type or size: MSG-CM-03 under the field. */
export function MediaUploadField({ value, onChange, disabled }: { value: NewMedia[]; onChange: (media: NewMedia[]) => void; disabled?: boolean }) {
  const { t } = useTranslation('warranty')
  const input = useRef<HTMLInputElement>(null)
  const errorId = useId()
  const [error, setError] = useState<string | null>(null)

  const add = async (files: FileList | null) => {
    if (!files?.length) return
    const list = [...files]
    const accepted = MEDIA_ACCEPT.split(',')
    if (list.some(file => !accepted.includes(file.type) || file.size > MEDIA_MAX_BYTES)) {
      setError(t('update.mediaInvalid', { max: Math.round(MEDIA_MAX_BYTES / 1024 / 1024) }))
      return
    }
    setError(null)
    onChange([...value, ...await Promise.all(list.map(readFile))])
    if (input.current) input.current.value = ''
  }

  return <div className="grid gap-2">
    <input ref={input} type="file" accept={MEDIA_ACCEPT} multiple hidden onChange={event => void add(event.target.files)}
      aria-describedby={error ? errorId : undefined} aria-label={t('update.addMedia')} />
    <div className="flex flex-wrap items-center gap-2">
      {value.map((item, index) => <div key={`${item.name}-${index}`} className="relative size-16 overflow-hidden rounded-md border border-border bg-background">
        {item.type === 'IMAGE' ? <img src={item.url} alt={item.name} className="size-full object-cover" />
          : <span className="flex size-full items-center justify-center" title={item.name}><PlayCircle size={22} aria-hidden="true" /></span>}
        <button type="button" disabled={disabled} onClick={() => onChange(value.filter((_, position) => position !== index))}
          aria-label={t('update.removeMedia', { name: item.name })} className="absolute end-0.5 top-0.5 rounded-full bg-overlay p-0.5">
          <X size={12} aria-hidden="true" />
        </button>
      </div>)}
      <Button size="sm" variant="outline" isDisabled={disabled} onPress={() => input.current?.click()}>
        <ImagePlus size={14} aria-hidden="true" />{t('update.addMedia')}
      </Button>
    </div>
    {error && <p id={errorId} role="alert" className="text-sm text-destructive">{error}</p>}
  </div>
}
