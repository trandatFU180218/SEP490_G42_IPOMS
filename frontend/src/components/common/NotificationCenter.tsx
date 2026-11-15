import { useSyncExternalStore } from 'react'
import { createPortal } from 'react-dom'
import { CircleCheck, CircleAlert } from 'lucide-react'
import { getFeedback, subscribeFeedback } from '@/services/feedbackStore'

/** One unobtrusive notification at the top; pointer events pass through to the page. */
export function NotificationCenter() {
  const feedback = useSyncExternalStore(subscribeFeedback, getFeedback, () => null)
  if (!feedback) return null
  const Icon = feedback.status === 'success' ? CircleCheck : CircleAlert
  return createPortal(<div className="notification-region">
    <div key={feedback.key} role={feedback.status === 'danger' ? 'alert' : 'status'}
      data-feedback={feedback.status} data-leaving={feedback.leaving || undefined}
      className={`feedback-toast feedback-toast--${feedback.status}`}>
      <Icon size={16} aria-hidden="true" /><span>{feedback.message}</span>
    </div>
  </div>, document.body)
}
