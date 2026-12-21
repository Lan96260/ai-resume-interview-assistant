<template>
  <div class="app-shell">
    <aside class="side" :class="{ 'mobile-open': mobileNavOpen }">
      <!-- 品牌 -->
      <div class="brand">
        <div class="brand-logo" title="兼程 · AI 面试">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="9.6" y="4.2" width="4.8" height="9.6" rx="2.4"></rect>
            <path d="M8.4 11.2a4.2 4.2 0 0 0 7.2 0"></path>
            <path d="M12 15v2.4"></path>
            <path d="M10.1 17.4h3.8"></path>
            <path d="M18.4 9.4a2.6 2.6 0 0 1 0 3.2"></path>
            <path d="M20.3 7.6a5.2 5.2 0 0 1 0 6.8"></path>
            <path d="M4.6 3.1l.52 1.24 1.24.52-1.24.52-.52 1.24-.52-1.24-1.24-.52 1.24-.52z" fill="currentColor" stroke="none"></path>
          </svg>
        </div>
        <div class="brand-name">
          <div class="bn-title"><span>兼程</span><em>AI</em></div>
          <div class="bn-body">简历面试助手</div>
          <span class="bn-sub">{{ brandSub }}</span>
        </div>
      </div>

      <!-- 导航 -->
      <nav class="side-nav">
        <!-- 岗位市场 -->
        <div class="nav-item" :class="{ on: currentView === 'market' }" @click="switchView('market')">
          <span class="nav-ico">💼</span>岗位市场
        </div>

        <!-- 管理员：我的收藏（岗位市场下方） -->
        <div v-if="role === 'admin'" class="nav-item" :class="{ on: currentView === 'afav' }" @click="switchView('afav')">
          <span class="nav-ico">⭐</span>我的收藏
        </div>

        <!-- 人才市场（企业） -->
        <div v-if="role === 'company'" class="nav-item" :class="{ on: currentView === 'talent' }" @click="switchView('talent')">
          <span class="nav-ico">🧑‍💼</span>人才市场
        </div>

        <!-- 求职论坛 -->
        <div class="nav-group" :class="{ open: navOpen.forum }">
          <div class="nav-parent" @click="toggleNav('forum')">
            <span class="nav-ico">💬</span>求职论坛
            <span class="nav-caret"></span>
          </div>
          <div class="nav-sub">
            <div class="nav-sub-item" :class="{ on: currentView === 'list' }" @click="switchView('list')">浏览讨论</div>
            <div class="nav-sub-item" :class="{ on: currentView === 'post' }" @click="switchView('post')">发布分享</div>
            <div class="nav-sub-item" :class="{ on: currentView === 'mine' }" @click="switchView('mine')">我发布的</div>
          </div>
        </div>

        <!-- 求职者专用 -->
        <template v-if="role === 'user'">
          <div class="nav-item js-role-user" @click="goInterview">
            <span class="nav-ico">🎤</span>模拟面试
          </div>
          <div class="nav-item js-role-user" @click="ElMessage.info('AI 代投建设中，敬请期待')">
            <span class="nav-ico">🤖</span>AI代投
          </div>
          <div class="nav-item" :class="{ on: currentView === 'match' }" @click="switchView('match')">
            <span class="nav-ico">📊</span>匹配度分析
          </div>
          <div class="nav-group" :class="{ open: navOpen.me }">
            <div class="nav-parent" @click="toggleNav('me')">
              <span class="nav-ico">👤</span>个人中心
              <span class="nav-caret"></span>
            </div>
            <div class="nav-sub">
              <div class="nav-sub-item" :class="{ on: currentView === 'applies' }" @click="switchView('applies')">投递记录</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'sessions' }" @click="switchView('sessions')">面试记录</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'me' }" @click="switchView('me')">我的简历</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'fav' }" @click="switchView('fav')">我的收藏</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'chat' }" @click="switchView('chat')">我的消息</div>
            </div>
          </div>
        </template>

        <!-- 企业端 -->
        <template v-if="role === 'company'">
          <div class="nav-item" :class="{ on: currentView === 'cworkbench' }" @click="switchView('cworkbench')">
            <span class="nav-ico">🏢</span>企业工作台
          </div>
          <div class="nav-group" :class="{ open: navOpen.cme }">
            <div class="nav-parent" @click="toggleNav('cme')">
              <span class="nav-ico">🏬</span>企业管理
              <span class="nav-caret"></span>
            </div>
            <div class="nav-sub">
              <div class="nav-sub-item" :class="{ on: currentView === 'cjobs' }" @click="switchView('cjobs')">岗位管理</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'ccandidates' }" @click="switchView('ccandidates')">候选人管理</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'cfav' }" @click="switchView('cfav')">我的收藏</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'cblacklist' }" @click="switchView('cblacklist')">黑名单管理</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'chat' }" @click="switchView('chat')">我的消息</div>
            </div>
          </div>
        </template>

        <!-- 管理员端 -->
        <template v-if="role === 'admin'">
          <div class="nav-group" :class="{ open: navOpen.admin }">
            <div class="nav-parent" @click="toggleNav('admin')">
              <span class="nav-ico">🛡️</span>管理中心
              <span class="nav-caret"></span>
            </div>
            <div class="nav-sub">
              <div class="nav-sub-item" :class="{ on: currentView === 'ausers' }" @click="switchView('ausers')">用户管理</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'aaudits' }" @click="switchView('aaudits')">企业管理</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'aforum' }" @click="switchView('aforum')">论坛管理</div>
              <div class="nav-sub-item" :class="{ on: currentView === 'chat' }" @click="switchView('chat')">我的消息</div>
            </div>
          </div>
          <div class="nav-item" :class="{ on: currentView === 'adashboard' }" @click="switchView('adashboard')">
            <span class="nav-ico">📊</span>数据看板
          </div>
          <div class="nav-item" :class="{ on: currentView === 'aperf' }" @click="switchView('aperf')">
            <span class="nav-ico">⚡</span>性能看板
          </div>
          <div class="nav-item" :class="{ on: currentView === 'stats' }" @click="switchView('stats')">
            <span class="nav-ico">💰</span>成本看板
          </div>
        </template>
      </nav>

      <div class="side-foot">
        <button class="set-btn" @click="openSettings" title="设置">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
            <line x1="4" y1="21" x2="4" y2="14"></line>
            <line x1="4" y1="10" x2="4" y2="3"></line>
            <line x1="12" y1="21" x2="12" y2="12"></line>
            <line x1="12" y1="8" x2="12" y2="3"></line>
            <line x1="20" y1="21" x2="20" y2="16"></line>
            <line x1="20" y1="12" x2="20" y2="3"></line>
            <line x1="1" y1="14" x2="7" y2="14"></line>
            <line x1="9" y1="8" x2="15" y2="8"></line>
            <line x1="17" y1="16" x2="23" y2="16"></line>
          </svg>
          <span>设置</span>
        </button>
      </div>
    </aside>

    <div v-if="mobileNavOpen" class="mobile-nav-mask" @click="mobileNavOpen = false"></div>

    <div class="main-col">
      <header class="topbar">
        <div class="topbar-left">
          <button type="button" class="mobile-menu-btn" aria-label="打开导航菜单" @click="mobileNavOpen = !mobileNavOpen">☰</button>
          <div class="topbar-title">{{ pageTitle }}</div>
        </div>
        <div class="topbar-user">
          <button class="bell" @click="switchView('chat')" title="我的消息 · 快捷入口">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"></path>
              <path d="M13.73 21a2 2 0 0 1-3.46 0"></path>
            </svg>
          </button>
          <div class="avatar-wrap">
            <button class="avatar-btn" :style="{ '--uaccent': userAvatarColor }" @click="toggleUserMenu">
              <span v-if="userAvatarUrl" class="avatar-img">
                <img :src="userAvatarUrl" alt="头像" />
              </span>
              <span v-else class="avatar-text">{{ avatarText }}</span>
            </button>
            <div v-if="userMenuOpen" class="user-menu">
              <div class="um-head">
                <div style="font-size:13px;font-weight:600;">{{ userStore.user ? (userDisplayName) : '未登录' }}</div>
                <div style="font-size:11px;color:var(--muted);">{{ userSubText }}</div>
              </div>
              <button v-if="!userStore.isLogin" class="um-item" @click="router.push('/login')">登录 / 注册</button>
              <button v-if="userStore.isLogin && role === 'user'" class="um-item" @click="goMe('resume')">个人简历</button>
              <button v-if="userStore.isLogin" class="um-item danger" @click="doLogout">退出登录</button>
            </div>
          </div>
        </div>
      </header>

      <!-- 内容区：按当前视图渲染对应组件 -->
      <div class="wrap">
        <component ref="activeViewRef" :is="currentComp" :key="currentView" @open-detail="openPostDetail" @published="openPostDetail" @cancel="switchView('list')" @go-post="switchView('post')" />
      </div>
    </div>

    <!-- 帖子详情弹窗 -->
    <PostDetailModal v-model="detailOpen" :post-id="detailPostId" @changed="notifyDetailChanged" />

    <!-- 设置弹窗 -->
    <div v-if="settingsOpen" class="modal-mask" @click.self="closeSettings">
      <div class="modal" style="max-width:460px;">
        <div class="detail-head" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">设置</h3>
          <button class="ghost sm" @click="closeSettings">关闭</button>
        </div>

        <div class="set-row">
          <div class="set-info"><div class="set-name">主题色调</div></div>
          <div class="theme-switch">
            <button class="ts-seg" :class="{ on: themeMode === 'light' }" @click="setTheme('light')">☀️ 浅色</button>
            <button class="ts-seg" :class="{ on: themeMode === 'dark' }" @click="setTheme('dark')">🌙 深色</button>
          </div>
        </div>

        <div class="set-lbl">功能入口</div>
        <div class="set-grid">
          <button class="set-feature" @click="ElMessage.info('无障碍求职 · 功能建设中')">
            <span class="sf-ico">♿</span>
            <span class="sf-txt"><b>无障碍求职</b><i>为残障人士提供专属求职渠道</i></span>
          </button>
          <button class="set-feature" @click="openSupport">
            <span class="sf-ico">🎧</span>
            <span class="sf-txt"><b>我的客服</b><i>AI 智能客服在线解答疑难</i></span>
          </button>
          <button class="set-feature" @click="openAcct">
            <span class="sf-ico">🔒</span>
            <span class="sf-txt"><b>账号安全</b><i>修改登录邮箱与密码</i></span>
          </button>
          <button class="set-feature" @click="switchAccount">
            <span class="sf-ico">🔄</span>
            <span class="sf-txt"><b>切换账号</b><i>退出当前账号并跳转到登录页</i></span>
          </button>
          <button v-if="userStore.user?.role" class="set-feature danger" @click="deactivateAccount">
            <span class="sf-ico">🗑️</span>
            <span class="sf-txt"><b>注销账号</b><i>永久注销当前账号，注销后无法恢复</i></span>
          </button>
        </div>
      </div>
    </div>

    <!-- 账号安全弹窗（修改邮箱 / 密码） -->
    <div v-if="acctOpen" class="modal-mask" @click.self="closeAcct">
      <div class="modal" style="max-width:460px;">
        <div class="detail-head" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">账号安全</h3>
          <button class="ghost sm" @click="closeAcct">关闭</button>
        </div>
        <div class="set-lbl">修改邮箱</div>
        <div class="row" style="gap:8px;margin-bottom:16px;flex-wrap:wrap;">
          <input v-model.trim="acctOldEmail" type="email" placeholder="旧邮箱（当前登录邮箱，用于验证）" autocomplete="off" spellcheck="false" style="flex:1;min-width:120px;">
          <input v-model.trim="acctNewEmail" type="email" placeholder="新邮箱" autocomplete="off" spellcheck="false" style="flex:1;min-width:120px;">
          <button class="sm" @click="submitEmailChange">保存</button>
        </div>
        <div class="set-lbl">修改密码</div>
        <div class="row" style="gap:8px;flex-wrap:wrap;">
          <input v-model="acctOldPass" type="password" placeholder="当前密码" style="flex:1;min-width:120px;">
          <input v-model="acctNewPass" type="password" placeholder="新密码（6-64位）" style="flex:1;min-width:120px;">
          <input v-model="acctNewPassConfirm" type="password" placeholder="确认新密码" style="flex:1;min-width:120px;">
          <button class="sm" @click="submitPasswordChange">保存</button>
        </div>
      </div>
    </div>

    <!-- 我的客服：右侧抽屉 -->
    <div v-if="supportOpen" class="support-mask" @click.self="closeSupport"></div>
    <aside v-if="supportOpen" class="support-drawer on" role="dialog" aria-label="我的客服">
      <div class="support-head">
        <div class="support-head-info">
          <b>🎧 我的客服</b>
          <span class="support-sub">兼程 AI 智能客服 · 小程 · 在线</span>
        </div>
        <button type="button" class="ghost sm" @click="closeSupport" aria-label="关闭客服">✕</button>
      </div>
      <div ref="supportBodyEl" class="support-body">
        <div
          v-for="(m, i) in supportMessages"
          :key="i"
          class="msg"
          :class="m.role === 'me' ? 'me' : 'other'"
        >{{ m.content }}</div>
        <div v-if="supportTyping" class="msg other support-typing"><i></i><i></i><i></i></div>
      </div>
      <div class="support-foot">
        <textarea
          v-model="supportInput"
          rows="1"
          placeholder="输入你的问题，Enter 发送…"
          @keydown.enter.exact.prevent="supportSend(false)"
        ></textarea>
        <button type="button" @click="supportSend(false)" :disabled="supportBusy">发送</button>
      </div>
    </aside>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import ListView from './forum/ListView.vue'
