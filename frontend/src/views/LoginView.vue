<template>
  <div class="login-page">
    <div class="stage">
      <!-- ===== 左栏 · 品牌卡 ===== -->
      <section class="card brand-card">
        <div class="b-ident">
          <div class="b-logo">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">
              <rect x="9.6" y="4.2" width="4.8" height="9.6" rx="2.4"></rect>
              <path d="M8.4 11.2a4.2 4.2 0 0 0 7.2 0"></path>
              <path d="M12 15v2.4"></path>
              <path d="M10.1 17.4h3.8"></path>
              <path d="M18.4 9.4a2.6 2.6 0 0 1 0 3.2"></path>
              <path d="M20.3 7.6a5.2 5.2 0 0 1 0 6.8"></path>
              <path d="M4.6 3.1l.52 1.24 1.24.52-1.24.52-.52 1.24-.52-1.24-1.24-.52 1.24-.52z" fill="currentColor" stroke="none"></path>
            </svg>
          </div>
          <span class="b-name">兼程<em> AI</em></span>
        </div>

        <h1 class="b-title">用 <span class="b-hl">AI 面试</span><br />先练好每一场应战。</h1>
        <div class="b-divider"></div>
        <p class="b-desc">兼程 · AI 简历面试助手，校园岗位 · 企业直招 · 模拟面试，一站式助力求职冲刺</p>

        <div class="b-points">
          <div class="b-point">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V5z"></path><path d="M8.5 12l2.5 2.5 4-4"></path></svg>
            简历优化 · AI 面试
          </div>
          <div class="b-point">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 2L11 13"></path><path d="M22 2l-7 20-4-9-9-4z"></path></svg>
            岗位 · JD 一键匹配
          </div>
          <div class="b-point">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12a8 8 0 0 1-8 8H4l2-3a8 8 0 1 1 15-5z"></path></svg>
            讨论区 · 公司面经避雷
          </div>
        </div>
      </section>

      <!-- ===== 右栏 · 登录卡 ===== -->
      <section class="card login-card">
        <!-- 层1 · 身份切换 -->
        <div class="seg-row">
          <button
            v-for="s in roleSegs"
            :key="s.value"
            type="button"
            class="seg"
            :class="{ on: role === s.value }"
            @click="role = s.value"
          >
            <b>{{ s.label }}</b><i>{{ s.sub }}</i>
          </button>
        </div>

        <!-- 层2 · 邮箱 -->
        <div class="field">
          <label>邮箱</label>
          <el-input v-model="email" placeholder="请输入邮箱" class="ui-input" />
        </div>

        <!-- 层3 · 密码 -->
        <div class="field">
          <label>密码</label>
          <el-input v-model="password" type="password" placeholder="请输入密码" show-password class="ui-input" />
        </div>

        <!-- 层4 · 注册附加字段 -->
        <div v-if="mode === 'register' && role !== 'admin'" class="field">
          <label>{{ role === 'company' ? '企业名称' : '昵称' }}</label>
          <el-input
            v-model="extra"
            :placeholder="role === 'company' ? '请输入企业名称' : '请输入昵称'"
            class="ui-input"
          />
        </div>

        <!-- 层5 · 主按钮 -->
        <button type="button" class="main-btn" :disabled="loading" @click="doSubmit">
          {{ loading ? '处理中…' : mode === 'register' ? '注 册' : '登 录' }}
        </button>

        <!-- 层5.5 · 游客入口 -->
        <div class="guest-tip"><b>游客模式</b> · 无需账号，先逛一逛</div>
        <div class="guest-btns">
          <button type="button" class="guest-btn" @click="enterGuest('user')">👤 求职者游客</button>
          <button type="button" class="guest-btn" @click="enterGuest('company')">🏢 企业游客</button>
        </div>

        <!-- 层6 · 辅助链接 -->
        <div class="aux">
          <span v-if="role === 'admin'" class="aux-tip">管理员账号由平台开通，如已开通请直接登录</span>
          <template v-else>
            <span v-if="mode === 'login'">还没有账号？<a @click="mode = 'register'">立即注册</a></span>
            <span v-else>已有账号？<a @click="mode = 'login'">直接登录</a></span>
          </template>
        </div>

        <!-- 层7 · 底部小字 -->
        <p class="foot-note">兼程 · 一站式兼职实习招聘平台</p>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

