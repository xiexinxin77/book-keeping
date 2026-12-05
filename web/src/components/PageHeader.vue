<script setup>
import { useI18n } from 'vue-i18n'
import SjIcon from './SjIcon.vue'

defineProps({ title: { type: String, required: true } })
const { t } = useI18n()
</script>

<template>
  <header class="page-header">
    <RouterLink class="icon-btn" :to="{ name: 'home' }" :aria-label="t('nav.back')">
      <SjIcon name="back" />
    </RouterLink>
    <h1>{{ title }}</h1>
    <div class="actions"><slot /></div>
  </header>
</template>

<style scoped>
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
.icon-btn {
  width: 44px;
  height: 44px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  background: var(--sj-card);
  color: var(--sj-ink);
  box-shadow: var(--sj-shadow-card);
}
</style>
