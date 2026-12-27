<template>
  <div class="min-h-screen bg-ink-0 flex justify-center">
    <div class="w-full max-w-[440px] min-h-screen bg-ink-1 border-x border-[#e7e0d0]/10 flex flex-col relative">
      <!-- 顶部状态栏：返回、士气值、静音 -->
      <header class="sticky top-0 z-30 bg-ink-1/95 backdrop-blur border-b border-[#e7e0d0]/12 px-4 py-3 flex items-center justify-between">
        <button
          type="button"
          class="flex items-center gap-1 text-xs text-[#a9a395] hover:text-cream transition"
          @click="router.push('/sandbox')"
        >
          <ArrowLeft class="w-4 h-4" />
          <span>返回沙盘</span>
        </button>

        <div v-if="playStore.checkpoint" class="flex items-center gap-1.5">
          <span class="text-[11px] font-mono text-[#a9a395] mr-1">士气</span>
          <Heart
            v-for="i in maxMorale"
            :key="i"
            class="w-4 h-4 transition"
            :class="i <= playStore.morale ? 'text-cinnabar-bright fill-cinnabar-bright' : 'text-[#8e8b7d]/35'"
          />
        </div>

        <button
          type="button"
          class="p-1.5 rounded border border-[#e7e0d0]/15 text-[#a9a395] hover:text-cream"
          @click="prefs.toggleMute()"
        >
          <VolumeX v-if="prefs.muted" class="w-4 h-4" />
          <Volume2 v-else class="w-4 h-4" />
        </button>
      </header>

      <!-- 版本变更提示 -->
      <div v-if="playStore.notice" class="mx-4 mt-3 p-2.5 rounded border border-brass/50 bg-brass/10 text-xs text-brass-bright">
        {{ playStore.notice.message }}
      </div>

      <!-- 阶段 1：角色身份卡简报 -->
      <main v-if="stage === 'briefing'" class="flex-1 p-5 flex flex-col justify-between gap-6">
        <div v-if="playStore.briefing" class="paper-card p-5 space-y-4">
          <div class="flex items-start justify-between border-b border-paper-ink/20 pb-3">
            <div>
              <p class="font-mono text-[11px] text-paper-muted uppercase">ROLE BRIEFING · 战地简报</p>
              <h2 class="font-display text-2xl font-bold text-paper-ink mt-1">{{ playStore.briefing.title }}</h2>
            </div>
            <span class="seal-badge">v{{ playStore.briefing.version }}</span>
          </div>

          <div class="text-xs font-mono text-cinnabar font-medium">
            {{ playStore.briefing.eraBackground }}
          </div>

          <div class="space-y-2 text-sm text-paper-ink/90 leading-relaxed">
            <p class="font-semibold text-paper-ink">你的身份</p>
            <p>{{ playStore.briefing.roleBriefing }}</p>
          </div>

          <div class="p-3 rounded bg-paper-lo/80 border border-paper-ink/15 space-y-1">
            <p class="text-xs font-semibold text-paper-ink">核心任务</p>
            <p class="text-xs text-paper-muted leading-relaxed">{{ playStore.briefing.taskGoal }}</p>
          </div>

          <div class="flex items-center justify-between text-xs text-paper-muted pt-2 border-t border-paper-ink/15">
            <span>初始士气：{{ playStore.briefing.initMorale }} 点</span>
            <span v-if="playStore.briefing.rewardRelic">
              奖励信物：{{ playStore.briefing.rewardRelic.relicName }}
            </span>
          </div>
        </div>

        <div v-else class="py-16 text-center text-sm text-[#8e8b7d]">正在调取战地档案...</div>

        <button
          v-if="playStore.briefing"
          type="button"
          :disabled="playStore.loading"
          class="w-full py-3.5 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream font-medium text-sm transition shadow-lg"
          @click="handleStart"
        >
          {{ playStore.briefing.progress === 'IN_PROGRESS' ? '继续推演（恢复断点）' : '进入历史现场' }}
        </button>
      </main>

      <!-- 阶段 2：沉浸式推演舞台 -->
      <main v-else-if="stage === 'playing' && node" class="flex-1 flex flex-col justify-between p-4 gap-4">
        <!-- 场景画面与立绘舞台 -->
        <div class="relative rounded-lg overflow-hidden border border-[#e7e0d0]/15 bg-ink-0 min-h-[220px] flex items-center justify-center">
          <template v-if="bgMedia">
            <div
              v-if="!bgLoaded"
              class="absolute inset-0 flex flex-col items-center justify-center text-[#8e8b7d] bg-gradient-to-b from-ink-2 to-ink-0"
            >
              <Compass class="w-7 h-7 opacity-40 mb-1.5 animate-pulse" />
              <span class="font-mono text-[11px]">场景绘制中...</span>
            </div>
            <img
              :src="bgMedia"
              alt="历史场景"
              class="w-full h-56 object-cover transition-opacity duration-300"
              :class="bgLoaded ? 'opacity-85' : 'opacity-0'"
              @load="bgLoaded = true"
              @error="bgLoaded = true"
            />
          </template>
          <div v-else class="h-56 w-full flex flex-col items-center justify-center text-[#8e8b7d] bg-gradient-to-b from-ink-2 to-ink-0">
            <Compass class="w-8 h-8 opacity-40 mb-2" />
            <span class="font-mono text-xs">{{ node.nodeType }} · STAGE</span>
          </div>

          <!-- 左右立绘 -->
          <img
            v-if="leftCharMedia"
            :src="leftCharMedia"
            alt="左侧人物"
            class="absolute bottom-0 left-2 h-44 object-contain pointer-events-none"
          />
          <img
            v-if="rightCharMedia"
            :src="rightCharMedia"
            alt="右侧人物"
            class="absolute bottom-0 right-2 h-44 object-contain pointer-events-none"
          />

          <!-- CLUE 搜证热区覆盖层（归一化坐标 0~1） -->
          <template v-if="node.nodeType === 'CLUE' && node.clues?.length">
            <button
              v-for="clue in node.clues"
              :key="clue.clueId"
              type="button"
              class="absolute border-2 rounded transition flex items-center justify-center"
              :class="clue.found
                ? 'border-jade bg-jade/25 text-cream'
                : 'border-brass-bright bg-brass/20 hover:bg-brass/35 animate-pulse'"
              :style="{
                left: `${(clue.x ?? 0) * 100}%`,
                top: `${(clue.y ?? 0) * 100}%`,
                width: `${(clue.width ?? 0.14) * 100}%`,
                height: `${(clue.height ?? 0.14) * 100}%`
              }"
              :title="clue.hint || clue.label"
              @click="handleCollectClue(clue)"
            >
              <Check v-if="clue.found" class="w-4 h-4 text-jade" />
              <Search v-else class="w-4 h-4 text-brass-bright" />
            </button>
          </template>
        </div>

        <!-- 叙事文本 / 搜证线索列表 / 答题区 -->
        <div class="archive-card p-4 space-y-3 flex-1">
          <div class="flex items-center justify-between">
            <span v-if="node.speakerName" class="px-2 py-0.5 rounded bg-brass/20 border border-brass/40 text-brass-bright text-xs font-medium">
              {{ node.speakerName }}
            </span>
            <span v-else class="eyebrow">{{ node.nodeType }}</span>

            <button
              v-if="node.nodeType === 'STORY' && node.canSkip"
              type="button"
              class="text-xs text-[#a9a395] hover:text-brass-bright underline"
              @click="handleAdvance(true)"
            >
              跳过已读
            </button>
          </div>

          <p class="text-sm leading-relaxed text-cream whitespace-pre-line">{{ node.content }}</p>

          <!-- CLUE 线索收集进度 -->
          <div v-if="node.nodeType === 'CLUE' && node.clues?.length" class="space-y-2 pt-2 border-t border-[#e7e0d0]/12">
            <p class="text-xs font-mono text-brass">
              已收集线索 {{ node.collectedClueIds?.length || 0 }} / {{ node.requiredClueIds?.length || node.clues.length }}
            </p>
            <div class="space-y-1.5">
              <div
                v-for="clue in node.clues"
                :key="clue.clueId"
                class="p-2 rounded text-xs border"
                :class="clue.found ? 'bg-jade/10 border-jade/40 text-cream' : 'bg-ink-1 border-[#e7e0d0]/10 text-[#8e8b7d]'"
              >
                <span class="font-medium">{{ clue.label }}</span>
                <span v-if="clue.found && clue.foundText" class="block mt-1 text-[#a9a395]">{{ clue.foundText }}</span>
                <span v-else-if="clue.hint" class="block mt-0.5 text-[11px]">提示：{{ clue.hint }}</span>
              </div>
            </div>
          </div>

          <!-- QUIZ 答题区 -->
          <div v-if="node.nodeType === 'QUIZ'" class="pt-2 border-t border-[#e7e0d0]/12">
            <QuizQuestionPanel
              :question-type="node.questionType"
              :options="node.options"
              :disabled="playStore.loading || Boolean(playStore.answerResult)"
              @submit="handleAnswer"
            />
          </div>
        </div>

        <!-- START / STORY 推进按钮 -->
        <button
          v-if="node.nodeType === 'START' || node.nodeType === 'STORY'"
          type="button"
          :disabled="playStore.loading"
          class="w-full py-3 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream text-sm font-medium transition"
          @click="handleAdvance(false)"
        >
          {{ playStore.loading ? '推进中...' : '继续剧情' }}
        </button>
      </main>

      <!-- 阶段 3：通关结算 -->
      <main v-else-if="stage === 'ending'" class="flex-1 p-5 flex flex-col justify-between gap-5">
        <div class="paper-card p-5 space-y-4">
          <div class="flex items-center justify-between border-b border-paper-ink/20 pb-3">
            <div>
              <p class="font-mono text-[11px] text-paper-muted">MISSION CLEARED</p>
              <h2 class="font-display text-2xl font-bold text-paper-ink mt-1">推演完成</h2>
            </div>
            <span class="seal-badge">{{ playStore.settlement?.rating || '圆满通关' }}</span>
          </div>

          <div v-if="node?.content" class="text-sm text-paper-ink/90 leading-relaxed whitespace-pre-line">
            {{ node.content }}
          </div>

          <div v-if="playStore.settlement" class="grid grid-cols-3 gap-2 text-center bg-paper-lo/70 rounded p-3">
            <div>
              <p class="text-[11px] text-paper-muted">推演得分</p>
              <p class="font-mono text-xl font-bold text-cinnabar">{{ playStore.settlement.score }}</p>
            </div>
            <div>
              <p class="text-[11px] text-paper-muted">首次准确率</p>
              <p class="font-mono text-xl font-bold text-paper-ink">{{ Math.round((playStore.settlement.firstTryAccuracy || 0) * 100) }}%</p>
            </div>
            <div>
              <p class="text-[11px] text-paper-muted">星火奖励</p>
              <p class="font-mono text-xl font-bold text-brass">+{{ playStore.settlement.starAward?.delta || 0 }}</p>
            </div>
          </div>

          <div v-if="playStore.settlement?.relic?.unlocked" class="p-3 rounded bg-paper-hi border border-paper-ink/15 flex items-center gap-3">
            <Sparkles class="w-5 h-5 text-cinnabar shrink-0" />
            <div class="text-xs">
              <p class="font-semibold text-paper-ink">解锁历史信物：{{ playStore.settlement.relic.relicName }}</p>
              <p class="text-paper-muted">已收入历史信物馆</p>
            </div>
          </div>
        </div>

        <div class="space-y-2.5">
          <button
            type="button"
            class="w-full py-3 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream text-sm font-medium transition"
            @click="showPoster = true"
          >
            生成战地手札分享海报
          </button>
          <button
            type="button"
            class="w-full py-3 rounded-lg border border-[#e7e0d0]/20 text-cream text-sm hover:bg-ink-2 transition"
            @click="router.push('/sandbox')"
          >
            返回时空沙盘
          </button>
        </div>
      </main>

      <!-- 判分结果 / 假设推演抽屉 -->
      <div v-if="playStore.answerResult" class="fixed inset-0 z-40 bg-black/80 flex items-end justify-center p-4">
        <div class="paper-card w-full max-w-[420px] p-5 space-y-4 max-h-[82vh] overflow-y-auto">
          <div class="flex items-center justify-between">
            <span
              class="px-2.5 py-0.5 rounded text-xs font-mono font-semibold"
              :class="playStore.answerResult.correct ? 'bg-jade/20 text-jade-deep' : 'bg-cinnabar/15 text-cinnabar'"
            >
              {{ playStore.answerResult.correct ? '抉择正确 · 正史推进' : '抉择偏差 · 假设推演' }}
            </span>
            <span v-if="playStore.answerResult.star?.delta > 0" class="font-mono text-xs text-brass font-bold">
              +{{ playStore.answerResult.star.delta }} 星火
            </span>
            <span v-else-if="playStore.answerResult.star?.capReached" class="font-mono text-[11px] text-paper-muted">
              今日星火已达上限(200)
            </span>
          </div>

          <div v-if="!playStore.answerResult.correct && playStore.answerResult.counterfactual" class="p-3 rounded bg-cinnabar/10 border border-cinnabar/30 space-y-1">
            <p class="text-xs font-semibold text-cinnabar">假设推演分支（士气 -1）</p>
            <p class="text-sm text-paper-ink leading-relaxed">{{ playStore.answerResult.counterfactual.content }}</p>
          </div>

          <div v-if="playStore.answerResult.analysis?.historicalAnalysis" class="space-y-1">
            <p class="text-xs font-semibold text-paper-ink">史实依据与解析</p>
            <p class="text-xs text-paper-muted leading-relaxed whitespace-pre-line">
              {{ playStore.answerResult.analysis.historicalAnalysis }}
            </p>
          </div>

          <div v-if="playStore.answerResult.historyNote" class="p-3 rounded bg-paper-lo/70 border border-paper-ink/15 text-xs text-paper-ink/90">
            {{ playStore.answerResult.historyNote }}
          </div>

          <button
            v-if="playStore.isMoraleZero"
            type="button"
            class="w-full py-3 rounded-lg bg-cinnabar text-cream text-sm font-medium"
            @click="handleResetMorale"
          >
            士气归零 · 原地重整士气
          </button>
          <button
            v-else
            type="button"
            class="w-full py-3 rounded-lg bg-paper-ink text-cream text-sm font-medium"
            @click="handleProceedAfterAnswer"
          >
            {{ playStore.answerResult.correct ? '继续向前' : '返回重新抉择' }}
          </button>
        </div>
      </div>

      <!-- 士气归零兜底弹层 -->
      <div v-if="playStore.isMoraleZero && !playStore.answerResult" class="fixed inset-0 z-40 bg-black/85 flex items-center justify-center p-4">
        <div class="paper-card w-full max-w-[360px] p-5 space-y-4 text-center">
          <h3 class="font-display text-xl font-bold text-cinnabar">队伍士气已耗尽</h3>
          <p class="text-xs text-paper-muted leading-relaxed">
            已获得的星火与线索保留，可从当前检查点重整士气后再次推演。
          </p>
          <button
            type="button"
            :disabled="playStore.loading"
            class="w-full py-3 rounded-lg bg-cinnabar text-cream text-sm font-medium"
            @click="handleResetMorale"
          >
            原地重整士气
          </button>
        </div>
      </div>

      <!-- 海报弹窗 -->
      <PosterModal
        v-if="showPoster"
        :script-id="scriptId"
        :script-title="playStore.briefing?.title || ''"
        :settlement="playStore.settlement"
        @close="showPoster = false"
      />
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Check, Compass, Heart, Search, Sparkles, Volume2, VolumeX } from 'lucide-vue-next'
import { usePlayStore } from '@/stores/playStore'
import { usePrefsStore } from '@/stores/prefsStore'
import { useUserStore } from '@/stores/userStore'
import QuizQuestionPanel from '@/components/QuizQuestionPanel.vue'
import PosterModal from '@/components/PosterModal.vue'

