<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, MarkLineComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { LegacyGridContainLabel } from 'echarts/features'
import { readToken } from '@/theme'
import { usePrefsStore } from '@/stores/prefs'
import { readDuration } from '@/composables/useMotion'

// ECharts 6 的 grid.containLabel 需要单独引入 LegacyGridContainLabel
echarts.use([LineChart, GridComponent, TooltipComponent, MarkLineComponent, CanvasRenderer, LegacyGridContainLabel])

/**
 * 统计页的趋势折线：只画一条线（当前看的支出或收入），颜色用 --sj-expense / --sj-income，跟皮肤走。
 * 可选一条虚线平均线。点某个点会 emit('select', point)。
 */
const props = defineProps({
  /** [{ key, label, title, value }]：label 是横轴文字，title 是 tooltip 标题，value 单位是分 */
  points: { type: Array, required: true },
  /** 线的颜色用哪个设计变量：'expense' | 'income' */
  tone: { type: String, default: 'expense' },
  /** 平均线（分），不画就传 null */
  average: { type: Number, default: null },
  averageLabel: { type: String, default: '' },
  valueFormatter: { type: Function, required: true },
  /** 横轴紧凑的金额（如 ¥1.2k） */
  axisFormatter: { type: Function, required: true },
  clickable: { type: Boolean, default: false },
  height: { type: Number, default: 240 },
  label: { type: String, default: '' },
})
const emit = defineEmits(['select'])

const el = ref(null)
let chart
let observer
const prefs = usePrefsStore()

/**
 * 动画：第一次画是从左往右「画出」折线；之后数据变了平滑过渡；换皮肤 / 深浅色 / 字体加载完不播动画。
 * 时长取 --sj-dur-chart（减少动态效果时为 0）。
 */
function render({ animate = true } = {}) {
  if (!chart) return
  const dur = animate ? readDuration('chart') : 0
  const color = readToken(props.tone)
  const ink = readToken('ink')
  const muted = readToken('muted')
  const line = readToken('divider') || muted
  const card = readToken('card')
  const font = getComputedStyle(document.documentElement).getPropertyValue('--sj-font-num').trim() || 'sans-serif'
  chart.setOption({
    animation: dur >= 16,
    animationDuration: dur,
    animationEasing: 'cubicOut',
    animationDurationUpdate: dur * 0.7,
    animationEasingUpdate: 'cubicInOut',
    textStyle: { fontFamily: font },
    grid: { left: 8, right: 16, top: 24, bottom: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: card,
      borderColor: card,
      textStyle: { color: ink },
      axisPointer: { type: 'line', lineStyle: { color: muted, type: 'dashed' } },
      formatter: (ps) => {
        const p = props.points[ps[0].dataIndex]
        return `<div style="font-size:12px;color:${muted}">${p.title}</div><b>${props.valueFormatter(p.value)}</b>`
      },
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: props.points.map((p) => p.label),
      axisLine: { lineStyle: { color: line } },
      axisTick: { show: false },
      axisLabel: { color: muted, hideOverlap: true },
    },
    yAxis: {
      type: 'value',
      splitNumber: 3,
      axisLabel: { color: muted, formatter: props.axisFormatter },
      splitLine: { lineStyle: { color: line, type: 'dashed' } },
    },
    series: [
      {
        id: 'main',
        type: 'line',
        data: props.points.map((p) => p.value),
        smooth: 0.3,
        showSymbol: false,
        symbolSize: 8,
        lineStyle: { width: 2, color },
        itemStyle: { color, borderColor: card, borderWidth: 2 },
        emphasis: { focus: 'none', scale: 1.4 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: hexAlpha(color, 0.22) },
            { offset: 1, color: hexAlpha(color, 0) },
          ]),
        },
        markLine:
          props.average != null && props.average > 0
            ? {
                silent: true,
                symbol: 'none',
                lineStyle: { color: muted, type: 'dashed', width: 1 },
                label: {
                  position: 'insideEndTop',
                  color: muted,
                  formatter: () => `${props.averageLabel} ${props.valueFormatter(props.average)}`,
                },
                data: [{ yAxis: props.average }],
              }
            : { data: [] }, // 合并模式下要显式清空，否则旧的平均线会留着
      },
    ],
  })
}

/** '#rrggbb' → rgba，用于面积渐变 */
function hexAlpha(hex, a) {
  const m = /^#?([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})$/i.exec(hex.trim())
  if (!m) return hex
  return `rgba(${parseInt(m[1], 16)}, ${parseInt(m[2], 16)}, ${parseInt(m[3], 16)}, ${a})`
}

onMounted(() => {
  chart = echarts.init(el.value)
  // 点图上任意位置都能选中：取十字准线当前指着的那个横轴下标（不必正好点在圆点上）
  let hoverIndex = -1
  chart.on('updateAxisPointer', (e) => {
    const info = e.axesInfo?.[0]
    hoverIndex = info ? Number(info.value) : -1
  })
  chart.getZr().on('click', () => {
    if (!props.clickable) return
    const p = props.points[hoverIndex]
    if (p) emit('select', p)
  })
  render()
  if (document.fonts && document.fonts.status !== 'loaded') {
    document.fonts.ready.then(() => render({ animate: false }), () => {})
  }
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})
watch(
  () => [props.points, props.tone, props.average],
  () => requestAnimationFrame(() => render()),
  { deep: true },
)
watch(
  () => [prefs.resolvedMode, prefs.theme],
  () => requestAnimationFrame(() => render({ animate: false })),
)
onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
})
</script>

<template>
  <div
    ref="el"
    class="trend"
    :class="{ clickable }"
    :style="{ height: `${height}px` }"
    role="img"
    :aria-label="label || undefined"
  />
</template>

<style lang="less" scoped>
.trend {
  width: 100%;
}
.clickable {
  cursor: pointer;
}
</style>
