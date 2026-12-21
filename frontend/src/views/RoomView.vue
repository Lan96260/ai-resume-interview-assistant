<template>
  <div class="app-shell-single">
    <div class="room-top">
      <h1>AI 简历面试助手 · <em>语音虚拟面试间</em></h1>
      <div class="row">
        <button class="ghost sm" @click="goForum">← 返回讨论区</button>
        <button class="ghost sm" @click="settingsOpen = true">⚙ 设置</button>
        <span class="pill" style="cursor:default;">{{ logged ? '已登录 ✓' : '未登录' }}</span>
      </div>
    </div>

    <!-- 设置弹窗 -->
    <div v-if="settingsOpen" class="modal-mask" @click.self="settingsOpen = false">
      <div class="modal" style="max-width:460px;">
        <div class="row" style="justify-content:space-between;margin-bottom:12px;">
          <h3 style="margin:0;">设置</h3>
          <button class="ghost sm" @click="settingsOpen = false">关闭</button>
        </div>
        <div class="set-row">
          <div class="set-info"><div class="set-name">主题色调</div></div>
          <div class="theme-switch">
            <button class="ts-seg" :class="{ on: themeMode === 'light' }" @click="setTheme('light')">☀️ 浅色</button>
            <button class="ts-seg" :class="{ on: themeMode === 'dark' }" @click="setTheme('dark')">🌙 深色</button>
          </div>
        </div>
        <div class="set-lbl">账号操作</div>
        <div class="set-grid">
          <button type="button" class="set-feature" @click="switchAccount">
            <span class="sf-ico">🔄</span>
            <span class="sf-txt"><b>切换账号</b><i>退出当前账号并跳转到登录页</i></span>
          </button>
          <button v-if="logged" type="button" class="set-feature danger" @click="deactivateAccount">
            <span class="sf-ico">🗑️</span>
            <span class="sf-txt"><b>注销账号</b><i>永久注销当前账号，注销后无法恢复</i></span>
          </button>
        </div>
      </div>
    </div>

    <div class="room-wrap">
      <!-- ① 登录 / 注册 -->
      <section v-show="panel === 'auth'" class="card fade-in">
        <h2>① 登录 / 注册</h2>
        <div class="row">
          <el-input v-model="authEmail" type="email" placeholder="邮箱" style="width:220px;" :value="authEmail" />
          <el-input v-model="authPass" type="password" placeholder="密码" style="width:220px;" show-password />
          <el-input v-model="authNick" type="text" placeholder="昵称（注册用）" style="width:180px;" />
          <el-button type="primary" @click="doLogin">登录</el-button>
          <el-button @click="doRegister">注册</el-button>
        </div>
      </section>

      <!-- ② 选择简历与职位 -->
      <section v-show="panel === 'setup'" class="card fade-in">
        <h2>② 选择简历与职位</h2>
        <div class="row" style="align-items:flex-start; flex-wrap:wrap; gap:14px;">
          <div style="width:284px;">
            <label>选择简历</label>
            <el-select v-model="selectResume" placeholder="请选择简历" style="width:220px;min-width:220px;">
              <el-option v-for="r in resumes" :key="r.id" :value="String(r.id)" :label="'#' + r.id + ' ' + (r.fileName || '简历')" />
            </el-select>
          </div>
          <div style="flex:0 0 250px;">
            <label>已上传 JD（未选择下方岗位时使用）</label>
            <el-select v-model="selectJd" placeholder="请选择 JD" style="width:220px;min-width:220px;display:block;">
              <el-option v-for="j in jds" :key="j.id" :value="String(j.id)" :label="'#' + j.id + ' ' + j.title" />
            </el-select>
            <div style="display:flex;gap:6px;margin-top:6px;">
              <button id="btn-rename-jd" class="ghost sm" type="button" :disabled="!selectJd" @click="renameJd">✏️ 重命名</button>
              <button id="btn-delete-jd" class="ghost sm" type="button" :disabled="!selectJd" @click="deleteJd">🗑 删除</button>
            </div>
            <div class="hint" style="margin-top:4px;max-width:250px;overflow-wrap:break-word;" :style="jdMsgColor">{{ jdManageMsg }}</div>
          </div>
          <div style="flex:1;min-width:300px;">
            <label>选择岗位 JD（来自<b>我的收藏 + 投递记录</b>，可多选（最多 3 个），DeepSeek 汇总后面试）</label>
            <div class="row" style="gap:6px;margin-top:6px;">
              <el-input v-model="jobSearch" placeholder="🔍 搜索岗位名称 / 公司 / 分类 / 城市…" autocomplete="off" clearable style="flex:1;" @input="onJobSearch" />
            </div>
            <div class="job-pick-wrap">
              <label
                v-for="j in filteredJobs"
                :key="j.id"
                class="job-pick-item"
                :class="{ checked: selectedJobIds.has(String(j.id)) }"
              >
                <input type="checkbox" :checked="selectedJobIds.has(String(j.id))" @change="onJobCheck(j, $event)" />
                <div style="min-width:0;">
                  <div class="jp-title">{{ j.title || '岗位 #' + j.id }}</div>
                  <div class="jp-meta">{{ j.companyName || '' }} · {{ jobWorkLabel(j) }} · {{ j.category || '' }} · {{ j.city || '' }}</div>
                </div>
              </label>
            </div>
            <div class="job-pick-tools">
              <button class="ghost sm" type="button" @click="pickAllJobs">全选</button>
              <button class="ghost sm" type="button" @click="clearAllJobs">清空</button>
              <span class="pill" style="cursor:default;">已选 <b>{{ selectedJobIds.size }}</b> 个岗位</span>
            </div>
            <div class="hint" style="text-align:left; margin-top:6px;">{{ jobPickMsg }}</div>
          </div>
        </div>
        <div class="row" style="align-items:flex-end; gap:8px; margin-top:14px;">
          <button class="big" :disabled="starting" @click="startInterview">{{ starting ? '⌛ 启动中…' : '🎙 开始语音面试' }}</button>
          <button class="ghost" type="button" :disabled="!selectedJobIds.size || genJdLoading" @click="genAggregateJd">{{ genJdLoading ? '⏳ 正在汇总 JD…' : '📋 生成汇总 JD' }}</button>
          <button class="ghost" @click="refreshLists">刷新列表</button>
          <div class="hint" style="text-align:left; margin-left:6px;" :style="setupMsgColor">{{ setupMsg }}</div>
        </div>
        <div class="hint" style="text-align:left; margin-top:2px;">💡 <b>两步流程</b>：勾选岗位（最多 3 个）后先点<b>「生成汇总 JD」</b>，生成的综合 JD 会落入上方「已上传 JD」名单并可重命名/删除；确认无误后再点<b>「开始语音面试」</b>。不勾选岗位时直接使用「已上传 JD」。</div>
      </section>

      <!-- ③ 面试房间 -->
      <section v-show="panel === 'room'" class="card fade-in" style="position:relative;">
        <div class="row" style="justify-content:space-between; margin-bottom:12px;">
          <div class="row">
            <span>会话</span>
            <code>{{ sidLabel }}</code>
            <span class="status-pill" :class="phase">{{ phaseLabel }}</span>
          </div>
          <button class="ghost" @click="endInterview">结束并退出</button>
        </div>

        <div class="question-text">{{ questionText }}</div>
        <div class="meter-bar"><i :style="{ width: meterPct + '%' }"></i></div>
        <div class="meta">
          <span>维度 <b>{{ qDim }}</b></span>
          <span>考察缺口 <b>{{ qGap }}</b></span>
          <span class="timer">{{ timerLabel }}</span>
        </div>

        <!-- 语音进度条 -->
        <div v-show="voiceProgressShow" style="margin-top:14px;">
          <div class="vp-head"><b>{{ vpLabel }}</b><span class="timer">{{ vpElapsed }}s</span></div>
          <div class="vp-indy"><i :style="{ width: vpFill + '%' }"></i></div>
          <div class="vp-steps">
            <span v-for="(s, i) in VP_STEPS" :key="s" class="vp-step" :class="{ done: i < vpIndex, cur: i === vpIndex }">
              <template v-if="i < vpIndex">✔ </template>{{ s }}
            </span>
          </div>
        </div>

        <!-- 控制中心 -->
        <div style="margin-top:16px; display:flex; gap:12px; flex-wrap:wrap; align-items:center;">
          <button class="danger" v-show="phase === 'speaking'" @click="bargeIn">⏹ 打断 AI（切聆听）</button>
          <div style="text-align:center;">
            <button
              class="rec-btn"
              :class="{ recording: recording }"
              :style="{ display: phase === 'listening' || recording ? 'flex' : 'none' }"
              @click="onRecordClick"
              v-html="recording ? '提交<br>作答' : '开始<br>作答'"
            ></button>
            <div class="hint">聆听状态下点击开始作答，再点一次完成提交</div>
          </div>
          <button class="ghost" :style="{ display: showAnswerRetry ? 'inline-block' : 'none' }" @click="routeRetry">无有效录音 → 重答</button>
        </div>

        <!-- 会话流 -->
        <div style="margin-top:16px;">
          <div class="chat-line sys">—— 实时会话记录 ——</div>
          <div
            v-for="(line, i) in chatLines"
            :key="i"
            class="chat-line"
            :class="line.kind"
            v-html="line.html"
          ></div>
        </div>

        <!-- 本题评分 -->
        <div v-show="scoreShow" style="margin-top:14px;">
          <h2 style="margin-bottom:10px;">⚠ 本题评分（reasoner 中位数）</h2>
          <div class="score-grid">
            <div v-for="(d, dim) in scoreDims" :key="dim" class="score-item">
              <div class="dim">{{ DIM_LABELS[dim] || dim }}</div>
              <div class="sc">{{ (d.score || 0).toFixed(1) }}/5.0</div>
              <div class="rs">{{ d.score < 6 ? '⚠' : '✔' }} {{ (d.reason || '').slice(0, 40) }}</div>
            </div>
            <div v-if="!scoreDims" class="chat-line sys">无评分数据</div>
          </div>
        </div>

        <!-- 报告 -->
        <div v-show="reportShow" style="margin-top:14px;">
          <h2 style="margin-bottom:10px;">🏁 面试总报告</h2>
          <div class="score-grid">
            <div class="score-item">
              <div class="dim">综合得分</div>
              <div class="sc">{{ report.totalScore != null ? Number(report.totalScore).toFixed(1) + '/25.0' : '-' }}</div>
            </div>
            <div v-for="(v, dim) in report.radar || {}" :key="dim" class="score-item">
              <div class="dim">{{ DIM_LABELS[dim] || dim }}</div>
              <div class="sc">{{ Number(v).toFixed(1) }}/5.0</div>
            </div>
          </div>
          <div v-if="(report.lowConfidenceCount || 0) > 0" class="chat-line sys" style="margin-top:8px;">
            ⚠ 有 {{ report.lowConfidenceCount }} 题评分置信度较低（模型评分分歧大），仅供参考
          </div>
          <template v-if="report.items && report.items.length">
            <h2 style="margin:16px 0 10px;">📋 逐题明细</h2>
            <div v-for="(it, idx) in report.items" :key="idx">
              <div class="question-text" style="margin-top:8px;"><b>Q{{ idx + 1 }}</b> {{ (it.question && it.question.content) || '' }}</div>
              <div class="chat-line user" style="white-space:pre-wrap;">答：{{ (it.answer || '').slice(0, 400) }}</div>
              <div v-if="it.questionTotal != null" class="hint" style="text-align:left;">
                本题得分：{{ Number(it.questionTotal).toFixed(1) }}/25.0<span v-if="it.comment">　评语：{{ it.comment }}</span>
              </div>
              <div v-else class="hint" style="text-align:left;">本题暂未评分</div>
            </div>
          </template>
        </div>
      </section>

      <!-- ④ 语音延迟看板（仅管理员） -->
      <section v-show="panel === 'stats'" class="card fade-in">
        <h2>语音延迟埋点 <span class="pill" style="cursor:default;">仅管理员可见</span></h2>
        <table class="stats">
          <thead><tr><th>场景</th><th>样例数</th><th>P50 (ms)</th><th>P95 (ms)</th><th>最大值 (ms)</th></tr></thead>
          <tbody>
            <tr v-for="k in ['asr', 'tts']" :key="k">
              <td>{{ k.toUpperCase() }}</td>
              <td>{{ (voiceStats[k] && voiceStats[k].count) || 0 }}</td>
              <td>{{ voiceStats[k] && voiceStats[k].p50Ms != null ? voiceStats[k].p50Ms : '-' }}</td>
              <td>{{ voiceStats[k] && voiceStats[k].p95Ms != null ? voiceStats[k].p95Ms : '-' }}</td>
              <td>{{ voiceStats[k] && voiceStats[k].maxMs != null ? voiceStats[k].maxMs : '-' }}</td>
            </tr>
          </tbody>
        </table>
        <div class="hint" style="text-align:left;"><code>{{ voiceStatsUpdated }}</code></div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'