const route = useRoute()
const router = useRouter()
const playStore = usePlayStore()
const prefs = usePrefsStore()
const userStore = useUserStore()

const scriptId = computed(() => String(route.params.scriptId))
const stage = ref('briefing') // briefing | playing | ending
const showPoster = ref(false)
const bgLoaded = ref(false)
let bgmAudio = null

const node = computed(() => playStore.currentNode)
const maxMorale = computed(() => playStore.briefing?.initMorale || 3)

const bgMedia = computed(() => node.value?.media?.find((m) => m.slot === 'BG')?.url || '')
const leftCharMedia = computed(() => node.value?.media?.find((m) => m.slot === 'LEFT_CHAR')?.url || '')
const rightCharMedia = computed(() => node.value?.media?.find((m) => m.slot === 'RIGHT_CHAR')?.url || '')
const bgmMedia = computed(() => node.value?.media?.find((m) => m.slot === 'BGM')?.url || '')

watch(bgMedia, (newUrl, oldUrl) => {
  if (newUrl !== oldUrl) {
    bgLoaded.value = false
  }
})

watch([bgmMedia, () => prefs.muted], ([url, muted]) => {
  if (bgmAudio) {
    bgmAudio.pause()
    bgmAudio = null
  }
  if (url && !muted) {
    bgmAudio = new Audio(url)
    bgmAudio.loop = true
    bgmAudio.volume = 0.35
    bgmAudio.play().catch(() => {})
    prefs.showSoundCaption('[音效] 现场环境音与电波背景乐已开启')
  }
})

