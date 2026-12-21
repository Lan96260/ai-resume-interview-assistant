<template>
  <div class="chat-layout" :class="{ 'sys-only': !isAdmin && chatTab === 'sys' }">
    <div class="card" style="padding:14px;">
      <div class="row" style="gap:4px;margin-left:auto;margin-bottom:8px;">
        <span v-if="!isAdmin" class="pill" :class="{ active: chatTab === 'conv' }" @click="setTab('conv')">会话</span>
        <span v-if="isAdmin" class="pill" :class="{ active: chatTab === 'official' }" @click="setTab('official')">会话</span>
        <span v-if="!isAdmin" class="pill" :class="{ active: chatTab === 'sys' }" @click="setTab('sys')">系统</span>
      </div>
      <input
        v-model.trim="chatKw"
        type="text"
        placeholder="🔍 搜索"
        style="width:100%;padding:7px 10px;margin-bottom:8px;"
        @keyup.enter="chatSearch()"
      >
      <div v-if="chatTab === 'conv' && !isAdmin">
        <div class="chat-side-list">
          <div
            class="conv-item official is-admin"
            :class="{ on: adminConv && officialId === adminConv.id }"
            @click="openAdminConv"
          >
            <span class="logo admin-logo">🛡</span>
            <div class="der">
              <div class="row" style="justify-content:space-between;align-items:center;gap:6px;">
                <span class="nm">系统管理员</span>
                <span class="sub" style="flex:none;margin-left:auto;">{{ adminConv && adminConv.updatedAt ? fmtTime(adminConv.updatedAt) : '官方会话' }}</span>
                <span v-if="adminConv && adminConv.unread" class="unread">{{ adminConv.unread }}</span>
              </div>
            </div>
          </div>
          <div
            v-for="c in convList"
            :key="c.id"
            class="conv-item"
            :class="{ on: convId === c.id }"
            @click="openConv(c.id)"
          >
            <span class="logo" :style="{ background: 'var(--' + (c.logoColor || 'accent') + ')' }">{{ logoText(c.studentName || c.companyName || '会话') }}</span>
            <div class="der">
              <div class="row" style="justify-content:space-between;align-items:center;gap:6px;">
                <span class="nm">{{ c.studentName || c.companyName || '会话' }}</span>
                <span class="sub" style="flex:none;">{{ fmtTime(c.updatedAt) }}</span>
                <span v-if="c.unread" class="unread">{{ c.unread }}</span>
              </div>
            </div>
          </div>
        </div>
        <div v-if="!convList.length && !adminConv" class="empty"><span>暂无会话</span></div>
      </div>
      <div v-else-if="chatTab === 'official' || isAdmin">
        <div class="chat-side-list">
          <div
            v-for="c in officialList"
            :key="c.id"
            class="conv-item"
            :class="{ on: officialId === c.id, official: !isAdmin }"
            @click="openOfficial(c.id)"
          >
            <span class="logo" :style="{ background: 'var(--' + (c.avatarColor || 'green') + ')' }">{{ logoText(officialName(c)) }}</span>
            <div class="der">
              <div class="row" style="justify-content:space-between;align-items:center;gap:6px;">
                <span class="nm">{{ isAdmin ? '' : '🛡 ' }}{{ officialName(c) }}</span>
                <span class="sub" style="flex:none;">{{ fmtTime(c.updatedAt) }}</span>
                <span v-if="c.unread" class="unread">{{ c.unread }}</span>
              </div>
            </div>
          </div>
        </div>
        <div v-if="!officialList.length" class="empty"><span>暂无官方会话</span></div>
      </div>
      <div v-else>
        <div class="chat-side-list" style="gap:14px;">
          <div v-for="g in sysGroups" :key="g.key" class="sys-group">
            <div class="sys-group-date">{{ g.key }}</div>
            <div v-for="m in g.items" :key="m.id" class="sys-msg">
              <span v-if="!m.read" class="sys-msg-dot"></span>
              <span class="sys-msg-tag">📢 系统消息</span>
              <div class="sys-msg-body">{{ m.content || '' }}</div>
              <button v-if="m.linkType && m.linkId" class="ghost sm" @click.stop="sysJumpTo(m.linkType, m.linkId)">查看详情 →</button>
              <span class="sys-msg-time">{{ sysClock(m.createdAt) }}</span>
            </div>
          </div>
        </div>
        <div v-if="!sysList.length" class="empty"><span>暂无系统消息</span></div>
        <div v-if="sysHasMore" style="text-align:center;margin-top:10px;">
          <button class="ghost sm" @click="sysMore()">加载更多</button>
        </div>
      </div>
    </div>

    <div v-if="!(chatTab === 'sys' && !isAdmin)" class="chat-main">
      <div class="chat-head">
        <span id="mk-chat-title">{{ chatTitle }}</span>
        <span v-if="chatOfficial" class="st-tag" style="background:rgba(16,163,127,.12);color:var(--ok);">🛡 官方</span>
        <span style="font-size:11px;color:var(--muted);">{{ chatMeta }}</span>
      </div>
      <div ref="chatBodyEl" class="chat-body" v-html="chatHtml"></div>
      <div class="chat-input">
        <input v-model.trim="inputText" type="text" placeholder="输入消息，Enter 发送" @keyup.enter="sendText()">
        <input ref="fileEl" type="file" class="hidden" style="display:none;" @change="upload($event)">
        <button class="ghost sm" @click="pickFile">📎 附件</button>
        <button class="sm" @click="sendText">发送</button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { openMarketJob } from '@/utils/jobNav'
