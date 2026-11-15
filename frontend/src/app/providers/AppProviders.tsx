import { NotificationCenter } from '@/components/common/NotificationCenter'
import { QueryClientProvider } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { I18nextProvider } from 'react-i18next'
import { i18n } from '@/services/i18n'
import { AuthProvider } from './AuthProvider'
import { queryClient } from './queryClient'
import { UiProvider } from './UiProvider'

export function AppProviders({ children }: { children: ReactNode }) {
  return (
    <I18nextProvider i18n={i18n}>
      <UiProvider>
        <QueryClientProvider client={queryClient}>
          <AuthProvider>{children}<NotificationCenter /></AuthProvider>
        </QueryClientProvider>
      </UiProvider>
    </I18nextProvider>
  )
}
