import type { ThemeConfig } from 'antd'

/** Shared Ant Design configuration. Tailwind remains responsible for page layout. */
export const antdTheme: ThemeConfig = {
  components: {
    Button: { borderRadiusLG: 2, primaryShadow: 'none', defaultShadow: 'none' },
    Input: { borderRadiusLG: 2 },
    InputNumber: { borderRadiusLG: 2 },
    Select: { borderRadiusLG: 2 },
    DatePicker: { borderRadiusLG: 2 },
  },
  token: {
    colorPrimary: '#163f3c',
    colorText: '#163f3c',
    colorTextHeading: '#163f3c',
    colorTextSecondary: '#526e68',
    colorTextDescription: '#526e68',
    colorTextPlaceholder: '#647c76',
    colorLink: '#163f3c',
    colorLinkHover: '#285c54',
    colorLinkActive: '#10312e',
    borderRadius: 2,
    borderRadiusLG: 4,
    borderRadiusSM: 2,
    borderRadiusXS: 0,
    boxShadow: 'none',
    boxShadowSecondary: 'none',
    fontSize: 14,
    fontFamily: 'Inter, ui-sans-serif, system-ui, -apple-system, "Segoe UI", sans-serif',
    controlHeight: 36,
  },
}
