<template>
  <div class="min-h-screen bg-ink-0 text-[#e7e0d0] flex">
    <!-- 左侧固定导航 -->
    <aside class="w-60 shrink-0 bg-ink-1 border-r border-[#e7e0d0]/12 flex flex-col">
      <div class="px-5 py-5 border-b border-[#e7e0d0]/12 flex items-center gap-3">
        <div class="w-8 h-8 rounded border border-cinnabar bg-cinnabar/15 flex items-center justify-center">
          <ShieldCheck class="w-4 h-4 text-cinnabar-bright" />
        </div>
        <div>
          <p class="eyebrow">ADMIN CONSOLE</p>
          <h1 class="font-display text-base font-semibold text-cream">星火运营后台</h1>
        </div>
      </div>

      <nav class="flex-1 p-3 space-y-1">
        <router-link
          v-for="item in menuItems"
          :key="item.to"
          :to="item.to"
          class="flex items-center gap-3 px-3 py-2.5 rounded-md text-sm transition"
          :class="$route.path.startsWith(item.to) ? 'bg-ink-3 text-brass-bright border border-brass/30' : 'text-[#a9a395] hover:bg-ink-2 hover:text-cream'"
        >
          <component :is="item.icon" class="w-4 h-4" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="p-4 border-t border-[#e7e0d0]/12 space-y-2">
        <div class="text-xs text-[#a9a395]">
          管理员：<span class="text-cream font-medium">{{ userStore.profile?.nickname || userStore.profile?.username }}</span>
        </div>
        <div class="flex items-center gap-2">
          <router-link
            to="/sandbox"
            class="flex-1 text-center py-1.5 rounded text-xs border border-[#e7e0d0]/15 text-[#a9a395] hover:text-cream transition"
          >
            返回学习端
          </router-link>
          <button
            type="button"
            class="px-2.5 py-1.5 rounded text-xs border border-cinnabar/40 text-cinnabar-bright hover:bg-cinnabar/15 transition"
            @click="handleLogout"
          >
            退出
          </button>
        </div>
      </div>
    </aside>

    <!-- 右侧 1440px 主工作台 -->
    <div class="flex-1 min-w-0 flex flex-col">
      <header class="h-14 bg-ink-1/80 border-b border-[#e7e0d0]/12 px-6 flex items-center justify-between">
        <h2 class="font-display text-lg text-cream">{{ $route.meta?.title || '工作台' }}</h2>
        <span class="font-mono text-xs text-[#8e8b7d]">RBAC: ROLE_ADMIN · 审计监控已开启</span>
      </header>
      <main class="flex-1 p-6 max-w-[1440px] w-full mx-auto overflow-y-auto">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import {
  BarChart3,
  FileCode2,
  FolderClock,
  Image,
  Landmark,
  Layers,
  ShieldCheck
} from 'lucide-vue-next'
import { useUserStore } from '@/stores/userStore'

const router = useRouter()
const userStore = useUserStore()

const menuItems = [
  { to: '/admin/dashboard', label: '运营看板', icon: BarChart3 },
  { to: '/admin/chapters', label: '历史时期', icon: Layers },
  { to: '/admin/scripts', label: '剧本编排', icon: FileCode2 },
  { to: '/admin/relics', label: '历史信物库', icon: Landmark },
  { to: '/admin/media', label: '素材媒体库', icon: Image },
  { to: '/admin/audit-logs', label: '只读审计日志', icon: FolderClock }
]

async function handleLogout() {
  await userStore.logout()
  router.push('/admin/login')
}
</script>
