<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Trash2 } from 'lucide-vue-next'
import { NAlert, NButton, NInput, NModal, NPopconfirm, NSelect } from 'naive-ui'

/**
 * 新建 / 编辑分类弹窗。
 * 新建：category 为空，可选「放在」一级或某个一级分类下。
 * 编辑：默认分类只能换图标和颜色；自定义分类还能改名、删除。
 * 弹窗、输入框、下拉、按钮用 Naive UI；图标和颜色格子保留手写。
 */
const props = defineProps({
  open: { type: Boolean, default: false },
  type: { type: String, required: true },
  /** 编辑时传入的分类；新建时为 null */
  category: { type: Object, default: null },
  /** 新建时可选的上级（一级分类列表） */
  parents: { type: Array, default: () => [] },
  defaultParentId: { type: Number, default: null },
  busy: { type: Boolean, default: false },
  error: { type: String, default: '' },
})
const emit = defineEmits(['close', 'save', 'delete'])
const { t, locale } = useI18n()

const ICONS = {
  EXPENSE: ['🍜', '🍱', '🧋', '☕', '🍰', '🍺', '🛒', '🧻', '👗', '💄', '📱', '🎮', '🎬', '🎁', '💐', '💜', '🚇', '🚕', '⛽', '✈️', '🏠', '💡', '🛋️', '🐱', '🐶', '💊', '🏸', '📚', '✂️', '🧧', '👶', '🚬', '🎵', '🧳', '🔧', '📦'],
  INCOME: ['💼', '🏆', '🧑‍💻', '📈', '🧧', '↩️', '💰', '🎁', '🏦', '🪙', '🏠', '💵', '📦', '🎉', '🌟', '🤝'],
}
const COLORS = ['#FF8A5B', '#F2B705', '#E85A9B', '#5847E8', '#8E7CC3', '#3BA4E8', '#4DB6AC', '#0B7A5E', '#E5534B', '#C49A6C', '#6C8EBF', '#9E9BB0']

const nameInput = ref(null)
const name = ref('')
const icon = ref('')
const color = ref(COLORS[0])
const parentId = ref(null)
const localError = ref('')

const isEdit = computed(() => !!props.category)
const isSystem = computed(() => !!props.category?.system)
const icons = computed(() => {
  const list = ICONS[props.type] ?? ICONS.EXPENSE
  return icon.value && !list.includes(icon.value) ? [icon.value, ...list] : list
})
const parentName = computed(() => {
  const p = props.parents.find((x) => x.id === parentId.value)
  return p ? displayName(p) : ''
})
const title = computed(() => {
  if (isEdit.value) return t('categories.editTitle')
  return parentId.value ? t('categories.newChildTitle', { parent: parentName.value }) : t('categories.newTitle')
})
/** 「放在」下拉：一级，或某个一级分类下面（Naive 的下拉把 null 当成「没选」，所以「一级」用 0 表示） */
const TOP = 0
const parentOptions = computed(() => [
  { value: TOP, label: t('categories.topLevel') },
  ...props.parents.map((p) => ({ value: p.id, label: `${p.icon} ${displayName(p)}` })),
])
const canDelete = computed(() => isEdit.value && !isSystem.value && !props.category.children?.length)

function displayName(c) {
  return locale.value === 'en-US' ? c.nameEn : c.nameZh
}

function reset() {
  localError.value = ''
  if (props.category) {
    name.value = displayName(props.category)
    icon.value = props.category.icon
    color.value = props.category.color?.toUpperCase() ?? COLORS[0]
    parentId.value = props.category.parentId ?? null
  } else {
    const parent = props.parents.find((x) => x.id === props.defaultParentId)
    name.value = ''
    icon.value = (ICONS[props.type] ?? ICONS.EXPENSE)[0]
    color.value = parent?.color?.toUpperCase() ?? COLORS[0]
    parentId.value = props.defaultParentId
  }
}

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    reset()
    await nextTick()
    if (!isSystem.value) nameInput.value?.focus()
  },
)

function submit() {
  localError.value = ''
  const n = name.value.trim()
  if (!isSystem.value && !n) {
    localError.value = t('categories.nameRequired')
    nameInput.value?.focus()
    return
  }
  if (isEdit.value) {
    const patch = { icon: icon.value, color: color.value }
    if (!isSystem.value) patch.name = n
    emit('save', patch)
  } else {
    emit('save', { type: props.type, parentId: parentId.value, name: n, icon: icon.value, color: color.value })
  }
}

function onDelete() {
  emit('delete')
}
</script>