import PostView from './forum/PostView.vue'
import MyPostsView from './forum/MyPostsView.vue'
import FavoritesView from './forum/FavoritesView.vue'
import ProfileView from './forum/ProfileView.vue'
import AppliesView from './forum/AppliesView.vue'
import SessionsView from './forum/SessionsView.vue'
import MarketView from './forum/MarketView.vue'
import MatchView from './forum/MatchView.vue'
import ChatView from './forum/ChatView.vue'
import TalentView from './forum/TalentView.vue'
import CworkbenchView from './forum/CworkbenchView.vue'
import CjobsView from './forum/CjobsView.vue'
import CcandidatesView from './forum/CcandidatesView.vue'
import CfavView from './forum/CfavView.vue'
import AfavView from './forum/AfavView.vue'
import CblacklistView from './forum/CblacklistView.vue'
import AusersView from './forum/AusersView.vue'
import AauditsView from './forum/AauditsView.vue'
import AforumView from './forum/AforumView.vue'
import AdashboardView from './forum/AdashboardView.vue'
import AperfView from './forum/AperfView.vue'
import StatsView from './forum/StatsView.vue'
import PostDetailModal from './forum/PostDetailModal.vue'
import PlaceholderView from './forum/PlaceholderView.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 主题 */
const themeMode = ref<'light' | 'dark'>(
  (document.documentElement.dataset.theme as 'light' | 'dark' | undefined) || 'light'
)
function setTheme(mode: 'light' | 'dark') {
  themeMode.value = mode
  document.documentElement.dataset.theme = mode
  try {
    localStorage.setItem('ai_theme', mode)
  } catch (e) {
    /* ignore */
  }
}

