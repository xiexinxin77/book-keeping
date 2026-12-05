<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import SjIcon from './SjIcon.vue'

/**
 * 新建 / 编辑分类弹窗。
 * 新建：category 为空，可选「放在」一级或某个一级分类下。
 * 编辑：默认分类只能换图标和颜色；自定义分类还能改名、删除。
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

const dialog = ref(null)
const nameInput = ref(null)
const name = ref('')
const icon = ref('')
const color = ref(COLORS[0])
const parentId = ref(null)
const localError = ref('')
const confirmingDelete = ref(false)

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
const canDelete = computed(() => isEdit.value && !isSystem.value && !props.category.children?.length)

function displayName(c) {
  return locale.value === 'en-US' ? c.nameEn : c.nameZh
}

function reset() {
  localError.value = ''
  confirmingDelete.value = false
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
    if (!dialog.value) return
    if (open) {
      reset()
      if (!dialog.value.open) dialog.value.showModal()
      await nextTick()
      if (!isSystem.value) nameInput.value?.focus()
    } else if (dialog.value.open) {
      dialog.value.close()
    }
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
  if (!confirmingDelete.value) {
    confirmingDelete.value = true
    return
  }
  emit('delete')
}
</script>

<template>
  <dialog ref="dialog" class="sj-dialog" aria-labelledby="cat-dialog-title" @close="emit('close')">
    <form class="body" @submit.prevent="submit">
      <div class="head">
        <span class="preview" :style="{ '--c': color }" aria-hidden="true">{{ icon }}</span>
        <h2 id="cat-dialog-title">{{ title }}</h2>
        <button type="button" class="sj-icon-btn" :aria-label="t('common.cancel')" @click="emit('close')">
          <SjIcon name="close" />
        </button>
      </div>

      <label class="field">
        <span class="label">{{ t('categories.name') }}</span>
        <input
          ref="nameInput"
          v-model="name"
          class="sj-input"
          maxlength="15"
          :placeholder="t('categories.namePlaceholder')"
          :disabled="isSystem"
        />
        <small v-if="isSystem" class="sj-muted">{{ t('categories.systemNameHint') }}</small>
      </label>

      <label v-if="!isEdit" class="field">
        <span class="label">{{ t('categories.parent') }}</span>
        <select v-model="parentId" class="sj-input">
          <option :value="null">{{ t('categories.topLevel') }}</option>
          <option v-for="p in parents" :key="p.id" :value="p.id">{{ p.icon }} {{ displayName(p) }}</option>
        </select>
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

      <p v-if="localError || error" class="sj-error" role="alert">{{ localError || error }}</p>

      <div class="foot">
        <button
          v-if="canDelete"
          type="button"
          class="delete"
          :class="{ confirming: confirmingDelete }"
          :disabled="busy"
          @click="onDelete"
        >
          <SjIcon name="trash" :size="18" />
          {{ confirmingDelete ? t('categories.deleteConfirm', { name: displayName(category) }) : t('categories.delete') }}
        </button>
        <span class="spacer" />
        <button type="button" class="sj-btn-ghost" @click="emit('close')">{{ t('common.cancel') }}</button>
        <button type="submit" class="sj-btn-primary" :disabled="busy">
          {{ busy ? t('common.saving') : t('common.save') }}
        </button>
      </div>
      <small v-if="isEdit && !isSystem" class="sj-muted hint">{{ t('categories.deleteHint') }}</small>
    </form>
  </dialog>
</template>

<style scoped>
.body {
  display: flex;
  flex-direction: column;
  gap: var(--sj-space-4);
  padding: var(--sj-space-5);
}
.head {
  display: flex;
  align-items: center;
  gap: var(--sj-space-3);
}
.head h2 {
  flex: 1;
  margin: 0;
  font-size: var(--sj-fs-lg);
  font-weight: var(--sj-fw-bold);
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
.sj-input:disabled {
  opacity: 0.7;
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
}
.icon-opt[aria-pressed='true'] {
  border-color: var(--sj-ink);
  background: color-mix(in srgb, var(--c) 22%, var(--sj-card));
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
}
.color-opt[aria-pressed='true'] {
  box-shadow: 0 0 0 2.5px var(--sj-ink);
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
.delete {
  display: inline-flex;
  align-items: center;
  gap: var(--sj-space-1);
  min-height: 36px;
  padding: 0 var(--sj-space-3);
  border: none;
  border-radius: var(--sj-radius-pill);
  background: transparent;
  color: var(--sj-danger);
  font-size: var(--sj-fs-sm);
  cursor: pointer;
}
.delete.confirming {
  background: var(--sj-danger);
  color: #fff;
}
.hint {
  font-size: var(--sj-fs-xs);
}
</style>
