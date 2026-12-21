import type { ThemeConfig } from 'ant-design-vue/es/config-provider/context'

/**
 * Ant Design Vue 主题
 * ------------------------------------------------------------------
 * 与 styles/tokens.css 保持一致，保证「原生组件」和「自定义样式」同色系。
 */
export const antdTheme = {
  token: {
    colorPrimary: '#7359ee',
    colorInfo: '#6f82c5',
    colorLink: '#5f46d2',
    colorLinkHover: '#7359ee',
    colorSuccess: '#48805d',
    colorWarning: '#ab834b',
    colorError: '#bb5366',
    colorTextBase: '#222333',
    colorText: '#585b6e',
    colorTextSecondary: '#767a8e',
    colorBorder: '#e5e5ed',
    colorBorderSecondary: '#efeff4',
    colorBgLayout: '#ffffff',
    colorBgContainer: '#ffffff',
    colorBgElevated: '#ffffff',
    borderRadius: 10,
    borderRadiusLG: 16,
    borderRadiusSM: 8,
    controlHeight: 40,
    fontSize: 14,
    fontFamily:
      "'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'HarmonyOS Sans SC', 'Hiragino Sans GB', 'Microsoft YaHei', 'Noto Sans SC', sans-serif",
    boxShadow: 'none',
    boxShadowSecondary: '0 8px 24px rgba(34, 35, 51, 0.08)',
    wireframe: false,
  },
  components: {
    Button: {
      fontWeight: 600,
      primaryShadow: 'none',
      defaultShadow: 'none',
      dangerShadow: 'none',
      borderRadius: 10,
      controlHeight: 40,
      controlHeightLG: 48,
    },
    Card: {
      borderRadiusLG: 12,
      paddingLG: 22,
      headerFontSize: 15,
    },
    Input: {
      borderRadius: 9,
      controlHeight: 42,
      activeShadow: '0 0 0 2px rgba(115, 89, 238, 0.14)',
    },
    InputNumber: {
      borderRadius: 9,
      controlHeight: 42,
    },
    Select: {
      borderRadius: 3,
      controlHeight: 42,
      optionSelectedBg: '#f0edff',
      optionSelectedColor: '#5943d2',
    },
    Table: {
      headerBg: '#f7f7fa',
      headerColor: '#585b6e',
      headerSplitColor: 'transparent',
      rowHoverBg: '#f8f8fb',
      borderColor: '#efeff4',
      cellPaddingBlock: 14,
    },
    Menu: {
      itemBorderRadius: 8,
      itemHeight: 44,
      itemSelectedBg: '#f0edff',
      itemSelectedColor: '#5943d2',
      itemHoverBg: '#f8f8fb',
      itemMarginInline: 8,
      groupTitleColor: '#9396a7',
    },
    Modal: {
      borderRadiusLG: 6,
      contentBg: '#ffffff',
      headerBg: 'transparent',
      titleFontSize: 17,
    },
    Tabs: {
      itemSelectedColor: '#5943d2',
      itemColor: '#767a8e',
      inkBarColor: '#7359ee',
      horizontalItemGutter: 6,
    },
    Tag: {
      defaultBg: '#f1f1f7',
      defaultColor: '#585b6e',
      borderRadiusSM: 8,
    },
    Progress: {
      defaultColor: '#7359ee',
      remainingColor: '#efeff4',
    },
    Pagination: {
      itemActiveBg: '#7359ee',
      borderRadius: 8,
    },
    Segmented: {
      itemSelectedBg: '#ffffff',
      itemSelectedColor: '#303144',
      trackBg: '#f1f1f7',
    },
    Descriptions: {
      labelBg: 'transparent',
      titleMarginBottom: 12,
    },
    Upload: {
      colorBorder: 'rgba(115, 89, 238, 0.24)',
    },
    Empty: {
      colorTextDescription: '#9396a7',
    },
    Message: {
      contentBg: 'rgba(255, 255, 255, 0.96)',
    },
    Dropdown: {
      borderRadiusLG: 4,
    },
    Form: {
      labelColor: '#585b6e',
      labelFontSize: 13,
    },
  },
} as ThemeConfig

export default antdTheme
