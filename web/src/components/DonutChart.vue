<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { PieChart } from 'echarts/charts'
import { GraphicComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { readChartPalette, readToken } from '@/theme'
import { usePrefsStore } from '@/stores/prefs'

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
const prefs = usePrefsStore()

function render() {
  if (!chart) return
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
  const center = []
  if (props.centerLabel) {
    center.push({
      type: 'text',
      left: 'center',
      top: props.centerSub ? '42%' : 'middle',
      style: { text: props.centerLabel, fill: ink, fontSize: 18, fontWeight: 700, fontFamily: font },
    })
  }
  if (props.centerSub) {
    center.push({
      type: 'text',
      left: 'center',
      top: '54%',
      style: { text: props.centerSub, fill: muted, fontSize: 12, fontFamily: font },
    })
  }
  chart.setOption(
    {
      tooltip: {
        trigger: 'item',
        valueFormatter: props.valueFormatter,
        backgroundColor: card,
        borderColor: card,
        textStyle: { color: ink },
      },
      series: [
        {
          type: 'pie',
          radius: ['60%', '84%'],
          padAngle: 2,
          itemStyle: { borderRadius: 6 },
          label: { show: false },
          emphasis: { scale: true, scaleSize: 4 },
          data,
        },
      ],
      graphic: center,
    },
    true,
  )
}

onMounted(() => {
  chart = echarts.init(el.value)
  chart.on('click', (p) => emit('select', props.data[p.dataIndex]))
  render()
  // 画布文字不会触发网页字体下载：数字字体还没加载时会先用后备字体画，加载完再画一次
  document.fonts?.ready.then(render, () => {})
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})
watch(
  () => [props.data, props.centerLabel, props.centerSub, prefs.resolvedMode, prefs.theme],
  () => requestAnimationFrame(render),
  { deep: true },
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
