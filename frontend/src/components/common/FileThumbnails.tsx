import { Button } from '@heroui/react'
import { FileText, ImagePlus, PlayCircle, X } from 'lucide-react'

/** One picked / saved file: an image shows its picture, a video a play icon, any other file (PDF) a document icon. */
export interface ThumbnailItem {
  key: string
  name: string
  /** Picture to show (object URL, data URL or a loaded blob URL); absent → icon by kind. */
  src?: string | null
  kind: 'image' | 'video' | 'file'
}

/**
 * Picked files as thumbnails (user 29/11: every upload shows the pictures, not file-name links): 64 px squares with a remove button,
 * then the add button. The caller owns the hidden <input type="file"> and its checks; `onAdd` only opens it.
 * Saved files (view only): leave out `onRemove` / `onAdd` and pass `onOpen`, so pressing a thumbnail opens the file.
 */
export function FileThumbnails({ items, onRemove, removeLabel, addLabel, onAdd, canAdd = true, disabled, onOpen }: {
  items: ThumbnailItem[]
  onRemove?: (index: number) => void
  removeLabel?: (name: string) => string
  addLabel?: string
  onAdd?: () => void
  onOpen?: (index: number) => void
  canAdd?: boolean
  disabled?: boolean
}) {
  return <div className="flex flex-wrap items-center gap-2">
    {items.map((item, index) => <div key={item.key} title={item.name} className="relative size-16 overflow-hidden rounded-md border border-border bg-background">
      {item.kind === 'image' && item.src ? <img src={item.src} alt={item.name} className="size-full object-cover" />
        : <span className="flex size-full flex-col items-center justify-center gap-0.5 px-1 text-muted-foreground">
          {item.kind === 'video' ? <PlayCircle size={22} aria-hidden="true" /> : <FileText size={20} aria-hidden="true" />}
          {item.kind !== 'video' && <span className="w-full truncate text-center text-[10px] leading-tight">{item.name}</span>}
        </span>}
      {onOpen && <button type="button" onClick={() => onOpen(index)} aria-label={item.name}
        className="absolute inset-0 cursor-pointer rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand" />}
      {onRemove && <button type="button" disabled={disabled} onClick={() => onRemove(index)} aria-label={removeLabel?.(item.name) ?? item.name}
        className="absolute end-0.5 top-0.5 rounded-full bg-overlay p-0.5 disabled:opacity-50">
        <X size={12} aria-hidden="true" />
      </button>}
    </div>)}
    {canAdd && onAdd && <Button size="sm" variant="outline" isDisabled={disabled} onPress={onAdd}><ImagePlus size={14} aria-hidden="true" />{addLabel}</Button>}
  </div>
}