const router = useRouter()

const themeMode = ref<'light' | 'dark'>(
  (document.documentElement.dataset.theme as 'light' | 'dark' | undefined) || 'light'
)
function setTheme(mode: 'light' | 'dark') {
  themeMode.value = mode
  document.documentElement.dataset.theme = mode
  try { localStorage.setItem('ai_theme', mode) } catch (e) { /* ignore */ }
}

const settingsOpen = ref(false)

/* ================= 工具 ================= */
function renderInline(text: string): string {
  const div = document.createElement('div')
  div.textContent = text || ''
  return div.innerHTML
}
function escapeHtml(s: any): string {
  const div = document.createElement('div')
  div.textContent = s == null ? '' : String(s)
  return div.innerHTML
}

/* ================= 登录态 ================= */
const token = ref(sessionStorage.getItem('ai_token') || '')
const logged = computed(() => !!token.value)

const authEmail = ref('demo@ai.com')
const authPass = ref('demo123')
const authNick = ref('演示用户')

async function doLogin() {
  try {
    const d: any = await http.post('/auth/login', { email: authEmail.value, password: authPass.value })
    token.value = d.token
    sessionStorage.setItem('ai_token', d.token)
    afterAuth()
  } catch (e: any) {
    ElMessage.error('登录失败：' + e.message)
  }
}
async function doRegister() {
  try {
    await http.post('/auth/register', { email: authEmail.value, password: authPass.value, nickname: authNick.value })
    await doLogin()
  } catch (e: any) {
    ElMessage.error('注册失败：' + e.message)
  }
}

