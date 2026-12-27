<template>
  <div class="p-5 space-y-6">
    <div class="space-y-1.5 pt-2">
      <p class="eyebrow">IDENTITY & ARCHIVE SYNC</p>
      <h2 class="font-display text-2xl font-bold text-cream">
        {{ mode === 'register' ? '注册正式档案' : mode === 'reset' ? '重置登录密码' : '登录星火档案' }}
      </h2>
      <p class="text-xs text-[#a9a395] leading-relaxed">
        登录后将自动合并您当前游客试玩期间的关卡进度、星火值与已解锁历史信物。
      </p>
    </div>

    <!-- 切换 Tab -->
    <div class="grid grid-cols-3 p-1 rounded-lg bg-ink-2 border border-[#e7e0d0]/12">
      <button
        type="button"
        class="py-2 rounded-md text-xs sm:text-sm font-medium transition"
        :class="mode === 'sms' ? 'bg-ink-4 text-cream' : 'text-[#8e8b7d] hover:text-cream'"
        @click="switchMode('sms')"
      >
        短信登录
      </button>
      <button
        type="button"
        class="py-2 rounded-md text-xs sm:text-sm font-medium transition"
        :class="mode === 'login' ? 'bg-ink-4 text-cream' : 'text-[#8e8b7d] hover:text-cream'"
        @click="switchMode('login')"
      >
        账号登录
      </button>
      <button
        type="button"
        class="py-2 rounded-md text-xs sm:text-sm font-medium transition"
        :class="mode === 'register' ? 'bg-ink-4 text-cream' : 'text-[#8e8b7d] hover:text-cream'"
        @click="switchMode('register')"
      >
        新用户注册
      </button>
    </div>

    <!-- 忘记密码：通过短信重置 -->
    <form v-if="mode === 'reset'" class="space-y-4" @submit.prevent="handleSubmit">
      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">已绑定手机号</label>
        <input
          v-model.trim="resetForm.phone"
          type="tel"
          inputmode="numeric"
          maxlength="11"
          required
          placeholder="请输入账号绑定的 11 位手机号"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">短信验证码</label>
        <div class="flex gap-2">
          <input
            v-model.trim="resetForm.code"
            type="text"
            inputmode="numeric"
            maxlength="6"
            required
            placeholder="6 位数字验证码"
            class="flex-1 min-w-0 px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
          />
          <button
            type="button"
            :disabled="sendingCode || countdown > 0"
            class="shrink-0 px-3.5 py-2.5 rounded-lg border border-brass/50 bg-ink-3 text-brass text-xs font-medium hover:bg-brass/10 transition disabled:opacity-50"
            @click="handleSendCode(resetForm.phone)"
          >
            {{ sendingCode ? '发送中...' : countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
          </button>
        </div>
      </div>

      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">新密码</label>
        <input
          v-model="resetForm.newPassword"
          type="password"
          required
          placeholder="8~20 位，须同时包含字母和数字"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">确认新密码</label>
        <input
          v-model="resetForm.confirmPassword"
          type="password"
          required
          placeholder="请再次输入新密码"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <p v-if="errorMsg" class="text-xs text-cinnabar-bright bg-cinnabar/10 border border-cinnabar/30 rounded p-2.5">
        {{ errorMsg }}
      </p>

      <button
        type="submit"
        :disabled="submitting"
        class="w-full py-3 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream font-medium text-sm transition disabled:opacity-50"
      >
        {{ submitting ? '提交中...' : '确认重置密码' }}
      </button>

      <div class="text-center">
        <button type="button" class="text-xs text-[#a9a395] hover:text-cream transition" @click="switchMode('login')">
          返回账号登录
        </button>
      </div>
    </form>

    <!-- 短信验证码登录（已绑定手机号账号） -->
    <form v-else-if="mode === 'sms'" class="space-y-4" @submit.prevent="handleSubmit">
      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">手机号</label>
        <input
          v-model.trim="smsForm.phone"
          type="tel"
          inputmode="numeric"
          maxlength="11"
          required
          placeholder="请输入已绑定的 11 位手机号"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">短信验证码</label>
        <div class="flex gap-2">
          <input
            v-model.trim="smsForm.code"
            type="text"
            inputmode="numeric"
            maxlength="6"
            required
            placeholder="6 位数字验证码"
            class="flex-1 min-w-0 px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
          />
          <button
            type="button"
            :disabled="sendingCode || countdown > 0"
            class="shrink-0 px-3.5 py-2.5 rounded-lg border border-brass/50 bg-ink-3 text-brass text-xs font-medium hover:bg-brass/10 transition disabled:opacity-50"
            @click="handleSendCode(smsForm.phone)"
          >
            {{ sendingCode ? '发送中...' : countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
          </button>
        </div>
        <p class="text-[11px] text-[#8e8b7d]">
          仅限已注册并绑定手机号的账号；未注册请先切换至「新用户注册」。
        </p>
      </div>

      <p v-if="errorMsg" class="text-xs text-cinnabar-bright bg-cinnabar/10 border border-cinnabar/30 rounded p-2.5">
        {{ errorMsg }}
      </p>

      <button
        type="submit"
        :disabled="submitting"
        class="w-full py-3 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream font-medium text-sm transition disabled:opacity-50"
      >
        {{ submitting ? '验证中...' : '短信验证并登录' }}
      </button>
    </form>

    <!-- 账号密码登录 / 新用户注册（绑定手机号） -->
    <form v-else class="space-y-4" @submit.prevent="handleSubmit">
      <div class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">用户名</label>
        <input
          v-model.trim="form.username"
          type="text"
          required
          minlength="3"
          maxlength="32"
          placeholder="3~32 位字符"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <div v-if="mode === 'register'" class="space-y-1.5">
        <label class="block text-xs text-[#a9a395]">昵称（可选）</label>
        <input
          v-model.trim="form.nickname"
          type="text"
          maxlength="12"
          placeholder="最多 12 个字符，默认同用户名"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <div class="space-y-1.5">
        <div class="flex items-center justify-between">
          <label class="block text-xs text-[#a9a395]">密码</label>
          <button
            v-if="mode === 'login'"
            type="button"
            class="text-[11px] text-brass hover:text-brass-bright transition"
            @click="switchMode('reset')"
          >
            忘记密码？短信重置
          </button>
        </div>
        <input
          v-model="form.password"
          type="password"
          required
          placeholder="8~20 位，须同时包含字母和数字"
          class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
        />
      </div>

      <template v-if="mode === 'register'">
        <div class="space-y-1.5">
          <label class="block text-xs text-[#a9a395]">绑定手机号</label>
          <input
            v-model.trim="form.phone"
            type="tel"
            inputmode="numeric"
            maxlength="11"
            required
            placeholder="请输入 11 位中国大陆手机号"
            class="w-full px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
          />
        </div>

        <div class="space-y-1.5">
          <label class="block text-xs text-[#a9a395]">短信验证码</label>
          <div class="flex gap-2">
            <input
              v-model.trim="form.code"
              type="text"
              inputmode="numeric"
              maxlength="6"
              required
              placeholder="6 位数字验证码"
              class="flex-1 min-w-0 px-3.5 py-2.5 rounded-lg bg-ink-2 border border-[#e7e0d0]/15 text-cream text-sm focus:outline-none focus:border-brass"
            />
            <button
              type="button"
              :disabled="sendingCode || countdown > 0"
              class="shrink-0 px-3.5 py-2.5 rounded-lg border border-brass/50 bg-ink-3 text-brass text-xs font-medium hover:bg-brass/10 transition disabled:opacity-50"
              @click="handleSendCode(form.phone)"
            >
              {{ sendingCode ? '发送中...' : countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
            </button>
          </div>
        </div>
      </template>

      <p v-if="errorMsg" class="text-xs text-cinnabar-bright bg-cinnabar/10 border border-cinnabar/30 rounded p-2.5">
        {{ errorMsg }}
      </p>

      <button
        type="submit"
        :disabled="submitting"
        class="w-full py-3 rounded-lg bg-cinnabar hover:bg-cinnabar-bright text-cream font-medium text-sm transition disabled:opacity-50"
      >
        {{ submitting ? '处理中...' : mode === 'login' ? '登录并同步进度' : '注册绑定并开启完整沙盘' }}
      </button>
    </form>

    <div class="pt-4 border-t border-[#e7e0d0]/10 flex items-center justify-between text-xs text-[#8e8b7d]">
      <router-link to="/sandbox" class="hover:text-cream transition">暂不登录，继续试玩</router-link>
      <router-link to="/admin/login" class="hover:text-brass transition">运营后台入口</router-link>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import { showPopupCaptcha } from '@/utils/alicomCaptcha'
import { useUserStore } from '@/stores/userStore'
import { usePrefsStore } from '@/stores/prefsStore'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const prefs = usePrefsStore()

const mode = ref('sms')
const submitting = ref(false)
const sendingCode = ref(false)
const countdown = ref(0)
const errorMsg = ref('')
const captchaConfig = ref({ enabled: false, mockEnabled: false, appId: '', sdkUrl: '/sdk/ct4.js' })
let timerId = null

const smsForm = reactive({
  phone: '',
  code: ''
})

const form = reactive({
  username: '',
  password: '',
  nickname: '',
  phone: '',
  code: ''
})

const resetForm = reactive({
  phone: '',
  code: '',
  newPassword: '',
  confirmPassword: ''
})

function resetForms() {
  smsForm.phone = ''
  smsForm.code = ''
  form.username = ''
  form.password = ''
  form.nickname = ''
  form.phone = ''
  form.code = ''
  resetForm.phone = ''
  resetForm.code = ''
  resetForm.newPassword = ''
  resetForm.confirmPassword = ''
  errorMsg.value = ''
}

function switchMode(nextMode) {
  mode.value = nextMode
  resetForms()
}

function validatePassword(pwd) {
  return /^(?=.*[A-Za-z])(?=.*\d).{8,20}$/.test(pwd)
}

function validatePhone(phone) {
  return /^1[3-9]\d{9}$/.test(phone)
}

function startCountdown(seconds = 60) {
  if (timerId) {
    clearInterval(timerId)
    timerId = null
  }
  countdown.value = seconds
  timerId = setInterval(() => {
    if (countdown.value <= 1) {
      countdown.value = 0
      clearInterval(timerId)
      timerId = null
    } else {
      countdown.value -= 1
    }
  }, 1000)
}

async function handleSendCode(targetPhone) {
  errorMsg.value = ''
  if (!validatePhone(targetPhone)) {
    errorMsg.value = '请输入正确的 11 位中国大陆手机号'
    return
  }

  sendingCode.value = true
  try {
    let payload = { phone: targetPhone }
    if (captchaConfig.value?.enabled) {
      if (captchaConfig.value.mockEnabled) {
        payload.lotNumber = `mock-lot-${Date.now()}`
      } else {
        const ticket = await showPopupCaptcha(captchaConfig.value)
        payload = { ...payload, ...ticket }
      }
    }

    const res = await authApi.sendSmsCode(payload)
    const cooldown = Number(res?.cooldownSeconds) || 60
    startCountdown(cooldown)
    prefs.showToast('验证码已发送，请注意查收', 'success')
  } catch (err) {
    if (!err?.canceled) {
      errorMsg.value = err.message || '验证码发送失败，请稍后重试'
    }
  } finally {
    sendingCode.value = false
  }
}

async function handleSubmit() {
  errorMsg.value = ''

  if (mode.value === 'sms') {
    if (!validatePhone(smsForm.phone)) {
      errorMsg.value = '请输入正确的 11 位中国大陆手机号'
      return
    }
    if (!/^\d{6}$/.test(smsForm.code)) {
      errorMsg.value = '请输入 6 位数字验证码'
      return
    }
  } else if (mode.value === 'register') {
    if (!validatePassword(form.password)) {
      errorMsg.value = '密码需为 8~20 位，且同时包含字母和数字'
      return
    }
    if (!validatePhone(form.phone)) {
      errorMsg.value = '请输入正确的 11 位中国大陆手机号'
      return
    }
    if (!/^\d{6}$/.test(form.code)) {
      errorMsg.value = '请输入 6 位数字验证码'
      return
    }
  } else if (mode.value === 'reset') {
    if (!validatePhone(resetForm.phone)) {
      errorMsg.value = '请输入正确的 11 位中国大陆手机号'
      return
    }
    if (!/^\d{6}$/.test(resetForm.code)) {
      errorMsg.value = '请输入 6 位数字验证码'
      return
    }
    if (!validatePassword(resetForm.newPassword)) {
      errorMsg.value = '新密码需为 8~20 位，且同时包含字母和数字'
      return
    }
    if (resetForm.newPassword !== resetForm.confirmPassword) {
      errorMsg.value = '两次输入的新密码不一致'
      return
    }
  }

  submitting.value = true
  try {
    if (mode.value === 'reset') {
      await authApi.resetPassword({
        phone: resetForm.phone,
        code: resetForm.code,
        newPassword: resetForm.newPassword
      })
      prefs.showToast('密码重置成功，请使用新密码登录', 'success')
      switchMode('login')
      return
    } else if (mode.value === 'sms') {
      await userStore.smsLogin({ phone: smsForm.phone, code: smsForm.code })
    } else if (mode.value === 'login') {
      await userStore.login({ username: form.username, password: form.password })
    } else {
      await userStore.register({
        username: form.username,
        password: form.password,
        nickname: form.nickname || undefined,
        phone: form.phone,
        code: form.code
      })
    }

    const report = userStore.mergeReport
    if (report && report.merged && !report.alreadyMerged) {
      prefs.showToast(
        `登录成功！已同步 ${report.scriptsMerged} 个剧本进度、${report.relicsMerged} 件信物`,
        'success'
      )
    } else {
      prefs.showToast('登录成功', 'success')
    }

    const redirect = route.query.redirect || '/sandbox'
    router.replace(String(redirect))
  } catch (err) {
    errorMsg.value = err.message || '操作失败，请重试'
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try {
    const cfg = await userStore.getCaptchaConfig()
    if (cfg) {
      captchaConfig.value = cfg
    }
  } catch {
    // 忽略配置拉取失败，保持默认
  }
})

onBeforeUnmount(() => {
  resetForms()
  if (timerId) {
    clearInterval(timerId)
    timerId = null
  }
})
</script>
