<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ApiError, ErrorCodes } from '@sugarjar/shared'
import { api } from '@/api/http'

const { t } = useI18n()
const data = ref(null)
const forbidden = ref(false)
const error = ref('')

onMounted(async () => {
  try {
    data.value = await api.admin.overview()
  } catch (e) {
    if (e instanceof ApiError && e.code === ErrorCodes.FORBIDDEN) forbidden.value = true
    else error.value = e instanceof Error ? e.message : String(e)
  }
})
</script>

<template>
  <el-alert v-if="forbidden" :title="t('admin.notAdmin')" type="warning" :closable="false" show-icon />
  <el-alert v-else-if="error" :title="error" type="error" :closable="false" />
  <template v-else-if="data">
    <el-row :gutter="16">
      <el-col :span="6"><el-card><el-statistic :title="t('admin.userCount')" :value="data.userCount" /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic :title="t('admin.ledgerCount')" :value="data.ledgerCount" /></el-card></el-col>
    </el-row>
    <el-row :gutter="16" class="models">
      <el-col :span="12">
        <el-card :header="t('admin.primaryModel')">
          <el-descriptions :column="1" border>
            <el-descriptions-item v-for="(v, k) in data.recognitionPrimary" :key="k" :label="String(k)">{{ v }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card :header="t('admin.fallbackModel')">
          <el-descriptions :column="1" border>
            <el-descriptions-item v-for="(v, k) in data.recognitionFallback" :key="k" :label="String(k)">{{ v }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
  </template>
  <el-skeleton v-else :rows="4" animated />
</template>

<style scoped>
.models {
  margin-top: 16px;
}
</style>