import { useUserStore } from '@/stores/user'
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const chatTab = ref<'conv' | 'official' | 'sys'>(userStore.role === 'admin' ? 'official' : 'conv')
const chatKw = ref('')
const convList = ref<any[]>([])
const officialList = ref<any[]>([])
const sysList = ref<any[]>([])
const convId = ref<number | null>(null)
const officialId = ref<number | null>(null)
let officialLoaded = false
let sysLoaded = false

const sysPage = ref(1)
const sysTotal = ref(0)
const sysHasMore = ref(false)

const chatTitle = ref('选择一个会话')
const chatMeta = ref('')
const chatOfficial = ref(false)
const chatHtml = ref('<div class="empty"><span>💬 从左侧选择会话开始沟通</span></div>')
const chatBodyEl = ref<HTMLElement | null>(null)
const inputText = ref('')
const fileEl = ref<HTMLInputElement | null>(null)

let pollTimer: ReturnType<typeof setInterval> | null = null
const jobCardCache: Record<number, any | null> = {}

const isAdmin = computed(() => userStore.role === 'admin')
// 求职者/企业端：管理员会话并入「会话」栏（与官方会话共用同一个后端口）
const adminConv = computed(
  () => officialList.value.find((x) => x.id === officialId.value) || officialList.value[0] || null
)
// 系统消息：按日期分组，消息多时也能保持清晰的阅读节奏
const sysGroups = computed(() => {
  const list = [...sysList.value].sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)))
  const out: { key: string; items: any[] }[] = []
  let last = ''
  for (const m of list) {
    const k = sysDayKey(m.createdAt)
    if (k !== last) {
      out.push({ key: k, items: [] })
      last = k
    }
    out[out.length - 1].items.push(m)
  }
  return out
})

function logoText(txt: string) {
  return esc((txt || '').trim() || '企').charAt(0)
}
function officialName(c: any) {
  if (isAdmin.value) return c.companyName || c.userName || '用户'
  return '官方 · 系统客服'
}
// 系统消息仅展示时分；同一天的消息按分组编排
function sysClock(t?: string) {
  if (!t) return ''
  return t.replace('T', ' ').substring(11, 16)
}
function sysDayKey(t?: string) {
  const d = new Date(t || '')
  if (isNaN(d.getTime())) return '历史消息'
  const now = new Date()
  const a = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const b = new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime()
  const diff = Math.round((a - b) / 86400000)
  if (diff <= 0) return '今天'
  if (diff === 1) return '昨天'
  if (diff < 7) return ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()]
  return d.getMonth() + 1 + '月' + d.getDate() + '日'
}

