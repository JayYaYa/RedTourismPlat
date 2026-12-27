<template>
  <div class="p-4 space-y-4">
    <!-- 游客引导 -->
    <div v-if="userStore.isGuest" class="paper-card p-5 space-y-3 text-center">
      <h2 class="font-display text-lg font-bold text-paper-ink">当前为游客试玩档案</h2>
      <p class="text-xs text-paper-muted leading-relaxed">
        登录或注册正式账号后，将自动迁移当前星火、进度与信物，并开启完整成长称号与复盘档案。
      </p>
      <router-link
        to="/login"
        class="inline-block w-full py-2.5 rounded-lg bg-cinnabar text-cream text-sm font-medium"
      >
        立即登录 / 注册
      </router-link>
    </div>

    <!-- 已登录档案 -->
    <template v-else-if="profile">
      <section class="archive-card p-4 space-y-4">
        <div class="flex items-center gap-3.5">
          <label class="relative cursor-pointer shrink-0">
            <img
              v-if="profile.avatarUrl"
              :src="profile.avatarUrl"
              alt="头像"
              class="w-14 h-14 rounded-full object-cover border-2 border-brass"
            />
            <div v-else class="w-14 h-14 rounded-full bg-ink-3 border-2 border-brass flex items-center justify-center font-display text-xl text-brass-bright">
              {{ (profile.nickname || profile.username || '火')[0] }}
            </div>
            <input type="file" accept="image/png,image/jpeg,image/webp" class="hidden" @change="handleAvatarUpload" />
          </label>
          <div class="flex-1 min-w-0">
            <div class="flex items-center gap-2">
              <h2 class="font-display text-lg font-bold text-cream truncate">{{ profile.nickname || profile.username }}</h2>
              <span class="seal-badge">{{ profile.title?.titleName || '星火同行者' }}</span>
            </div>
            <p class="text-[11px] font-mono text-[#8e8b7d] mt-0.5 truncate">
              用户名：{{ profile.username }}
            </p>
            <p class="text-xs text-[#a9a395] mt-1 truncate">{{ profile.signature || '以史为鉴，砥砺前行' }}</p>
          </div>
        </div>

        <!-- 下一称号进度 -->
        <div v-if="profile.nextTitle" class="space-y-1">
          <div class="flex justify-between text-[11px] font-mono text-[#a9a395]">
            <span>距离「{{ profile.nextTitle.titleName }}」</span>
            <span>{{ profile.totalSpark }} / {{ profile.nextTitle.minSpark }}</span>
          </div>
          <div class="h-1.5 rounded-full bg-ink-0 overflow-hidden">
            <div
              class="h-full bg-brass-bright transition-all"
              :style="{ width: `${Math.min(100, (profile.totalSpark / profile.nextTitle.minSpark) * 100)}%` }"
            />
          </div>
        </div>

        <!-- 统计网格 -->
        <div class="grid grid-cols-4 gap-2 pt-2 border-t border-[#e7e0d0]/12 text-center">
          <div>
            <p class="font-mono text-base font-bold text-brass-bright">{{ profile.totalSpark }}</p>
            <p class="text-[11px] text-[#8e8b7d]">星火</p>
          </div>
          <div>
            <p class="font-mono text-base font-bold text-cream">{{ Math.round((profile.clearRate || 0) * 100) }}%</p>
            <p class="text-[11px] text-[#8e8b7d]">通关率</p>
          </div>
          <div>
            <p class="font-mono text-base font-bold text-cream">{{ Math.round((profile.firstTryAccuracy || 0) * 100) }}%</p>
            <p class="text-[11px] text-[#8e8b7d]">首次正确</p>
          </div>
          <div>
            <p class="font-mono text-base font-bold text-jade">{{ profile.streakDays }}</p>
            <p class="text-[11px] text-[#8e8b7d]">连续天数</p>
          </div>
        </div>
      </section>

      <!-- 通关记录 -->
      <section class="space-y-2.5">
        <h3 class="font-display text-base font-semibold text-cream">通关记录</h3>
        <div v-if="records.length === 0" class="archive-card p-4 text-center text-xs text-[#8e8b7d]">
          暂无通关记录
        </div>
        <div v-for="rec in records" :key="rec.recordId" class="archive-card p-3 flex items-center justify-between">
          <div>
            <p class="text-sm font-medium text-cream">{{ rec.scriptTitle }} <span class="text-xs font-mono text-[#8e8b7d]">v{{ rec.scriptVersion }}</span></p>
            <p class="text-[11px] font-mono text-[#a9a395]">
              最高 {{ rec.bestScore }} 分 · 准确率 {{ Math.round((rec.bestFirstAccuracy || 0) * 100) }}% · 通关 {{ rec.clearCount }} 次
            </p>
          </div>
          <span class="seal-badge">{{ rec.bestRating || '已通关' }}</span>
        </div>
      </section>

      <!-- 资料与密码操作 -->
      <section class="archive-card p-4 space-y-3">
        <h3 class="font-display text-sm font-semibold text-cream">档案设置</h3>
        <div class="grid grid-cols-3 gap-2 text-xs">
          <button type="button" class="py-2 rounded border border-[#e7e0d0]/15 text-cream hover:border-brass" @click="showEditModal = true">
            修改资料
          </button>
          <button type="button" class="py-2 rounded border border-[#e7e0d0]/15 text-cream hover:border-brass" @click="openPhoneModal">
            {{ profile.phone ? '换绑手机' : '绑定手机' }}
          </button>
          <button type="button" class="py-2 rounded border border-[#e7e0d0]/15 text-cream hover:border-brass" @click="openPwdModal">
            修改密码
          </button>
        </div>
        <button
          v-if="userStore.isAdmin"
          type="button"
          class="w-full py-2 rounded border border-brass/50 text-brass-bright text-xs"
          @click="router.push('/admin/dashboard')"
        >
          进入内容运营后台
        </button>
        <button
          type="button"
          class="w-full py-2 rounded border border-cinnabar/40 text-cinnabar-bright text-xs"
          @click="handleLogout"
        >
          退出登录
        </button>
      </section>
    </template>

    <!-- 修改资料弹窗 -->
    <div v-if="showEditModal" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
      <form class="archive-card w-full max-w-[360px] p-5 space-y-3" @submit.prevent="saveProfile">
        <h3 class="font-display text-base font-bold text-cream">修改个人资料</h3>
        <input v-model.trim="editForm.nickname" maxlength="12" placeholder="昵称（≤12字）" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
        <input v-model.trim="editForm.signature" maxlength="50" placeholder="个人签名（≤50字）" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
        <div class="flex gap-2 pt-1">
          <button type="submit" class="flex-1 py-2 rounded bg-cinnabar text-cream text-xs">保存</button>
          <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="showEditModal = false">取消</button>
        </div>
      </form>
    </div>

    <!-- 修改密码弹窗（绑定手机短信验证） -->
    <div v-if="showPwdModal" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
      <form class="archive-card w-full max-w-[360px] p-5 space-y-3" @submit.prevent="savePassword">
        <h3 class="font-display text-base font-bold text-cream">修改登录密码</h3>
        <template v-if="!profile.phone">
          <p class="text-xs text-[#a9a395] leading-relaxed">
            当前账号尚未绑定手机号，请先完成手机号绑定后再通过短信验证修改密码。
          </p>
          <div class="flex gap-2 pt-1">
            <button type="button" class="flex-1 py-2 rounded bg-cinnabar text-cream text-xs" @click="switchToBindPhone">
              去绑定手机号
            </button>
            <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="closePwdModal">取消</button>
          </div>
        </template>
        <template v-else>
          <p class="text-[11px] text-[#a9a395]">将向当前绑定手机 {{ profile.phone }} 发送验证码</p>
          <div class="flex gap-2">
            <input
              v-model.trim="pwdForm.code"
              type="text"
              inputmode="numeric"
              maxlength="6"
              required
              placeholder="6 位验证码"
              class="flex-1 min-w-0 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream"
            />
            <button
              type="button"
              :disabled="sendingPwdCode || pwdCountdown > 0"
              class="shrink-0 px-3 py-2 rounded border border-brass/50 bg-ink-3 text-brass text-xs disabled:opacity-50"
              @click="sendPwdCode"
            >
              {{ sendingPwdCode ? '发送中...' : pwdCountdown > 0 ? `${pwdCountdown}s` : '获取验证码' }}
            </button>
          </div>
          <input v-model="pwdForm.newPassword" type="password" required placeholder="新密码（8~20位字母+数字）" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
          <input v-model="pwdForm.confirmPassword" type="password" required placeholder="确认新密码" class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream" />
          <div class="flex gap-2 pt-1">
            <button type="submit" :disabled="savingPwd" class="flex-1 py-2 rounded bg-cinnabar text-cream text-xs disabled:opacity-50">
              {{ savingPwd ? '提交中...' : '确认修改' }}
            </button>
            <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="closePwdModal">取消</button>
          </div>
        </template>
      </form>
    </div>

    <!-- 绑定/换绑手机号弹窗 -->
    <div v-if="showPhoneModal" class="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
      <form class="archive-card w-full max-w-[360px] p-5 space-y-3" @submit.prevent="savePhone">
        <h3 class="font-display text-base font-bold text-cream">
          {{ profile.phone ? '换绑手机号' : '绑定手机号' }}
        </h3>
        <p v-if="profile.phone" class="text-[11px] text-[#a9a395]">
          当前已绑定手机号：{{ profile.phone }}
        </p>
        <input
          v-model.trim="phoneForm.phone"
          type="tel"
          inputmode="numeric"
          maxlength="11"
          required
          placeholder="请输入新的 11 位手机号"
          class="w-full px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream"
        />
        <div class="flex gap-2">
          <input
            v-model.trim="phoneForm.code"
            type="text"
            inputmode="numeric"
            maxlength="6"
            required
            placeholder="6 位验证码"
            class="flex-1 min-w-0 px-3 py-2 rounded bg-ink-0 border border-[#e7e0d0]/20 text-sm text-cream"
          />
          <button
            type="button"
            :disabled="sendingCode || phoneCountdown > 0"
            class="shrink-0 px-3 py-2 rounded border border-brass/50 bg-ink-3 text-brass text-xs disabled:opacity-50"
            @click="sendPhoneCode"
          >
            {{ sendingCode ? '发送中...' : phoneCountdown > 0 ? `${phoneCountdown}s` : '获取验证码' }}
          </button>
        </div>
        <div class="flex gap-2 pt-1">
          <button type="submit" :disabled="bindingPhone" class="flex-1 py-2 rounded bg-cinnabar text-cream text-xs disabled:opacity-50">
            {{ bindingPhone ? '提交中...' : '确认绑定' }}
          </button>
          <button type="button" class="px-4 py-2 rounded border border-[#e7e0d0]/20 text-xs" @click="closePhoneModal">取消</button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import { archiveApi } from '@/api/archive'
