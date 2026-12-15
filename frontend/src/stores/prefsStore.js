import { defineStore } from 'pinia'
import { ref } from 'vue'

const MUTED_KEY = 'rs_audio_muted'
const SUBTITLE_KEY = 'rs_audio_subtitle_enabled'

export const usePrefsStore = defineStore('prefs', () => {
  const muted = ref(localStorage.getItem(MUTED_KEY) === 'true')
  const subtitleEnabled = ref(localStorage.getItem(SUBTITLE_KEY) !== 'false')
  const activeCaption = ref('')
  const toast = ref({ visible: false, message: '', type: 'info' })

  let captionTimer = null
  let toastTimer = null

  function toggleMute() {
    muted.value = !muted.value
    localStorage.setItem(MUTED_KEY, String(muted.value))
  }

  function toggleSubtitle() {
    subtitleEnabled.value = !subtitleEnabled.value
    localStorage.setItem(SUBTITLE_KEY, String(subtitleEnabled.value))
  }

  /** 触发环境音效字幕提示（例如："[音效] 电报机滴答声响起"） */
  function showSoundCaption(captionText, durationMs = 3200) {
    if (!subtitleEnabled.value || !captionText) return
    activeCaption.value = captionText
    if (captionTimer) clearTimeout(captionTimer)
    captionTimer = setTimeout(() => {
      activeCaption.value = ''
    }, durationMs)
  }

  function showToast(message, type = 'info', durationMs = 2800) {
    toast.value = { visible: true, message, type }
    if (toastTimer) clearTimeout(toastTimer)
    toastTimer = setTimeout(() => {
      toast.value.visible = false
    }, durationMs)
  }

  return {
    muted,
    subtitleEnabled,
    activeCaption,
    toast,
    toggleMute,
    toggleSubtitle,
    showSoundCaption,
    showToast
  }
})