const panel = ref<'auth' | 'setup' | 'room' | 'stats'>('auth')
let meRole = 'user'

function afterAuth() {
  panel.value = 'setup'
  loadMe()
  refreshLists().catch((e) => {
    setupMsg.value = '❌ ' + e.message
  })
  logSetup('✅ 登录成功，选择简历与职位即可开始面试')
}
async function loadMe() {
  try {
    const me: any = await http.get('/auth/me')
    meRole = me && me.role ? me.role : 'user'
  } catch (e) {
    /* ignore */
  }
  if (meRole === 'admin') {
    panel.value = 'stats'
    refreshStats()
  }
}

/* ================= 简历 & JD ================= */
const resumes = ref<any[]>([])
const jds = ref<any[]>([])
const selectResume = ref('')
const selectJd = ref('')
const jdManageMsg = ref('选中 JD 后可重命名或删除')
const jdMsgColor = ref('')
const marketJobs = ref<any[]>([])
const selectedJobIds = ref<Set<string>>(new Set())
const jobSearch = ref('')
const jobPickMsg = ref('加载岗位中…')
const setupMsg = ref('')
const setupMsgColor = ref('')

const genJdLoading = ref(false)
const starting = ref(false)
let pendingGeneratedJd: { id: number; title: string } | null = null

function jobWorkLabel(j: any) {
  const map: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
  return map[j.workType] || j.workType || ''
}
function filterJobsByKeyword(list: any[], kw: string) {
  const key = (kw || '').trim().toLowerCase()
  if (!key) return list
  return (list || []).filter((j) => {
    const hay = [j.title, j.companyName, j.category, j.city].join(' ').toLowerCase()
    return hay.includes(key)
  })
}
const filteredJobs = computed(() => filterJobsByKeyword(marketJobs.value, jobSearch.value))