import { showPopupCaptcha } from '@/utils/alicomCaptcha'
import { useUserStore } from '@/stores/userStore'
import { usePrefsStore } from '@/stores/prefsStore'

const router = useRouter()
const userStore = useUserStore()
const prefs = usePrefsStore()

const profile = computed(() => userStore.profile)
const records = ref([])
const showEditModal = ref(false)
const showPwdModal = ref(false)
const showPhoneModal = ref(false)
const sendingCode = ref(false)
const bindingPhone = ref(false)
const phoneCountdown = ref(0)
const sendingPwdCode = ref(false)
const savingPwd = ref(false)
const pwdCountdown = ref(0)
const captchaConfig = ref({ enabled: false, mockEnabled: false, appId: '', sdkUrl: '/sdk/ct4.js' })
let phoneTimerId = null
let pwdTimerId = null

const editForm = reactive({ nickname: '', signature: '' })
const pwdForm = reactive({ code: '', newPassword: '', confirmPassword: '' })
const phoneForm = reactive({ phone: '', code: '' })

onMounted(async () => {
  try {
    const cfg = await userStore.getCaptchaConfig()
    if (cfg) captchaConfig.value = cfg
  } catch {
    // ignore
  }
  if (userStore.isAuthenticated) {
    editForm.nickname = profile.value?.nickname || ''
    editForm.signature = profile.value?.signature || ''
    try {
      const res = await archiveApi.getRecords({ page: 1, size: 20 })
      records.value = res.records || []
    } catch {
      // ignore
    }
  }
})

