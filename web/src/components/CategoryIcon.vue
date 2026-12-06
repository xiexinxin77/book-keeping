<script setup>
import { computed } from 'vue'
import { getCategoryIconSvg } from '@/icons/categoryIcons'

/**
 * 分类彩色矢量图标。
 * 内置 Fluent Emoji Flat 彩色 SVG，跨设备显示统一；若遇到未收录的自定义字符则自动回退为文本显示。
 */
const props = defineProps({
  icon: { type: String, default: '' },
  size: { type: [Number, String], default: null },
})

const svg = computed(() => getCategoryIconSvg(props.icon))
const sizeStyle = computed(() => {
  if (props.size == null) return undefined
  const px = typeof props.size === 'number' ? `${props.size}px` : props.size
  return { width: px, height: px }
})
const textStyle = computed(() => {
  if (props.size == null) return undefined
  const px = typeof props.size === 'number' ? `${props.size}px` : props.size
  return { fontSize: px }
})
</script>

<template>
  <svg
    v-if="svg"
    class="sj-cat-icon"
    viewBox="0 0 32 32"
    :style="sizeStyle"
    aria-hidden="true"
    v-html="svg"
  />
  <span v-else class="sj-cat-icon-text" :style="textStyle" aria-hidden="true">{{ icon }}</span>
</template>

<style lang="less" scoped>
.sj-cat-icon {
  display: inline-block;
  width: 1em;
  height: 1em;
  flex: none;
  vertical-align: -0.15em;
  overflow: hidden;
}
.sj-cat-icon-text {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
  flex: none;
}
</style>
