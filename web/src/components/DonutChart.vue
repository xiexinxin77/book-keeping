<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { PieChart } from 'echarts/charts'
import { GraphicComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { readChartPalette, readToken } from '@sugarjar/shared'
import { usePrefsStore } from '@/stores/prefs'

// 按需引入，减小打包体积；以后新增图表类型在这里注册
echarts.use([PieChart, TooltipComponent, GraphicComponent, CanvasRenderer])

const props = defineProps({
  /** [{ name, value }] */
  data: { type: Array, required: true },
  centerLabel: { type: String, default: '' },
})

const el = ref(null)
let chart
let observer
const prefs = usePrefsStore()

function render() {
  if (!chart) return
  // 颜色从 CSS 变量读取，切换主题 / 深浅色后重新渲染即可跟随
  chart.setOption(
    {
      color: readChartPalette(),
      tooltip: { trigger: 'item', valueFormatter: (v) => `¥${Number(v).toFixed(2)}` },
      series: [
        {
          type: 'pie',
          radius: ['58%', '82%'],
          padAngle: 2,
          itemStyle: { borderRadius: 6 },
          label: { show: false },
          data: props.data,
        },
      ],
      graphic: props.centerLabel
        ? [
            {
              type: 'text',
              left: 'center',
              top: 'middle',
              style: { text: props.centerLabel, fill: readToken('ink'), fontSize: 18, fontWeight: 700, fontFamily: 'Outfit' },
            },
          ]
        : [],
    },
    true,
  )
}

onMounted(() => {
  chart = echarts.init(el.value)
  render()
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})
watch(() => [props.data, prefs.resolvedMode, prefs.theme], () => requestAnimationFrame(render), { deep: true })
onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
})
</script>

<template>
  <div ref="el" class="donut" />
</template>

<style scoped>
.donut {
  width: 100%;
  height: 220px;
}
</style>
