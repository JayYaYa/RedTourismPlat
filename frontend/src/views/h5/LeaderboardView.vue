<template>
  <div class="p-4 space-y-4">
    <div class="flex items-end justify-between">
      <div>
        <p class="eyebrow">LEADERBOARD / 星火榜</p>
        <h2 class="font-display text-xl font-bold text-cream">星火排行榜</h2>
      </div>
      <div class="grid grid-cols-2 p-0.5 rounded bg-ink-2 border border-[#e7e0d0]/12 text-xs">
        <button
          type="button"
          class="px-3 py-1 rounded transition"
          :class="period === 'week' ? 'bg-ink-4 text-brass-bright' : 'text-[#8e8b7d]'"
          @click="switchPeriod('week')"
        >
          自然周榜
        </button>
        <button
          type="button"
          class="px-3 py-1 rounded transition"
          :class="period === 'total' ? 'bg-ink-4 text-brass-bright' : 'text-[#8e8b7d]'"
          @click="switchPeriod('total')"
        >
          累计总榜
        </button>
      </div>
    </div>

    <!-- 我的排名卡片 -->
    <div v-if="data?.self" class="paper-card p-3.5 flex items-center justify-between">
      <div>
        <p class="text-[11px] text-paper-muted">我的当前排名</p>
        <p class="font-mono text-lg font-bold text-cinnabar">
          {{ data.self.rank ? `第 ${data.self.rank} 名` : '暂未上榜' }}
        </p>
      </div>
      <div class="text-right">
        <p class="font-mono text-base font-bold text-paper-ink">{{ data.self.spark }} 星火</p>
        <p v-if="data.self.gapToPrevious > 0" class="text-[11px] text-paper-muted">
          距上一名差 {{ data.self.gapToPrevious }} 星火
        </p>
      </div>
    </div>

    <div v-if="loading" class="py-12 text-center text-sm text-[#8e8b7d]">正在加载榜单...</div>
    <div v-else-if="!data?.items?.length" class="py-12 text-center text-sm text-[#8e8b7d]">暂无上榜数据</div>

    <div v-else class="space-y-2">
      <div
        v-for="item in data.items"
        :key="item.userId"
        class="archive-card px-3.5 py-2.5 flex items-center gap-3"
      >
        <span
          class="w-7 h-7 rounded-full flex items-center justify-center font-mono text-xs font-bold shrink-0"
          :class="item.rank <= 3 ? 'bg-cinnabar text-cream' : 'bg-ink-3 text-[#a9a395]'"
        >
          {{ item.rank }}
        </span>
        <img
          v-if="item.avatarUrl"
          :src="item.avatarUrl"
          alt="头像"
          class="w-8 h-8 rounded-full object-cover border border-[#e7e0d0]/20 shrink-0"
        />
        <div v-else class="w-8 h-8 rounded-full bg-ink-3 border border-[#e7e0d0]/15 flex items-center justify-center text-xs text-brass shrink-0">
          {{ (item.nickname || '星')[0] }}
        </div>
        <div class="flex-1 min-w-0">
          <p class="text-sm font-medium text-cream truncate">{{ item.nickname }}</p>
          <p class="text-[11px] text-brass font-mono">{{ item.titleName || '星火同行者' }}</p>
        </div>
        <div class="text-right font-mono text-sm font-bold text-brass-bright shrink-0">
          {{ item.spark }}
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { archiveApi } from '@/api/archive'
import { usePrefsStore } from '@/stores/prefsStore'

const prefs = usePrefsStore()
const period = ref('week')
const data = ref(null)
const loading = ref(true)

async function fetchBoard() {
  loading.value = true
  try {
    data.value = await archiveApi.getLeaderboard({ period: period.value, limit: 50 })
  } catch (err) {
    prefs.showToast(err.message || '加载排行榜失败', 'error')
  } finally {
    loading.value = false
  }
}

function switchPeriod(p) {
  period.value = p
  fetchBoard()
}

onMounted(fetchBoard)
</script>
