<template>
  <router-view />
  <!-- 全局 Toast 通知 -->
  <Transition
    enter-active-class="transition duration-200 ease-out"
    enter-from-class="opacity-0 -translate-y-2"
    enter-to-class="opacity-100 translate-y-0"
    leave-active-class="transition duration-150 ease-in"
    leave-from-class="opacity-100 translate-y-0"
    leave-to-class="opacity-0 -translate-y-2"
  >
    <div
      v-if="prefs.toast.visible"
      class="fixed top-4 left-1/2 -translate-x-1/2 z-[100] px-4 py-2.5 rounded-md border shadow-xl text-sm font-ui flex items-center gap-2 max-w-[90vw]"
      :class="toastClass"
      role="status"
    >
      <span>{{ prefs.toast.message }}</span>
    </div>
  </Transition>

  <!-- 关键环境音效文字字幕提示（无障碍规范，置于顶部以避让底部抽屉弹窗） -->
  <div
    v-if="prefs.activeCaption"
    class="fixed top-14 left-1/2 -translate-x-1/2 z-[90] px-3.5 py-1.5 rounded bg-ink-0/90 border border-brass/50 text-cream text-xs font-mono tracking-wide shadow-lg pointer-events-none max-w-[90vw] truncate"
    aria-live="polite"
  >
    {{ prefs.activeCaption }}
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { usePrefsStore } from '@/stores/prefsStore'

const prefs = usePrefsStore()

const toastClass = computed(() => {
  if (prefs.toast.type === 'error') {
    return 'bg-cinnabar-deep/95 border-cinnabar-bright text-cream'
  }
  if (prefs.toast.type === 'success') {
    return 'bg-ink-3/95 border-jade text-cream'
  }
  return 'bg-ink-2/95 border-brass/60 text-cream'
})
</script>
