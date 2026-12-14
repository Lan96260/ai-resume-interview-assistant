<template>
  <div>
    <div class="card">
      <h2>简历 × 岗位 JD 匹配度分析</h2>
      <div style="font-size:12px;color:var(--muted);margin-bottom:12px;">
        选择你的简历与一个已收藏 / 已投递的岗位，AI（DeepSeek）将逐项解读岗位 JD 与简历经历，
        输出综合匹配分、已覆盖能力与待补短板（含改进建议），并联动公司讨论区热帖。
      </div>
      <div v-if="!userStore.token" class="empty">
        <span>请先登录后使用匹配度分析</span>
        <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
      </div>
      <template v-else>
        <div class="row" style="gap:10px;align-items:flex-end;flex-wrap:wrap;">
          <div style="flex:1;min-width:220px;">
            <div style="font-size:12px;margin-bottom:6px;">📄 选择简历</div>
            <input v-model.trim="resumeKw" type="text" placeholder="🔍 搜索简历文件名 / 编号…" style="width:100%;margin-bottom:6px;">
            <select v-model="resumeId" class="wide" style="width:100%;">
              <option value="">未选择</option>
              <option v-for="r in filteredResumes" :key="r.id" :value="String(r.id)">简历 #{{ r.id }} · {{ r.fileName || '-' }}（{{ fmtTime(r.createdAt) }}）</option>
            </select>
          </div>
          <div style="flex:1;min-width:220px;">
            <div style="font-size:12px;margin-bottom:6px;">💼 选择岗位（我的收藏 / 投递）</div>
            <input v-model.trim="jobKw" type="text" placeholder="🔍 搜索岗位 / 公司 / 城市…" style="width:100%;margin-bottom:6px;">
            <select v-model="jobId" class="wide" style="width:100%;">
              <option value="">未选择</option>
              <option v-for="j in filteredJobs" :key="j.id" :value="String(j.id)">{{ j.title || '未命名岗位' }} · {{ j.companyName || '-' }}{{ j.city ? ' · ' + j.city : '' }}{{ j.salaryText ? ' · ' + j.salaryText : '' }}</option>
            </select>
          </div>
          <button class="sm" :disabled="analyzing" @click="runAnalyze()">🚀 AI 分析</button>
        </div>
        <div style="font-size:11px;color:var(--muted);margin-top:8px;">
          提示：搜索框可快速过滤候选；没有可选岗位时，请先去岗位市场收藏或投递岗位；
          分析结果会保存到下方「历史分析记录」，可随时回看。
        </div>
      </template>
    </div>

    <div v-if="resultVisible" id="mh-result-box">
      <div class="card">
        <div class="row" style="align-items:center;gap:14px;">
          <div :style="{ width: '76px', height: '76px', borderRadius: '50%', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: '24px', fontWeight: '700', color: '#fff', background: scoreColor(resultScore), flex: 'none' }">{{ resultScore == null ? '-' : resultScore }}</div>
          <div>
            <div style="font-size:16px;font-weight:600;">{{ result.jobTitle || '未命名岗位' }} · {{ result.companyName || '-' }}</div>
            <div style="font-size:12px;color:var(--muted);margin-top:4px;">综合匹配分 0-100 · {{ resultTimeLabel }}</div>
          </div>
        </div>
        <div class="row" style="gap:12px;margin-top:14px;align-items:flex-start;">
          <div style="flex:1;min-width:0;">
            <div style="font-size:13px;font-weight:600;color:var(--green);margin-bottom:8px;">✅ 已覆盖能力（{{ coveredCount }}）</div>
            <template v-if="covered.length">
              <div v-for="c in covered" :key="c.capability" class="post-card" style="margin-bottom:8px;">
                <div class="row" style="gap:8px;">
                  <span style="flex:1;font-size:13px;">{{ c.capability || '-' }}</span>
                  <span :style="{ display: 'inline-block', padding: '2px 8px', borderRadius: '10px', fontSize: '12px', color: '#fff', background: weightColor(c.weight) }">权重 {{ pct(c.weight) }}</span>
                </div>
              </div>
            </template>
            <div v-else style="font-size:12px;color:var(--muted);padding:8px 0;">暂无已覆盖能力</div>
          </div>
          <div style="flex:1;min-width:0;">
            <div style="font-size:13px;font-weight:600;color:#e06040;margin-bottom:8px;">⚠️ 待补短板（{{ gapsCount }}）</div>
            <template v-if="gaps.length">
              <div v-for="g in gaps" :key="g.capability" class="post-card" style="margin-bottom:8px;">
                <div class="row" style="gap:8px;">
                  <span style="flex:1;font-size:13px;">{{ g.capability || '-' }}</span>
                  <span :style="{ display: 'inline-block', padding: '2px 8px', borderRadius: '10px', fontSize: '12px', color: '#fff', background: weightColor(g.weight) }">权重 {{ pct(g.weight) }}</span>
                </div>
                <div v-if="g.suggestion" style="font-size:12px;color:var(--muted);margin-top:6px;line-height:1.6;">💡 {{ g.suggestion }}</div>
              </div>
            </template>
            <div v-else style="font-size:12px;color:var(--muted);padding:8px 0;">无短板，与岗位高度契合 🎉</div>
          </div>
        </div>
        <div v-if="communityTip" style="margin-top:14px;padding:10px 12px;background:var(--bg);border-radius:8px;font-size:12px;">
          <span style="font-weight:600;">🏢 公司讨论区联动：</span>
          {{ communityTip }}
        </div>
      </div>
    </div>

    <div class="card">
      <h2>历史分析记录</h2>
      <input v-model.trim="historyKw" type="text" placeholder="🔍 搜索历史：公司 / 岗位 / 分数 / 简历号…" style="width:100%;max-width:420px;margin:6px 0 12px;">
      <div v-if="!userStore.token" class="empty"><span>登录后可查看历史分析记录</span></div>
      <template v-else-if="history.length">
        <template v-if="filteredHistory.length">
          <div v-for="h in filteredHistory" :key="h.id" class="post-card" style="margin-bottom:10px;cursor:pointer;" @click="openHistory(h.id)">
            <div class="meta">
              <span>{{ h.companyName || '-' }} · <b>{{ h.jobTitle || '未命名岗位' }}</b></span>
              <span>综合分 <b :style="{ color: scoreColor(h.score) }">{{ h.score == null ? '-' : h.score }}</b></span>
              <span>简历 #{{ h.resumeId }}</span>
              <span>时间 {{ fmtTime(h.createdAt) }}</span>
            </div>
            <div class="post-foot">
              <span style="font-size:12px;color:var(--accent);">📈 点击查看本次分析详情 →</span>
            </div>
          </div>
        </template>
        <div v-else class="empty"><span>未找到匹配的历史记录，换个关键词试试</span></div>
      </template>
      <div v-else class="empty"><span>暂无分析记录，选择简历与岗位后点击「🚀 AI 分析」生成第一份报告</span></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const resumes = ref<any[]>([])