function setTab(tab: 'conv' | 'official' | 'sys') {
  // 与原版一致：管理员的「会话」栏即官方会话列表（管理端无「系统」栏）
  chatTab.value = tab
  if (isAdmin.value && !officialLoaded) loadOfficial()
  if (tab === 'official' && !officialLoaded) loadOfficial()
  if (tab === 'sys' && !sysLoaded) loadSys()
}
function chatSearch() {
  loadConvs()
  loadOfficial()
}

async function loadConvs() {
  if (!userStore.token) return
  try {
    const kw = chatKw.value
    const list = await http.get('/market/chat/conversations' + (kw ? '?keyword=' + encodeURIComponent(kw) : ''))
    convList.value = list || []
  } catch (e) {
    /* 静默失败，等待下次轮询 */
  }
}
async function loadOfficial() {
  if (!userStore.token) return
  officialLoaded = true
  try {
    officialList.value = (await http.get('/market/notice/official/conversations')) || []
  } catch (e) {
    /* ignore */
  }
}
async function loadSys() {
  if (!userStore.token) return
  sysLoaded = true
  try {
    const d = await http.get('/market/notice/system-messages?page=1&size=20')
    sysList.value = d.records || []
    sysTotal.value = d.total || 0
    sysPage.value = 1
    sysHasMore.value = sysList.value.length > 0 && sysList.value.length < sysTotal.value
    try {
      const su = (await http.get('/market/notice/system-unread')) as any
      if (su > 0) {
        await http.post('/market/notice/system-mark-read')
        sysList.value.forEach((m) => (m.read = true))
      }
    } catch (e) {
      /* ignore */
    }
  } catch (e) {
    /* ignore */
  }
}
async function sysMore() {
  if (!userStore.token) return
  try {
    const next = sysPage.value + 1
    const d = await http.get('/market/notice/system-messages?page=' + next + '&size=20')
    const recs: any[] = d.records || []
    if (!recs.length) {
      sysHasMore.value = false
      return
    }
    sysList.value = sysList.value.concat(recs)
    sysTotal.value = d.total || sysTotal.value
    sysPage.value = next
    sysHasMore.value = sysList.value.length < sysTotal.value
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

function renderChatBody(html: string) {
  chatHtml.value = html || '<div class="empty"><span>暂无消息，发个招呼吧</span></div>'
  nextTick(() => {
    if (chatBodyEl.value) chatBodyEl.value.scrollTop = chatBodyEl.value.scrollHeight
  })
}
function appendMsg(m: any) {
  const body = chatBodyEl.value
  if (body) {
    if (body.querySelector('.empty')) chatHtml.value = ''
    chatHtml.value += mkMsgView(m)
    nextTick(() => {
      if (chatBodyEl.value) chatBodyEl.value.scrollTop = chatBodyEl.value.scrollHeight
    })
  }
}

function mkMsgView(m: any) {
  let inner: string
  if (m.type === 'image') {
    inner = `<img src="${esc(m.url)}" alt="图片" style="max-width:220px;border-radius:8px;cursor:pointer;" onclick="window.open('${esc(m.url)}','_blank')">`
  } else if (m.type === 'file') {
    inner = `<a href="${esc(m.url)}" target="_blank" rel="noopener">📎 ${esc(m.fileName || '文件')}</a>`
  } else if (m.type === 'job_card' || m.type === 'card') {
    inner = mkJobCardMsg(m)
  } else {
    inner = esc(m.content || '')
  }
  const who = m.mine ? '我' : (m.senderRole === 'company' ? '企业' : '求职者')
  return `<div class="msg ${m.mine ? 'me' : 'other'}"><div class="who">${who} · ${fmtTime(m.createdAt)}</div>${inner}</div>`
}
function mkOfficialMsgView(m: any) {
  const who = m.mine ? '我' : '官方客服'
  const icon = m.mine ? '' : '🛡 '
  return `<div class="msg ${m.mine ? 'me' : 'other official'}"><div class="who">${icon}${who} · ${fmtTime(m.createdAt)}</div>${esc(m.content || '')}</div>`
}
async function loadJobCard(jid: number) {
  if (jid == null || jobCardCache[jid] !== undefined) return
  jobCardCache[jid] = null
  try {
    jobCardCache[jid] = (await http.get('/market/jobs/' + jid)) || null
  } catch (e) {
    /* 请求失败保留缓存为 null，避免无限重试 */
  }
  if (convId.value) pollMessages()
}
function mkJobCardMsg(m: any) {
  let job: any = null
  let isPayload = false
  try {
    const p = JSON.parse(m.content || '{}')
    if (p && p.job) {
      job = p.job
      isPayload = true
    }
  } catch (e) {
    /* content 为纯文本 */
  }
  const jid = (job && job.id) || m.jobId
  if (!job && jid != null) job = jobCardCache[jid] === undefined ? null : jobCardCache[jid]
  if (jid != null && jobCardCache[jid] === undefined) loadJobCard(jid)
  const title = '💼 岗位邀请：' + (job ? (job.title || '岗位详情') : '岗位详情')
  const t2 = job ? ([job.companyName, job.salaryText, job.city].filter(Boolean).join(' · ') || '点击查看岗位详情') : '点击查看岗位详情'
  const desc = isPayload ? (m.text || '企业向您发出了岗位邀请，点击卡片查看岗位详情') : (m.content || '企业向您发出了岗位邀请，点击卡片查看岗位详情')
  const logo = job ? (job.companyName || job.logoText || '岗位') : '岗位'
  return `<div class="job-card" style="cursor:pointer;" onclick="window.__mkSysJumpTo('job',${jid})">
    <div class="top">
      <span class="logo" style="background:var(--${job && job.logoColor ? job.logoColor : 'accent'});">${logoText(logo)}</span>
      <div style="flex:1;min-width:0;">
        <div style="font-size:13px;font-weight:600;">${esc(title)}</div>
        <div class="t2">${esc(t2)}</div>
      </div>
    </div>
    <div style="font-size:12px;color:var(--muted);margin-top:6px;">${esc(desc)}</div>
    <div class="foot"><span class="st-tag" style="background:rgba(16,163,127,.12);color:var(--ok);">点击查看岗位 →</span></div>
  </div>`
}

/** 供 v-html 中的岗位卡片跳转使用 */
;(window as any).__mkSysJumpTo = (linkType: string, linkId: number) => {
  sysJumpTo(linkType, linkId)
}

function sysJumpTo(linkType: string, linkId: number) {
  if (linkType === 'job' && linkId) {
    openMarketJob(router, linkId)
  } else if (linkType === 'post' && linkId) {
    router.push('/forum?view=list&post=' + linkId)
  } else {
    ElMessage.warning('暂不支持跳转的链接类型')
  }
}

async function openConv(id: number) {
  if (!userStore.token) return
  convId.value = id
  officialId.value = null
  chatOfficial.value = false
  const c = convList.value.find((x) => x.id === id)
  chatTitle.value = c ? (c.studentName || c.companyName || '会话') : '会话'
  const meta = c
    ? (c.studentName ? ((c.school || '') + (c.major ? ' · ' + c.major : '')).trim() : (c.jobTitle ? '岗位：' + c.jobTitle : ''))
    : ''
  chatMeta.value = meta
  try {
    const msgs = await http.get('/market/chat/conversations/' + id + '/messages')
    renderChatBody(msgs.map(mkMsgView).join(''))
    const cur = convList.value.find((x) => x.id === id)
    if (cur) cur.unread = 0
    loadConvs()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function openOfficial(id: number) {
  if (!userStore.token) return
  officialId.value = id
  convId.value = null
  chatOfficial.value = true
  chatTitle.value = '🛡 官方 · 系统客服'
  chatMeta.value = '官方会话'
  try {
    const msgs = await http.get('/market/notice/official/conversations/' + id + '/messages')
    renderChatBody(msgs.map(mkOfficialMsgView).join(''))
    loadOfficial()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function openAdminConv() {
  if (!userStore.token) return
  if (chatTab.value !== 'conv') setTab('conv')
  try {
    const r = await http.post('/market/notice/official/self')
    const cid = r && (r as any).conversationId
    if (!cid) {
      ElMessage.warning('暂无法建立官方会话')
      return
    }
    if (!officialLoaded) await loadOfficial()
    await openOfficial(cid)
    loadConvs()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

async function pollMessages() {
  if (convId.value) {
    try {
      const msgs = await http.get('/market/chat/conversations/' + convId.value + '/messages')
      const body = chatBodyEl.value
      if (!body) return
      const wasBottom = body.scrollHeight - body.scrollTop - body.clientHeight < 80
      chatHtml.value = msgs.length ? msgs.map(mkMsgView).join('') : '<div class="empty"><span>暂无消息</span></div>'
      if (wasBottom) {
        nextTick(() => {
          if (chatBodyEl.value) chatBodyEl.value.scrollTop = chatBodyEl.value.scrollHeight
        })
      }
    } catch (e) {
      /* ignore */
    }
  } else if (officialId.value) {
    try {
      const msgs = await http.get('/market/notice/official/conversations/' + officialId.value + '/messages')
      const body = chatBodyEl.value
      if (!body) return
      const wasBottom = body.scrollHeight - body.scrollTop - body.clientHeight < 80
      chatHtml.value = msgs.map(mkOfficialMsgView).join('')
      if (wasBottom) {
        nextTick(() => {
          if (chatBodyEl.value) chatBodyEl.value.scrollTop = chatBodyEl.value.scrollHeight
        })
      }
    } catch (e) {
      /* ignore */
    }
  }
}

async function sendText() {
  if (!userStore.token) return
  const t = inputText.value.trim()
  if (!t) return
  if (!convId.value && !officialId.value) {
    ElMessage.warning('请先选择一个会话')
    return
  }
  inputText.value = ''
  try {
    if (officialId.value) {
      const m = await http.post('/market/notice/official/conversations/' + officialId.value + '/messages?content=' + encodeURIComponent(t))
      appendMsg({ ...m, senderRole: (m as any).senderRole || 'user' })
      loadOfficial()
    } else {
      const m = await http.post('/market/chat/conversations/' + convId.value + '/messages?content=' + encodeURIComponent(t))
      appendMsg(m)
      loadConvs()
    }
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function pickFile() {
  if (!convId.value) {
    ElMessage.warning('官方会话暂不支持发送附件，请使用文本消息')
    return
  }
  fileEl.value?.click()
}
async function upload(ev: Event) {
  if (!userStore.token || !convId.value) return
  const input = ev.target as HTMLInputElement
  const file = input.files && input.files[0]
  input.value = ''
  if (!file) return
  const fd = new FormData()
  fd.append('file', file)
  try {
    const m = await http.post('/market/chat/conversations/' + convId.value + '/upload', fd)
    appendMsg(m)
    loadConvs()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

onMounted(async () => {
  if (userStore.token) {
    await Promise.all([loadConvs(), loadOfficial(), loadSys()])
    // 求职者/企业端默认「会话」栏（含置顶的系统管理员会话）；管理员默认「会话」栏即官方会话列表
    pollTimer = setInterval(() => {
      loadConvs()
      loadOfficial()
      pollMessages()
    }, 6000)
  }
})
onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
  pollTimer = null
  delete (window as any).__mkSysJumpTo
})

/** 从岗位详情/候选人管理/用户管理跳转：自动打开对应会话 */
watch(
  () => [route.query.company, route.query.student, route.query.official],
  async ([company, student, official], old) => {
    if (official != null) {
      // 管理员用户管理 → 官方会话
      if (chatTab.value !== 'official') {
        setTab('official')
        if (!officialLoaded) await loadOfficial()
      }
      const c = officialList.value.find((x) => String(x.id) === String(official))
      if (c) {
        await openOfficial(c.id)
      }
      return
    }
    const target = company != null ? { key: 'companyId', v: String(company) } : student != null ? { key: 'studentId', v: String(student) } : null
    if (!target) return
    if (chatTab.value !== 'conv') setTab('conv')
    const op = (list: any[]) => list.find((x) => String(x[target.key]) === target.v)
    if (convList.value.length) {
      const c = op(convList.value)
      if (c) {
        await openConv(c.id)
        return
      }
    }
    // 会话列表未就绪时稍后重试
    const t = setTimeout(async () => {
      await loadConvs()
      const c = op(convList.value)
      if (c) openConv(c.id)
      clearTimeout(t)
    }, 500)
  },
  { immediate: true }
)

defineExpose({
  refresh: () => {
    if (userStore.token) {
      loadConvs()
      loadOfficial()
      loadSys()
    }
  }
})
</script>