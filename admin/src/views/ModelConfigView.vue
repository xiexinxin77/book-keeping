<script setup>
import { useI18n } from 'vue-i18n'
const { t } = useI18n()
</script>

<template>
  <el-card :header="t('admin.modelConfig')">
    <el-empty :description="t('admin.modelConfigTodo')" />
  </el-card>
</template>