type Role = 'user' | 'company' | 'admin'

const roleSegs: { value: Role; label: string; sub: string }[] = [
  { value: 'user', label: '我是求职者', sub: '找兼职 找实习' },
  { value: 'company', label: '我是企业', sub: '发岗位 招学生' },
  { value: 'admin', label: '我是管理员', sub: '平台运营审核' }
]

const role = ref<Role>('user')
const mode = ref<'login' | 'register'>('login')
const email = ref('')
const password = ref('')
const extra = ref('')
const loading = ref(false)

const roleMap: Record<string, string> = { user: '求职者', company: '企业', admin: '管理员' }

async function doSubmit() {
  if (!email.value.trim() || !password.value) {
    ElMessage.warning('请输入邮箱和密码')
    return
  }
  if (mode.value === 'register') {
    if (role.value === 'admin') {
      ElMessage.warning('管理员不支持自助注册')
      return
    }
    if (!extra.value.trim()) {
      ElMessage.warning(role.value === 'company' ? '请填写企业名称' : '请填写昵称')
      return
    }
  }
  loading.value = true
  try {
    if (mode.value === 'register') {
      await http.post('/auth/register', {
        email: email.value.trim(),
        password: password.value,
        nickname: role.value === 'company' ? '' : extra.value.trim(),
        role: role.value,
        companyName: role.value === 'company' ? extra.value.trim() : ''
      })
    }
    const d = (await http.post('/auth/login', {
      email: email.value.trim(),
      password: password.value
    })) as { token: string }
    userStore.setToken(d.token)
    await userStore.fetchMe()
    ElMessage.success(`欢迎回来，${userStore.user?.nickname || roleMap[role.value] || '用户'}`)
    try { sessionStorage.setItem('forum_view', 'market') } catch (e) { /* ignore */ }
    router.push('/forum')
  } catch (e: any) {
    ElMessage.error((mode.value === 'register' ? '注册失败：' : '登录失败：') + (e?.message || '网络错误'))
  } finally {
    loading.value = false
  }
}

function enterGuest(r: string) {
  userStore.setToken('')
  userStore.setGuestRole(r === 'company' ? 'company' : 'user')
  userStore.user = null
  router.push('/forum')
}
</script>