const resumeId = ref('')
const resumeKw = ref('')
const jobs = ref<any[]>([])
const jobId = ref('')
const jobKw = ref('')
const analyzing = ref(false)

const history = ref<any[]>([])
const historyKw = ref('')

const resultVisible = ref(false)
const result = ref<any>({})
const resultTimeLabel = ref('')
let lastShownScore: number | null = null

const filteredResumes = computed(() => {
  const kw = resumeKw.value.toLowerCase()
  return resumes.value.filter((r) => !kw || String(r.id).includes(kw) || String(r.fileName || '').toLowerCase().includes(kw))
})
const filteredJobs = computed(() => {
  const kw = jobKw.value.toLowerCase()
  return jobs.value.filter((j) => !kw || String(j.id).includes(kw) || String(j.title || '').toLowerCase().includes(kw) || String(j.companyName || '').toLowerCase().includes(kw) || String(j.city || '').toLowerCase().includes(kw))
})
const filteredHistory = computed(() => {
  const kw = historyKw.value.toLowerCase()
  return history.value.filter((h) => !kw || String(h.id).includes(kw) || String(h.resumeId).includes(kw) || String(h.jobTitle || '').toLowerCase().includes(kw) || String(h.companyName || '').toLowerCase().includes(kw) || (h.score != null && String(h.score).includes(kw)))
})

