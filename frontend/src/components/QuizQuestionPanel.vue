<template>
  <div class="space-y-4">
    <div class="flex items-center justify-between">
      <span class="seal-badge">{{ typeLabel }}</span>
      <span v-if="questionType === 'SORT'" class="text-xs text-[#a9a395]">使用上下箭头调整历史顺序</span>
      <span v-else-if="questionType === 'MULTI'" class="text-xs text-[#a9a395]">可选择多项</span>
    </div>

    <!-- 单选 / 多选 -->
    <div v-if="questionType === 'SINGLE' || questionType === 'MULTI'" class="space-y-2.5">
      <button
        v-for="opt in sortedOptions"
        :key="opt.optionId || opt.optionKey"
        type="button"
        :disabled="disabled"
        class="w-full text-left p-3.5 rounded-lg border transition flex items-start gap-3"
        :class="isSelected(opt.optionKey)
          ? 'bg-cinnabar/20 border-cinnabar-bright text-cream'
          : 'bg-ink-2 border-[#e7e0d0]/15 text-[#e7e0d0] hover:border-brass/50'"
        @click="toggleOption(opt.optionKey)"
      >
        <span
          class="w-6 h-6 shrink-0 rounded border flex items-center justify-center text-xs font-mono"
          :class="isSelected(opt.optionKey)
            ? 'border-cinnabar-bright bg-cinnabar text-cream'
            : 'border-[#e7e0d0]/25 text-[#a9a395]'"
        >
          {{ opt.optionKey }}
        </span>
        <span class="text-sm leading-relaxed">{{ opt.optionText }}</span>
      </button>
    </div>

    <!-- 排序题 -->
    <div v-else-if="questionType === 'SORT'" class="space-y-2">
      <div
        v-for="(opt, idx) in sortList"
        :key="opt.optionKey"
        class="p-3 rounded-lg border border-[#e7e0d0]/15 bg-ink-2 flex items-center gap-3"
      >
        <span class="w-6 h-6 shrink-0 rounded bg-brass/20 border border-brass/50 text-brass-bright font-mono text-xs flex items-center justify-center">
          {{ idx + 1 }}
        </span>
        <div class="flex-1 min-w-0 text-sm text-cream">
          <span class="font-mono text-xs text-brass mr-1.5">[{{ opt.optionKey }}]</span>
          <span>{{ opt.optionText }}</span>
        </div>
        <div class="flex flex-col gap-1 shrink-0">
          <button
            type="button"
            :disabled="disabled || idx === 0"
            class="p-1 rounded border border-[#e7e0d0]/15 text-[#a9a395] hover:text-cream disabled:opacity-30"
            @click="moveSort(idx, -1)"
          >
            <ChevronUp class="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            :disabled="disabled || idx === sortList.length - 1"
            class="p-1 rounded border border-[#e7e0d0]/15 text-[#a9a395] hover:text-cream disabled:opacity-30"
            @click="moveSort(idx, 1)"
          >
            <ChevronDown class="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    </div>

    <!-- 填空 / 破译题 -->
    <div v-else-if="questionType === 'CIPHER'" class="space-y-2">
      <label class="block text-xs text-[#a9a395] font-mono">CIPHER INPUT / 请输入破译密文或历史关键词</label>
      <input
        v-model="cipherText"
        type="text"
        :disabled="disabled"
        placeholder="输入答案..."
        class="w-full px-3.5 py-2.5 rounded-lg bg-ink-0 border border-[#e7e0d0]/20 text-cream placeholder:text-[#8e8b7d] focus:outline-none focus:border-brass"
      />
    </div>

    <button
      type="button"
      :disabled="disabled || !canSubmit"
      class="w-full py-3 rounded-lg font-medium text-sm transition flex items-center justify-center gap-2"
      :class="canSubmit && !disabled
        ? 'bg-cinnabar hover:bg-cinnabar-bright text-cream shadow-lg'
        : 'bg-ink-3 text-[#8e8b7d] cursor-not-allowed'"
      @click="emitSubmit"
    >
      <Send class="w-4 h-4" />
      <span>{{ submitLabel }}</span>
    </button>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ChevronDown, ChevronUp, Send } from 'lucide-vue-next'

const props = defineProps({
  questionType: { type: String, default: 'SINGLE' },
  options: { type: Array, default: () => [] },
  disabled: { type: Boolean, default: false },
  submitLabel: { type: String, default: '确认抉择' }
})

const emit = defineEmits(['submit'])

const selectedSingle = ref('')
const selectedMulti = ref([])
const sortList = ref([])
const cipherText = ref('')

const sortedOptions = computed(() => {
  return [...(props.options || [])].sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0))
})

watch(
  () => [props.questionType, props.options],
  () => {
    selectedSingle.value = ''
    selectedMulti.value = []
    cipherText.value = ''
    sortList.value = [...sortedOptions.value]
  },
  { immediate: true }
)

const typeLabel = computed(() => {
  const map = {
    SINGLE: '单项抉择',
    MULTI: '多项研判',
    SORT: '时序推演',
    CIPHER: '密文破译'
  }
  return map[props.questionType] || '历史抉择'
})

function isSelected(key) {
  if (props.questionType === 'SINGLE') return selectedSingle.value === key
  if (props.questionType === 'MULTI') return selectedMulti.value.includes(key)
  return false
}

function toggleOption(key) {
  if (props.questionType === 'SINGLE') {
    selectedSingle.value = key
  } else if (props.questionType === 'MULTI') {
    const idx = selectedMulti.value.indexOf(key)
    if (idx >= 0) selectedMulti.value.splice(idx, 1)
    else selectedMulti.value.push(key)
  }
}

function moveSort(index, delta) {
  const target = index + delta
  if (target < 0 || target >= sortList.value.length) return
  const next = [...sortList.value]
  const [item] = next.splice(index, 1)
  next.splice(target, 0, item)
  sortList.value = next
}

const canSubmit = computed(() => {
  if (props.questionType === 'SINGLE') return Boolean(selectedSingle.value)
  if (props.questionType === 'MULTI') return selectedMulti.value.length > 0
  if (props.questionType === 'SORT') return sortList.value.length > 0
  if (props.questionType === 'CIPHER') return cipherText.value.trim().length > 0
  return false
})

function emitSubmit() {
  if (!canSubmit.value || props.disabled) return
  if (props.questionType === 'SINGLE') {
    emit('submit', { optionKey: selectedSingle.value })
  } else if (props.questionType === 'MULTI') {
    emit('submit', { optionKeys: [...selectedMulti.value] })
  } else if (props.questionType === 'SORT') {
    emit('submit', { orderedOptionKeys: sortList.value.map((o) => o.optionKey) })
  } else if (props.questionType === 'CIPHER') {
    emit('submit', { text: cipherText.value.trim() })
  }
}
</script>
