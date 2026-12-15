<template>
  <div class="space-y-3">
    <!-- 顶部剧本工具栏 -->
    <div class="archive-card px-4 py-3 flex flex-wrap items-center justify-between gap-3">
      <div class="flex items-center gap-3">
        <router-link to="/admin/scripts" class="text-xs text-[#a9a395] hover:text-cream">← 返回列表</router-link>
        <h2 class="font-display text-base font-bold text-cream">{{ script?.title || '剧本编排' }}</h2>
        <span class="font-mono text-xs px-2 py-0.5 rounded bg-ink-3 text-brass-bright">v{{ script?.version }}</span>
        <span class="text-xs" :class="isDraft ? 'text-brass-bright' : 'text-jade'">
          {{ isDraft ? '草稿可编排' : '已发布（仅允许热改文案与素材）' }}
        </span>
      </div>

      <div class="flex items-center gap-2 text-xs">
        <label v-if="isDraft" class="px-3 py-1.5 rounded border border-[#e7e0d0]/20 text-cream cursor-pointer hover:border-brass">
          批量导入 (.json/.xlsx)
          <input type="file" accept=".json,.xlsx" class="hidden" @change="handleImport" />
        </label>
        <button type="button" class="px-3 py-1.5 rounded border border-brass/50 text-brass-bright" @click="runValidate">
          DAG 校验
        </button>
        <button v-if="script?.status !== 1" type="button" class="px-4 py-1.5 rounded bg-cinnabar text-cream font-medium" @click="runPublish">
          校验并上架
        </button>
      </div>
    </div>

    <!-- DAG 校验 / 导入错误回显 -->
    <div v-if="dagErrors.length" class="archive-card p-3 border-cinnabar/60 bg-cinnabar/10 space-y-1.5">
      <p class="text-xs font-semibold text-cinnabar-bright">DAG 校验未通过（共 {{ dagErrors.length }} 项）：</p>
      <ul class="text-xs text-cream space-y-1 list-disc list-inside">
        <li v-for="(err, idx) in dagErrors" :key="idx">
          <span class="font-mono text-brass">[节点 {{ err.nodeId || '-' }} · {{ err.field }}]</span> {{ err.message }}
        </li>
      </ul>
    </div>

    <div v-if="importErrors.length" class="archive-card p-3 border-cinnabar/60 bg-cinnabar/10 space-y-1.5">
      <p class="text-xs font-semibold text-cinnabar-bright">批量导入失败并已整批回滚：</p>
      <ul class="text-xs text-cream space-y-1 list-disc list-inside">
        <li v-for="(err, idx) in importErrors" :key="idx">
          第 {{ err.row }} 行 [{{ err.field }}]：{{ err.message }}
        </li>
      </ul>
    </div>

    <!-- 主编排区：1440×900 视口下双栏独立滚动 -->
    <div class="grid grid-cols-12 gap-4 items-start">
      <!-- 左侧节点清单 -->
      <div class="col-span-12 lg:col-span-4 xl:col-span-3 archive-card p-3.5 flex flex-col gap-2.5 lg:h-[calc(100vh-12.5rem)]">
        <div class="flex items-center justify-between shrink-0">
          <h3 class="font-display text-sm font-semibold text-cream">节点列表 ({{ nodes.length }})</h3>
          <button v-if="isDraft" type="button" class="px-2.5 py-1 rounded bg-cinnabar text-cream text-xs" @click="openNewNode">
            + 新增节点
          </button>
        </div>

        <div class="space-y-1.5 flex-1 min-h-0 overflow-y-auto pr-1">
          <div
            v-for="n in nodes"
            :key="n.nodeId"
            class="p-2 rounded border cursor-pointer transition text-xs space-y-1"
            :class="selectedNode?.nodeId === n.nodeId
              ? 'bg-ink-3 border-brass-bright'
              : 'bg-ink-1 border-[#e7e0d0]/12 hover:border-[#e7e0d0]/30'"
            @click="selectNode(n)"
          >
            <div class="flex items-center justify-between">
              <span class="font-mono text-[11px] px-1.5 py-0.5 rounded bg-ink-0 text-brass-bright">{{ n.nodeType }}</span>
              <span class="font-mono text-[11px] text-[#8e8b7d]">ID: {{ n.nodeId }}</span>
            </div>
            <p class="text-cream line-clamp-2">{{ n.content }}</p>
          </div>
        </div>
      </div>

      <!-- 右侧节点属性、选项、答案、素材 -->
      <div class="col-span-12 lg:col-span-8 xl:col-span-9 archive-card p-4 space-y-4 lg:max-h-[calc(100vh-12.5rem)] lg:overflow-y-auto">
        <div v-if="!selectedNode" class="py-16 text-center text-xs text-[#8e8b7d]">
          请在左侧选择一个节点进行编辑，或点击“新增节点”
        </div>

        <template v-else>
          <div class="flex items-center justify-between border-b border-[#e7e0d0]/12 pb-2.5">
            <div class="flex items-center gap-3">
              <h3 class="font-display text-base font-semibold text-cream">{{ selectedNode.nodeType }} 节点配置</h3>
              <span class="font-mono text-[11px] text-[#8e8b7d]">NODE ID: {{ selectedNode.nodeId }}</span>
            </div>
            <button v-if="isDraft" type="button" class="text-xs text-cinnabar-bright hover:underline" @click="deleteCurrentNode">
              删除节点
            </button>
          </div>

          <!-- 基础字段 -->
          <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-3 text-xs">
            <div>
              <label class="text-[#a9a395]">节点类型</label>
              <select v-model="nodeForm.nodeType" :disabled="!isDraft" class="w-full mt-1 px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream disabled:opacity-50">
                <option value="START">START（开端）</option>
                <option value="STORY">STORY（剧情）</option>
                <option value="CLUE">CLUE（搜证）</option>
                <option value="QUIZ">QUIZ（决策答题）</option>
                <option value="COUNTERFACTUAL">COUNTERFACTUAL（假设推演）</option>
                <option value="ENDING">ENDING（结局）</option>
              </select>
            </div>
            <div>
              <label class="text-[#a9a395]">说话人（可选）</label>
              <input v-model.trim="nodeForm.speakerName" class="w-full mt-1 px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream" />
            </div>
            <div>
              <label class="text-[#a9a395]">默认下一节点 ID</label>
              <select v-model="nodeForm.defaultNextNodeId" :disabled="!isDraft" class="w-full mt-1 px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream disabled:opacity-50">
                <option :value="null">无</option>
                <option v-for="n in nodes" :key="n.nodeId" :value="n.nodeId">{{ n.nodeId }} ({{ n.nodeType }})</option>
              </select>
            </div>
            <div v-if="nodeForm.nodeType === 'QUIZ'">
              <label class="text-[#a9a395]">题型 / 假设推演节点</label>
              <div class="grid grid-cols-2 gap-1.5 mt-1">
                <select v-model="nodeForm.questionType" :disabled="!isDraft" class="px-2 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream disabled:opacity-50">
                  <option value="SINGLE">SINGLE</option>
                  <option value="MULTI">MULTI</option>
                  <option value="SORT">SORT</option>
                  <option value="CIPHER">CIPHER</option>
                </select>
                <select v-model="nodeForm.counterfactualNodeId" :disabled="!isDraft" class="px-2 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream disabled:opacity-50">
                  <option :value="null">错选分支节点</option>
                  <option v-for="n in nodes.filter(x => x.nodeType === 'COUNTERFACTUAL')" :key="n.nodeId" :value="n.nodeId">
                    {{ n.nodeId }}
                  </option>
                </select>
              </div>
            </div>
          </div>

          <div class="space-y-1 text-xs">
            <label class="text-[#a9a395]">剧情文案 / 题干（CLUE 节点存 JSON）</label>
            <textarea v-model="nodeForm.content" rows="3" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream font-mono text-xs" />
          </div>

          <button type="button" class="px-4 py-1.5 rounded bg-ink-3 border border-brass/50 text-brass-bright text-xs" @click="saveNodeBase">
            保存节点基础配置
          </button>

          <!-- QUIZ 选项与答案配置 -->
          <div v-if="selectedNode.nodeType === 'QUIZ'" class="pt-4 border-t border-[#e7e0d0]/12 space-y-4">
            <div class="flex items-center justify-between">
              <h4 class="text-xs font-semibold text-cream">选项配置</h4>
              <button v-if="isDraft" type="button" class="text-xs text-brass-bright hover:underline" @click="addOption">
                + 添加选项
              </button>
            </div>
            <div class="space-y-2">
              <div v-for="opt in selectedNode.options || []" :key="opt.optionId" class="flex items-center gap-2 text-xs">
                <input v-model="opt.optionKey" :disabled="!isDraft" class="w-12 px-2 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-center font-mono" />
                <input v-model="opt.optionText" :disabled="!isDraft" class="flex-1 px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20" />
                <select v-model="opt.targetNodeId" :disabled="!isDraft" class="w-36 px-2 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20">
                  <option :value="null">默认目标</option>
                  <option v-for="n in nodes" :key="n.nodeId" :value="n.nodeId">{{ n.nodeId }} ({{ n.nodeType }})</option>
                </select>
                <button v-if="isDraft" type="button" class="px-2 py-1 rounded bg-ink-3 text-cream" @click="saveOption(opt)">存</button>
                <button v-if="isDraft" type="button" class="px-2 py-1 rounded text-cinnabar-bright" @click="removeOption(opt)">删</button>
              </div>
            </div>

            <div class="space-y-2 text-xs pt-2 border-t border-[#e7e0d0]/10">
              <h4 class="font-semibold text-cream">答案与史实解析（仅管理端与判分服务可见）</h4>
              <input
                v-model="answerForm.answerConfigJson"
                :disabled="!isDraft"
                placeholder='例如 {"optionKey":"B"} 或 {"optionKeys":["A","C"]} 或 {"text":"电波"}'
                class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 font-mono"
              />
              <textarea
                v-model="answerForm.historicalAnalysis"
                rows="2"
                placeholder="史实依据与解析..."
                class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20"
              />
              <button v-if="isDraft" type="button" class="px-3 py-1.5 rounded bg-cinnabar text-cream" @click="saveAnswerConfig">
                保存答案配置
              </button>
            </div>
          </div>

          <!-- 素材槽位绑定 -->
          <div class="pt-4 border-t border-[#e7e0d0]/12 space-y-2 text-xs">
            <h4 class="font-semibold text-cream">节点素材槽位（BG / LEFT_CHAR / RIGHT_CHAR / BGM）</h4>
            <div class="grid grid-cols-2 gap-2">
              <div v-for="slot in ['BG', 'LEFT_CHAR', 'RIGHT_CHAR', 'BGM']" :key="slot">
                <label class="text-[#a9a395]">{{ slot }}</label>
                <select v-model="mediaSlots[slot]" class="w-full mt-1 px-2.5 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20">
                  <option value="">不绑定</option>
                  <option v-for="m in mediaList" :key="m.assetId" :value="m.assetId">
                    {{ m.assetName || m.assetId }} ({{ m.assetType }})
                  </option>
                </select>
              </div>
            </div>
            <button type="button" class="px-3 py-1.5 rounded bg-ink-3 border border-[#e7e0d0]/20 text-cream" @click="saveMediaSlots">
              保存素材绑定
            </button>
          </div>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adminApi } from '@/api/admin'
