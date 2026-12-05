<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { api } from '@/api/http'
import { useLedgerStore } from '@/stores/ledger'
import { useErrorText } from '@/composables/useErrorText'
import { useToast } from '@/composables/useToast'
import PageHeader from '@/components/PageHeader.vue'
import { ArrowDown, ArrowUp, ChevronRight, Eye, EyeOff, Pencil, Plus } from 'lucide-vue-next'
import { NAlert, NButton, NCollapseTransition, NEmpty, NSpin, NTab, NTabs, NTag } from 'naive-ui'
import CategoryDialog from '@/components/CategoryDialog.vue'
import CategoryIcon from '@/components/CategoryIcon.vue'

const { t, locale } = useI18n()
const ledgerStore = useLedgerStore()
const errorText = useErrorText()
const toast = useToast()

const TYPES = ['EXPENSE', 'INCOME']
/** 小标签配色：系统 = 页面底色，自定义 = 强调色（柠檬黄 / 草莓粉），已隐藏 = 浅主色 */
const TAG = {
  sys: { color: 'var(--sj-bg)', textColor: 'var(--sj-muted)' },
  mine: { color: 'var(--sj-accent)', textColor: 'var(--sj-on-accent)' },
  off: { color: 'var(--sj-soft)', textColor: 'var(--sj-soft-text)' },
}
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
    toast.error(errorText(e))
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
    toast.error(errorText(e))
    await reloadType()
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <PageHeader :title="t('categories.title')">
      <NButton
        :type="sorting ? 'primary' : 'default'"
        :secondary="!sorting"
        class="sort-btn"
        :aria-pressed="sorting"
        :disabled="loading || !!loadError"
        @click="sorting = !sorting"
      >
        {{ sorting ? t('categories.done') : t('categories.sort') }}
      </NButton>
    </PageHeader>

    <NTabs v-model:value="type" type="segment" class="tabs" :aria-label="t('categories.title')">
      <NTab v-for="tp in TYPES" :key="tp" :name="tp">
        {{ tp === 'EXPENSE' ? t('categories.expense') : t('categories.income') }}
        <span class="num count">{{ countOf(tp) }}</span>
      </NTab>
    </NTabs>

    <p class="sj-muted hint">{{ sorting ? t('categories.sortHint') : t('categories.hiddenHint') }}</p>

    <div v-if="loading" class="loading"><NSpin size="small" :description="t('common.loading')" /></div>
    <NAlert v-else-if="loadError" type="error" role="alert">
      {{ loadError }}
      <NButton size="small" secondary class="retry" @click="load">{{ t('common.retry') }}</NButton>
    </NAlert>

    <template v-else>
      <NEmpty v-if="!list.length" class="empty" :description="t('categories.empty')" />

      <!-- 列表依次浮现；排序时上下移动的分类会平滑换位（sj-list-move）；切换收支时整个列表重新浮现 -->
      <TransitionGroup v-else :key="type" tag="ul" name="sj-list" class="list" role="list" appear>
        <li v-for="(c, i) in list" :key="c.id" class="group" :style="{ '--i': Math.min(i, 10) }">
          <div class="row" :class="{ hidden: c.hidden }">
            <span class="tile" :style="{ '--c': c.color }" aria-hidden="true"><CategoryIcon :icon="c.icon" /></span>
            <div class="text">
              <div class="title">
                <span class="name">{{ name(c) }}</span>
                <NTag size="small" :bordered="false" class="tag" :color="c.system ? TAG.sys : TAG.mine">
                  {{ c.system ? t('categories.system') : t('categories.custom') }}
                </NTag>
                <NTag v-if="c.hidden" size="small" :bordered="false" class="tag" :color="TAG.off">
                  {{ t('categories.hidden') }}
                </NTag>
              </div>
              <div v-if="subtitle(c)" class="sub">{{ subtitle(c) }}</div>
            </div>

            <div v-if="sorting" class="ops">
              <NButton
                quaternary
                circle
                class="op"
                :disabled="i === 0"
                :aria-label="`${t('categories.moveUp')} ${name(c)}`"
                @click="move(list, i, -1)"
              >
                <ArrowUp :size="20" />
              </NButton>
              <NButton
                quaternary
                circle
                class="op"
                :disabled="i === list.length - 1"
                :aria-label="`${t('categories.moveDown')} ${name(c)}`"
                @click="move(list, i, 1)"
              >
                <ArrowDown :size="20" />
              </NButton>
            </div>
            <div v-else class="ops">
              <NButton
                quaternary
                circle
                class="op"
                :aria-label="`${c.hidden ? t('categories.show') : t('categories.hide')} ${name(c)}`"
                :title="c.hidden ? t('categories.show') : t('categories.hide')"
                @click="toggleHidden(c)"
              >
                <EyeOff v-if="c.hidden" :size="20" />
                <Eye v-else :size="20" />
              </NButton>
              <NButton
                quaternary
                circle
                class="op"
                :aria-label="`${t('categories.edit')} ${name(c)}`"
                :title="t('categories.edit')"
                @click="openEdit(c)"
              >
                <Pencil :size="20" />
              </NButton>
              <NButton
                quaternary
                circle
                class="op expand"
                :class="{ open: expanded.has(c.id) }"
                :aria-expanded="expanded.has(c.id)"
                :aria-label="`${expanded.has(c.id) ? t('categories.collapse') : t('categories.expand')} ${name(c)}`"
                @click="toggle(c.id)"
              >
                <ChevronRight :size="20" />
                <span v-if="c.children.length" class="num badge">{{ c.children.length }}</span>
              </NButton>
            </div>
          </div>

          <NCollapseTransition :show="expanded.has(c.id)">
            <TransitionGroup tag="ul" name="sj-list" class="children" role="list">
              <li v-for="(s, j) in c.children" :key="s.id" class="row child" :class="{ hidden: s.hidden || c.hidden }">
                <span class="tile small" :style="{ '--c': s.color }" aria-hidden="true"><CategoryIcon :icon="s.icon" /></span>
                <div class="text">
                  <div class="title">
                    <span class="name">{{ name(s) }}</span>
                    <NTag v-if="!s.system" size="small" :bordered="false" class="tag" :color="TAG.mine">
                      {{ t('categories.custom') }}
                    </NTag>
                    <NTag v-if="s.hidden" size="small" :bordered="false" class="tag" :color="TAG.off">
                      {{ t('categories.hidden') }}
                    </NTag>
                  </div>
                </div>
                <div v-if="sorting" class="ops">
                  <NButton
                    quaternary
                    circle
                    class="op"
                    :disabled="j === 0"
                    :aria-label="`${t('categories.moveUp')} ${name(s)}`"
                    @click="move(c.children, j, -1, c.id)"
                  >
                    <ArrowUp :size="20" />
                  </NButton>
                  <NButton
                    quaternary
                    circle
                    class="op"
                    :disabled="j === c.children.length - 1"
                    :aria-label="`${t('categories.moveDown')} ${name(s)}`"
                    @click="move(c.children, j, 1, c.id)"
                  >
                    <ArrowDown :size="20" />
                  </NButton>
                </div>
                <div v-else class="ops">
                  <NButton
                    quaternary
                    circle
                    class="op"
                    :aria-label="`${s.hidden ? t('categories.show') : t('categories.hide')} ${name(s)}`"
                    @click="toggleHidden(s)"
                  >
                    <EyeOff v-if="s.hidden" :size="20" />
                    <Eye v-else :size="20" />
                  </NButton>
                  <NButton
                    quaternary
                    circle
                    class="op"
                    :aria-label="`${t('categories.edit')} ${name(s)}`"
                    @click="openEdit(s)"
                  >
                    <Pencil :size="20" />
                  </NButton>
                </div>
              </li>
              <li v-if="!sorting" key="add">
                <NButton text type="primary" class="add-child" @click="openCreate(c.id)">
                  <template #icon><Plus :size="16" /></template>
                  {{ t('categories.addChild') }}
                </NButton>
              </li>
            </TransitionGroup>
          </NCollapseTransition>
        </li>
      </TransitionGroup>

      <NButton v-if="!sorting" dashed block type="primary" size="large" class="add" @click="openCreate()">
        <template #icon><Plus :size="18" /></template>
        {{ t('categories.add') }}
      </NButton>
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

  </div>