<template>
  <NModal
    :show="open"
    preset="card"
    class="sj-modal"
    style="width: min(440px, calc(100vw - 32px))"
    :bordered="false"
    :auto-focus="false"
    :close-aria-label="t('common.cancel')"
    @update:show="(v) => !v && emit('close')"
  >
    <template #header>
      <span class="head">
        <span class="preview" :style="{ '--c': color }" aria-hidden="true">{{ icon }}</span>
        {{ title }}
      </span>
    </template>
    <form class="body" @submit.prevent="submit">
      <label class="field">
        <span class="label">{{ t('categories.name') }}</span>
        <NInput
          ref="nameInput"
          v-model:value="name"
          :maxlength="15"
          :placeholder="t('categories.namePlaceholder')"
          :disabled="isSystem"
        />
        <small v-if="isSystem" class="sj-muted">{{ t('categories.systemNameHint') }}</small>
      </label>

      <label v-if="!isEdit" class="field">
        <span class="label">{{ t('categories.parent') }}</span>
        <NSelect :value="parentId ?? TOP" :options="parentOptions" @update:value="(v) => (parentId = v || null)" />
      </label>

      <fieldset class="field">
        <legend class="label">{{ t('categories.icon') }}</legend>
        <div class="icons">
          <button
            v-for="i in icons"
            :key="i"
            type="button"
            class="icon-opt"
            :aria-pressed="icon === i"
            :aria-label="i"
            :style="{ '--c': color }"
            @click="icon = i"
          >
            {{ i }}
          </button>
        </div>
      </fieldset>

      <fieldset class="field">
        <legend class="label">{{ t('categories.color') }}</legend>
        <div class="colors">
          <button
            v-for="c in COLORS"
            :key="c"
            type="button"
            class="color-opt"
            :aria-pressed="color === c"
            :aria-label="c"
            :style="{ background: c }"
            @click="color = c"
          />
        </div>
      </fieldset>

      <NAlert v-if="localError || error" type="error" :show-icon="false" role="alert">
        {{ localError || error }}
      </NAlert>

      <div class="foot">
        <NPopconfirm
          v-if="canDelete"
          :positive-text="t('common.delete')"
          :negative-text="t('common.cancel')"
          :positive-button-props="{ type: 'error' }"
          @positive-click="onDelete"
        >
          <template #trigger>
            <NButton type="error" quaternary :disabled="busy">
              <template #icon><Trash2 :size="18" /></template>
              {{ t('categories.delete') }}
            </NButton>
          </template>
          {{ t('categories.deleteConfirm', { name: displayName(category) }) }}
        </NPopconfirm>
        <span class="spacer" />
        <NButton secondary @click="emit('close')">{{ t('common.cancel') }}</NButton>
        <NButton type="primary" attr-type="submit" :loading="busy" :disabled="busy">
          {{ t('common.save') }}
        </NButton>
      </div>
      <small v-if="isEdit && !isSystem" class="sj-muted hint">{{ t('categories.deleteHint') }}</small>
    </form>
  </NModal>
</template>

<style lang="less" scoped>
.body {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
}
.head {
  display: flex;
  align-items: center;
  gap: var(--sj-space-3);
}
.preview {
  width: 48px;
  height: 48px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 16px;
  font-size: 26px;
  background: color-mix(in srgb, var(--c) 20%, var(--sj-card));
}
.field {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-2);
  margin: 0;
  padding: 0;
  border: none;
  min-width: 0;
}
.label {
  padding: 0;
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  color: var(--sj-muted);
}
.icons {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(44px, 1fr));
  gap: var(--sj-space-2);
}
.icon-opt {
  height: 44px;
  border: 2px solid transparent;
  border-radius: 14px;
  background: var(--sj-bg);
  font-size: 22px;
  cursor: pointer;
  &[aria-pressed='true'] {
    border-color: var(--sj-ink);
    background: color-mix(in srgb, var(--c) 22%, var(--sj-card));
  }
}
.colors {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sj-space-2);
}
.color-opt {
  width: 36px;
  height: 36px;
  border: 3px solid var(--sj-card);
  border-radius: 50%;
  box-shadow: 0 0 0 1.5px var(--sj-divider);
  cursor: pointer;
  &[aria-pressed='true'] {
    box-shadow: 0 0 0 2.5px var(--sj-ink);
  }
}
.foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sj-space-2);
}
.spacer {
  flex: 1;
}
.hint {
  font-size: var(--sj-fs-xs);
}
</style>