function onJobSearch() {
  jobPickMsg.value = filteredJobs.value.length === 0
    ? (jobSearch.value.trim() ? '没有匹配「' + jobSearch.value.trim() + '」的岗位，换个关键词试试。' : '暂无来自收藏/投递的岗位，可先到「岗位市场」收藏或投递岗位，或使用上方「已上传 JD」。')
    : '从下方勾选岗位（最多 3 个），DeepSeek 将汇总其 JD 后开始面试。'
}

function onJobCheck(j: any, e: Event) {
  pendingGeneratedJd = null
  const cb = e.target as HTMLInputElement
  const id = String(j.id)
  if (cb.checked) {
    if (selectedJobIds.value.size >= 3) {
      cb.checked = false
      jobPickMsg.value = '最多只能选择 3 个岗位 JD，已满 3 个，请先取消再选择其他岗位。'
      return
    }
    selectedJobIds.value.add(id)
    jobPickMsg.value = '已选 ' + selectedJobIds.value.size + ' 个岗位，DeepSeek 将汇总其 JD 后开始面试。'
  } else {
    selectedJobIds.value.delete(id)
    jobPickMsg.value = '从下方勾选岗位（最多 3 个），DeepSeek 将汇总其 JD 后开始面试。'
  }
}

function pickAllJobs() {
  const visible = filterJobsByKeyword(marketJobs.value, jobSearch.value)
  visible.slice(0, 3).forEach((j) => selectedJobIds.value.add(String(j.id)))
  jobPickMsg.value = visible.length > 3
    ? '岗位较多，已默认勾选前 3 个（最多 3 个），可取消后选择其他岗位。'
    : '已选 ' + selectedJobIds.value.size + ' 个岗位，DeepSeek 将汇总其 JD 后开始面试。'
}
function clearAllJobs() {
  selectedJobIds.value.clear()
  pendingGeneratedJd = null
  jobPickMsg.value = '从下方勾选岗位（最多 3 个），DeepSeek 将汇总其 JD 后开始面试。'
}

async function genAggregateJd() {
  const picked = Array.from(selectedJobIds.value).map(Number)
  if (!picked.length) {
    logSetup('⚠ 请先勾选至少一个岗位 JD')
    return
  }
  if (picked.length > 3) {
    logSetup('⚠ 最多勾选 3 个岗位 JD')
    return
  }
  genJdLoading.value = true
  try {
    const jd: any = await http.post('/interviews/prepare-jd', { jobIds: picked })
    pendingGeneratedJd = { id: jd.id, title: jd.title }
    if (!jds.value.some((j) => Number(j.id) === Number(jd.id))) {
      jds.value.push(jd)
    }
    selectJd.value = String(jd.id)
    updateJdMsg('✅ 汇总 JD 已生成', true)
    logSetup('✅ 汇总 JD 已生成（' + jd.title + '）：可在上方下拉重命名或删除，确认后点「开始语音面试」。', true)
  } catch (e: any) {
    pendingGeneratedJd = null
    logSetup('❌ 汇总 JD 生成失败：' + e.message, false)
  } finally {
    genJdLoading.value = false
  }
}

async function refreshLists() {
  const [rs, js, jobs]: any = await Promise.all([
    http.get('/resumes'),
    http.get('/jd'),
    http.get('/market/interview-jobs')
  ])
  resumes.value = rs || []
  jds.value = js || []
  marketJobs.value = jobs || []
  if (!selectResume.value && resumes.value.length) selectResume.value = String(resumes.value[0].id)
  if (!selectJd.value && jds.value.length) selectJd.value = String(jds.value[0].id)
  updateJdMsg()
  onJobSearch()
  setupMsg.value = '简历 ' + (rs || []).length + ' 份，已上传 JD ' + (js || []).length + ' 条，收藏/投递岗位 ' + (jobs || []).length + ' 个。'
}

function updateJdMsg(msg?: string, ok?: boolean) {
  if (msg) {
    jdManageMsg.value = msg
    jdMsgColor.value = ok ? 'color:#2ecc71;' : 'color:#d0414e;'
    return
  }
  jdMsgColor.value = ''
  jdManageMsg.value = selectJd.value ? '选中 JD 后可重命名或删除' : '选中 JD 后可重命名或删除'
}