import { usePrefsStore } from '@/stores/prefsStore'

const route = useRoute()
const prefs = usePrefsStore()
const scriptId = computed(() => String(route.params.scriptId))

const script = ref(null)
const nodes = ref([])
const mediaList = ref([])
const selectedNode = ref(null)
const dagErrors = ref([])
const importErrors = ref([])

const isDraft = computed(() => script.value?.status === 0)

const nodeForm = reactive({
  nodeType: 'STORY',
  speakerName: '',
  content: '',
  questionType: 'SINGLE',
  defaultNextNodeId: null,
  counterfactualNodeId: null,
  sortOrder: 1
})

const answerForm = reactive({
  answerConfigJson: '',
  answerAliasesJson: '[]',
  moralePenalty: 1,
  historicalAnalysis: ''
})

const mediaSlots = reactive({ BG: '', LEFT_CHAR: '', RIGHT_CHAR: '', BGM: '' })

async function loadData() {
  try {
    const [detail, mediaRes] = await Promise.all([
      adminApi.getScriptDetail(scriptId.value),
      adminApi.getMedia({ page: 1, size: 100 }).catch(() => ({ records: [] }))
    ])
    script.value = detail
    nodes.value = detail.nodes || []
    mediaList.value = mediaRes.records || []
    if (selectedNode.value) {
      const updated = nodes.value.find((n) => n.nodeId === selectedNode.value.nodeId)
      if (updated) selectNode(updated)
    } else if (nodes.value.length) {
      selectNode(nodes.value[0])
    }
  } catch (err) {
    prefs.showToast(err.message || '加载剧本详情失败', 'error')
  }
}

