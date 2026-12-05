<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useLedgerStore } from '@/stores/ledger'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import PageHeader from '@/components/PageHeader.vue'
import SjIcon from '@/components/SjIcon.vue'
import CategoryDialog from '@/components/CategoryDialog.vue'

const { t, locale } = useI18n()
const ledgerStore = useLedgerStore()
const errorText = useErrorText()
const toast = useToast()

const TYPES = ['EXPENSE', 'INCOME']
const type = ref('EXPENSE')
/** 两种类型的分类树都先加载，方便显示数量 */
const trees = reactive({ EXPENSE: [], INCOME: [] })
const loading = ref(true)
const loadError = ref('')
const sorting = ref(false)
const expanded = ref(new Set())

const dialog = reactive({ open: false, category: null, defaultParentId: null, busy: false, error: '' })

const ledgerId = computed(() => ledgerStore.current?.id)
const list = computed(() => trees[type.value])
const countOf = (tp) => trees[tp].reduce((n, c) => n + 1 + c.children.length, 0)
const name = (c) => (locale.value === 'en-US' ? c.nameEn : c.nameZh)
const subtitle = (c) =>
  c.children
    .filter((x) => !x.hidden)
    .map(name)
    .join(locale.value === 'en-US' ? ', ' : '、')

async function load() {
  loadError.value = ''
  try {
    const ledger = await ledgerStore.ensure()
    const [expense, income] = await Promise.all(TYPES.map((tp) => api.category.tree(ledger.id, tp)))
    trees.EXPENSE = expense
    trees.INCOME = income
  } catch (e) {
    loadError.value = errorText(e)
  } finally {
    loading.value = false
  }
}

async function reloadType(tp = type.value) {
  trees[tp] = await api.category.tree(ledgerId.value, tp)
}

function toggle(id) {
  const next = new Set(expanded.value)
  next.has(id) ? next.delete(id) : next.add(id)
  expanded.value = next
}

// ---------- 新建 / 编辑 ----------

function openCreate(parentId = null) {
  Object.assign(dialog, { open: true, category: null, defaultParentId: parentId, busy: false, error: '' })
}
function openEdit(c) {
  Object.assign(dialog, { open: true, category: c, defaultParentId: null, busy: false, error: '' })
}

async function save(payload) {
  dialog.busy = true
  dialog.error = ''
  try {
    if (dialog.category) {
      await api.category.update(ledgerId.value, dialog.category.id, payload)
      toast.show(t('categories.saved'))
    } else {
      const created = await api.category.create(ledgerId.value, payload)
      if (created.parentId) expanded.value = new Set(expanded.value).add(created.parentId)
      toast.show(t('categories.created', { name: name(created) }))
    }
    dialog.open = false
    await reloadType()
  } catch (e) {
    dialog.error = errorText(e)
  } finally {
    dialog.busy = false
  }
}

async function remove() {
  dialog.busy = true
  dialog.error = ''
  try {
    await api.category.remove(ledgerId.value, dialog.category.id)
    dialog.open = false
    toast.show(t('categories.deleted'))
    await reloadType()
  } catch (e) {
    dialog.error = errorText(e)
  } finally {
    dialog.busy = false
  }
}

// ---------- 隐藏、排序 ----------

async function toggleHidden(c) {
  const hidden = !c.hidden
  c.hidden = hidden // 先改界面，失败再改回来
  try {
    await api.category.setHidden(ledgerId.value, c.id, hidden)
  } catch (e) {
    c.hidden = !hidden
    toast.show(errorText(e))
  }
}