async function renameJd() {
  if (!selectJd.value) return
  const jdId = selectJd.value
  const jd = jds.value.find((j) => String(j.id) === jdId)
  if (!jd) return
  const oldTitle = jd.title
  try {
    const { value } = await ElMessageBox.prompt('请输入该 JD 的新名称：', '重命名 JD', {
      inputValue: oldTitle,
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
    if (!value || !value.trim()) return
    await http.request({ url: '/jd/' + jdId, method: 'PUT', data: { title: value.trim() } })
    jd.title = value.trim()
    updateJdMsg('✅ 已重命名', true)
  } catch (e: any) {
    if (e === 'cancel' || e?.message === 'cancel') return
    updateJdMsg('❌ 重命名失败：' + (e.message || e), false)
  }
}

async function deleteJd() {
  if (!selectJd.value) return
  const jdId = selectJd.value
  const jd = jds.value.find((j) => String(j.id) === jdId)
  try {
    await ElMessageBox.confirm('确认删除 JD「' + (jd ? jd.title : jdId) + '」？\n同时会清理已产生的能力匹配数据，此操作不可恢复。', '删除 JD', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.request({ url: '/jd/' + jdId, method: 'DELETE' })
    if (pendingGeneratedJd && Number(pendingGeneratedJd.id) === Number(jdId)) {
      pendingGeneratedJd = null
    }
    await refreshLists()
    updateJdMsg('🗑 已删除', true)
  } catch (e: any) {
    updateJdMsg('❌ 删除失败：' + e.message, false)
  }
}

function logSetup(text: string, ok?: boolean) {
  setupMsg.value = text
  setupMsgColor.value = ok ? 'color:#2ecc71;' : ''
}

/* ================= 面试房间核心状态 ================= */
const VP_STEPS = ['上传', '转写', '评分', '出题', '播报']
let sid: string | null = null
let currentQuestionId: number | null = null
const phase = ref<'idle' | 'speaking' | 'listening' | 'recognizing' | 'thinking' | 'finished' | 'error'>('idle')
const phaseLabel = computed(
  () => (({ speaking: 'SPEAKING', listening: 'LISTENING', recognizing: 'RECOGNIZING', thinking: 'THINKING', finished: 'FINISHED', idle: 'IDLE', error: 'ERROR' }) as any)[phase.value]
)
const sidLabel = ref('-')
const questionText = ref('等待面试官提问…')
const qDim = ref('-')
const qGap = ref('-')
const timerLabel = ref('')
const meterPct = ref(0)

const chatLines = ref<{ kind: string; html: string }[]>([])
function logLine(kind: string, text: string) {
  chatLines.value.push({ kind, html: text })
  scrollChat()
}
const chatLogEl = ref<HTMLDivElement | null>(null)
function scrollChat() {
  requestAnimationFrame(() => {
    if (chatLogEl.value) chatLogEl.value.scrollTop = chatLogEl.value.scrollHeight
  })
}

/* 语音进度条 */
const voiceProgressShow = ref(false)
const vpLabel = ref('准备中…')
const vpElapsed = ref(0)
const vpIndex = ref(-1)
const vpFill = ref(0)
let vpTimer: number | null = null
let vpStartAt = 0

function showVoiceProgress(label: string) {
  voiceProgressShow.value = true
  vpIndex.value = -1
  vpStartAt = Date.now()
  vpElapsed.value = 0
  renderVpSteps()
  setVoiceStage(0, label)
  if (vpTimer) window.clearInterval(vpTimer)
  vpTimer = window.setInterval(() => {
    vpElapsed.value = Math.floor((Date.now() - vpStartAt) / 1000)
  }, 1000)
}
function setVoiceStage(i: number, label?: string) {
  vpIndex.value = Math.max(vpIndex.value, i)
  if (label) vpLabel.value = label
  vpFill.value = Math.round((i / (VP_STEPS.length - 1)) * 100)
  renderVpSteps()
}
function renderVpSteps() { /* reactive template handles it */ }
function hideVoiceProgress() {
  if (vpTimer) window.clearInterval(vpTimer)
  vpTimer = null
  voiceProgressShow.value = false
}

/* 打分状态 */
const scoreShow = ref(false)
const scoreDims = ref<Record<string, any> | null>(null)
const DIM_LABELS: Record<string, string> = {
  relevance: '岗位相关性', structure: '结构逻辑', evidence: '成果量化', clarity: '表达清晰', reflection: '深度与反思'
}

function renderScore(s: any) {
  scoreShow.value = true
  scoreDims.value = (s && s.scores) || null
  logLine('ai', '📊 评分完成（reasoner 3 次取中位数）')
}

/* 报告 */
const reportShow = ref(false)
const report = ref<any>({})

/* ================= 音频队列（分句合成） ================= */
class AudioQueue {
  ctx: AudioContext | null = null
  queue: AudioBuffer[] = []
  current: AudioBufferSourceNode | null = null
  playing = false
  cancelled = false
  onQueueEmpty: (() => void) | null = null

  async getCtx(): Promise<AudioContext> {
    if (this.ctx) {
      if (this.ctx.state === 'suspended') await this.ctx.resume()
      return this.ctx
    }
    this.ctx = new (window.AudioContext || (window as any).webkitAudioContext)()
    return this.ctx
  }
  async enqueueArrayBuffer(ab: ArrayBuffer): Promise<boolean> {
    try {
      const ctx = await this.getCtx()
      const buf = await ctx.decodeAudioData(ab)
      if (this.cancelled) return false
      this.queue.push(buf)
      this.pump()
      return true
    } catch (e) {
      return false
    }
  }
  pump() {
    if (this.playing || this.queue.length === 0) return
    const ctx = this.ctx
    if (!ctx) return
    const buf = this.queue.shift()!
    const src = ctx.createBufferSource()
    src.buffer = buf
    src.connect(ctx.destination)
    src.onended = () => {
      this.playing = false
      this.current = null
      if (this.queue.length) this.pump()
      else if (this.onQueueEmpty) this.onQueueEmpty()
    }
    this.current = src
    this.playing = true
    src.start()
  }
  stop() {
    if (this.current) {
      try { this.current.stop() } catch (e) { /* ignore */ }
      this.current = null
    }
    this.playing = false
    this.queue = []
    this.cancelled = true
  }
}

function splitSentences(text: string, max = 20): string[] {
  const parts: string[] = []
  let cur = ''
  const breakers = '。！？!?；;，,、\n'
  for (const ch of text || '') {
    cur += ch
    if (cur.trim().length >= max || breakers.includes(ch)) {
      const s = cur.trim()
      if (s) parts.push(s)
      cur = ''
    }
  }
  const tail = cur.trim()
  if (tail) parts.push(tail)
  return parts
}

const ttsAborts = new Set<AbortController>()
const audioQueue = new AudioQueue()

async function playQuestionText(text: string, questionMeta?: string) {
  setPhase('speaking')
  audioQueue.cancelled = false
  startVad()
  meterPct.value = 0
  const sentences = splitSentences(text)
  logLine('ai', (questionMeta || '') + renderInline(text))
  if (!sentences.length) {
    bargeIn()
    return
  }

  const buffers: ({ ab: ArrayBuffer } | { skipped: true } | null)[] = new Array(sentences.length).fill(null)
  let pending = sentences.length
  let nextIndex = 0
  let sendIdx = 0
  let inFlight = 0
  const MAX_TTS_CONCURRENCY = 3
  let pumpBusy = false
  let anyQueued = false
  let finishedGuard = false

  const finishIfDone = () => {
    if (!finishedGuard && pending === 0 && nextIndex >= sentences.length &&
        (!anyQueued || (!audioQueue.playing && audioQueue.queue.length === 0))) {
      finishedGuard = true
      if (phase.value === 'speaking') {
        stopVad()
        startListening()
      }
    }
  }
  audioQueue.onQueueEmpty = () => {
    if (phase.value !== 'speaking') return
    if (pending === 0 && nextIndex >= sentences.length) {
      stopVad()
      startListening()
    }
  }

  const pumpBuffers = async () => {
    if (pumpBusy) return
    pumpBusy = true
    try {
      while (nextIndex < sentences.length) {
        if (phase.value !== 'speaking') return
        const item = buffers[nextIndex]
        if (!item) return
        nextIndex++
        if ('skipped' in item) continue
        const ok = await audioQueue.enqueueArrayBuffer((item as { ab: ArrayBuffer }).ab)
        if (ok) anyQueued = true
      }
      if (pending === 0) finishIfDone()
    } finally {
      pumpBusy = false
    }
  }

  const synthOne = (idx: number) =>
    new Promise<void>((resolve) => {
      const attempt = (tryNum: number) => {
        const ctrl = new AbortController()
        const ttl = window.setTimeout(() => ctrl.abort(), 40000)
        ttsAborts.add(ctrl)
        fetch('/api/voice/tts', {
          method: 'POST',
          headers: { Authorization: 'Bearer ' + token.value, 'Content-Type': 'application/json' },
          body: JSON.stringify({ text: sentences[idx], speed: 1 }),
          signal: ctrl.signal
        })
          .then((r) => {
            if (!r.ok) throw new Error('tts ' + r.status)
            return r.arrayBuffer()
          })
          .then((ab) => {
            buffers[idx] = { ab }
            resolve()
          })
          .catch((err) => {
            if (phase.value === 'speaking' && tryNum < 2) {
              attempt(tryNum + 1)
            } else {
              if (!buffers[idx]) buffers[idx] = { skipped: true }
              resolve()
            }
          })
          .finally(() => {
            window.clearTimeout(ttl)
            ttsAborts.delete(ctrl)
          })
      }
      attempt(1)
    })

  const dispatch = () => {
    while (phase.value === 'speaking' && inFlight < MAX_TTS_CONCURRENCY && sendIdx < sentences.length) {
      const idx = sendIdx++
      inFlight++
      synthOne(idx).finally(() => {
        pending--
        inFlight--
        pumpBuffers()
        dispatch()
      })
    }
  }
  dispatch()
  window.setTimeout(() => {
    if (phase.value === 'speaking' && pending === 0 && !anyQueued) startListening()
  }, 6000)
}

/* ================= 打断 ================= */
function bargeIn() {
  stopVad()
  audioQueue.stop()
  for (const c of ttsAborts) {
    try { c.abort() } catch (e) { /* ignore */ }
  }
  ttsAborts.clear()
  audioQueue.onQueueEmpty = null
  startListening()
}

/* ================= VAD ================= */
let vadStream: MediaStream | null = null
let vadCtx: AudioContext | null = null
let vadAnalyser: AnalyserNode | null = null
let vadData: Uint8Array | null = null
let vadTimer: number | null = null
let vadHitFrames = 0
const VAD_RMS_THRESHOLD = 0.22
const VAD_HIT_N = 4

async function startVad() {
  stopVad()
  try {
    vadStream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } })
    vadCtx = new (window.AudioContext || (window as any).webkitAudioContext)()
    const src = vadCtx.createMediaStreamSource(vadStream)
    vadAnalyser = vadCtx.createAnalyser()
    vadAnalyser.fftSize = 512
    src.connect(vadAnalyser)
    vadData = new Uint8Array(vadAnalyser.fftSize)
    vadTimer = window.setInterval(checkVad, 120)
  } catch (e) {
    console.warn('VAD mic unavailable:', (e as Error).message)
  }
}
function checkVad() {
  if (phase.value !== 'speaking' || !vadAnalyser || !vadData) return
  vadAnalyser.getByteTimeDomainData(vadData)
  let sum = 0
  for (let i = 0; i < vadData.length; i++) {
    const v = (vadData[i] - 128) / 128
    sum += v * v
  }
  const rms = Math.sqrt(sum / vadData.length)
  if (rms > VAD_RMS_THRESHOLD) {
    vadHitFrames++
    if (vadHitFrames >= VAD_HIT_N) {
      vadHitFrames = 0
      bargeIn()
    }
  } else {
    vadHitFrames = 0
  }
}
function stopVad() {
  if (vadTimer) window.clearInterval(vadTimer)
  vadTimer = null
  vadHitFrames = 0
  if (vadStream) {
    vadStream.getTracks().forEach((t) => t.stop())
    vadStream = null
  }
  if (vadCtx) {
    vadCtx.close().catch(() => { /* ignore */ })
    vadCtx = null
  }
  vadAnalyser = null
}

