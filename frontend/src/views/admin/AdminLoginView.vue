<template>
  <div class="min-h-screen bg-ink-0 flex items-center justify-center p-6">
    <div class="archive-card w-full max-w-md p-7 space-y-6">
      <div class="space-y-1.5">
        <p class="eyebrow">ADMIN ACCESS ONLY</p>
        <h1 class="font-display text-2xl font-bold text-cream">星火沙盘 · 内容运营后台</h1>
        <p class="text-xs text-[#a9a395]">仅限授权管理员（ROLE_ADMIN）登录，所有敏感操作将记入只读审计日志。</p>
      </div>

      <form class="space-y-4" @submit.prevent="handleLogin">
        <div class="space-y-1.5">
          <label class="block text-xs text-[#a9a395]">管理员账号</label>
          <input
            v-model.trim="form.username"
            type="text"
            required
            class="w-full px-3.5 py-2.5 rounded-lg bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream focus:outline-none focus:border-brass"
          />
        </div>
        <div class="space-y-1.5">
          <label class="block text-xs text-[#a9a395]">密码</label>
          <input
            v-model="form.password"
            type="password"
            required
            class="w-full px-3.5 py-2.5 rounded-lg bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream focus:outline-none focus:border-brass"
          />
        </div>

        <p v-if="errorMsg" class="text-xs text-cinnabar-bright bg-cinnabar/10 border border-cinnabar/30 rounded p-2.5">
          {{ errorMsg }}
        </p>

        <button
          type="submit"
          :disabled="submitting"
          class="w-full py-2.5 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream text-sm font-medium transition disabled:opacity-50"
        >
          {{ submitting ? '验证中...' : '登录运营后台' }}
        </button>
      </form>

      <div class="pt-3 border-t border-[#e7e0d0]/12 text-center">
        <router-link to="/sandbox" class="text-xs text-[#8e8b7d] hover:text-cream">返回 H5 学习端</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/userStore'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const form = reactive({ username: '', password: '' })
const submitting = ref(false)
const errorMsg = ref('')

async function handleLogin() {
  errorMsg.value = ''
  submitting.value = true
  try {
    const profile = await userStore.login(form)
    if (profile?.role !== 'ROLE_ADMIN') {
      await userStore.logout()
      errorMsg.value = '当前账号无后台管理权限（需 ROLE_ADMIN）'
      return
    }
    router.replace(String(route.query.redirect || '/admin/dashboard'))
  } catch (err) {
    errorMsg.value = err.message || '登录失败'
  } finally {
    submitting.value = false
  }
}
</script>
