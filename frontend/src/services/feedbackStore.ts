export interface Feedback { key: string; message: string; status: 'success' | 'danger'; leaving: boolean }
let current: Feedback | null = null
let lastKey = ''
let leaveTimer: ReturnType<typeof setTimeout> | undefined
let clearTimer: ReturnType<typeof setTimeout> | undefined
const listeners = new Set<() => void>()
const emit = () => listeners.forEach(listener => listener())
export const subscribeFeedback = (listener: () => void) => { listeners.add(listener); return () => { listeners.delete(listener) } }
export const getFeedback = () => current
export function showFeedback(feedback: Omit<Feedback, 'leaving'>) {
  if (lastKey === feedback.key) return // StrictMode repeats effects; one operation should only notify once.
  lastKey = feedback.key
  clearTimeout(leaveTimer); clearTimeout(clearTimer)
  current = { ...feedback, leaving: false }; emit()
  leaveTimer = setTimeout(() => { if (current?.key === feedback.key) { current = { ...current, leaving: true }; emit() } }, 2840)
  clearTimer = setTimeout(() => { if (current?.key === feedback.key) { current = null; emit() } }, 3000)
}

/** Toast for the result of an action (saved, failed); each call is a new event. */
export const notify = (status: Feedback['status'], message: string) => showFeedback({ key: `${status}:${Date.now()}:${message}`, status, message })
