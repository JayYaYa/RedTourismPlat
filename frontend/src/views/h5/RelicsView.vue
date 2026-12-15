<template>
  <div class="p-4 space-y-4">
    <div class="space-y-1">
      <p class="eyebrow">COLLECTION / 历史信物</p>
      <h2 class="font-display text-xl font-bold text-cream">历史信物馆</h2>
      <p class="text-xs text-[#a9a395]">通关对应剧本后点亮历史信物，查看背后的革命故事。</p>
    </div>

    <div v-if="loading" class="py-12 text-center text-sm text-[#8e8b7d]">正在加载信物图鉴...</div>

    <div v-else-if="relics.length === 0" class="py-12 text-center text-sm text-[#8e8b7d]">
      暂无已启用的历史信物
    </div>

    <div v-else class="grid grid-cols-2 gap-3">
      <div
        v-for="item in relics"
        :key="item.relicId"
        class="archive-card p-3 flex flex-col justify-between gap-2.5 cursor-pointer hover:border-brass/50 transition"
        @click="openDetail(item)"
      >
        <div class="aspect-square rounded bg-ink-0 border border-[#e7e0d0]/10 overflow-hidden flex items-center justify-center relative">
          <img
            v-if="item.unlocked && item.imageUrl"
            :src="item.imageUrl"
            :alt="item.relicName"
            class="w-full h-full object-cover"
          />
          <div v-else-if="item.unlocked" class="flex flex-col items-center gap-1.5 text-brass-bright p-3 text-center">
            <Sparkles class="w-6 h-6 opacity-85" />
            <span class="text-[11px] text-cream/85">{{ item.relicName }}</span>
          </div>
          <div v-else class="flex flex-col items-center gap-1.5 text-[#8e8b7d] p-3 text-center">
            <Lock class="w-6 h-6 opacity-60" />
            <span class="text-[11px]">未解锁剪影</span>
          </div>
          <span
            v-if="item.unlocked"
            class="absolute top-1.5 right-1.5 px-1.5 py-0.5 text-[10px] font-mono rounded bg-jade/80 text-ink-0 font-semibold"
          >
            已点亮
          </span>
        </div>

        <div>
          <p class="text-[11px] font-mono text-brass truncate">{{ item.era || item.chapterName }}</p>
          <h3 class="font-display text-sm font-semibold text-cream truncate mt-0.5">
            {{ item.unlocked ? item.relicName : '？？？' }}
          </h3>
          <p v-if="!item.unlocked" class="text-[11px] text-[#8e8b7d] line-clamp-2 mt-1">
            {{ item.unlockHint || '完成对应剧本解锁' }}
          </p>
        </div>
      </div>
    </div>

    <!-- 信物详情弹窗 -->
    <div v-if="detail" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4" @click.self="detail = null">
      <div class="paper-card w-full max-w-[380px] p-5 space-y-3 max-h-[85vh] overflow-y-auto">
        <div class="flex items-start justify-between">
          <div>
            <p class="font-mono text-[11px] text-paper-muted">{{ detail.era }} · {{ detail.chapterName }}</p>
            <h3 class="font-display text-xl font-bold text-paper-ink mt-0.5">{{ detail.relicName }}</h3>
          </div>
          <button type="button" aria-label="关闭信物详情" class="text-paper-muted hover:text-paper-ink" @click="detail = null">
            <X class="w-5 h-5" />
          </button>
        </div>
        <img
          v-if="detail.imageUrl"
          :src="detail.imageUrl"
          :alt="detail.relicName"
          class="w-full aspect-video object-cover rounded border border-paper-ink/20"
        />
        <p class="text-sm leading-relaxed text-paper-ink/90 whitespace-pre-line">{{ detail.historicalStory }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Lock, Sparkles, X } from 'lucide-vue-next'
import { archiveApi } from '@/api/archive'
import { usePrefsStore } from '@/stores/prefsStore'

const prefs = usePrefsStore()
const relics = ref([])
const loading = ref(true)
const detail = ref(null)

onMounted(async () => {
  try {
    const res = await archiveApi.getRelics({ page: 1, size: 50 })
    relics.value = res.records || []
  } catch (err) {
    prefs.showToast(err.message || '加载信物失败', 'error')
  } finally {
    loading.value = false
  }
})

async function openDetail(item) {
  if (!item.unlocked) {
    prefs.showToast(item.unlockHint || '该信物尚未解锁', 'info')
    return
  }
  try {
    detail.value = await archiveApi.getRelicDetail(item.relicId)
  } catch (err) {
    prefs.showToast(err.message || '获取信物详情失败', 'error')
  }
}
</script>
