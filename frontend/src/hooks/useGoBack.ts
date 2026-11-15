import { useNavigate } from 'react-router'

/**
 * True when the app has an earlier entry in its history (React Router keeps the index in `history.state.idx`); false when the
 * page was opened directly (link, reload, new tab).
 */
export const hasAppHistory = () => ((window.history.state as { idx?: number } | null)?.idx ?? 0) > 0

/**
 * Back to the previous screen (the one the user came from). When the page was opened directly there is no previous screen
 * in the app, so it goes to `fallback` instead, replacing the current entry.
 */
export function useGoBack() {
  const navigate = useNavigate()
  return (fallback: string) => {
    if (hasAppHistory()) navigate(-1)
    else navigate(fallback, { replace: true })
  }
}