<style scoped>
/* ===== 页面骨架：与原 login.html 保持一致 ===== */
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bg, #f4f7fb);
  color: var(--text, #1f2a3d);
  padding: 0 16px;
}
.stage {
  width: 100%;
  max-width: 1440px;
  display: grid;
  grid-template-columns: 7fr 3fr;
  gap: 32px;
  padding: 32px 0;
}
.card {
  border-radius: 16px;
  background: var(--panel, #fff);
  border: 1px solid var(--line, #dfe7f0);
}
@media (max-width: 1024px) {
  .stage { grid-template-columns: 1fr; gap: 20px; }
}

/* ===== 左栏 · 品牌区 ===== */
.brand-card {
  padding: 48px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.b-ident { display: flex; align-items: center; gap: 14px; }
.b-logo {
  width: 54px; height: 54px; border-radius: 15px; flex: none; position: relative; overflow: hidden;
  background: linear-gradient(140deg, #1d5ff2, #0ea5e9);
  color: #fff; display: flex; align-items: center; justify-content: center;
  box-shadow: 0 4px 14px rgba(29, 95, 242, .28), inset 0 1px 0 rgba(255, 255, 255, .22);
}
.b-logo::after {
  content: ""; position: absolute; top: -12px; right: -12px; width: 32px; height: 32px;
  border-radius: 50%; background: rgba(255, 255, 255, .16);
}
.b-logo svg { width: 32px; height: 32px; position: relative; z-index: 1; filter: drop-shadow(0 1px 1px rgba(15, 23, 42, .18)); }
.b-name { font-size: 28px; font-weight: 800; letter-spacing: .02em; }
.b-name em { font-style: normal; color: var(--accent, #2f7cf6); font-size: 20px; font-weight: 800; letter-spacing: .14em; }
.b-title { margin-top: 28px; font-size: 48px; font-weight: 700; line-height: 1.25; letter-spacing: .01em; }
.b-title .b-hl { color: var(--accent, #2f7cf6); }
.b-divider { width: 100%; height: 1px; background: var(--line, #dfe7f0); margin: 32px 0; }
.b-desc { font-size: 14px; font-weight: 400; color: var(--text, #1f2a3d); }
.b-points { margin-top: 40px; display: flex; gap: 48px; flex-wrap: wrap; }
.b-point {
  display: flex; align-items: center; gap: 6px;
  font-size: 13px; font-weight: 400; white-space: nowrap;
  color: var(--text, #1f2a3d);
}
.b-point svg { width: 16px; height: 16px; flex: none; color: var(--accent, #2f7cf6); }

/* ===== 右栏 · 登录卡 ===== */
.login-card {
  padding: 40px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 16px;
}
.seg-row { display: flex; gap: 8px; }
.seg {
  flex: 1; min-width: 0; height: 56px; padding: 0 6px;
  border: 1.5px solid var(--line, #dfe7f0); border-radius: 10px;
  background: var(--panel, #fff); color: var(--text, #1f2a3d);
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px;
  cursor: pointer; outline: none; box-shadow: none;
  transition: border-color .15s, background .15s, box-shadow .15s;
}
.seg b { font-size: 14px; font-weight: 500; }
.seg i { font-style: normal; font-size: 12px; font-weight: 400; color: var(--muted, #6b7a93); }
.seg:hover { border-color: var(--accent, #2f7cf6); }
.seg.on {
  border-color: var(--accent, #2f7cf6);
  background: rgba(47, 124, 246, .08);
  box-shadow: inset 0 0 0 1px var(--accent, #2f7cf6);
}
.seg.on b, .seg.on i { color: var(--accent, #2f7cf6); }

.field { display: grid; gap: 8px; }
.field label { font-size: 13px; font-weight: 400; color: var(--text, #1f2a3d); }

/* Element Plus 输入框对齐原版 44px 高度与细边框 */
.ui-input :deep(.el-input__wrapper) {
  height: 44px;
  border-radius: 10px;
  background: var(--panel, #fff);
  box-shadow: 0 0 0 1px var(--line, #dfe7f0) inset;
  padding: 0 14px;
  transition: box-shadow .15s;
}
.ui-input :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px var(--accent, #2f7cf6) inset;
}
.ui-input :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--accent, #2f7cf6) inset, 0 0 0 3px rgba(47, 124, 246, .12);
}
.ui-input :deep(.el-input__inner) {
  font-size: 13px;
  height: 42px;
  color: var(--text, #1f2a3d);
}
.ui-input :deep(.el-input__inner::placeholder) { color: var(--muted, #6b7a93); }

.main-btn {
  width: 100%; height: 44px; border: none; border-radius: 10px;
  background: linear-gradient(135deg, var(--accent, #2f7cf6), var(--accent2, #5b9bff));
  color: #fff; font-size: 14px; font-weight: 500; cursor: pointer;
  box-shadow: 0 2px 8px rgba(47, 124, 246, .25);
  transition: opacity .15s;
}
.main-btn:hover { opacity: .9; }
.main-btn:disabled { opacity: .45; cursor: not-allowed; box-shadow: none; }

.guest-tip { text-align: center; font-size: 12px; font-weight: 400; color: var(--text, #1f2a3d); }
.guest-tip b { color: var(--accent, #2f7cf6); font-weight: 500; }
.guest-btns { display: flex; gap: 8px; }
.guest-btn {
  flex: 1; height: 40px; padding: 0 6px;
  border: 1.5px dashed var(--line, #dfe7f0); border-radius: 10px;
  background: transparent; color: var(--text, #1f2a3d);
  font-size: 13px; font-weight: 400; cursor: pointer;
  display: flex; align-items: center; justify-content: center; gap: 6px;
  transition: border-color .15s, color .15s, background .15s;
}
.guest-btn:hover {
  border-color: var(--accent, #2f7cf6);
  color: var(--accent, #2f7cf6);
  background: rgba(47, 124, 246, .06);
}
.aux { text-align: center; font-size: 13px; color: var(--text, #1f2a3d); }
.aux a { color: var(--accent, #2f7cf6); text-decoration: none; cursor: pointer; }
.aux a:hover { opacity: .8; }
.aux-tip { color: var(--muted, #6b7a93); font-size: 12px; }
.foot-note { text-align: center; font-size: 12px; font-weight: 400; color: var(--muted, #6b7a93); }
</style>
