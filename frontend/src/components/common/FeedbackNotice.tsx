import { useEffect, useId, type ReactNode } from 'react'
import { showFeedback } from '@/services/feedbackStore'

interface FeedbackNoticeProps {
  status: 'success' | 'danger'
  message: string
  eventKey?: string | number
  /** Workflow actions stay in the page; they are never put inside the toast. */
  children?: ReactNode
}

/** Publishes a three-second global toast without reserving space in the page. */
export function FeedbackNotice({ status, message, eventKey, children }: FeedbackNoticeProps) {
  const id = useId()
  useEffect(() => {
    if (message) showFeedback({ key: `${id}:${status}:${eventKey ?? ''}:${message}`, status, message })
  }, [id, status, message, eventKey])
  return children ?? null
}