/** 角色与品牌描述 */
const role = computed<string>(() => userStore.role as string)
const brandSub = computed(() =>
  role.value === 'company' ? '企业直招 · 校园人才'
  : role.value === 'admin' ? '平台运营 · 内容审核'
  : '兼职 · 实习 · 求职'
)
const userDisplayName = computed(() => {
  const u = userStore.user
  const nm = u?.nickname || u?.companyName || u?.email || '我'
  return u ? nm : '未登录'
})
const userSubText = computed(() => {
  const u = userStore.user
  if (u) {
    const roleTxt = u.role === 'admin' ? '管理员' : u.role === 'company' ? '企业账号' : '求职者'
    return roleTxt + (u.email ? ' · ' + u.email : '')
  }
  if (userStore.guestRole === 'company') return '企业游客 · 浏览可用'
  if (userStore.guestRole === 'user') return '求职者游客 · 浏览可用'
  return '游客模式 · 浏览可用'
})
const userAvatarUrl = computed(() => userStore.user?.avatarUrl || '')
/** 头像底色：与原版一致，取用户 avatarColor 对应的主题变量 */
const userAvatarColor = computed(() => {
  const c = userStore.user?.avatarColor
  const allow = ['accent', 'green', 'orange', 'purple', 'cyan', 'pink']
  return c && allow.includes(c) ? `var(--${c})` : 'linear-gradient(135deg, var(--accent), var(--accent2))'
})
const avatarText = computed(() => {
  if (userStore.user) {
    return (userDisplayName.value || '游').trim().charAt(0).toUpperCase()
  }
  return '?'
})