onMounted(async () => {
  playStore.resetState()
  try {
    await playStore.loadBriefing(scriptId.value)
  } catch (err) {
    prefs.showToast(err.message || '加载剧本简报失败', 'error')
    router.replace('/sandbox')
  }
})

onBeforeUnmount(() => {
  if (bgmAudio) {
    bgmAudio.pause()
    bgmAudio = null
  }
})

async function handleStart() {
  try {
    await playStore.startOrResume(scriptId.value)
    stage.value = playStore.isEnding ? 'ending' : 'playing'
    prefs.showSoundCaption('[音效] 翻开历史档案卷宗')
  } catch (err) {
    prefs.showToast(err.message || '进入剧本失败', 'error')
  }
}

async function handleAdvance(skip = false) {
  try {
    await playStore.advance(scriptId.value, { skip })
    if (playStore.isEnding) {
      stage.value = 'ending'
      if (userStore.isAuthenticated) {
        userStore.fetchProfile().catch(() => {})
      }
    }
  } catch (err) {
    prefs.showToast(err.message || '推进失败', 'error')
  }
}

async function handleCollectClue(clue) {
  if (clue.found) return
  try {
    const res = await playStore.advance(scriptId.value, { clueId: clue.clueId, skip: false })
    prefs.showSoundCaption(`[搜证] 发现关键线索：${clue.label}`)
    if (res?.advanced && playStore.isEnding) {
      stage.value = 'ending'
    }
  } catch (err) {
    prefs.showToast(err.message || '搜证失败', 'error')
  }
}

async function handleAnswer(answer) {
  try {
    const res = await playStore.submitAnswer(scriptId.value, answer)
    if (res?.correct) {
      prefs.showSoundCaption('[音效] 抉择确认 · 正史电文发报')
      if (res.settlement && userStore.isAuthenticated) {
        userStore.fetchProfile().catch(() => {})
      }
    } else {
      prefs.showSoundCaption('[音效] 警报提示 · 士气下降')
    }
  } catch (err) {
    prefs.showToast(err.message || '提交答案失败', 'error')
  }
}

function handleProceedAfterAnswer() {
  const wasEnding = Boolean(playStore.settlement)
  playStore.proceedAfterAnswer()
  if (wasEnding || playStore.isEnding) {
    stage.value = 'ending'
  }
}

async function handleResetMorale() {
  try {
    await playStore.resetMorale(scriptId.value)
    prefs.showToast('士气已重整，继续推演', 'success')
  } catch (err) {
    prefs.showToast(err.message || '重整失败', 'error')
  }
}
</script>
