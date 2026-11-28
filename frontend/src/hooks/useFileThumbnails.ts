import { useEffect, useMemo, useState } from 'react'
import type { ThumbnailItem } from '@/components/common/FileThumbnails'

const kindOf = (type: string): ThumbnailItem['kind'] => type.startsWith('image/') ? 'image' : type.startsWith('video/') ? 'video' : 'file'

const readAsDataUrl = (file: File) => new Promise<string>(resolve => {
  const reader = new FileReader()
  reader.onload = () => resolve(String(reader.result))
  reader.onerror = () => resolve('')
  reader.readAsDataURL(file)
})

/**
 * Thumbnails of local files (File objects) for FileThumbnails: images are read as data URLs (asynchronously, kept per file so a
 * new pick does not reload the others); videos and other files (PDF) get an icon.
 */
export function useFileThumbnails(files: readonly File[]): ThumbnailItem[] {
  const [previews, setPreviews] = useState<ReadonlyMap<File, string>>(new Map())
  useEffect(() => {
    let active = true
    const missing = files.filter(file => kindOf(file.type) === 'image' && !previews.has(file))
    if (missing.length) void Promise.all(missing.map(async file => [file, await readAsDataUrl(file)] as const)).then(read => {
      if (active) setPreviews(current => new Map([...current, ...read].filter(([file]) => files.includes(file))))
    })
    return () => { active = false }
  }, [files, previews])
  return useMemo(() => files.map((file, index) => ({
    key: `${file.name}-${file.size}-${index}`, name: file.name, kind: kindOf(file.type), src: previews.get(file) ?? null,
  })), [files, previews])
}
