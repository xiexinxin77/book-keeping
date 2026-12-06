import { onBeforeUnmount, ref, watch } from 'vue'

/**
 * JS 里用到的动效（数字滚动、图表动画）。时长从 tokens.less 的 --sj-dur-* 读，
 * 所以每个皮肤可以不同；系统开了「减少动态效果」时这些变量是 0.01ms，这里就直接跳到结果。
 */

/**
 * 读一个时长变量，返回毫秒。如 readDuration('count') → 650
 * @param {string} name 不带前缀，如 'count'、'chart'、'base'
 */
export function readDuration(name, el = document.documentElement) {
  const raw = getComputedStyle(el).getPropertyValue(`--sj-dur-${name}`).trim()
  const n = parseFloat(raw)
  if (Number.isNaN(n)) return 0
  return raw.endsWith('ms') ? n : n * 1000
}

/** 先快后慢，和 --sj-ease-out 的手感接近 */
const easeOutQuart = (t) => 1 - (1 - t) ** 4

/**
 * 数字滚动：source 变了以后，返回的 ref 在一小段时间内从旧值过渡到新值（整数，单位和 source 一样，通常是分）。
 * source 变成 null / undefined 时保持上一个值不动（页面上会显示「—」），下次有值时从上一个值滚过去，
 * 所以翻月份时金额是从上个月的数滚到这个月的数，而不是从 0 开始。
 * @param {() => number | null | undefined} source
 * @param {{ duration?: string }} [options] duration：用哪个时长变量，默认 'count'
 */
export function useCountUp(source, { duration = 'count' } = {}) {
  const value = ref(0)
  let frame = 0
  let first = true

  function stop() {
    if (frame) cancelAnimationFrame(frame)
    frame = 0
  }

  watch(
    source,
    (target) => {
      if (target === null || target === undefined) return
      stop()
      const from = value.value
      const ms = readDuration(duration)
      // 第一次出现也滚（从 0 开始）；时长太短（减少动态效果）或没有变化时直接给结果
      if (ms < 16 || from === target) {
        value.value = target
        first = false
        return
      }
      const start = performance.now()
      const span = first ? ms : ms * 0.8
      first = false
      const tick = (now) => {
        const p = Math.min((now - start) / span, 1)
        value.value = Math.round(from + (target - from) * easeOutQuart(p))
        frame = p < 1 ? requestAnimationFrame(tick) : 0
      }
      frame = requestAnimationFrame(tick)
    },
    { immediate: true },
  )

  onBeforeUnmount(stop)
  return value
}
