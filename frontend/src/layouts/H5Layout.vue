<template>
  <div class="min-h-screen bg-ink-0 flex justify-center">
    <!-- H5 学习端容器：375px 基准，PC 居中限宽 max-w-[440px] -->
    <div class="w-full max-w-[440px] min-h-screen bg-ink-1 border-x border-[#e7e0d0]/10 flex flex-col relative shadow-2xl">
      <!-- 顶部档案栏 -->
      <header class="sticky top-0 z-30 bg-ink-1/95 backdrop-blur border-b border-[#e7e0d0]/12 px-4 py-3 flex items-center justify-between">
        <div class="flex items-center gap-2.5">
          <div class="w-7 h-7 rounded border border-cinnabar bg-cinnabar/15 flex items-center justify-center">
            <Flame class="w-4 h-4 text-cinnabar-bright" />
          </div>
          <div>
            <p class="eyebrow leading-none">SPARK SANDBOX</p>
            <h1 class="font-display text-sm font-semibold text-cream tracking-wide mt-0.5">星火沙盘</h1>
          </div>
        </div>

        <div class="flex items-center gap-2">
          <button
            type="button"
            class="p-1.5 rounded border border-[#e7e0d0]/15 text-[#a9a395] hover:text-cream hover:border-brass/50 transition"
            :title="prefs.muted ? '取消静音' : '静音'"
            @click="prefs.toggleMute()"
          >
            <VolumeX v-if="prefs.muted" class="w-4 h-4" />
            <Volume2 v-else class="w-4 h-4" />
          </button>

          <router-link
            v-if="userStore.isGuest"
            to="/login"
            class="px-2.5 py-1 rounded text-xs font-medium border border-brass/50 text-brass-bright bg-brass/10 hover:bg-brass/20 transition"
          >
            游客试用 · 登录
          </router-link>
          <router-link
            v-else
            to="/profile"
            class="flex items-center gap-1.5 px-2.5 py-1 rounded text-xs border border-[#e7e0d0]/15 bg-ink-2 text-cream"
          >
            <Sparkles class="w-3.5 h-3.5 text-brass-bright" />
            <span class="font-mono">{{ userStore.profile?.totalSpark ?? 0 }}</span>
          </router-link>
        </div>
      </header>

      <!-- 主内容区 -->
      <main class="flex-1 overflow-y-auto pb-20">
        <router-view />
      </main>

      <!-- 底部导航栏 -->
      <nav
        v-if="!$route.meta?.hideNav"
        class="fixed bottom-0 left-1/2 -translate-x-1/2 w-full max-w-[440px] z-30 bg-ink-1/95 backdrop-blur border-t border-[#e7e0d0]/12 grid grid-cols-5 h-16"
        aria-label="主导航"
      >
        <router-link
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="flex flex-col items-center justify-center gap-1 text-[11px] transition"
          :class="$route.path.startsWith(item.to) ? 'text-brass-bright' : 'text-[#8e8b7d] hover:text-[#e7e0d0]'"
        >
          <component :is="item.icon" class="w-4 h-4" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
    </div>
  </div>
</template>

<script setup>
import { BookOpen, Compass, Flame, Landmark, Sparkles, Trophy, User, Volume2, VolumeX } from 'lucide-vue-next'
import { usePrefsStore } from '@/stores/prefsStore'
import { useUserStore } from '@/stores/userStore'

const prefs = usePrefsStore()
const userStore = useUserStore()

const navItems = [
  { to: '/sandbox', label: '沙盘', icon: Compass },
  { to: '/relics', label: '信物馆', icon: Landmark },
  { to: '/wrong-book', label: '复盘本', icon: BookOpen },
  { to: '/leaderboard', label: '星火榜', icon: Trophy },
  { to: '/profile', label: '档案', icon: User }
]
</script>
