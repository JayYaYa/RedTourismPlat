<template>
  <div class="space-y-4">
    <div class="flex items-center justify-between">
      <p class="text-xs text-[#a9a395]">管理时空沙盘中的历史时期，仅允许删除下属无剧本的空时期。</p>
      <button type="button" class="px-4 py-2 rounded bg-cinnabar text-cream text-xs font-medium" @click="openCreate">
        新建历史时期
      </button>
    </div>

    <div class="archive-card overflow-hidden">
      <table class="w-full text-sm text-left">
        <thead class="bg-ink-1 border-b border-[#e7e0d0]/12 text-xs text-[#a9a395]">
          <tr>
            <th class="px-4 py-3">排序</th>
            <th class="px-4 py-3">时期名称</th>
            <th class="px-4 py-3">描述</th>
            <th class="px-4 py-3">状态</th>
            <th class="px-4 py-3 text-right">操作</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-[#e7e0d0]/10">
          <tr v-for="ch in chapters" :key="ch.chapterId">
            <td class="px-4 py-3 font-mono text-xs">{{ ch.sortOrder }}</td>
            <td class="px-4 py-3 font-medium text-cream">{{ ch.chapterName }}</td>
            <td class="px-4 py-3 text-xs text-[#a9a395] max-w-md truncate">{{ ch.description }}</td>
            <td class="px-4 py-3 text-xs">
              <span :class="ch.status === 1 ? 'text-jade' : 'text-[#8e8b7d]'">
                {{ ch.status === 1 ? '启用' : '停用' }}
              </span>
            </td>
            <td class="px-4 py-3 text-right space-x-2 text-xs">
              <button type="button" class="text-brass-bright hover:underline" @click="openEdit(ch)">编辑</button>
              <button type="button" class="text-cinnabar-bright hover:underline" @click="handleDelete(ch)">删除</button>
            </td>
          </tr>
          <tr v-if="chapters.length === 0">
            <td colspan="5" class="py-8 text-center text-xs text-[#8e8b7d]">暂无历史时期</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 弹窗 -->
    <div v-if="showModal" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
      <form class="archive-card w-full max-w-md p-6 space-y-4" @submit.prevent="save">
        <h3 class="font-display text-lg font-bold text-cream">{{ editingId ? '编辑历史时期' : '新建历史时期' }}</h3>
        <div class="space-y-1">
          <label class="text-xs text-[#a9a395]">时期名称</label>
          <input v-model.trim="form.chapterName" required class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
        </div>
        <div class="space-y-1">
          <label class="text-xs text-[#a9a395]">排序号</label>
          <input v-model.number="form.sortOrder" type="number" min="1" required class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
        </div>
        <div class="space-y-1">
          <label class="text-xs text-[#a9a395]">描述</label>
          <textarea v-model.trim="form.description" rows="3" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
        </div>
        <div class="space-y-1">
          <label class="text-xs text-[#a9a395]">状态</label>
          <select v-model.number="form.status" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream">
            <option :value="1">启用</option>
            <option :value="0">停用</option>
          </select>
        </div>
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
const chapters = ref([])
const showModal = ref(false)
const editingId = ref(null)
const form = reactive({ chapterName: '', description: '', sortOrder: 1, status: 1 })

async function fetchList() {
  try {
    chapters.value = await adminApi.getChapters()
  } catch (err) {
    prefs.showToast(err.message || '加载失败', 'error')
  }
}

onMounted(fetchList)

function openCreate() {
  editingId.value = null
  Object.assign(form, { chapterName: '', description: '', sortOrder: chapters.value.length + 1, status: 1 })
  showModal.value = true
}

function openEdit(ch) {
  editingId.value = ch.chapterId
  Object.assign(form, {
    chapterName: ch.chapterName,
    description: ch.description || '',
    sortOrder: ch.sortOrder,
    status: ch.status
  })
  showModal.value = true
}

async function save() {
  try {
    if (editingId.value) {
      await adminApi.updateChapter(editingId.value, form)
    } else {
      await adminApi.createChapter(form)
    }
    showModal.value = false
    prefs.showToast('保存成功', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '保存失败', 'error')
  }
}

async function handleDelete(ch) {
  if (!confirm(`确定删除「${ch.chapterName}」？`)) return
  try {
    await adminApi.deleteChapter(ch.chapterId)
    prefs.showToast('已删除', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '删除失败', 'error')
  }
}
</script>
