<template>
  <div class="space-y-6">
    <!-- 日期筛选栏 -->
    <div class="archive-card p-4 flex flex-wrap items-center justify-between gap-4">
      <div class="flex items-center gap-3 text-sm">
        <span class="text-[#a9a395]">统计区间：</span>
        <input v-model="range.from" type="date" class="px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <span class="text-[#8e8b7d]">至</span>
        <input v-model="range.to" type="date" class="px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        <button type="button" class="px-3 py-1.5 rounded bg-cinnabar text-cream text-xs" @click="loadAll">查询</button>
      </div>
      <div class="flex items-center gap-3">
        <span class="font-mono text-xs text-[#8e8b7d]">口径：仅统计 scene_type = 1 正常闯关流水</span>
        <button type="button" class="px-3 py-1.5 rounded border border-brass/50 text-brass-bright text-xs hover:bg-brass/10" @click="openSparkConfig">
          星火规则配置
        </button>
      </div>
    </div>

    <!-- 核心指标卡 -->
    <div class="grid grid-cols-1 md:grid-cols-4 gap-4">
      <div class="archive-card p-4 space-y-1">
        <p class="text-xs text-[#a9a395]">累计注册用户</p>
        <p class="font-mono text-2xl font-bold text-cream">{{ overview?.registeredUsers ?? 0 }}</p>
      </div>
      <div class="archive-card p-4 space-y-1">
        <p class="text-xs text-[#a9a395]">今日/区间 DAU（注册 / 游客）</p>
        <p class="font-mono text-2xl font-bold text-brass-bright">
          {{ overview?.dauRegistered ?? 0 }} <span class="text-sm text-[#8e8b7d]">/ {{ overview?.dauGuest ?? 0 }}</span>
        </p>
      </div>
      <div class="archive-card p-4 space-y-1">
        <p class="text-xs text-[#a9a395]">累计完成推演次数</p>
        <p class="font-mono text-2xl font-bold text-cream">{{ overview?.totalPlays ?? 0 }}</p>
      </div>
      <div class="archive-card p-4 space-y-1">
        <p class="text-xs text-[#a9a395]">全站首次准确率</p>
        <p class="font-mono text-2xl font-bold text-jade">{{ Math.round((overview?.firstTryAccuracy ?? 0) * 100) }}%</p>
      </div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <!-- 剧本通关漏斗 -->
      <section class="archive-card p-5 space-y-3">
        <h3 class="font-display text-base font-semibold text-cream">剧本进入 → 通关漏斗</h3>
        <div class="overflow-x-auto">
          <table class="w-full text-xs text-left">
            <thead class="border-b border-[#e7e0d0]/12 text-[#a9a395]">
              <tr>
                <th class="py-2">剧本</th>
                <th class="py-2 text-right">进入人数</th>
                <th class="py-2 text-right">通关人数</th>
                <th class="py-2 text-right">完课率</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-[#e7e0d0]/10">
              <tr v-for="item in funnels" :key="item.scriptId">
                <td class="py-2.5 text-cream">{{ item.scriptTitle }}</td>
                <td class="py-2.5 text-right font-mono">{{ item.enteredUsers }}</td>
                <td class="py-2.5 text-right font-mono">{{ item.clearedUsers }}</td>
                <td class="py-2.5 text-right font-mono text-brass-bright">{{ Math.round((item.completionRate || 0) * 100) }}%</td>
              </tr>
              <tr v-if="funnels.length === 0">
                <td colspan="4" class="py-6 text-center text-[#8e8b7d]">暂无数据</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <!-- 高频错题 TOP N -->
      <section class="archive-card p-5 space-y-3">
        <h3 class="font-display text-base font-semibold text-cream">高频错题 TOP 10（样本量 ≥ 10）</h3>
        <div class="overflow-x-auto">
          <table class="w-full text-xs text-left">
            <thead class="border-b border-[#e7e0d0]/12 text-[#a9a395]">
              <tr>
                <th class="py-2">剧本</th>
                <th class="py-2">节点 ID</th>
                <th class="py-2 text-right">样本量</th>
                <th class="py-2 text-right">首答错误率</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-[#e7e0d0]/10">
              <tr v-for="row in topWrong" :key="row.nodeId">
                <td class="py-2.5 text-cream">{{ row.scriptTitle }}</td>
                <td class="py-2.5 font-mono text-[#a9a395]">{{ row.nodeId }}</td>
                <td class="py-2.5 text-right font-mono">{{ row.sampleSize }}</td>
                <td class="py-2.5 text-right font-mono text-cinnabar-bright">{{ Math.round((row.errorRate || 0) * 100) }}%</td>
              </tr>
              <tr v-if="topWrong.length === 0">
                <td colspan="4" class="py-6 text-center text-[#8e8b7d]">暂无样本量 ≥ 10 的错题</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </div>

    <!-- 星火规则配置弹窗 -->
    <div v-if="showSparkModal" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
      <form class="archive-card w-full max-w-sm p-6 space-y-4" @submit.prevent="saveSparkConfig">
        <h3 class="font-display text-lg font-bold text-cream">星火奖励规则配置</h3>
        <p class="text-xs text-[#a9a395]">修改后立即对后续答题与结算生效，并记录审计日志。</p>
        <div class="space-y-1">
          <label class="block text-xs text-[#a9a395]">每日星火获取上限（10 ~ 10000）</label>
          <input v-model.number="sparkForm.dailySparkCap" type="number" min="10" max="10000" required class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream font-mono" />
        </div>
        <div class="space-y-1">
          <label class="block text-xs text-[#a9a395]">节点首次答对奖励（1 ~ 500）</label>
          <input v-model.number="sparkForm.firstAnswerSpark" type="number" min="1" max="500" required class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream font-mono" />
        </div>
        <div class="flex justify-end gap-2 pt-2">
          <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="showSparkModal = false">取消</button>
          <button type="submit" class="px-4 py-2 rounded bg-cinnabar text-cream text-xs">保存配置</button>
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
const range = reactive({ from: '', to: '' })

const overview = ref(null)
const funnels = ref([])
const topWrong = ref([])
const showSparkModal = ref(false)
const sparkForm = reactive({ dailySparkCap: 200, firstAnswerSpark: 10 })

async function openSparkConfig() {
  try {
    const cfg = await adminApi.getSparkConfig()
    sparkForm.dailySparkCap = cfg?.dailySparkCap ?? 200
    sparkForm.firstAnswerSpark = cfg?.firstAnswerSpark ?? 10
    showSparkModal.value = true
  } catch (err) {
    prefs.showToast(err.message || '加载星火配置失败', 'error')
  }
}

async function saveSparkConfig() {
  try {
    await adminApi.updateSparkConfig({
      dailySparkCap: sparkForm.dailySparkCap,
      firstAnswerSpark: sparkForm.firstAnswerSpark
    })
    showSparkModal.value = false
    prefs.showToast('星火规则配置已更新', 'success')
  } catch (err) {
    prefs.showToast(err.message || '保存配置失败', 'error')
  }
}

async function loadAll() {
  const params = {}
  if (range.from) params.from = range.from
  if (range.to) params.to = range.to
  try {
    const [ov, sc, tw] = await Promise.all([
      adminApi.getDashboardOverview(params),
      adminApi.getDashboardScripts(params),
      adminApi.getDashboardTopWrong({ ...params, limit: 10 })
    ])
    overview.value = ov
    funnels.value = sc || []
    topWrong.value = tw || []
  } catch (err) {
    prefs.showToast(err.message || '加载看板数据失败', 'error')
  }
}

onMounted(loadAll)
</script>