onMounted(loadData)

function selectNode(n) {
  selectedNode.value = n
  Object.assign(nodeForm, {
    nodeType: n.nodeType,
    speakerName: n.speakerName || '',
    content: n.content || '',
    questionType: n.questionType || 'SINGLE',
    defaultNextNodeId: n.defaultNextNodeId || null,
    counterfactualNodeId: n.counterfactualNodeId || null,
    sortOrder: n.sortOrder || 1
  })
  Object.assign(answerForm, {
    answerConfigJson: n.answerConfig?.answerConfigJson || '',
    answerAliasesJson: n.answerConfig?.answerAliasesJson || '[]',
    moralePenalty: n.answerConfig?.moralePenalty ?? 1,
    historicalAnalysis: n.answerConfig?.historicalAnalysis || ''
  })
  mediaSlots.BG = ''
  mediaSlots.LEFT_CHAR = ''
  mediaSlots.RIGHT_CHAR = ''
  mediaSlots.BGM = ''
  ;(n.media || []).forEach((m) => {
    if (m.slot && m.assetId) mediaSlots[m.slot] = m.assetId
  })
}

async function openNewNode() {
  try {
    const created = await adminApi.createNode(scriptId.value, {
      nodeType: 'STORY',
      content: '新剧情节点内容',
      sortOrder: nodes.value.length + 1
    })
    prefs.showToast('已创建新节点', 'success')
    await loadData()
    if (created?.nodeId) {
      const found = nodes.value.find((n) => n.nodeId === created.nodeId)
      if (found) selectNode(found)
    }
  } catch (err) {
    prefs.showToast(err.message || '创建节点失败', 'error')
  }
}

