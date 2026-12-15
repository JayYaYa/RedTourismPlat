<template>
  <div class="space-y-4">
    <div class="flex items-center justify-between">
      <p class="text-xs text-[#a9a395]">管理历史信物图鉴内容，已被剧本引用的信物受保护禁止直接删除。</p>
      <button type="button" class="px-4 py-2 rounded bg-cinnabar text-cream text-xs font-medium" @click="openCreate">
        新建历史信物
      </button>
    </div>

    <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
      <div v-for="item in relics" :key="item.relicId" class="archive-card p-4 space-y-3">
        <div class="flex items-start justify-between gap-2">
          <div>
            <p class="font-mono text-[11px] text-brass">{{ item.era }}</p>
            <h3 class="font-display text-base font-semibold text-cream">{{ item.relicName }}</h3>
          </div>
          <span class="text-xs" :class="item.isEnabled ? 'text-jade' : 'text-[#8e8b7d]'">
            {{ item.isEnabled ? '已启用' : '未启用' }}
          </span>
        </div>
        <p class="text-xs text-[#a9a395] line-clamp-3">{{ item.historicalStory }}</p>
        <div class="flex justify-end gap-3 text-xs pt-2 border-t border-[#e7e0d0]/10">
          <button type="button" class="text-brass-bright hover:underline" @click="openEdit(item)">编辑</button>
          <button type="button" class="text-cinnabar-bright hover:underline" @click="removeRelic(item)">删除</button>
        </div>
      </div>
    </div>

    <div v-if="showModal" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
      <form class="archive-card w-full max-w-md p-6 space-y-3" @submit.prevent="save">
        <h3 class="font-display text-lg font-bold text-cream">{{ editingId ? '编辑信物' : '新建信物' }}</h3>
        <select v-model="form.chapterId" required class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream">
          <option value="" disabled>请选择所属历史时期（必选）</option>
          <option v-for="c in chapters" :key="c.chapterId" :value="c.chapterId">{{ c.chapterName }}</option>
        </select>
        <input v-model.trim="form.relicName" required placeholder="信物名称" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <input v-model.trim="form.era" placeholder="所属年代（如 1934年）" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <input v-model.trim="form.imageUrl" required placeholder="高清图 URL（必填）" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <input v-model.trim="form.unlockHint" placeholder="未解锁提示" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <textarea v-model.trim="form.historicalStory" rows="3" placeholder="信物背后的历史故事..." class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <label class="flex items-center gap-2 text-xs text-cream">
          <input v-model="form.isEnabled" type="checkbox" :true-value="1" :false-value="0" /> 启用展示
        </label>
        <div class="flex justify-end gap-2 pt-2">
          <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="showModal = false">取消</button>
          <button type="submit" class="px-4 py-2 rounded bg-cinnabar text-cream text-xs">保存</button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { adminApi } from '@/api/admin'
import { usePrefsStore } from '@/stores/prefsStore'

const prefs = usePrefsStore()
const relics = ref([])
const chapters = ref([])
const showModal = ref(false)
const editingId = ref(null)
const form = reactive({ chapterId: '', relicName: '', era: '', imageUrl: '', unlockHint: '', historicalStory: '', isEnabled: 1, sortOrder: 0 })

async function fetchList() {
  try {
    const [relicList, chapterList] = await Promise.all([adminApi.getRelics(), adminApi.getChapters()])
    relics.value = relicList
    chapters.value = chapterList
  } catch (err) {
    prefs.showToast(err.message || '加载失败', 'error')
  }
}

onMounted(fetchList)

function openCreate() {
  editingId.value = null
  const defaultChapterId = chapters.value[0]?.chapterId || ''
  Object.assign(form, { chapterId: defaultChapterId, relicName: '', era: '', imageUrl: '', unlockHint: '', historicalStory: '', isEnabled: 1, sortOrder: 0 })
  showModal.value = true
}

function openEdit(item) {
  editingId.value = item.relicId
  Object.assign(form, {
    chapterId: item.chapterId || chapters.value[0]?.chapterId || '',
    relicName: item.relicName,
    era: item.era || '',
    imageUrl: item.imageUrl || '',
    unlockHint: item.unlockHint || '',
    historicalStory: item.historicalStory || '',
    isEnabled: item.isEnabled ?? 1,
    sortOrder: item.sortOrder ?? 0
  })
  showModal.value = true
}

async function save() {
  try {
    if (editingId.value) await adminApi.updateRelic(editingId.value, form)
    else await adminApi.createRelic(form)
    showModal.value = false
    prefs.showToast('保存成功', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '保存失败', 'error')
  }
}

async function removeRelic(item) {
  if (!confirm(`确定删除信物「${item.relicName}」？`)) return
  try {
    await adminApi.deleteRelic(item.relicId)
    prefs.showToast('已删除', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '删除失败', 'error')
  }
}
</script>
