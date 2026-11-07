import { Alert } from '@heroui/react'
import { useEffect, useState, type ReactNode } from 'react'

interface FeedbackNoticeProps {
  status: 'success' | 'danger'
  message: string
  eventKey?: string | number
  autoDismiss?: boolean
  className?: string
  children?: ReactNode
}

/** Each operation gets a fresh five-second lifetime, even for an identical message. */
export function FeedbackNotice(props: FeedbackNoticeProps) {
  return <Notice key={`${props.eventKey ?? ''}:${props.message}`} {...props} />
}

function Notice({ status, message, autoDismiss = true, className, children }: FeedbackNoticeProps) {
  const [hidden, setHidden] = useState(false)
  useEffect(() => {
    if (!autoDismiss) return
    const timer = window.setTimeout(() => setHidden(true), 5000)
    return () => window.clearTimeout(timer)
  }, [autoDismiss])
  if (hidden) return null
  return <Alert status={status} className={className} role={status === 'danger' ? 'alert' : 'status'}>
    <Alert.Indicator />
    <Alert.Content><Alert.Description>{message}</Alert.Description>{children}</Alert.Content>
  </Alert>
}
