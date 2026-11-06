import { I18nProvider } from 'react-aria-components'
import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'

/** HeroUI v3 uses CSS tokens; React Aria provides locale for accessible controls. */
export function UiProvider({ children }: { children: ReactNode }) {
  const { i18n } = useTranslation()
  return <I18nProvider locale={i18n.resolvedLanguage === 'en' ? 'en-GB' : 'vi-VN'}>{children}</I18nProvider>
}