async function handleAvatarUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  try {
    await authApi.uploadAvatar(file)
    await userStore.fetchProfile()
    prefs.showToast('头像更新成功', 'success')
  } catch (err) {
    prefs.showToast(err.message || '头像上传失败', 'error')
  }
}

async function saveProfile() {
  try {
    await authApi.updateProfile(editForm)
    await userStore.fetchProfile()
    showEditModal.value = false
    prefs.showToast('资料已更新', 'success')
  } catch (err) {
    prefs.showToast(err.message || '更新失败', 'error')
  }
}

function openPwdModal() {
  pwdForm.code = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  showPwdModal.value = true
}

function closePwdModal() {
  pwdForm.code = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  showPwdModal.value = false
}

function switchToBindPhone() {
  closePwdModal()
  openPhoneModal()
}

function startPwdCountdown(seconds = 60) {
  if (pwdTimerId) {
    clearInterval(pwdTimerId)
    pwdTimerId = null
  }
  pwdCountdown.value = seconds
  pwdTimerId = setInterval(() => {
    if (pwdCountdown.value <= 1) {
      pwdCountdown.value = 0
      clearInterval(pwdTimerId)
      pwdTimerId = null
    } else {
      pwdCountdown.value -= 1
    }
  }, 1000)
}

async function sendPwdCode() {
  sendingPwdCode.value = true
  try {
    let payload = {}
    if (captchaConfig.value?.enabled) {
      if (captchaConfig.value.mockEnabled) {
        payload.lotNumber = `mock-lot-${Date.now()}`
      } else {
        const ticket = await showPopupCaptcha(captchaConfig.value)
        payload = { ...ticket }
      }
    }
    const res = await authApi.sendPasswordSmsCode(payload)
    startPwdCountdown(Number(res?.cooldownSeconds) || 60)
    prefs.showToast('验证码已发送至绑定手机，请注意查收', 'success')
  } catch (err) {
    if (!err?.canceled) {
      prefs.showToast(err.message || '验证码发送失败', 'error')
    }
  } finally {
    sendingPwdCode.value = false
  }
}