/** 页面标题映射 */
const PAGE_TITLES: Record<string, string> = {
  list: '求职论坛 · 浏览讨论', post: '求职论坛 · 发布分享', mine: '求职论坛 · 我发布的',
  market: '岗位市场', applies: '投递记录', sessions: '面试记录', me: '我的简历',
  match: '匹配度分析',
  fav: '我的收藏', afav: '我的收藏', chat: '我的消息', stats: '成本看板',
  talent: '人才市场', cworkbench: '企业工作台',
  cjobs: '岗位管理', ccandidates: '候选人管理', cfav: '我的收藏', cblacklist: '黑名单管理',
  ausers: '用户管理', aaudits: '企业管理', aforum: '论坛管理', adashboard: '数据看板',
  aperf: '性能看板'
}

/** 当前视图状态 */
const currentView = ref<string>('market')
/** 子组件注册表：已迁移的用真组件，未迁移的用占位组件 */
const VUE_VIEWS: Record<string, any> = {
  list: ListView,
  post: PostView,
  mine: MyPostsView,
  fav: FavoritesView,
  afav: AfavView,
  me: ProfileView,
  applies: AppliesView,
  sessions: SessionsView,
  market: MarketView,
  match: MatchView,
  chat: ChatView,
  talent: TalentView,
  cworkbench: CworkbenchView,
  cjobs: CjobsView,
  ccandidates: CcandidatesView,
  cfav: CfavView,
  cblacklist: CblacklistView,
  ausers: AusersView,
  aaudits: AauditsView,
  aforum: AforumView,
  adashboard: AdashboardView,
  aperf: AperfView,
  stats: StatsView
}

const currentComp = computed<any>(() => {
  return VUE_VIEWS[currentView.value] || PlaceholderView
})
const pageTitle = computed(() => PAGE_TITLES[currentView.value] || '求职中心')

