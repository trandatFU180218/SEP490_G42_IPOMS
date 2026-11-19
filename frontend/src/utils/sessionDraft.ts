/**
 * Drafts kept in the browser session only (user 19/11: "Lưu nháp" no longer writes to the database). sessionStorage lives
 * as long as the tab: closing the tab drops the draft, another tab or device never sees it. Files (order photos) are not
 * kept, only JSON content. Every access is guarded: a blocked storage simply means no draft.
 */
export interface SessionDraft<T> { value: T; savedAt: string }

const PREFIX = 'ipoms.draft.'

/** Keys of the drafts: RX order form (per user and, for a Sales, per dealer), returned order correction, Lab production setup. */
export const sessionDraftKey = {
  order: (userId: number | string, dealerId?: number | null) => `${PREFIX}order.${userId}.${dealerId ?? 'own'}`,
  returned: (orderId: number) => `${PREFIX}returned.${orderId}`,
  setup: (orderId: number) => `${PREFIX}setup.${orderId}`,
}

export function readSessionDraft<T>(key: string): SessionDraft<T> | null {
  try {
    const raw = sessionStorage.getItem(key)
    const parsed = raw ? JSON.parse(raw) as SessionDraft<T> : null
    return parsed && typeof parsed === 'object' && 'value' in parsed ? parsed : null
  } catch { return null }
}

/** Saves the content and returns the save time (ISO), or null when the browser refuses the storage. */
export function writeSessionDraft<T>(key: string, value: T): string | null {
  const savedAt = new Date().toISOString()
  try { sessionStorage.setItem(key, JSON.stringify({ value, savedAt } satisfies SessionDraft<T>)); return savedAt } catch { return null }
}

export function clearSessionDraft(key: string) {
  try { sessionStorage.removeItem(key) } catch { /* nothing to clear */ }
}

/** True when the session holds a draft under this key prefix (order list banner). */
export function hasSessionDraft(key: string) { return readSessionDraft(key) !== null }
