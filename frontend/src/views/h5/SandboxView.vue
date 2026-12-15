<template>
  <div class="p-4 space-y-5">
    <!-- 顶部导语卡 -->
    <section class="paper-card p-4 space-y-2">
      <div class="flex items-center justify-between">
        <span class="eyebrow !text-cinnabar">TIMELINE SANDBOX</span>
        <span class="font-mono text-[11px] text-paper-muted">
          {{ userStore.isGuest ? '游客试玩模式' : `已登录 · ${userStore.profile?.title?.titleName || '星火同行者'}` }}
        </span>
      </div>
      <h2 class="font-display text-lg font-bold text-paper-ink">重走关键抉择的历史现场</h2>
      <p class="text-xs text-paper-muted leading-relaxed">
        选择历史时期与推演剧本。试玩剧本免登录即可体验，正式登录后可解锁全部时期与复盘档案。
      </p>
    </section>

    <div v-if="loading" class="py-12 text-center text-sm text-[#8e8b7d]">正在加载时空沙盘...</div>

    <div v-else-if="chapters.length === 0" class="py-12 text-center text-sm text-[#8e8b7d]">
      暂无已上架的历史时期与剧本
    </div>

    <!-- 历史时期列表 -->
    <section v-for="chapter in chapters" :key="chapter.chapterId" class="space-y-3">
      <div class="flex items-baseline justify-between border-b border-[#e7e0d0]/12 pb-2">
        <div>
          <span class="font-mono text-[11px] text-brass mr-2">CH.{{ chapter.sortOrder }}</span>
          <h3 class="inline font-display text-base font-semibold text-cream">{{ chapter.chapterName }}</h3>
        </div>
        <span class="text-xs text-[#8e8b7d]">{{ chapter.scripts?.length || 0 }} 个剧本</span>
      </div>
      <p v-if="chapter.description" class="text-xs text-[#a9a395]">{{ chapter.description }}</p>

      <div class="space-y-2.5">
        <div
          v-for="script in chapter.scripts"
          :key="script.scriptId"
          class="archive-card p-3.5 transition"
          :class="script.unlockState === 'UNLOCKED' ? 'hover:border-brass/60 cursor-pointer' : 'opacity-75'"
          @click="enterScript(script)"
        >
          <div class="flex items-start justify-between gap-2">
            <div class="space-y-1 min-w-0">
              <div class="flex items-center gap-2 flex-wrap">
                <h4 class="font-display text-base font-semibold text-cream truncate">{{ script.title }}</h4>
                <span v-if="script.isFreeTrial" class="seal-badge">试玩</span>
                <span
                  v-if="script.progress === 'CLEARED'"
                  class="px-1.5 py-0.5 text-[10px] font-mono rounded bg-jade/20 text-jade border border-jade/40"
                >
                  已通关
                </span>
                <span
                  v-else-if="script.progress === 'IN_PROGRESS'"
                  class="px-1.5 py-0.5 text-[10px] font-mono rounded bg-brass/20 text-brass-bright border border-brass/40"
                >
                  推演中
                </span>
              </div>
              <div class="flex items-center gap-3 text-xs text-[#8e8b7d] font-mono">
                <span class="flex items-center gap-1">
                  <Clock class="w-3 h-3" /> 约 {{ script.estimatedMinutes || 3 }} 分钟
                </span>
                <span v-if="script.bestScore > 0">最高 {{ script.bestScore }} 分</span>
                <span v-if="script.bestRating" class="text-brass">{{ script.bestRating }}</span>
              </div>
            </div>

            <div class="shrink-0 mt-1">
              <ChevronRight v-if="script.unlockState === 'UNLOCKED'" class="w-5 h-5 text-brass-bright" />
              <Lock v-else class="w-4 h-4 text-[#8e8b7d]" />
            </div>
          </div>

          <p v-if="script.unlockState !== 'UNLOCKED'" class="mt-2 text-xs text-cinnabar-bright">
            {{ script.unlockState === 'LOCKED_LOGIN_REQUIRED' ? '需登录正式账号解锁完整剧本' : (script.lockReason || '请先完成前置剧本') }}
          </p>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ChevronRight, Clock, Lock } from 'lucide-vue-next'
import { playApi } from '@/api/play'
import { useUserStore } from '@/stores/userStore'
import { usePrefsStore } from '@/stores/prefsStore'

const router = useRouter()
const userStore = useUserStore()
const prefs = usePrefsStore()

const chapters = ref([])
const loading = ref(true)

onMounted(async () => {
  try {
    const data = await playApi.getSandbox()
    chapters.value = data.chapters || []
  } catch (err) {
    prefs.showToast(err.message || '加载沙盘失败', 'error')
  } finally {
    loading.value = false
  }
})

function enterScript(script) {
  if (script.unlockState === 'LOCKED_LOGIN_REQUIRED') {
    prefs.showToast('该剧本需登录后解锁', 'info')
    router.push({ path: '/login', query: { redirect: `/play/${script.scriptId}` } })
    return
  }
  if (script.unlockState !== 'UNLOCKED') {
    prefs.showToast(script.lockReason || '请先通关前置剧本', 'info')
    return
  }
  router.push(`/play/${script.scriptId}`)
}
</script>
