<template>
  <div class="space-y-4">
    <div class="archive-card p-4 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap items-center gap-2 text-xs">
        <select v-model="filters.type" class="px-3 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream" @change="handleSearch">
          <option value="">全部类型</option>
          <option value="IMAGE">图片 (IMAGE)</option>
          <option value="AUDIO">音效 (AUDIO)</option>
        </select>
        <input
          v-model.trim="filters.keyword"
          placeholder="搜索素材名称"
          class="px-3 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream"
          @keyup.enter="handleSearch"
        />
        <button type="button" class="px-3 py-1.5 rounded bg-ink-3 border border-[#e7e0d0]/20 text-cream hover:border-brass" @click="handleSearch">
          筛选
        </button>
      </div>
      <div class="flex items-center gap-3">
        <span class="hidden xl:inline text-xs text-[#8e8b7d]">支持图片 JPG/PNG/WebP (≤2MB) 与音效 MP3 (≤5MB)</span>
        <label class="px-4 py-2 rounded bg-cinnabar text-cream text-xs font-medium cursor-pointer shrink-0">
          上传新素材
          <input type="file" accept="image/jpeg,image/png,image/webp,audio/mpeg" class="hidden" @change="handleUpload" />
        </label>
      </div>
    </div>

    <div v-if="mediaList.length > 0" class="grid grid-cols-2 md:grid-cols-4 gap-4">
      <div v-for="m in mediaList" :key="m.assetId" class="archive-card p-3 space-y-2">
        <div class="aspect-video rounded bg-ink-0 flex items-center justify-center overflow-hidden border border-[#e7e0d0]/10">
          <img v-if="m.assetType !== 'AUDIO' && (m.ossUrl || m.url)" :src="m.ossUrl || m.url" :alt="m.assetName" class="w-full h-full object-cover" />
          <span v-else class="font-mono text-xs text-brass">{{ m.assetType === 'AUDIO' ? 'AUDIO · MP3' : '无预览地址' }}</span>
        </div>
        <div class="flex items-center justify-between text-xs">
          <span class="truncate text-cream">{{ m.assetName || m.assetId }}</span>
          <button type="button" class="text-cinnabar-bright hover:underline shrink-0 ml-2" @click="removeMedia(m)">删除</button>
        </div>
      </div>
    </div>
    <div v-else class="archive-card py-12 text-center text-xs text-[#8e8b7d]">
      暂无匹配的多媒体素材，请调整筛选条件或点击右上角「上传新素材」。
    </div>

    <div class="archive-card px-4 py-3 flex flex-wrap items-center justify-between gap-3 text-xs text-[#a9a395]">
      <span class="font-mono">共 {{ pagination.total }} 项素材 · 第 {{ pagination.page }} / {{ totalPages }} 页</span>
      <div class="flex items-center gap-2">
        <button
          type="button"
          :disabled="pagination.page <= 1"
          class="px-3 py-1 rounded border border-[#e7e0d0]/20 text-cream disabled:opacity-40"
          @click="changePage(pagination.page - 1)"
        >
          上一页
        </button>
        <button
          type="button"
          :disabled="pagination.page >= totalPages"
          class="px-3 py-1 rounded border border-[#e7e0d0]/20 text-cream disabled:opacity-40"
          @click="changePage(pagination.page + 1)"
        >
          下一页
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { adminApi } from '@/api/admin'
import { usePrefsStore } from '@/stores/prefsStore'

const prefs = usePrefsStore()
const mediaList = ref([])
const filters = reactive({ type: '', keyword: '' })
const pagination = reactive({ page: 1, size: 24, total: 0 })

const totalPages = computed(() => Math.max(1, Math.ceil((pagination.total || 0) / pagination.size)))

async function fetchList() {
  try {
    const params = { page: pagination.page, size: pagination.size }
    if (filters.type) params.type = filters.type
    if (filters.keyword) params.keyword = filters.keyword
    const res = await adminApi.getMedia(params)
    mediaList.value = res.records || []
    pagination.total = Number(res.total || 0)
  } catch (err) {
    prefs.showToast(err.message || '加载素材失败', 'error')
  }
}

function handleSearch() {
  pagination.page = 1
  fetchList()
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  pagination.page = nextPage
  fetchList()
}

onMounted(fetchList)

async function handleUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  try {
    const type = file.type.startsWith('audio/') ? 'AUDIO' : 'IMAGE'
    await adminApi.uploadMedia(file, type)
    prefs.showToast('上传成功', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '上传失败', 'error')
  } finally {
    e.target.value = ''
  }
}

async function removeMedia(m) {
  if (!confirm('确定删除该素材？')) return
  try {
    await adminApi.deleteMedia(m.assetId)
    prefs.showToast('已删除', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '删除失败', 'error')
  }
}
</script>
