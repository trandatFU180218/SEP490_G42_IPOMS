/** File name of a download from Content-Disposition; the fallback when the header is missing. */
export function fileNameOf(disposition: unknown, fallback: string) {
  const match = /filename\*?="?([^";]+)"?/i.exec(String(disposition ?? ''))
  return match ? decodeURIComponent(match[1]) : fallback
}

/** Lets the browser save a downloaded file (Excel export) under its name. */
export function saveBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob)
  const link = Object.assign(document.createElement('a'), { href: url, download: fileName })
  document.body.append(link); link.click(); link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