const resultScore = computed(() => (result.value.score != null ? result.value.score : (result.value.result || {}).score))
const covered = computed(() => (result.value.result || {}).covered || [])
const gaps = computed(() => (result.value.result || {}).gaps || [])
const coveredCount = computed(() => covered.value.length)
const gapsCount = computed(() => gaps.value.length)
const communityTip = computed(() => {
  const community = (result.value.result || {}).community
  if (!community) return ''
  const issues = community.topIssues && community.topIssues.length ? ' · 高频问题：' + community.topIssues.map(esc).join('；') : ''
  return (result.value.companyName || '该公司') + ' 已有 ' + community.postCount + ' 帖讨论' + issues
})

function pct(w: number) {
  return Math.round((Number(w) || 0) * 100) + '%'
}
function scoreColor(s: number) {
  if (s == null) return '#8891a3'
  return s >= 80 ? '#17b26a' : s >= 60 ? '#2f7cf6' : '#e06040'
}
function weightColor(w: number) {
  const p = Number(w) || 0
  return p >= 0.8 ? '#17b26a' : p >= 0.6 ? '#2f7cf6' : '#e0a020'
}

async function init() {
  if (!userStore.token) return
  const prevResume = resumeId.value
  const prevJob = jobId.value
  try {
    const [r, j, h] = await Promise.all([
      http.get('/resumes'),
      http.get('/market/interview-jobs'),
      http.get('/match-history')
    ])
    resumes.value = r || []
    jobs.value = j || []
    history.value = h || []
    if (prevResume && resumes.value.some((x: any) => String(x.id) === prevResume)) resumeId.value = prevResume
    if (prevJob && jobs.value.some((x: any) => String(x.id) === prevJob)) jobId.value = prevJob
  } catch (e: any) {
    ElMessage.error('匹配度分析页加载失败：' + e.message)
  }
}

async function runAnalyze() {
  if (!userStore.token) return
  if (!resumeId.value) {
    ElMessage.warning('请先选择要分析的简历')
    return
  }
  if (!jobId.value) {
    ElMessage.warning('请先选择要分析的岗位（需为已收藏或已投递的岗位）')
    return
  }
  analyzing.value = true
  resultVisible.value = true
  result.value = {}
  resultTimeLabel.value = '分析中…'
  try {
    const data = await http.post('/match-history/analyze', { resumeId: Number(resumeId.value), jobId: Number(jobId.value) })
    renderResult(data, '刚刚')
    await reloadHistory()
  } catch (e: any) {
    result.value = { error: e.message }
    resultTimeLabel.value = '分析失败'
  } finally {
    analyzing.value = false
  }
}

function renderResult(d: any, timeLabel: string) {
  result.value = d || {}
  resultTimeLabel.value = timeLabel || ''
  lastShownScore = d ? (d.score != null ? d.score : (d.result || {}).score) : null
  resultVisible.value = true
  requestAnimationFrame(() => {
    const el = document.getElementById('mh-result-box')
    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
  })
}

async function reloadHistory() {
  try {
    history.value = (await http.get('/match-history')) || []
  } catch (e) {
    /* 静默失败，下次进入页面自动刷新 */
  }
}

function openHistory(id: number) {
  const h = history.value.find((x) => x.id === id)
  if (!h) return
  resultVisible.value = true
  renderResult(h, fmtTime(h.createdAt))
}

onMounted(() => {
  init()
})
</script>