import { StyleProvider } from '@ant-design/cssinjs'
import { App as AntdApp, ConfigProvider } from 'antd'
import enGB from 'antd/locale/en_GB'
import viVN from 'antd/locale/vi_VN'
import dayjs from 'dayjs'
import 'dayjs/locale/vi'
import 'dayjs/locale/en-gb'
import { useEffect, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { antdTheme } from '@/styles/antdTheme'

export function UiProvider({ children }: { children: ReactNode }) {
  const { i18n } = useTranslation()
  const english = i18n.resolvedLanguage === 'en'
  useEffect(() => { dayjs.locale(english ? 'en-gb' : 'vi') }, [english])
  return (
    <StyleProvider layer>
      <ConfigProvider locale={english ? enGB : viVN} theme={antdTheme}>
        <AntdApp component={false}>{children}</AntdApp>
      </ConfigProvider>
    </StyleProvider>
  )
}

