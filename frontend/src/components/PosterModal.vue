<template>
  <div class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4 overflow-y-auto">
    <div class="w-full max-w-[380px] space-y-3">
      <!-- 待截图的纸面手札卡片 -->
      <div ref="posterRef" class="paper-card p-5 space-y-4 relative overflow-hidden">
        <div class="flex items-start justify-between border-b border-paper-ink/20 pb-3">
          <div>
            <p class="font-mono text-[10px] tracking-[0.2em] text-paper-muted uppercase">SPARK SANDBOX · FIELD NOTE</p>
            <h3 class="font-display text-xl font-bold text-paper-ink mt-1">{{ scriptTitle }}</h3>
          </div>
          <span class="inline-flex items-center justify-center px-2 h-6 border border-cinnabar text-cinnabar font-mono text-xs leading-none rounded-sm">
            {{ settlement?.rating || '历史见证者' }}
          </span>
        </div>

        <div class="grid grid-cols-3 gap-2 text-center bg-paper-lo/70 rounded p-2.5 border border-paper-ink/10">
          <div>
            <p class="text-[11px] text-paper-muted">推演得分</p>
            <p class="font-mono text-lg font-bold text-cinnabar">{{ settlement?.score ?? 0 }}</p>
          </div>
          <div>
            <p class="text-[11px] text-paper-muted">首次准确率</p>
            <p class="font-mono text-lg font-bold text-paper-ink">{{ Math.round((settlement?.firstTryAccuracy ?? 0) * 100) }}%</p>
          </div>
          <div>
            <p class="text-[11px] text-paper-muted">星火收获</p>
            <p class="font-mono text-lg font-bold text-brass">+{{ settlement?.starAward?.delta ?? 0 }}</p>
          </div>
        </div>

        <div v-if="settlement?.relic?.imageUrl" class="flex items-center gap-3 bg-paper-hi p-3 rounded border border-paper-ink/15">
          <img
            :src="corsImageUrl(settlement.relic.imageUrl)"
            crossorigin="anonymous"
            alt="信物"
            class="w-14 h-14 object-cover rounded border border-paper-ink/20 shrink-0"
          />
          <div>
            <p class="text-[11px] text-paper-muted">点亮历史信物</p>
            <p class="font-display font-semibold text-sm text-paper-ink">{{ settlement.relic.relicName }}</p>
          </div>
        </div>

        <p v-if="closingQuote" class="font-display text-xs leading-relaxed text-paper-ink/85 italic border-l-2 border-cinnabar pl-3">
          “{{ closingQuote }}”
        </p>

        <div class="pt-2 border-t border-paper-ink/15 flex items-center justify-between text-[11px] text-paper-muted">
          <span>重走历史现场 · 星火沙盘</span>
          <span class="font-mono">ID: {{ scriptId }}</span>
        </div>
      </div>

      <!-- 已生成的图片预览 -->
      <div v-if="generatedUrl" class="archive-card p-3 space-y-2">
        <p class="text-xs text-jade">手札海报已生成，可长按或点击下载保存：</p>
        <img :src="generatedUrl" alt="手札海报" class="w-full rounded border border-[#e7e0d0]/15" />
      </div>

      <!-- 操作按钮 -->
      <div class="flex items-center gap-2">
        <button
          type="button"
          :disabled="generating"
          class="flex-1 py-2.5 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream text-sm font-medium flex items-center justify-center gap-2 transition"
          @click="generatePoster"
        >
          <Download class="w-4 h-4" />
          <span>{{ generating ? '生成中...' : generatedUrl ? '重新生成海报' : '生成手札海报' }}</span>
        </button>
        <button
          type="button"
          class="px-4 py-2.5 rounded-lg border border-[#e7e0d0]/20 text-cream text-sm hover:bg-ink-2 transition"
          @click="$emit('close')"
        >
          关闭
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import html2canvas from 'html2canvas'
import { Download } from 'lucide-vue-next'
import { usePrefsStore } from '@/stores/prefsStore'

const props = defineProps({
  scriptId: { type: String, required: true },
  scriptTitle: { type: String, default: '' },
  closingQuote: { type: String, default: '' },
  settlement: { type: Object, default: null }
})

defineEmits(['close'])

const prefs = usePrefsStore()
const posterRef = ref(null)
const generating = ref(false)
const generatedUrl = ref('')

/** 阿里云 OSS 图片强制附加防缓存时间戳，避免 html2canvas 跨域污染 */
function corsImageUrl(url) {
  if (!url) return ''
  const sep = url.includes('?') ? '&' : '?'
  return `${url}${sep}_t=${Date.now()}`
}

async function generatePoster() {
  if (!posterRef.value || generating.value) return
  generating.value = true
  try {
    const canvas = await html2canvas(posterRef.value, {
      useCORS: true,
      allowTaint: false,
      scale: 2,
      backgroundColor: '#e9e1d0'
    })
    const dataUrl = canvas.toDataURL('image/png')
    generatedUrl.value = dataUrl

    // 自动触发下载
    const link = document.createElement('a')
    link.href = dataUrl
    link.download = `星火手札-${props.scriptTitle || props.scriptId}.png`
    link.click()
    prefs.showToast('手札海报已生成', 'success')
  } catch (err) {
    prefs.showToast(err.message || '海报生成失败', 'error')
  } finally {
    generating.value = false
  }
}
</script>