async function saveNodeBase() {
  if (!selectedNode.value) return
  try {
    await adminApi.updateNode(selectedNode.value.nodeId, nodeForm)
    prefs.showToast('节点已保存', 'success')
    loadData()
  } catch (err) {
    prefs.showToast(err.message || '保存节点失败', 'error')
  }
}

async function deleteCurrentNode() {
  if (!selectedNode.value || !confirm('确定删除该节点？')) return
  try {
    await adminApi.deleteNode(selectedNode.value.nodeId)
    selectedNode.value = null
    prefs.showToast('节点已删除', 'success')
    loadData()
  } catch (err) {
    prefs.showToast(err.message || '删除失败', 'error')
  }
}

async function addOption() {
  if (!selectedNode.value) return
  const key = String.fromCharCode(65 + (selectedNode.value.options?.length || 0))
  try {
    await adminApi.createOption(selectedNode.value.nodeId, {
      optionKey: key,
      optionText: `选项 ${key}`,
      sortOrder: (selectedNode.value.options?.length || 0) + 1
    })
    loadData()
  } catch (err) {
    prefs.showToast(err.message || '添加选项失败', 'error')
  }
}

async function saveOption(opt) {
  try {
    await adminApi.updateOption(opt.optionId, opt)
    prefs.showToast('选项已保存', 'success')
  } catch (err) {
    prefs.showToast(err.message || '保存选项失败', 'error')
  }
}

async function removeOption(opt) {
  try {
    await adminApi.deleteOption(opt.optionId)
    loadData()
  } catch (err) {
    prefs.showToast(err.message || '删除选项失败', 'error')
  }
}

async function saveAnswerConfig() {
  if (!selectedNode.value) return
  try {
    await adminApi.saveAnswerConfig(selectedNode.value.nodeId, answerForm)
    prefs.showToast('答案配置已保存', 'success')
    loadData()
  } catch (err) {
    prefs.showToast(err.message || '保存答案配置失败', 'error')
  }
}

async function saveMediaSlots() {
  if (!selectedNode.value) return
  const payload = Object.entries(mediaSlots)
    .filter(([, assetId]) => Boolean(assetId))
    .map(([slot, assetId]) => ({ slot, assetId }))
  try {
    await adminApi.bindNodeMedia(selectedNode.value.nodeId, payload)
    prefs.showToast('素材绑定已更新', 'success')
    loadData()
  } catch (err) {
    prefs.showToast(err.message || '素材绑定失败', 'error')
  }
}

async function runValidate() {
  dagErrors.value = []
  try {
    const res = await adminApi.validateScript(scriptId.value)
    if (res?.valid) {
      prefs.showToast('DAG 校验通过，图结构合法', 'success')
    } else {
      dagErrors.value = res?.errors || []
    }
  } catch (err) {
    dagErrors.value = err.data?.errors || []
    prefs.showToast(err.message || 'DAG 校验失败', 'error')
  }
}

async function runPublish() {
  dagErrors.value = []
  try {
    const res = await adminApi.publishScript(scriptId.value)
    if (res && res.valid === false) {
      dagErrors.value = res.errors || []
      return
    }
    prefs.showToast('校验通过并已上架', 'success')
    loadData()
  } catch (err) {
    dagErrors.value = err.data?.errors || []
    prefs.showToast(err.message || '上架失败', 'error')
  }
}

async function handleImport(e) {
  const file = e.target.files?.[0]
  if (!file) return
  importErrors.value = []
  try {
    const res = await adminApi.importScriptNodes(scriptId.value, file)
    if (res && res.success === false) {
      importErrors.value = res.rowErrors || []
      prefs.showToast('导入校验失败，已整批回滚', 'error')
    } else {
      prefs.showToast(`导入成功（${res?.succeeded ?? 0} 条）`, 'success')
      loadData()
    }
  } catch (err) {
    importErrors.value = err.data?.rowErrors || []
    prefs.showToast(err.message || '导入失败', 'error')
  } finally {
    e.target.value = ''
  }
}
</script>
