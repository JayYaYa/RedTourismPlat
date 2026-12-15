<template>
  <div class="space-y-4">
    <div class="archive-card p-4 flex flex-wrap items-center gap-3 text-xs">
      <select v-model="filters.actionType" class="px-3 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream">
        <option value="">全部操作类型</option>
        <option value="CREATE">CREATE（新增）</option>
        <option value="UPDATE">UPDATE（修改）</option>
        <option value="DELETE">DELETE（删除）</option>
        <option value="PUBLISH">PUBLISH（上架）</option>
        <option value="UNPUBLISH">UNPUBLISH（下架）</option>
        <option value="IMPORT">IMPORT（导入）</option>
      </select>
      <select v-model="filters.targetType" class="px-3 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream">
        <option value="">全部对象类型</option>
        <option value="CHAPTER">CHAPTER（时期）</option>
        <option value="SCRIPT">SCRIPT（剧本）</option>
        <option value="NODE">NODE（节点）</option>
        <option value="RELIC">RELIC（信物）</option>
        <option value="ASSET">ASSET（素材）</option>
        <option value="CONFIG">CONFIG（配置）</option>
      </select>
      <input v-model="filters.from" type="date" aria-label="开始日期" class="px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream font-mono" />
      <span class="text-[#8e8b7d]">至</span>
      <input v-model="filters.to" type="date" aria-label="结束日期" class="px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream font-mono" />
      <button type="button" class="px-3 py-1.5 rounded bg-cinnabar text-cream" @click="handleSearch">查询</button>
      <button type="button" class="px-3 py-1.5 rounded border border-[#e7e0d0]/20 text-[#a9a395] hover:text-cream" @click="handleReset">重置</button>
      <span class="ml-auto font-mono text-[#8e8b7d]">只读审计日志 · 自动保留 180 天</span>
    </div>

    <div class="archive-card overflow-x-auto">
      <table class="w-full text-xs text-left">
        <thead class="bg-ink-1 border-b border-[#e7e0d0]/12 text-[#a9a395]">
          <tr>
            <th class="px-3 py-3">时间</th>
            <th class="px-3 py-3">管理员 ID</th>
            <th class="px-3 py-3">操作类型</th>
            <th class="px-3 py-3">对象类型 / ID</th>
            <th class="px-3 py-3">变更摘要</th>
            <th class="px-3 py-3">IP</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-[#e7e0d0]/10">
          <tr v-for="log in logs" :key="log.logId || log.auditId || log.id">
            <td class="px-3 py-3 font-mono text-[#a9a395] whitespace-nowrap">{{ log.createdAt }}</td>
            <td class="px-3 py-3 font-mono whitespace-nowrap">{{ log.adminUserId ?? log.adminId ?? '-' }}</td>
            <td class="px-3 py-3 font-mono text-brass-bright whitespace-nowrap">{{ log.actionType }}</td>
            <td class="px-3 py-3 font-mono whitespace-nowrap">{{ log.targetType }} #{{ log.targetId }}</td>
            <td class="px-3 py-3 text-cream max-w-xs truncate" :title="log.changeDetail || log.detail || log.summary">{{ log.changeDetail || log.detail || log.summary || '-' }}</td>
            <td class="px-3 py-3 font-mono text-[#8e8b7d] whitespace-nowrap">{{ log.clientIp || log.ipAddress || '-' }}</td>
          </tr>
          <tr v-if="logs.length === 0">
            <td colspan="6" class="py-8 text-center text-[#8e8b7d]">暂无审计日志</td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="archive-card px-4 py-3 flex flex-wrap items-center justify-between gap-3 text-xs text-[#a9a395]">
      <span class="font-mono">共 {{ pagination.total }} 条 · 第 {{ pagination.page }} / {{ totalPages }} 页</span>
      <div class="flex items-center gap-2">
        <select v-model.number="pagination.size" class="px-2 py-1 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream font-mono" @change="handleSizeChange">
          <option :value="20">20 条/页</option>
          <option :value="50">50 条/页</option>
        </select>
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
const logs = ref([])
const filters = reactive({ actionType: '', targetType: '', from: '', to: '' })
const pagination = reactive({ page: 1, size: 20, total: 0 })

const totalPages = computed(() => Math.max(1, Math.ceil((pagination.total || 0) / pagination.size)))

async function fetchLogs() {
  try {
    const params = { page: pagination.page, size: pagination.size }
    if (filters.actionType) params.actionType = filters.actionType
    if (filters.targetType) params.targetType = filters.targetType
    if (filters.from) params.from = filters.from
    if (filters.to) params.to = filters.to
    const res = await adminApi.getAuditLogs(params)
    logs.value = res.records || []
    pagination.total = Number(res.total || 0)
  } catch (err) {
    prefs.showToast(err.message || '加载审计日志失败', 'error')
  }
}

function handleSearch() {
  pagination.page = 1
  fetchLogs()
}

function handleReset() {
  filters.actionType = ''
  filters.targetType = ''
  filters.from = ''
  filters.to = ''
  pagination.page = 1
  fetchLogs()
}

function handleSizeChange() {
  pagination.page = 1
  fetchLogs()
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  pagination.page = nextPage
  fetchLogs()
}

onMounted(fetchLogs)
</script>
