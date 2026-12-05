import { darkTheme } from 'naive-ui'

/**
 * Naive UI 的主题：从 tokens.less 的 --sj-* 设计变量生成 themeOverrides，皮肤和深浅色切换后重新生成。
 *
 * 为什么不直接把 var(--sj-primary) 传给 Naive：Naive 会用主色计算悬停、按下、半透明等派生色，
 * 必须是真实的颜色值。所以这里按「皮肤 + 深浅色」读出变量的实际值再交给它。
 * 新增皮肤只需要改 tokens.less，这里不用动。
 */

/** 用一个隐藏元素读某个皮肤 / 深浅色下的设计变量（选择器匹配任意元素，不依赖 <html> 当前状态） */
function readTokens(theme, mode) {
  const probe = document.createElement('div')
  probe.dataset.theme = theme
  probe.dataset.mode = mode
  probe.style.display = 'none'
  document.body.appendChild(probe)
  const style = getComputedStyle(probe)
  const get = (name) => style.getPropertyValue(`--sj-${name}`).trim()
  const names = [
    'bg',
    'card',
    'ink',
    'muted',
    'divider',
    'primary',
    'primary-text',
    'on-primary',
    'soft',
    'soft-text',
    'accent',
    'on-accent',
    'focus',
    'income',
    'danger',
    'overlay',
    'font-body',
    'font-num',
    'radius-sm',
    'radius-md',
    'radius-lg',
    'radius-pill',
    'ease-standard',
    'ease-out',
    'ease-in',
  ]
  const tokens = Object.fromEntries(names.map((n) => [n, get(n)]))
  probe.remove()
  return tokens
}

// ---------- 颜色小工具（只支持 #rgb / #rrggbb / rgb() / rgba()，tokens 里都是这几种） ----------

function parse(color) {
  const c = color.trim()
  if (c.startsWith('#')) {
    let hex = c.slice(1)
    if (hex.length === 3) hex = [...hex].map((x) => x + x).join('')
    return [0, 2, 4].map((i) => parseInt(hex.slice(i, i + 2), 16)).concat(1)
  }
  const m = c.match(/rgba?\(([^)]+)\)/)
  if (!m) return [0, 0, 0, 1]
  const [r, g, b, a = '1'] = m[1].split(/[\s,/]+/).filter(Boolean)
  return [Number(r), Number(g), Number(b), Number(a)]
}

const toRgba = ([r, g, b, a]) => `rgba(${Math.round(r)}, ${Math.round(g)}, ${Math.round(b)}, ${+a.toFixed(3)})`

/** 把 a 往 b 混合 weight（0~1） */
function mix(a, b, weight) {
  const x = parse(a)
  const y = parse(b)
  return toRgba(x.map((v, i) => v + (y[i] - v) * weight))
}

/** 改透明度 */
function alpha(color, a) {
  const [r, g, b] = parse(color)
  return toRgba([r, g, b, a])
}

// ---------- 生成 ----------

/**
 * @param {string} theme 皮肤名（grape / strawberry …）
 * @param {'light' | 'dark'} mode
 * @returns {{ theme: import('naive-ui').GlobalTheme | null, overrides: import('naive-ui').GlobalThemeOverrides }}
 */
