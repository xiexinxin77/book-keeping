<script setup>
import { ref, watch } from 'vue'

/**
 * 会左右滑动的一小段文字（月份 / 年份标题）：value 变大从右边滑进来，变小从左边滑进来。
 * value 用可以比较大小的字符串或数字，如 '2026-12'、'2026'；text 是要显示的文字。
 */
const props = defineProps({
  value: { type: [String, Number], required: true },
  text: { type: String, required: true },
})

const dir = ref('next')
watch(
  () => props.value,
  (v, old) => {
    dir.value = String(v) < String(old) ? 'prev' : 'next'
  },
)
</script>

<template>
  <span class="slide-text">
    <Transition :name="`sj-slide-${dir}`" mode="out-in">
      <span :key="value" class="inner">{{ text }}</span>
    </Transition>
  </span>
</template>

<style lang="less" scoped>
.slide-text {
  display: inline-block;
}
.inner {
  display: inline-block;
}
</style>