const navOpen = ref<Record<string, boolean>>({ forum: true, me: true, cme: true, admin: true })
const mobileNavOpen = ref(false)
const settingsOpen = ref(false)
const userMenuOpen = ref(false)
const activeViewRef = ref()

/** 帖子详情弹窗 */
const detailOpen = ref(false)
const detailPostId = ref<number | null>(null)
function openPostDetail(id: number) {
  detailOpen.value = false
  detailPostId.value = id
  requestAnimationFrame(() => {
    detailOpen.value = true
  })
}
function notifyDetailChanged() {
  const active = activeViewRef.value as any
  if (active && typeof active.refresh === 'function') active.refresh()
}

function toggleNav(key: string) {
  navOpen.value[key] = !navOpen.value[key]
}

let bootstrapped = false

function saveLastView(v: string) {
  try { sessionStorage.setItem('forum_view', v) } catch (e) { /* ignore */ }
}

/** 应用视图（不做权限校验，内部使用） */
function applyView(v: string) {
  currentView.value = v
  saveLastView(v)
  mobileNavOpen.value = false
  closeSettings()
  closeUserMenu()
}

/** 将当前视图同步到 URL 的 view 参数（保留其它参数，如 post/student 等） */
function syncViewToUrl(v: string) {
  if (route.query.view === v) return
  router.replace({ path: '/forum', query: { ...route.query, view: v } }).catch(() => {})
}

function switchView(v: string) {
  const companyOnly = ['talent', 'cworkbench', 'cjobs', 'ccandidates', 'cfav', 'cblacklist']
  const adminOnly = ['ausers', 'aaudits', 'aforum', 'afav', 'adashboard', 'aperf', 'stats']
  if (v === 'fav' && !userStore.token) { ElMessage.warning('请先登录后查看我的收藏'); return }
  if (v === 'match' && !userStore.token) { ElMessage.warning('请先登录后使用匹配度分析'); return }
  if (companyOnly.includes(v)) {
    if (!userStore.user || userStore.user.role !== 'company') {
      ElMessage.warning('仅企业账号可用')
      return
    }
  }
  if (adminOnly.includes(v)) {
    if (!userStore.user || userStore.user.role !== 'admin') {
      ElMessage.warning('仅管理员可用')
      return
    }
  }
  applyView(v)
  syncViewToUrl(v)
}

/**
 * 启动/刷新时的视图恢复：
 * - 未登录：默认岗位市场页面；
 * - 已登录：停留在刷新前所在页面（无记录时按 URL 参数或默认岗位市场）。
 */
async function restoreLastView() {
  userStore.loadFromStorage()
  if (!userStore.token) {
    userStore.user = null
    applyView('market')
    syncViewToUrl('market')
    bootstrapped = true
    return
  }
  await userStore.fetchMe()
  // token 失效时拦截器已清理 sessionStorage，这里同步清理并回岗位市场
  let alive = ''
  try { alive = sessionStorage.getItem('ai_token') || '' } catch (e) { /* ignore */ }
  if (!alive) {
    userStore.setToken('')
    userStore.user = null
    applyView('market')
    syncViewToUrl('market')
    bootstrapped = true
    return
  }
  let v: string | null = null
  try { v = sessionStorage.getItem('forum_view') } catch (e) { /* ignore */ }
  if (!v || !PAGE_TITLES[v]) {
    const q = route.query.view
    v = typeof q === 'string' && q && PAGE_TITLES[q] ? q : 'market'
  }
  const role = userStore.user?.role
  const adminOnly = ['ausers', 'aaudits', 'aforum', 'afav', 'adashboard', 'aperf', 'stats']
  const companyOnly = ['talent', 'cworkbench', 'cjobs', 'ccandidates', 'cfav', 'cblacklist']
  // 上次停留在当前账号无权访问的页面（如管理员看性能看板后切换成求职者）：回到岗位市场
  if ((adminOnly.includes(v) && role !== 'admin') || (companyOnly.includes(v) && role !== 'company')) {
    v = 'market'
  }
  applyView(v)
  syncViewToUrl(v)
  bootstrapped = true
}

function goInterview() {
  if (!userStore.token) {
    ElMessage.warning('请先登录后进入模拟面试')
    router.push('/login')
    return
  }
  router.push({ name: 'room', params: { token: 'demo' } })
}

function goMe(sec: string) {
  closeUserMenu()
  switchView('me')
}

function toggleUserMenu() {
  userMenuOpen.value = !userMenuOpen.value
}
function closeUserMenu() {
  userMenuOpen.value = false
}

function openSettings() {
  settingsOpen.value = true
  closeUserMenu()
}
function closeSettings() {
  settingsOpen.value = false
}

