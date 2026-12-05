<script setup>
/** 页面标题行（导航在全局的 AppHeader / TabBar 里，这里不再放返回按钮） */
defineProps({ title: { type: String, required: true } })
</script>

<template>
  <header class="page-header">
    <h1>{{ title }}</h1>
    <div class="actions"><slot /></div>
  </header>
</template>

<style lang="less" scoped>
.page-header {
  display: flex;
  align-items: center;
  gap: var(--sj-space-3);
  min-height: 48px;
}
h1 {
  flex: 1;
  margin: 0;
  font-size: 22px;
  font-weight: 800;
}
.actions {
  display: flex;
  gap: var(--sj-space-2);
}
</style>