/** siblings：同一层的数组（一级列表或某个分类的 children） */
async function move(siblings, index, delta, parentId = null) {
  const to = index + delta
  if (to < 0 || to >= siblings.length) return
  const [item] = siblings.splice(index, 1)
  siblings.splice(to, 0, item)
  try {
    await api.category.sort(
      ledgerId.value,
      type.value,
      parentId,
      siblings.map((s) => s.id),
    )
  } catch (e) {
    toast.show(errorText(e))
    await reloadType()
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <PageHeader :title="t('categories.title')">
      <button
        type="button"
        class="sort-btn"
        :aria-pressed="sorting"
        :disabled="loading || !!loadError"
        @click="sorting = !sorting"
      >
        {{ sorting ? t('categories.done') : t('categories.sort') }}
      </button>
    </PageHeader>

    <div class="tabs" role="tablist" :aria-label="t('categories.title')">
      <button v-for="tp in TYPES" :key="tp" type="button" role="tab" :aria-selected="type === tp" @click="type = tp">
        {{ tp === 'EXPENSE' ? t('categories.expense') : t('categories.income') }}
        <span class="num count">{{ countOf(tp) }}</span>
      </button>
    </div>

    <p class="sj-muted hint">{{ sorting ? t('categories.sortHint') : t('categories.hiddenHint') }}</p>

    <p v-if="loading" class="sj-muted">{{ t('common.loading') }}</p>
    <p v-else-if="loadError" class="sj-error">
      {{ loadError }} <button class="sj-btn-ghost" type="button" @click="load">{{ t('common.retry') }}</button>
    </p>

    <template v-else>
      <p v-if="!list.length" class="sj-muted">{{ t('categories.empty') }}</p>

      <ul v-else class="list" role="list">
        <li v-for="(c, i) in list" :key="c.id" class="group">
          <div class="row" :class="{ hidden: c.hidden }">
            <span class="tile" :style="{ '--c': c.color }" aria-hidden="true">{{ c.icon }}</span>
            <div class="text">
              <div class="title">
                <span class="name">{{ name(c) }}</span>
                <span class="tag" :class="c.system ? 'sys' : 'mine'">
                  {{ c.system ? t('categories.system') : t('categories.custom') }}
                </span>
                <span v-if="c.hidden" class="tag off">{{ t('categories.hidden') }}</span>
              </div>
              <div v-if="subtitle(c)" class="sub">{{ subtitle(c) }}</div>
            </div>

            <div v-if="sorting" class="ops">
              <button
                type="button"
                class="sj-icon-btn"
                :disabled="i === 0"
                :aria-label="`${t('categories.moveUp')} ${name(c)}`"
                @click="move(list, i, -1)"
              >
                <SjIcon name="arrowUp" />
              </button>
              <button
                type="button"
                class="sj-icon-btn"
                :disabled="i === list.length - 1"
                :aria-label="`${t('categories.moveDown')} ${name(c)}`"
                @click="move(list, i, 1)"
              >
                <SjIcon name="arrowDown" />
              </button>
            </div>
            <div v-else class="ops">
              <button
                type="button"
                class="sj-icon-btn"
                :aria-label="`${c.hidden ? t('categories.show') : t('categories.hide')} ${name(c)}`"
                :title="c.hidden ? t('categories.show') : t('categories.hide')"
                @click="toggleHidden(c)"
              >
                <SjIcon :name="c.hidden ? 'eyeOff' : 'eye'" />
              </button>
              <button
                type="button"
                class="sj-icon-btn"
                :aria-label="`${t('categories.edit')} ${name(c)}`"
                :title="t('categories.edit')"
                @click="openEdit(c)"
              >
                <SjIcon name="pencil" />
              </button>
              <button
                type="button"
                class="sj-icon-btn expand"
                :class="{ open: expanded.has(c.id) }"
                :aria-expanded="expanded.has(c.id)"
                :aria-label="`${expanded.has(c.id) ? t('categories.collapse') : t('categories.expand')} ${name(c)}`"
                @click="toggle(c.id)"
              >
                <SjIcon name="chevron" />
                <span v-if="c.children.length" class="num badge">{{ c.children.length }}</span>
              </button>
            </div>
          </div>

          <ul v-if="expanded.has(c.id)" class="children" role="list">
            <li v-for="(s, j) in c.children" :key="s.id" class="row child" :class="{ hidden: s.hidden || c.hidden }">
              <span class="tile small" :style="{ '--c': s.color }" aria-hidden="true">{{ s.icon }}</span>
              <div class="text">
                <div class="title">
                  <span class="name">{{ name(s) }}</span>
                  <span v-if="!s.system" class="tag mine">{{ t('categories.custom') }}</span>
                  <span v-if="s.hidden" class="tag off">{{ t('categories.hidden') }}</span>
                </div>
              </div>
              <div v-if="sorting" class="ops">
                <button
                  type="button"
                  class="sj-icon-btn"
                  :disabled="j === 0"
                  :aria-label="`${t('categories.moveUp')} ${name(s)}`"
                  @click="move(c.children, j, -1, c.id)"
                >
                  <SjIcon name="arrowUp" />
                </button>
                <button
                  type="button"
                  class="sj-icon-btn"
                  :disabled="j === c.children.length - 1"
                  :aria-label="`${t('categories.moveDown')} ${name(s)}`"
                  @click="move(c.children, j, 1, c.id)"
                >
                  <SjIcon name="arrowDown" />
                </button>
              </div>
              <div v-else class="ops">
                <button
                  type="button"
                  class="sj-icon-btn"
                  :aria-label="`${s.hidden ? t('categories.show') : t('categories.hide')} ${name(s)}`"
                  @click="toggleHidden(s)"
                >
                  <SjIcon :name="s.hidden ? 'eyeOff' : 'eye'" />
                </button>
                <button
                  type="button"
                  class="sj-icon-btn"
                  :aria-label="`${t('categories.edit')} ${name(s)}`"
                  @click="openEdit(s)"
                >
                  <SjIcon name="pencil" />
                </button>
              </div>
            </li>
            <li v-if="!sorting">
              <button type="button" class="add-child" @click="openCreate(c.id)">
                <SjIcon name="plus" :size="16" />{{ t('categories.addChild') }}
              </button>
            </li>
          </ul>
        </li>
      </ul>

      <button v-if="!sorting" type="button" class="add" @click="openCreate()">
        <SjIcon name="plus" :size="18" />{{ t('categories.add') }}
      </button>
    </template>

    <CategoryDialog
      :open="dialog.open"
      :type="type"
      :category="dialog.category"
      :parents="list"
      :default-parent-id="dialog.defaultParentId"
      :busy="dialog.busy"
      :error="dialog.error"
      @close="dialog.open = false"
      @save="save"
      @delete="remove"
    />

    <div v-if="toast.message.value" class="sj-toast" role="status">{{ toast.message.value }}</div>
  </div>
</template>

<style scoped>
.page {
  max-width: 720px;
  margin: 0 auto;
  padding: var(--sj-space-4) var(--sj-space-4) 96px;
}
.sort-btn {
  height: 44px;
  padding: 0 var(--sj-space-4);
  border: none;
  border-radius: 14px;
  background: var(--sj-card);
  color: var(--sj-primary-text);
  font-weight: var(--sj-fw-bold);
  box-shadow: var(--sj-shadow-card);
  cursor: pointer;
}
.sort-btn[aria-pressed='true'] {
  background: var(--sj-primary);
  color: var(--sj-on-primary);
}
.sort-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.tabs {
  display: flex;
  margin-top: var(--sj-space-4);
  padding: 4px;
  border-radius: 14px;
  background: var(--sj-soft);
}
.tabs button {
  flex: 1;
  height: 40px;
  border: none;
  border-radius: 11px;
  background: transparent;
  color: var(--sj-soft-text);
  font-size: var(--sj-fs-sm);
  cursor: pointer;
}
.tabs button[aria-selected='true'] {
  background: var(--sj-card);
  color: var(--sj-ink);
  font-weight: var(--sj-fw-bold);
  box-shadow: 0 1px 3px rgba(27, 26, 46, 0.1);
}
.count {
  margin-left: 4px;
  opacity: 0.7;
}
.hint {
  margin: var(--sj-space-3) 0;
  font-size: var(--sj-fs-xs);
}

.list,
.children {
  list-style: none;
  margin: 0;
  padding: 0;
}
.list {
  background: var(--sj-card);
  border-radius: 22px;
  box-shadow: var(--sj-shadow-card);
  padding: 2px 6px 2px 14px;
}
.group + .group {
  border-top: var(--sj-line);
}
.row {
  display: flex;
  align-items: center;
  gap: var(--sj-space-3);
  min-height: 60px;
}
.row.hidden .tile,
.row.hidden .text {
  opacity: 0.45;
}
.tile {
  width: 40px;
  height: 40px;
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: color-mix(in srgb, var(--c) 20%, var(--sj-card));
  font-size: 21px;
}
.tile.small {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  font-size: 17px;
}
.text {
  flex: 1;
  min-width: 0;
}
.title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
.name {
  font-size: 15px;
  font-weight: 600;
}
.sub {
  overflow: hidden;
  font-size: var(--sj-fs-xs);
  color: var(--sj-muted);
  white-space: nowrap;
  text-overflow: ellipsis;
}
.tag {
  padding: 1px 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: var(--sj-fw-bold);
  line-height: 18px;
}
.tag.sys {
  background: var(--sj-bg);
  color: var(--sj-muted);
}
.tag.mine {
  background: var(--sj-accent);
  color: var(--sj-on-accent);
}
.tag.off {
  background: var(--sj-soft);
  color: var(--sj-soft-text);
}
.ops {
  display: flex;
  flex: none;
}
.expand {
  position: relative;
}
.expand :deep(svg) {
  transition: transform 0.15s ease;
}
.expand.open :deep(svg) {
  transform: rotate(90deg);
}
.badge {
  position: absolute;
  top: 2px;
  right: 0;
  min-width: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--sj-soft);
  color: var(--sj-soft-text);
  font-size: 10px;
  line-height: 16px;
}
.children {
  margin: 0 0 var(--sj-space-2) 26px;
  padding-left: var(--sj-space-4);
  border-left: 2px solid var(--sj-divider);
}
.row.child {
  min-height: 48px;
}
.add-child {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 40px;
  padding: 0 var(--sj-space-2);
  border: none;
  background: transparent;
  color: var(--sj-primary-text);
  font-size: var(--sj-fs-sm);
  font-weight: var(--sj-fw-medium);
  cursor: pointer;
}
.add {
  width: 100%;
  height: 52px;
  margin-top: var(--sj-space-3);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: 2px dashed color-mix(in srgb, var(--sj-primary) 45%, transparent);
  border-radius: 18px;
  background: transparent;
  color: var(--sj-primary-text);
  font-size: 15px;
  font-weight: var(--sj-fw-bold);
  cursor: pointer;
}
</style>