/** 账号安全：修改邮箱 / 密码 */
const acctOpen = ref(false)
const acctOldEmail = ref('')
const acctNewEmail = ref('')
const acctOldPass = ref('')
const acctNewPass = ref('')
const acctNewPassConfirm = ref('')
function openAcct() {
  if (!userStore.token) {
    ElMessage.warning('请先登录后使用账号安全')
    return
  }
  closeSettings()
  acctOldEmail.value = ''
  acctNewEmail.value = ''
  acctOldPass.value = ''
  acctNewPass.value = ''
  acctNewPassConfirm.value = ''
  acctOpen.value = true
}
function closeAcct() {
  acctOpen.value = false
}
function normEmail(v: string) {
  return (v || '')
    .replace(/[＠]/g, '@')
    .replace(/[．。]/g, '.')
    .replace(/[Ａ-Ｚ]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0))
    .replace(/[ａ-ｚ]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0))
    .replace(/[０-９]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0))
    .trim()
}
async function submitEmailChange() {
  const oldEmail = normEmail(acctOldEmail.value)
  const newEmail = normEmail(acctNewEmail.value)
  if (!oldEmail) {
    ElMessage.warning('请输入当前登录邮箱（旧邮箱）')
    return
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(oldEmail)) {
    ElMessage.warning('旧邮箱格式不正确（应形如 user@mail.com），请检查输入')
    return
  }
  if (!newEmail) {
    ElMessage.warning('请输入新邮箱')
    return
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(newEmail)) {
    ElMessage.warning('新邮箱格式不正确（应形如 user@mail.com），请检查输入')
    return
  }
  try {
    const u = await http.post('/auth/email', { oldEmail, newEmail })
    if (u) userStore.user = { ...(userStore.user || {}), ...(u as any) }
    closeAcct()
    ElMessage.success('邮箱修改成功')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function submitPasswordChange() {
  const oldPassword = acctOldPass.value || ''
  const newPassword = acctNewPass.value || ''
  const confirmPassword = acctNewPassConfirm.value || ''
  if (!oldPassword) {
    ElMessage.warning('请输入当前密码')
    return
  }
  if (newPassword.length < 6 || newPassword.length > 64) {
    ElMessage.warning('新密码长度需在 6-64 之间')
    return
  }
  if (newPassword !== confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  try {
    await http.post('/auth/password', { oldPassword, newPassword })
    closeAcct()
    ElMessage.success('密码修改成功，请使用新密码重新登录')
    switchAccount()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

function switchAccount() {
  userStore.logout()
  router.push('/login')
}
async function deactivateAccount() {
  try {
    await ElMessageBox.confirm('确定要注销当前账号吗？账号将无法再登录，该操作不可恢复。', '注销账号', {
      confirmButtonText: '确定注销',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  if (!userStore.token) {
    ElMessage.warning('当前未登录，无需注销')
    return
  }
  try {
    await http.post('/auth/deactivate')
    userStore.logout()
    ElMessage.success('账号已注销，感谢使用')
    setTimeout(() => router.push('/login'), 800)
  } catch (e: any) {
    ElMessage.error('注销失败：' + (e.message || e))
  }
}
async function doLogout() {
  closeUserMenu()
  userStore.logout()
  sessionStorage.removeItem('forum_guest_role')
  localStorage.removeItem('forum_guest_cities')
  ElMessage.success('已退出登录')
  router.push('/login')
}

/** 客服抽屉 */
const supportOpen = ref(false)
let supportAbort: AbortController | null = null
const supportMessages = ref<{ role: string; content: string }[]>([])
const supportInput = ref('')
const supportBusy = ref(false)
const supportTyping = ref(false)
const supportBodyEl = ref<HTMLElement | null>(null)
function scrollSupportBody() {
  requestAnimationFrame(() => {
    if (supportBodyEl.value) supportBodyEl.value.scrollTop = supportBodyEl.value.scrollHeight
  })
}
function openSupport() {
  closeSettings()
  supportOpen.value = true
  if (!supportBusy.value && !supportMessages.value.length) {
    supportSend(true)
  }
}
function closeSupport() {
  supportOpen.value = false
  if (supportAbort) supportAbort.abort()
}
async function supportSend(greeting: boolean) {
  if (supportBusy.value) return
  const text = supportInput.value.trim()
  if (!greeting && !text) return
  if (text) {
    supportMessages.value.push({ role: 'me', content: text })
    supportInput.value = ''
  }
  supportBusy.value = true
  supportTyping.value = true
  scrollSupportBody()
  const history = supportMessages.value.map((m) => ({
    role: m.role === 'me' ? 'user' : 'assistant',
    content: m.content
  }))
  try {
    const token = sessionStorage.getItem('ai_token') || ''
    supportAbort = new AbortController()
    const resp = await fetch('/api/support/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
      body: JSON.stringify({ messages: history }),
      signal: supportAbort.signal
    })
    if (!resp.ok || !resp.body) {
      const j = await resp.json().catch(() => ({}))
      throw new Error(j?.message || resp.statusText)
    }
    supportMessages.value.push({ role: 'other', content: '' })
    supportTyping.value = false
    scrollSupportBody()
    const reply = supportMessages.value[supportMessages.value.length - 1]
    const reader = resp.body.getReader()
    const dec = new TextDecoder('utf-8')
    let buf = ''
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buf += dec.decode(value, { stream: true })
      let idx
      while ((idx = buf.indexOf('\n\n')) >= 0) {
        const block = buf.slice(0, idx)
        buf = buf.slice(idx + 2)
        let evName = 'message'
        const dataLines: string[] = []
        block.split('\n').forEach((line) => {
          if (line.startsWith('event:')) evName = line.slice(6).trim()
          else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
        })
        if (!dataLines.length) continue
        let data
        try {
          data = JSON.parse(dataLines.join('\n'))
        } catch (e) {
          continue
        }
        if (evName === 'delta' && data && typeof data.d === 'string') {
          reply.content += data.d
          scrollSupportBody()
        } else if (evName === 'error' && data && data.message) {
          throw new Error(data.message)
        }
      }
    }
    if (!reply.content.trim()) {
      reply.content = greeting
        ? '你好呀，我是兼程 AI 智能客服，有什么可以帮你的吗？'
        : '已经收到你的消息，稍后我为你详细解答～'
    }
  } catch (e: any) {
    supportMessages.value.push({
      role: 'other',
      content: greeting
        ? '你好，我是兼程 AI 智能客服。当前网络或客服服务暂未就绪，请稍后再试。'
        : '⚠️ 客服连接失败：' + (e.message || '请稍后重试')
    })
  } finally {
    supportBusy.value = false
    supportTyping.value = false
    scrollSupportBody()
  }
}

/** 启动时同步登录态 */
onMounted(() => {
  restoreLastView()
})

/** 路由 query.view 同步（如 ListView 中「去发第一条」、跨视图跳转）；初始加载交由 restoreLastView 处理 */
watch(
  () => [route.query.view, route.query.nav],
  ([v]) => {
    if (!bootstrapped) return
    if (v && typeof v === 'string') switchView(v)
  }
)

/** 路由 query.post 同步（如聊天中的帖子跳转） */
watch(
  () => route.query.post,
  (v) => {
    if (v && typeof v === 'string' && Number.isFinite(Number(v))) {
      const id = Number(v)
      requestAnimationFrame(() => openPostDetail(id))
    }
  },
  { immediate: true }
)
</script>

<style scoped>
.app-shell {
  display: grid;
  grid-template-columns: 236px 1fr;
  min-height: 100vh;
  background: var(--bg);
  color: var(--text);
}
@media (max-width: 860px) {
  .app-shell {
    grid-template-columns: 1fr;
  }
}
.side {
  position: sticky;
  top: 0;
  height: 100vh;
  background: var(--panel);
  border-right: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.mobile-menu-btn {
  display: none;
  width: 36px;
  height: 36px;
  border: 1px solid var(--line);
  border-radius: 9px;
  background: var(--panel);
  color: var(--text);
  font-size: 18px;
  line-height: 1;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  flex: none;
}
.mobile-nav-mask {
  display: none;
}
@media (max-width: 860px) {
  .side {
    display: flex;
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    width: min(260px, 82vw);
    z-index: 60;
    transform: translateX(-100%);
    transition: transform 0.2s ease;
    box-shadow: none;
  }
  .side.mobile-open {
    transform: translateX(0);
    box-shadow: 2px 0 18px rgba(0, 0, 0, 0.28);
  }
  .mobile-menu-btn {
    display: inline-flex;
  }
  .mobile-nav-mask {
    display: block;
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.45);
    z-index: 55;
  }
}
.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 18px 16px 16px;
  border-bottom: 1px solid var(--line);
}
.brand-logo {
  width: 40px;
  height: 40px;
  border-radius: 13px;
  flex: none;
  position: relative;
  overflow: hidden;
  background: linear-gradient(140deg, #1d5ff2, #0ea5e9);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 3px 10px rgba(29, 95, 242, 0.28), inset 0 1px 0 rgba(255, 255, 255, 0.22);
}
.brand-logo svg {
  width: 23px;
  height: 23px;
  position: relative;
  z-index: 1;
}
.brand-name {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.brand-name .bn-title {
  display: flex;
  align-items: baseline;
  gap: 5px;
  font-size: 15px;
  font-weight: 800;
  color: var(--text);
  line-height: 1.2;
}
.brand-name .bn-title em {
  font-style: normal;
  color: var(--accent);
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
}
.brand-name .bn-body {
  font-size: 10.5px;
  color: var(--muted);
  font-weight: 500;
  letter-spacing: 0.04em;
}
.brand-name .bn-sub {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  background: var(--panel2);
  border: 1px solid var(--line);
  color: var(--accent);
  font-size: 10.5px;
  font-weight: 600;
  line-height: 1;
  padding: 4px 8px;
  border-radius: 999px;
}
.brand-name .bn-sub::before {
  content: '';
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--ok);
  flex: none;
}
.side-nav {
  flex: 1;
  overflow: auto;
  padding: 10px;
  display: grid;
  gap: 2px;
  align-content: start;
}
.nav-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--text);
  cursor: pointer;
  user-select: none;
  transition: background 0.15s, color 0.15s;
}
.nav-item:hover {
  background: var(--panel2);
}
.nav-item.on {
  background: linear-gradient(135deg, var(--accent), var(--accent2));
  color: #fff;
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(47, 124, 246, 0.25);
}
.nav-item .nav-ico {
  font-size: 15px;
  width: 20px;
  text-align: center;
  flex: none;
}
.nav-group {
  display: grid;
  gap: 2px;
}
.nav-parent {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
  user-select: none;
  transition: background 0.15s;
}
.nav-parent:hover {
  background: var(--panel2);
}
.nav-caret {
  margin-left: auto;
  flex: none;
  width: 8px;
  height: 8px;
  border-right: 1.6px solid currentColor;
  border-bottom: 1.6px solid currentColor;
  transform: rotate(45deg);
  transition: transform 0.2s;
  opacity: 0.6;
}
.nav-group.open .nav-caret {
  transform: rotate(-135deg);
}
.nav-sub {
  display: none;
  padding: 2px 0 4px 28px;
}
.nav-group.open .nav-sub {
  display: grid;
  gap: 2px;
}
.nav-sub-item {
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--muted);
  cursor: pointer;
  transition: all 0.15s;
  user-select: none;
}
.nav-sub-item:hover {
  color: var(--accent);
  background: var(--panel2);
}
.nav-sub-item.on {
  color: var(--accent);
  font-weight: 600;
  background: rgba(47, 124, 246, 0.08);
}
.side-foot {
  padding: 12px 14px;
  border-top: 1px solid var(--line);
}
.set-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 9px 12px;
  border-radius: 8px;
  border: 1px solid var(--line);
  background: var(--panel);
  color: var(--text);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s;
}
.set-btn:hover {
  color: var(--accent);
  border-color: var(--accent);
}
.set-btn svg {
  width: 16px;
  height: 16px;
  flex: none;
}
.main-col {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 24px;
  border-bottom: 1px solid var(--line);
  background: var(--topbar-bg);
  position: sticky;
  top: 0;
  z-index: 20;
  backdrop-filter: blur(8px);
}
@media (max-width: 860px) {
  .topbar {
    padding: 10px 16px;
  }
}
.topbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.topbar-title {
  font-size: 15px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.topbar-user {
  display: flex;
  align-items: center;
  gap: 10px;
}
.bell {
  position: relative;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  border: 1px solid var(--line);
  background: var(--panel);
  color: var(--muted);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.15s;
  flex: none;
  padding: 0;
}
.bell:hover {
  color: var(--accent);
  border-color: var(--accent);
}
.bell svg {
  width: 18px;
  height: 18px;
}
.avatar-wrap {
  position: relative;
}
.avatar-btn {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  padding: 0;
  flex: none;
  border: 1px solid var(--line);
  overflow: hidden;
  background: none;
  cursor: pointer;
}
.avatar-text {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  font-weight: 700;
  color: #fff;
  font-size: 15px;
  background: var(--uaccent, linear-gradient(135deg, var(--accent), var(--accent2)));
}
.avatar-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.user-menu {
  position: absolute;
  right: 0;
  top: calc(100% + 8px);
  width: 210px;
  z-index: 30;
  background: var(--panel);
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow: 0 6px 24px rgba(31, 42, 61, 0.12);
  overflow: hidden;
}
.um-head {
  padding: 12px 14px;
  border-bottom: 1px solid var(--line);
  display: grid;
  gap: 2px;
}
.um-item {
  display: block;
  width: 100%;
  text-align: left;
  padding: 10px 14px;
  font-size: 13px;
  background: none;
  border: none;
  color: var(--text);
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}
.um-item:hover {
  background: var(--panel2);
  color: var(--accent);
}
.um-item.danger {
  color: var(--danger);
}
.um-item.danger:hover {
  background: rgba(229, 72, 77, 0.12);
  color: var(--danger);
}
.wrap {
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  padding: 20px 20px 40px;
  min-width: 0;
}
@media (max-width: 860px) {
  .wrap {
    padding: 14px 14px 40px;
  }
}
</style>