async function savePassword() {
  if (!/^\d{6}$/.test(pwdForm.code)) {
    prefs.showToast('请输入 6 位数字验证码', 'error')
    return
  }
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,20}$/.test(pwdForm.newPassword)) {
    prefs.showToast('新密码需为 8~20 位，且同时包含字母和数字', 'error')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    prefs.showToast('两次输入的新密码不一致', 'error')
    return
  }
  savingPwd.value = true
  try {
    await authApi.updatePassword({ code: pwdForm.code, newPassword: pwdForm.newPassword })
    closePwdModal()
    prefs.showToast('密码已修改，请重新登录', 'success')
    await userStore.logout()
    router.push('/login')
  } catch (err) {
    prefs.showToast(err.message || '修改密码失败', 'error')
  } finally {
    savingPwd.value = false
  }
}

async function handleLogout() {
  await userStore.logout()
  prefs.showToast('已退出登录', 'info')
  router.push('/sandbox')
}

function openPhoneModal() {
  phoneForm.phone = ''
  phoneForm.code = ''
  showPhoneModal.value = true
}

function closePhoneModal() {
  phoneForm.phone = ''
  phoneForm.code = ''
  showPhoneModal.value = false
}

function startPhoneCountdown(seconds = 60) {
  if (phoneTimerId) {
    clearInterval(phoneTimerId)
    phoneTimerId = null
  }
  phoneCountdown.value = seconds
  phoneTimerId = setInterval(() => {
    if (phoneCountdown.value <= 1) {
      phoneCountdown.value = 0
      clearInterval(phoneTimerId)
      phoneTimerId = null
    } else {
      phoneCountdown.value -= 1
    }
  }, 1000)
}

async function sendPhoneCode() {
  if (!/^1[3-9]\d{9}$/.test(phoneForm.phone)) {
    prefs.showToast('请输入正确的 11 位中国大陆手机号', 'error')
    return
  }
  sendingCode.value = true
  try {
    let payload = { phone: phoneForm.phone }
    if (captchaConfig.value?.enabled) {
      if (captchaConfig.value.mockEnabled) {
        payload.lotNumber = `mock-lot-${Date.now()}`
      } else {
        const ticket = await showPopupCaptcha(captchaConfig.value)
        payload = { ...payload, ...ticket }
      }
    }
    const res = await authApi.sendSmsCode(payload)
    startPhoneCountdown(Number(res?.cooldownSeconds) || 60)
    prefs.showToast('验证码已发送，请注意查收', 'success')
  } catch (err) {
    if (!err?.canceled) {
      prefs.showToast(err.message || '验证码发送失败', 'error')
    }
  } finally {
    sendingCode.value = false
  }
}

async function savePhone() {
  if (!/^1[3-9]\d{9}$/.test(phoneForm.phone)) {
    prefs.showToast('请输入正确的 11 位中国大陆手机号', 'error')
    return
  }
  if (!/^\d{6}$/.test(phoneForm.code)) {
    prefs.showToast('请输入 6 位数字验证码', 'error')
    return
  }
  bindingPhone.value = true
  try {
    await authApi.bindPhone({ phone: phoneForm.phone, code: phoneForm.code })
    await userStore.fetchProfile()
    closePhoneModal()
    prefs.showToast('手机号绑定成功', 'success')
  } catch (err) {
    prefs.showToast(err.message || '绑定失败', 'error')
  } finally {
    bindingPhone.value = false
  }
}

onBeforeUnmount(() => {
  if (phoneTimerId) {
    clearInterval(phoneTimerId)
    phoneTimerId = null
  }
  if (pwdTimerId) {
    clearInterval(pwdTimerId)
    pwdTimerId = null
  }
})
</script>
