<template>
  <div class="p-4 space-y-4">
    <div class="flex items-end justify-between">
      <div>
        <p class="eyebrow">REVIEW / 推演复盘</p>
        <h2 class="font-display text-xl font-bold text-cream">推演复盘本</h2>
      </div>
      <div class="flex gap-1.5 text-xs">
        <button
          v-for="tab in tabs"
          :key="String(tab.val)"
          type="button"
          class="px-2.5 py-1 rounded border transition"
          :class="filterMastered === tab.val
            ? 'border-brass bg-brass/20 text-brass-bright'
            : 'border-[#e7e0d0]/15 text-[#8e8b7d]'"
          @click="changeFilter(tab.val)"
        >
          {{ tab.label }}
        </button>
      </div>
    </div>

    <div v-if="loading" class="py-12 text-center text-sm text-[#8e8b7d]">正在加载错题记录...</div>
    <div v-else-if="records.length === 0" class="py-12 text-center text-sm text-[#8e8b7d]">
      暂无需要复盘的错题记录
    </div>

    <div v-else class="space-y-2.5">
      <div
        v-for="item in records"
        :key="item.wrongId"
        class="archive-card p-3.5 space-y-2 cursor-pointer hover:border-brass/50 transition"
        @click="openReplay(item)"
      >
        <div class="flex items-center justify-between">
          <span class="font-mono text-[11px] text-brass">{{ item.chapterName }} · {{ item.scriptTitle }}</span>
          <span
            class="px-1.5 py-0.5 text-[10px] font-mono rounded border"
            :class="item.isMastered ? 'border-jade text-jade bg-jade/10' : 'border-cinnabar text-cinnabar-bright bg-cinnabar/10'"
          >
            {{ item.isMastered ? '已掌握' : `待复盘 (${item.wrongCount}次)` }}
          </span>
        </div>
        <p class="text-sm text-cream line-clamp-2">{{ item.questionSummary }}</p>
      </div>
    </div>

    <!-- 错题重演弹窗（严格 scene_type=2 隔离） -->
    <div v-if="activeDetail" class="fixed inset-0 z-50 bg-black/85 flex items-center justify-center p-4 overflow-y-auto">
      <div class="archive-card w-full max-w-[400px] p-5 space-y-4 max-h-[88vh] overflow-y-auto">
        <div class="flex items-center justify-between border-b border-[#e7e0d0]/12 pb-2.5">
          <div>
            <span class="eyebrow">SCENE_TYPE = 2 · 情景重演</span>
            <p class="text-xs text-[#a9a395] mt-0.5">重演不影响当前闯关断点、士气与星火</p>
          </div>
          <button type="button" aria-label="关闭复盘详情" class="text-[#a9a395] hover:text-cream" @click="closeReplay">
            <X class="w-5 h-5" />
          </button>
        </div>

        <p class="text-sm text-cream leading-relaxed">{{ activeDetail.replayContext?.content }}</p>

        <QuizQuestionPanel
          v-if="activeDetail.replayContext"
          :question-type="activeDetail.replayContext.questionType"
          :options="activeDetail.replayContext.options"
          :disabled="replaying"
          submit-label="提交重演验证"
          @submit="submitReplay"
        />

        <div v-if="replayResult" class="paper-card p-3.5 space-y-2">
          <div class="flex items-center justify-between">
            <span class="text-xs font-bold" :class="replayResult.correct ? 'text-jade-deep' : 'text-cinnabar'">
              {{ replayResult.correct ? '重演正确！可标记为已掌握' : '仍需巩固，请查看解析' }}
            </span>
            <button
              v-if="replayResult.correct"
              type="button"
              class="px-2.5 py-1 rounded bg-jade-deep text-cream text-xs"
              @click="toggleMastered(activeDetail.wrongId, true)"
            >
              标记已掌握
            </button>
          </div>
          <p v-if="replayResult.analysis?.historicalAnalysis" class="text-xs text-paper-muted leading-relaxed">
            {{ replayResult.analysis.historicalAnalysis }}
          </p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { X } from 'lucide-vue-next'
import { archiveApi } from '@/api/archive'
import { usePrefsStore } from '@/stores/prefsStore'
import QuizQuestionPanel from '@/components/QuizQuestionPanel.vue'

const prefs = usePrefsStore()
const records = ref([])
const loading = ref(true)
const filterMastered = ref(undefined)
const activeDetail = ref(null)
const replayResult = ref(null)
const replaying = ref(false)

const tabs = [
  { label: '全部', val: undefined },
  { label: '未掌握', val: false },
  { label: '已掌握', val: true }
]

async function fetchList() {
  loading.value = true
  try {
    const res = await archiveApi.getWrongBook({ page: 1, size: 30, mastered: filterMastered.value })
    records.value = res.records || []
  } catch (err) {
    prefs.showToast(err.message || '加载复盘本失败', 'error')
  } finally {
    loading.value = false
  }
}

onMounted(fetchList)

function changeFilter(val) {
  filterMastered.value = val
  fetchList()
}

async function openReplay(item) {
  replayResult.value = null
  try {
    const detail = await archiveApi.getWrongBookDetail(item.wrongId)
    activeDetail.value = { ...detail, wrongId: item.wrongId }
  } catch (err) {
    prefs.showToast(err.message || '获取错题详情失败', 'error')
  }
}

function closeReplay() {
  activeDetail.value = null
  replayResult.value = null
}

async function submitReplay(answer) {
  if (!activeDetail.value) return
  replaying.value = true
  try {
    replayResult.value = await archiveApi.replayWrongQuestion(activeDetail.value.wrongId, answer)
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '重演提交失败', 'error')
  } finally {
    replaying.value = false
  }
}

async function toggleMastered(wrongId, mastered) {
  try {
    await archiveApi.setWrongMastered(wrongId, mastered)
    prefs.showToast('已标记为掌握', 'success')
    closeReplay()
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '操作失败', 'error')
  }
}
</script>
