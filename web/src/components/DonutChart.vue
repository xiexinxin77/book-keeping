<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { PieChart } from 'echarts/charts'
import { GraphicComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { readChartPalette, readToken } from '@/theme'
import { usePrefsStore } from '@/stores/prefs'
import { readDuration } from '@/composables/useMotion'

// 按需引入，减小打包体积；以后新增图表类型在这里注册
echarts.use([PieChart, TooltipComponent, GraphicComponent, CanvasRenderer])

const props = defineProps({
  /** [{ name, value, colorIndex? }]；colorIndex 是 --sj-chart-N 的下标（0 起），不传就按顺序取 */
  data: { type: Array, required: true },
  centerLabel: { type: String, default: '' },
  /** 中间第二行的小字（如「支出」「餐饮」） */
  centerSub: { type: String, default: '' },
  /** tooltip 里的金额格式，默认按「元」显示 */
  valueFormatter: { type: Function, default: (v) => `¥${Number(v).toFixed(2)}` },
  height: { type: Number, default: 220 },
  /** 无障碍：图的文字说明 */
  label: { type: String, default: '' },
})
const emit = defineEmits(['select'])

const el = ref(null)
let chart
let observer
let drawn = false // 画过一次以后，才需要显式删掉不用的中间文字
const prefs = usePrefsStore()

/**
 * 动画：第一次画是「展开」入场；之后数据变了（翻月、下钻）各扇区平滑过渡到新角度；
 * 只是换皮肤 / 深浅色 / 字体加载完时不播动画，直接换颜色。时长取 --sj-dur-chart（减少动态效果时为 0）。
 */
function render({ animate = true } = {}) {
  if (!chart) return
  const dur = animate ? readDuration('chart') : 0
  // 颜色从 CSS 变量读取，切换主题 / 深浅色后重新渲染即可跟随
  const palette = readChartPalette()
  const ink = readToken('ink')
  const muted = readToken('muted')
  const card = readToken('card')
  const font = getComputedStyle(document.documentElement).getPropertyValue('--sj-font-num').trim() || 'sans-serif'
  const data = props.data.map((d, i) => ({
    ...d,
    itemStyle: { color: palette[(d.colorIndex ?? i) % palette.length] },
  }))
  // 中间的文字用固定 id 合并更新；不需要时显式删掉（setOption 是合并模式，不删会留着旧的）
  const center = []
  if (props.centerLabel) {
    center.push({
      id: 'center-label',
      type: 'text',
      left: 'center',
      top: props.centerSub ? '42%' : 'middle',
      style: { text: props.centerLabel, fill: ink, fontSize: 18, fontWeight: 700, fontFamily: font },
    })
  } else if (drawn) {
    center.push({ id: 'center-label', $action: 'remove' })
  }
  if (props.centerSub) {
    center.push({
      id: 'center-sub',
      type: 'text',
      left: 'center',
      top: '54%',
      style: { text: props.centerSub, fill: muted, fontSize: 12, fontFamily: font },
    })
  } else if (drawn) {
    center.push({ id: 'center-sub', $action: 'remove' })
  }
  chart.setOption({
    animation: dur >= 16,
    animationDuration: dur,
    animationEasing: 'cubicOut',
    animationDurationUpdate: dur * 0.7,
    animationEasingUpdate: 'cubicInOut',
    tooltip: {
      trigger: 'item',
      valueFormatter: props.valueFormatter,
      backgroundColor: card,
      borderColor: card,
      textStyle: { color: ink },
    },
    series: [
      {
        id: 'main',
        type: 'pie',
        animationType: 'expansion',
        radius: ['60%', '84%'],
        padAngle: 2,
        itemStyle: { borderRadius: 6 },
        label: { show: false },
        emphasis: { scale: true, scaleSize: 4 },
        data,
      },
    ],
    graphic: center,
  })
  drawn = true
}

onMounted(() => {
  chart = echarts.init(el.value)
  chart.on('click', (p) => emit('select', props.data[p.dataIndex]))
  render()
  // 画布文字不会触发网页字体下载：数字字体还没加载时会先用后备字体画，加载完再画一次（不重播动画）
  if (document.fonts && document.fonts.status !== 'loaded') {
    document.fonts.ready.then(() => render({ animate: false }), () => {})
  }
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})
watch(
  () => [props.data, props.centerLabel, props.centerSub],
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
  <div ref="el" class="donut" :style="{ height: `${height}px` }" role="img" :aria-label="label || undefined" />
</template>

<style lang="less" scoped>
.donut {
  width: 100%;
}
</style>
