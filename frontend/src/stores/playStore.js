import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { playApi } from '@/api/play'

export const usePlayStore = defineStore('play', () => {
  const briefing = ref(null)
  const checkpoint = ref(null)
  const currentNode = ref(null)
  const answerResult = ref(null)
  const settlement = ref(null)
  const notice = ref(null)
  const loading = ref(false)

  const morale = computed(() => checkpoint.value?.currentMorale ?? 0)
  const isMoraleZero = computed(() => checkpoint.value !== null && checkpoint.value.currentMorale <= 0)
  const isEnding = computed(() => currentNode.value?.nodeType === 'ENDING' || Boolean(settlement.value))

  function resetState() {
    briefing.value = null
    checkpoint.value = null
    currentNode.value = null
    answerResult.value = null
    settlement.value = null
    notice.value = null
  }

  async function loadBriefing(scriptId) {
    loading.value = true
    try {
      briefing.value = await playApi.getBriefing(scriptId)
      return briefing.value
    } finally {
      loading.value = false
    }
  }

  async function startOrResume(scriptId) {
    loading.value = true
    answerResult.value = null
    settlement.value = null
    try {
      const data = await playApi.startOrResume(scriptId)
      checkpoint.value = data.checkpoint
      currentNode.value = data.node
      notice.value = data.notice || null
      return data
    } finally {
      loading.value = false
    }
  }

  async function advance(scriptId, payload = {}) {
    if (!currentNode.value) return null
    loading.value = true
    try {
      const data = await playApi.advanceNode(scriptId, currentNode.value.nodeId, payload)
      checkpoint.value = data.checkpoint
      currentNode.value = data.node
      if (data.settlement) {
        settlement.value = data.settlement
      }
      return data
    } finally {
      loading.value = false
    }
  }

  async function submitAnswer(scriptId, answer) {
    if (!currentNode.value) return null
    loading.value = true
    try {
      const res = await playApi.answerNode(scriptId, currentNode.value.nodeId, answer)
      answerResult.value = res
      checkpoint.value = res.checkpoint
      if (res.settlement) {
        settlement.value = res.settlement
      }
      return res
    } finally {
      loading.value = false
    }
  }

  /** 答对后确认进入下一节点，或答错看完假设推演后返回原 QUIZ 节点 */
  function proceedAfterAnswer() {
    if (!answerResult.value) return
    if (answerResult.value.correct) {
      if (answerResult.value.nextNode) {
        currentNode.value = answerResult.value.nextNode
      }
    } else if (answerResult.value.returnNode) {
      currentNode.value = answerResult.value.returnNode
    }
    answerResult.value = null
  }

  async function resetMorale(scriptId) {
    loading.value = true
    try {
      const data = await playApi.resetMorale(scriptId)
      checkpoint.value = data.checkpoint
      currentNode.value = data.node
      answerResult.value = null
      return data
    } finally {
      loading.value = false
    }
  }

  return {
    briefing,
    checkpoint,
    currentNode,
    answerResult,
    settlement,
    notice,
    loading,
    morale,
    isMoraleZero,
    isEnding,
    resetState,
    loadBriefing,
    startOrResume,
    advance,
    submitAnswer,
    proceedAfterAnswer,
    resetMorale
  }
})