/* ================= 录音（Web Audio → 16kHz PCM WAV） ================= */
let mediaStream: MediaStream | null = null
let audioCtx: AudioContext | null = null
let scriptNode: ScriptProcessorNode | null = null
let recChunks: Float32Array[] = []
const recording = ref(false)
let needAnswerRetry = false
const showAnswerRetry = computed(() => phase.value === 'recognizing' && needAnswerRetry)

function setPhase(p: 'idle' | 'speaking' | 'listening' | 'recognizing' | 'thinking' | 'finished' | 'error') {
  phase.value = p
  if (p !== 'recognizing') needAnswerRetry = false
}

function startListening() {
  needAnswerRetry = false
  hideVoiceProgress()
  setPhase('listening')
  recording.value = false
  logLine('sys', '👂 面试官正在聆听，请开始作答…')
}

async function beginRecord() {
  if (phase.value !== 'listening') return
  try {
    mediaStream = await navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true }
    })
    audioCtx = new (window.AudioContext || (window as any).webkitAudioContext)()
    const source = audioCtx.createMediaStreamSource(mediaStream)
    scriptNode = audioCtx.createScriptProcessor(4096, 1, 1)
    recChunks = []
    scriptNode.onaudioprocess = (e) => {
      const ch = e.inputBuffer.getChannelData(0)
      recChunks.push(new Float32Array(ch))
    }
    source.connect(scriptNode)
    scriptNode.connect(audioCtx.destination)
    recording.value = true
    logLine('user', '🎙 作答录音中…（再次点击提交转写）')
  } catch (e: any) {
    logLine('sys', '❌ 无法访问麦克风：' + e.message)
  }
}