export function buildNaiveTheme(theme, mode) {
  const t = readTokens(theme, mode)
  const dark = mode === 'dark'
  const white = '#ffffff'
  const black = '#000000'
  const hover = (c) => mix(c, white, 0.14)
  const pressed = (c) => mix(c, black, dark ? 0.18 : 0.12)

  const focusRing = `0 0 0 3px ${alpha(t.focus, 0.18)}`
  const inputBorder = `1.5px solid ${t.divider}`
  const inputBorderHover = `1.5px solid ${mix(t.divider, t.focus, 0.5)}`
  const inputBorderFocus = `1.5px solid ${t.focus}`
  const pill = t['radius-pill'] || '999px'
  // 浅色下的错误提示图标放在深色底的提示条上，用亮一点的红
  const toastError = dark ? t.danger : mix(t.danger, white, 0.4)

  const primaryText = {
    textColorPrimary: t['on-primary'],
    textColorHoverPrimary: t['on-primary'],
    textColorPressedPrimary: t['on-primary'],
    textColorFocusPrimary: t['on-primary'],
    textColorDisabledPrimary: t['on-primary'],
  }

  /** @type {import('naive-ui').GlobalThemeOverrides} */
  const overrides = {
    common: {
      primaryColor: t.primary,
      primaryColorHover: hover(t.primary),
      primaryColorPressed: pressed(t.primary),
      primaryColorSuppl: hover(t.primary),
      infoColor: t['primary-text'],
      infoColorHover: hover(t['primary-text']),
      infoColorPressed: pressed(t['primary-text']),
      infoColorSuppl: hover(t['primary-text']),
      successColor: t.income,
      successColorHover: hover(t.income),
      successColorPressed: pressed(t.income),
      successColorSuppl: hover(t.income),
      errorColor: t.danger,
      errorColorHover: hover(t.danger),
      errorColorPressed: pressed(t.danger),
      errorColorSuppl: hover(t.danger),

      textColorBase: t.ink,
      textColor1: t.ink,
      textColor2: t.ink,
      textColor3: t.muted,
      placeholderColor: mix(t.muted, t.card, 0.25),
      iconColor: t.muted,

      baseColor: t.card,
      bodyColor: t.bg,
      cardColor: t.card,
      modalColor: t.card,
      popoverColor: t.card,
      tableColor: t.card,
      inputColor: t.card,
      actionColor: t.bg,
      tabColor: t.soft,
      hoverColor: t.soft,
      pressedColor: mix(t.soft, t.primary, 0.12),
      borderColor: t.divider,
      dividerColor: t.divider,

      fontFamily: t['font-body'],
      fontFamilyMono: t['font-num'],
      fontSize: '14px',
      fontSizeMedium: '14px',
      fontSizeLarge: '16px',
      fontWeightStrong: '700',
      borderRadius: t['radius-sm'],
      borderRadiusSmall: '8px',
      heightMedium: '40px',
      heightLarge: '48px',
      // 缓动曲线和我们自己的动效统一（tokens.less 的 --sj-ease-*）
      ...(t['ease-standard'] && { cubicBezierEaseInOut: t['ease-standard'] }),
      ...(t['ease-out'] && { cubicBezierEaseOut: t['ease-out'] }),
      ...(t['ease-in'] && { cubicBezierEaseIn: t['ease-in'] }),
      boxShadow2: dark ? '0 16px 40px rgba(0, 0, 0, 0.45)' : '0 16px 40px rgba(20, 12, 30, 0.16)',
    },
    Button: {
      borderRadiusTiny: pill,
      borderRadiusSmall: pill,
      borderRadiusMedium: pill,
      borderRadiusLarge: pill,
      fontWeight: '600',
      ...primaryText,
      // 文字按钮、幽灵按钮用「主色文字」：草莓粉只适合做填充，文字要用深一档的颜色
      textColorTextPrimary: t['primary-text'],
      textColorTextHoverPrimary: t['primary-text'],
      textColorTextPressedPrimary: pressed(t['primary-text']),
      textColorTextFocusPrimary: t['primary-text'],
      textColorGhostPrimary: t['primary-text'],
      textColorGhostHoverPrimary: t['primary-text'],
      textColorGhostPressedPrimary: pressed(t['primary-text']),
      textColorGhostFocusPrimary: t['primary-text'],
      borderPrimary: `1px solid ${t.primary}`,
      // 次要按钮（secondary）：浅色底
      colorSecondary: t.soft,
      colorSecondaryHover: mix(t.soft, t.primary, 0.1),
      colorSecondaryPressed: mix(t.soft, t.primary, 0.18),
      textColor: t.ink,
    },
    Input: {
      borderRadius: t['radius-md'],
      color: t.card,
      colorFocus: t.card,
      border: inputBorder,
      borderHover: inputBorderHover,
      borderFocus: inputBorderFocus,
      boxShadowFocus: focusRing,
      caretColor: t.focus,
      heightLarge: '48px',
    },
    InternalSelection: {
      borderRadius: t['radius-md'],
      color: t.card,
      colorActive: t.card,
      border: inputBorder,
      borderHover: inputBorderHover,
      borderActive: inputBorderFocus,
      borderFocus: inputBorderFocus,
      boxShadowActive: focusRing,
      boxShadowFocus: focusRing,
      caretColor: t.focus,
    },
    InternalSelectMenu: {
      borderRadius: t['radius-md'],
      optionColorActive: t.soft,
      optionColorActivePending: mix(t.soft, t.primary, 0.1),
      optionColorPending: mix(t.soft, t.card, 0.4),
      optionTextColorActive: t['soft-text'],
      optionCheckColor: t['soft-text'],
      groupHeaderTextColor: t.muted,
    },
    InputNumber: {
      peers: { Input: { borderRadius: pill } },
    },
    DatePicker: {
      itemColorActive: t.primary,
      itemTextColorActive: t['on-primary'],
      itemTextColorCurrent: t['primary-text'],
      itemColorHover: t.soft,
      itemColorIncluded: alpha(t.primary, 0.15),
      itemBorderRadius: '10px',
      panelColor: t.card,
      panelBorderRadius: t['radius-lg'],
      calendarTitleFontWeight: '700',
      peers: { Button: primaryText },
    },
    Card: {
      borderRadius: t['radius-lg'],
      color: t.card,
      colorModal: t.card,
      titleFontWeight: '700',
      titleFontSizeHuge: '20px',
      titleFontSizeMedium: '20px',
      paddingMedium: '20px 20px 20px',
      paddingHuge: '20px 20px 20px',
    },
    Popover: {
      borderRadius: t['radius-lg'],
      color: t.card,
      padding: '16px',
    },
    Tabs: {
      colorSegment: t.soft,
      tabColorSegment: t.card,
      tabTextColorSegment: t['soft-text'],
      tabTextColorHoverSegment: t.ink,
      tabTextColorActiveSegment: t.ink,
      tabBorderRadius: pill,
      tabFontWeightActive: '700',
      tabFontSizeMedium: '14px',
      tabPaddingMediumSegment: '4px 14px',
      tabPaddingSmallSegment: '3px 12px',
    },
    Tag: {
      borderRadius: '6px',
      colorCheckable: 'transparent',
      colorHoverCheckable: t.soft,
      colorChecked: t.soft,
      colorCheckedHover: mix(t.soft, t.primary, 0.08),
      colorCheckedPressed: mix(t.soft, t.primary, 0.16),
      textColorChecked: t['soft-text'],
      textColorCheckable: t.ink,
      textColorHoverCheckable: t['soft-text'],
      textColorPressedCheckable: t['soft-text'],
    },
    Message: {
      // 底部轻提示：深色胶囊（墨色底 + 页面底色的字），和原型一致
      borderRadius: pill,
      padding: '10px 18px',
      color: t.ink,
      colorInfo: t.ink,
      colorSuccess: t.ink,
      colorError: t.ink,
      colorWarning: t.ink,
      colorLoading: t.ink,
      textColor: t.bg,
      textColorInfo: t.bg,
      textColorSuccess: t.bg,
      textColorError: t.bg,
      textColorWarning: t.bg,
      textColorLoading: t.bg,
      iconColorInfo: t.accent,
      iconColorSuccess: t.accent,
      iconColorWarning: t.accent,
      iconColorError: toastError,
      iconColorLoading: t.accent,
    },
    Alert: {
      borderRadius: t['radius-md'],
    },
    Divider: {
      color: t.divider,
      textColor: t.muted,
    },
    Empty: {
      textColor: t.muted,
      iconColor: t.muted,
    },
    Avatar: {
      color: t.soft,
    },
  }
  return { theme: dark ? darkTheme : null, overrides }
}
