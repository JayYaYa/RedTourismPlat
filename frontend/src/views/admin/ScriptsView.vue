<template>
  <div class="space-y-4">
    <!-- 顶部筛选与新建 -->
    <div class="archive-card p-4 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap items-center gap-2.5 text-xs">
        <input
          v-model.trim="filters.keyword"
          placeholder="搜索剧本标题..."
          class="px-3 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream"
        />
        <select v-model="filters.status" class="px-3 py-1.5 rounded bg-ink-0 border border-[#e7e0d0]/20 text-cream">
          <option value="">全部状态</option>
          <option :value="0">草稿</option>
          <option :value="1">已上架</option>
          <option :value="2">已下架</option>
        </select>
        <button type="button" class="px-3 py-1.5 rounded bg-ink-3 text-cream border border-[#e7e0d0]/15" @click="fetchList">
          筛选
        </button>
      </div>
      <button type="button" class="px-4 py-2 rounded bg-cinnabar text-cream text-xs font-medium" @click="openCreate">
        新建草稿剧本
      </button>
    </div>

    <!-- 剧本列表 -->
    <div class="archive-card overflow-x-auto">
      <table class="w-full text-sm text-left">
        <thead class="bg-ink-1 border-b border-[#e7e0d0]/12 text-xs text-[#a9a395]">
          <tr>
            <th class="px-4 py-3">剧本标题</th>
            <th class="px-4 py-3">所属时期</th>
            <th class="px-4 py-3">版本</th>
            <th class="px-4 py-3">状态</th>
            <th class="px-4 py-3">试玩</th>
            <th class="px-4 py-3 text-right">操作</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-[#e7e0d0]/10">
          <tr v-for="s in scripts" :key="s.scriptId">
            <td class="px-4 py-3 font-medium text-cream">{{ s.title }}</td>
            <td class="px-4 py-3 text-xs text-[#a9a395]">{{ s.chapterName }}</td>
            <td class="px-4 py-3 font-mono text-xs">v{{ s.version }}</td>
            <td class="px-4 py-3 text-xs">
              <span v-if="s.status === 1" class="text-jade">已上架</span>
              <span v-else-if="s.status === 0" class="text-brass-bright">草稿</span>
              <span v-else class="text-[#8e8b7d]">已下架</span>
            </td>
            <td class="px-4 py-3 text-xs">{{ s.isFreeTrial ? '是' : '否' }}</td>
            <td class="px-4 py-3 text-right space-x-2 text-xs whitespace-nowrap">
              <router-link :to="`/admin/scripts/${s.scriptId}/editor`" class="text-brass-bright hover:underline">
                节点编排
              </router-link>
              <button v-if="s.status !== 1" type="button" class="text-jade hover:underline" @click="handlePublish(s)">
                上架
              </button>
              <button v-else type="button" class="text-[#a9a395] hover:underline" @click="handleUnpublish(s)">
                下架
              </button>
              <button type="button" class="text-cream hover:underline" @click="handleNewVersion(s)">
                新版本
              </button>
              <button v-if="s.status === 0" type="button" class="text-cinnabar-bright hover:underline" @click="handleDelete(s)">
                删除
              </button>
            </td>
          </tr>
          <tr v-if="scripts.length === 0">
            <td colspan="6" class="py-8 text-center text-xs text-[#8e8b7d]">暂无剧本</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新建剧本弹窗 -->
    <div v-if="showCreate" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4 overflow-y-auto">
      <form class="archive-card w-full max-w-lg p-6 space-y-3" @submit.prevent="createScript">
        <h3 class="font-display text-lg font-bold text-cream">新建草稿剧本</h3>
        <div class="grid grid-cols-2 gap-3">
          <div>
            <label class="text-xs text-[#a9a395]">所属时期</label>
            <select v-model="createForm.chapterId" required class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream">
              <option v-for="c in chapters" :key="c.chapterId" :value="c.chapterId">{{ c.chapterName }}</option>
            </select>
          </div>
          <div>
            <label class="text-xs text-[#a9a395]">剧本标题</label>
            <input v-model.trim="createForm.title" required class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
          </div>
          <div>
            <label class="text-xs text-[#a9a395]">时期内排序号</label>
            <input v-model.number="createForm.sortOrder" type="number" min="1" required class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
          </div>
          <div>
            <label class="text-xs text-[#a9a395]">初始士气</label>
            <input v-model.number="createForm.initMorale" type="number" min="1" required class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
          </div>
        </div>
        <div>
          <label class="text-xs text-[#a9a395]">时代背景</label>
          <input v-model.trim="createForm.eraBackground" placeholder="如：1934年11月 · 湖南汝城沙洲村" class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        </div>
        <div>
          <label class="text-xs text-[#a9a395]">角色简报</label>
          <textarea v-model.trim="createForm.roleBriefing" rows="2" class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        </div>
        <div>
          <label class="text-xs text-[#a9a395]">任务目标</label>
          <input v-model.trim="createForm.taskGoal" class="w-full mt-1 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-xs text-cream" />
        </div>
        <label class="flex items-center gap-2 text-xs text-cream">
          <input v-model="createForm.isFreeTrial" type="checkbox" /> 设为游客免费试玩剧本
        </label>
        <div class="flex justify-end gap-2 pt-2">
          <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="showCreate = false">取消</button>
          <button type="submit" class="px-4 py-2 rounded bg-cinnabar text-cream text-xs">创建草稿</button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminApi } from '@/api/admin'