function resampleTo(samples: Float32Array, fromRate: number, toRate: number): Float32Array {
  if (fromRate === toRate || !samples.length) return samples
  const ratio = toRate / fromRate
  const out = new Float32Array(Math.max(1, Math.floor(samples.length * ratio)))
  for (let i = 0; i < out.length; i++) {
    const pos = i / ratio
    const i0 = Math.floor(pos)
    const i1 = Math.min(i0 + 1, samples.length - 1)
    const frac = pos - i0
    out[i] = samples[i0] * (1 - frac) + samples[i1] * frac
  }
  return out
}
function encodeWav(samples: Float32Array, sampleRate: number): Blob {
  const len = samples.length
  const buffer = new ArrayBuffer(44 + len * 2)
  const view = new DataView(buffer)
  const writeStr = (off: number, s: string) => {
    for (let i = 0; i < s.length; i++) view.setUint8(off + i, s.charCodeAt(i))
  }
  writeStr(0, 'RIFF')
  view.setUint32(4, 36 + len * 2, true)
  writeStr(8, 'WAVE')
  writeStr(12, 'fmt ')
  view.setUint32(16, 16, true)
  view.setUint16(20, 1, true)
  view.setUint16(22, 1, true)
  view.setUint32(24, sampleRate, true)
  view.setUint32(28, sampleRate * 2, true)
  view.setUint16(32, 2, true)
  view.setUint16(34, 16, true)
  writeStr(36, 'data')
  view.setUint32(40, len * 2, true)
  let offset = 44
  for (let i = 0; i < len; i++) {
    const s = Math.max(-1, Math.min(1, samples[i]))
    view.setInt16(offset, s < 0 ? s * 0x8000 : s * 0x7fff, true)
    offset += 2
  }
  return new Blob([buffer], { type: 'audio/wav' })
}

async function stopRecordAndSubmit() {
  if (!audioCtx || !mediaStream) return
  setPhase('recognizing')
  recording.value = false
  showVoiceProgress('上传录音中…')
  logLine('sys', '⚙ 转写中（ASR + 评分 + 追问决策）…')
  const sampleRate = audioCtx.sampleRate
  try {
    if (scriptNode) scriptNode.disconnect()
  } catch (e) { /* ignore */ }
  try {
    if (mediaStream) mediaStream.getTracks().forEach((t) => t.stop())
  } catch (e) { /* ignore */ }
  try {
    if (audioCtx) audioCtx.close()
  } catch (e) { /* ignore */ }
  const total = recChunks.reduce((acc, c) => acc + c.length, 0)
  const flat = new Float32Array(total)
  let off = 0
  for (const c of recChunks) {
    flat.set(c, off)
    off += c.length
  }
  recChunks = []
  const pcm16k = resampleTo(flat, sampleRate, 16000)
  const blob = encodeWav(pcm16k, 16000)
  mediaStream = null
  audioCtx = null
  scriptNode = null
  if (!blob.size) {
    needAnswerRetry = true
    setPhase('recognizing')
    hideVoiceProgress()
    logLine('sys', '❌ 未捕获到录音数据：请检查麦克风是否被占用/已被其他程序独占，点击「无有效录音 → 重答」重新作答')
    return
  }
  try {
    const fd = new FormData()
    fd.append('audio', blob, 'answer-' + currentQuestionId + '.wav')
    setVoiceStage(1, 'ASR 转写中…')
    const data: any = await http.post('/interviews/' + sid + '/answer', fd)
    logLine('user', '💬 转写结果：' + (data.asrText || '(空)') + '　<code>conf ' + (data.confidence || 0).toFixed(2) + '</code>')
    await scoreAndNext()
  } catch (e: any) {
    setPhase('listening')
    hideVoiceProgress()
    logLine('sys', '❌ 作答失败：' + e.message + '（可重试）')
  }
}

function routeRetry() {
  needAnswerRetry = false
  setPhase('listening')
}

