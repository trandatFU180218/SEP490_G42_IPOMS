import { createInstance } from 'i18next'
import { initReactI18next } from 'react-i18next'
import { DEFAULT_LANGUAGE, isAppLanguage, LANGUAGE_STORAGE_KEY } from '@/constants/languages'
import { resources } from '@/locales/resources'

function initialLanguage() {
  try {
    const saved = localStorage.getItem(LANGUAGE_STORAGE_KEY)
    return isAppLanguage(saved) ? saved : DEFAULT_LANGUAGE
  } catch {
    return DEFAULT_LANGUAGE
  }
}

export const i18n = createInstance()
// Resources are bundled so the first render never waits for a translation request.
void i18n.use(initReactI18next).init({
  resources,
  lng: initialLanguage(),
  fallbackLng: DEFAULT_LANGUAGE,
  supportedLngs: ['vi', 'en'],
  defaultNS: 'common',
  initAsync: false,
  interpolation: { escapeValue: false },
  react: { useSuspense: false },
})

function persistLanguage(language: string) {
  const normalized = isAppLanguage(language) ? language : DEFAULT_LANGUAGE
  document.documentElement.lang = normalized
  try {
    localStorage.setItem(LANGUAGE_STORAGE_KEY, normalized)
  } catch {
    // Switching still works when browser storage is disabled.
  }
}
i18n.on('languageChanged', persistLanguage)
persistLanguage(i18n.language)