</template>

<style lang="less" scoped>
.page {
  max-width: 720px;
  margin: 0 auto;
  padding: var(--sj-space-4) var(--sj-space-4) 96px;
}
.sort-btn {
  min-width: 72px;
}
.tabs {
  margin-top: var(--sj-space-4);
  :deep(.n-tabs-tab) {
    padding: 8px 14px;
  }
}
.count {
  margin-left: 4px;
  opacity: 0.7;
}
.loading {
  padding: var(--sj-space-4) 0;
  text-align: center;
}
.retry {
  margin-left: var(--sj-space-2);
}
.empty {
  padding: var(--sj-space-6) 0;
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
.list,
.children {
  position: relative; /* 离场的条目脱离文档流后，相对这里定位 */
}
.list > .sj-list-leave-active {
  left: 14px;
  right: 6px;
}
.children > .sj-list-leave-active {
  left: var(--sj-space-4);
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
  &.hidden .tile,
  &.hidden .text {
    opacity: 0.45;
  }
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
  &.small {
    width: 32px;
    height: 32px;
    border-radius: 10px;
    font-size: 17px;
  }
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
  font-weight: var(--sj-fw-bold);
}
.ops {
  display: flex;
  flex: none;
}
.expand {
  position: relative;
  :deep(svg) {
    transition: transform var(--sj-dur-base) var(--sj-ease-spring);
  }
  &.open :deep(svg) {
    transform: rotate(90deg);
  }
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
  min-height: 40px;
  padding: 0 var(--sj-space-2);
}
.add {
  margin-top: var(--sj-space-3);
  height: 52px;
  border-radius: 18px;
  font-size: 15px;
}
</style>