function onRecordClick() {
  if (phase.value !== 'listening') return
  if (audioCtx && mediaStream && scriptNode) stopRecordAndSubmit()
  else beginRecord()
}

/* ================= 评分 → 下一题 ================= */
async function scoreAndNext() {
  setPhase('thinking')
  setVoiceStage(2, 'AI 评分中…')
  try {
    const scoreData: any = await http.post('/interviews/' + sid + '/score', { questionId: currentQuestionId })
    renderScore(scoreData)
    setVoiceStage(3, '生成下一题…')
    const next: any = await http.post('/interviews/' + sid + '/next')
    if (next.finished) {
      hideVoiceProgress()
      await finishRoom(next.message)
      return
    }
    currentQuestionId = next.question.id
    questionText.value = next.question.content || ''
    qDim.value = next.question.dimension || '-'
    qGap.value = next.question.targetGap || '-'
    setVoiceStage(4, 'TTS 合成播报中…')
    const tag = next.question.followup ? '↳ 追问' : '▸ 下一题'
    await playQuestionText(next.question.content, tag)
  } catch (e: any) {
    logLine('sys', '❌ 评分/下一题失败：' + e.message)
    setPhase('listening')
    hideVoiceProgress()
  }
}

/* ================= 结束面试 ================= */
async function finishRoom(message?: string) {
  setPhase('finished')
  hideVoiceProgress()
  stopVad()
  audioQueue.stop()
  logLine('sys', message || '✅ 面试结束')
  try {
    const r: any = await http.post('/interviews/' + sid + '/finish')
    reportShow.value = true
    report.value = r || {}
  } catch (e: any) {
    logLine('sys', '❌ 报告生成失败：' + e.message)
  }
}

async function endInterview() {
  try {
    await ElMessageBox.confirm('确定结束并退出本场面试？', '结束面试', {
      confirmButtonText: '结束',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  stopVad()
  audioQueue.stop()
  try {
    await finishRoom('手动结束')
  } finally {
    router.push('/forum')
  }
}

/* ================= 启动面试 ================= */
async function startInterview() {
  const resumeId = selectResume.value
  if (!resumeId) {
    logLine('sys', '❌ 请选择简历')
    return
  }
  const picked = Array.from(selectedJobIds.value).filter((id) => marketJobs.value.some((j) => String(j.id) === id))
  const jdId = selectJd.value
  let useJdId: number | null = null
  if (picked.length) {
    if (pendingGeneratedJd && pendingGeneratedJd.id) {
      useJdId = pendingGeneratedJd.id
    } else {
      logSetup('❌ 请先点击「生成汇总 JD」再开始面试', false)
      return
    }
  } else if (jdId) {
    useJdId = Number(jdId)
  } else {
    logLine('sys', '❌ 请勾选收藏/投递岗位（或先生成汇总 JD / 选择已上传 JD）')
    return
  }
  starting.value = true
  try {
    const data: any = await http.post('/interviews', { resumeId: Number(resumeId), jdId: useJdId, mode: 'voice' })
    sid = data.sessionId
    currentQuestionId = data.firstQuestion.id
    sidLabel.value = sid || '-'
    panel.value = 'room'
    qDim.value = data.firstQuestion.dimension || '-'
    qGap.value = data.firstQuestion.targetGap || '-'
    questionText.value = data.firstQuestion.content || ''
    chatLines.value = []
    scoreShow.value = false
    scoreDims.value = null
    reportShow.value = false
    report.value = {}
    await playQuestionText(data.firstQuestion.content, '🗣 面试官：')
  } catch (e: any) {
    setPhase('error')
    logLine('sys', '❌ 启动面试失败：' + e.message)
    logSetup('❌ 启动面试失败：' + e.message, false)
    panel.value = 'setup'
  } finally {
    starting.value = false
  }
}

/* ================= 延迟看板 ================= */
const voiceStats = ref<Record<string, any>>({})
const voiceStatsUpdated = ref('')
async function refreshStats() {
  try {
    const s: any = await http.get('/voice/stats')
    voiceStats.value = { asr: s.asr || {}, tts: s.tts || {} }
    voiceStatsUpdated.value = s.updatedAt ? 'updatedAt: ' + s.updatedAt : ''
  } catch (e) {
    /* 未登录时忽略 */
  }
}

/* ================= 账户操作 ================= */
function switchAccount() {
  token.value = ''
  sessionStorage.removeItem('ai_token')
  settingsOpen.value = false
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
  if (!token.value) {
    ElMessage.warning('请先登录后再注销')
    return
  }
  try {
    await http.post('/auth/deactivate')
    token.value = ''
    sessionStorage.removeItem('ai_token')
    settingsOpen.value = false
    ElMessage.success('账号已注销，感谢使用')
    router.push('/login')
  } catch (e: any) {
    ElMessage.error('注销失败：' + e.message)
  }
}

function goForum() {
  router.push('/forum')
}

/* ================= 启动 ================= */
onMounted(async () => {
  if (!token.value) return
  try {
    const me: any = await http.get('/auth/me')
    if (me && me.role === 'admin') {
      ElMessageBox.alert('管理员账号不参与模拟面试，请到讨论区个人中心进行内容审核；已为你返回。', '提示', {
        confirmButtonText: '知道了'
      }).then(() => {
        router.push('/forum')
      })
      return
    }
  } catch (e) {
    /* 未登录时忽略 */
  }
  afterAuth()
})

onUnmounted(() => {
  stopVad()
  audioQueue.stop()
  if (vpTimer) window.clearInterval(vpTimer)
})
</script>