import { usePrefsStore } from '@/stores/prefsStore'

const router = useRouter()
const prefs = usePrefsStore()

const scripts = ref([])
const chapters = ref([])
const filters = reactive({ keyword: '', status: '' })
const showCreate = ref(false)
const createForm = reactive({
  chapterId: '',
  title: '',
  sortOrder: 1,
  initMorale: 3,
  estimatedMinutes: 3,
  eraBackground: '',
  roleBriefing: '',
  taskGoal: '',
  isFreeTrial: false
})

async function fetchList() {
  try {
    const params = { page: 1, size: 50 }
    if (filters.keyword) params.keyword = filters.keyword
    if (filters.status !== '') params.status = filters.status
    const res = await adminApi.getScripts(params)
    scripts.value = res.records || []
  } catch (err) {
    prefs.showToast(err.message || '加载剧本失败', 'error')
  }
}

onMounted(async () => {
  fetchList()
  chapters.value = await adminApi.getChapters().catch(() => [])
})

function openCreate() {
  createForm.chapterId = chapters.value[0]?.chapterId || ''
  showCreate.value = true
}

async function createScript() {
  try {
    const created = await adminApi.createScript(createForm)
    showCreate.value = false
    prefs.showToast('草稿创建成功', 'success')
    if (created?.scriptId) {
      router.push(`/admin/scripts/${created.scriptId}/editor`)
    } else {
      fetchList()
    }
  } catch (err) {
    prefs.showToast(err.message || '创建失败', 'error')
  }
}

async function handlePublish(s) {
  try {
    const res = await adminApi.publishScript(s.scriptId)
    if (res && res.valid === false) {
      prefs.showToast(`DAG 校验未通过：${res.errors?.[0]?.message || '请进入编排页检查'}`, 'error')
      return
    }
    prefs.showToast('剧本已上架', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '上架失败', 'error')
  }
}

async function handleUnpublish(s) {
  try {
    await adminApi.unpublishScript(s.scriptId)
    prefs.showToast('剧本已下架', 'info')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '下架失败', 'error')
  }
}

async function handleNewVersion(s) {
  try {
    const res = await adminApi.createNewVersion(s.scriptId)
    prefs.showToast('已生成新草稿版本', 'success')
    if (res?.scriptId) {
      router.push(`/admin/scripts/${res.scriptId}/editor`)
    } else {
      fetchList()
    }
  } catch (err) {
    prefs.showToast(err.message || '生成新版本失败', 'error')
  }
}

async function handleDelete(s) {
  if (!confirm(`确定删除草稿「${s.title}」？`)) return
  try {
    await adminApi.deleteScript(s.scriptId)
    prefs.showToast('已删除草稿', 'success')
    fetchList()
  } catch (err) {
    prefs.showToast(err.message || '删除失败', 'error')
  }
}
</script>
