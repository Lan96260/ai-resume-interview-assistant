<template>
  <div class="card">
    <h2>我的投递</h2>
    <div class="row" style="gap:6px;margin-bottom:12px;">
      <span class="pill" :class="{ active: statusSel === '' }" @click="setStatus('')">全部</span>
      <span class="pill" :class="{ active: statusSel === 'submitted' }" @click="setStatus('submitted')">待查看</span>
      <span class="pill" :class="{ active: statusSel === 'viewed' }" @click="setStatus('viewed')">已查看</span>
      <span class="pill" :class="{ active: statusSel === 'interview_invited' }" @click="setStatus('interview_invited')">约面试</span>
      <span class="pill" :class="{ active: statusSel === 'hired' }" @click="setStatus('hired')">已录用</span>
      <span class="pill" :class="{ active: statusSel === 'rejected' }" @click="setStatus('rejected')">未通过</span>
      <span class="pill" :class="{ active: statusSel === 'withdrawn' }" @click="setStatus('withdrawn')">已撤回</span>
    </div>
    <div v-if="!userStore.token" class="empty">
      <span>登录后查看投递记录</span>
      <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
    </div>
    <template v-else>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!records.length" class="empty">
        <span>还没有投递记录</span>
        <button class="ghost sm" @click="$router.push('/forum?view=market')">去逛岗位</button>
      </div>
      <div v-else style="display:grid;gap:10px;">
        <div v-for="a in records" :key="a.id" class="card" style="margin:0;padding:14px 16px;cursor:default;">
          <div class="top">
            <span class="logo" :style="{ background: 'var(--' + (a.logoColor || 'accent') + ')' }">{{ logoText(a) }}</span>
            <div style="flex:1;min-width:0;">
              <div class="row" style="gap:6px;"><span style="font-size:14px;font-weight:600;">{{ a.jobTitle || '-' }}</span> <span :class="appStClass(a.status)">{{ appStText(a.status) }}</span></div>
              <div style="font-size:12px;color:var(--muted);">{{ a.companyName || '' }}{{ a.companyName && (a.workType || a.city) ? ' · ' : '' }}{{ workTypeLabel(a.workType) }}{{ (a.workType || a.city) ? ' · ' : '' }}{{ a.city || '' }}</div>
            </div>
            <span class="price" style="font-size:14px;">{{ a.salaryText || '-' }}</span>
          </div>
          <div class="meta" style="font-size:11px;color:var(--muted);margin-top:4px;">
            <span>投递 {{ fmtTime(a.applyAt) }}{{ a.lastUpdateAt ? ' · 更新 ' + fmtTime(a.lastUpdateAt) : '' }}</span>
          </div>
          <div v-if="a.note" class="snippet" style="color:var(--accent);">💬 企业备注：{{ a.note }}</div>
          <div v-if="a.status === 'interview_invited'" class="snippet" style="color:var(--warn);">📅 企业已向你发出面试邀请，保持电话/消息畅通</div>
          <div class="foot" style="margin-top:6px;">
            <span style="font-size:11px;color:var(--muted);">{{ a.status === 'hired' ? '🎉 恭喜被录用，记得确认到岗时间' : a.status === 'rejected' ? '已结束，可继续看看其他岗位' : '' }}</span>
            <div class="row" style="gap:6px;">
              <button class="ghost sm" style="flex:none;" @click="openJob(a.jobId)">查看岗位</button>
              <button v-if="needWithdraw(a)" class="ghost sm danger" style="flex:none;" @click="withdraw(a.id)">撤销投递</button>
            </div>
          </div>
        </div>
      </div>
    </template>
    <div v-if="userStore.token && !loading" class="pagination" style="margin-top:12px;">
      <button class="ghost sm" :disabled="page <= 1" @click="flip(-1)">‹</button>
      <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
      <button class="ghost sm" :disabled="page >= totalPages" @click="flip(1)">›</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { openMarketJob } from '@/utils/jobNav'
import { useUserStore } from '@/stores/user'
import { fmtTime } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const records = ref<any[]>([])
const loading = ref(false)
const page = ref(1)
const totalPages = ref(1)
const statusSel = ref('')

const WORKTYPE: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
function workTypeLabel(wt: string) {
  return WORKTYPE[wt] || wt || ''
}
function logoText(a: any) {
  const t = ((a.companyName || '企') as string).trim()
  return t.charAt(0) || '企'
}
function appStText(st: string) {
  const m: Record<string, string> = {
    submitted: '待查看',
    viewed: '已查看',
    interview_invited: '约面试 📅',
    hired: '已录用',
    rejected: '未通过',
    withdrawn: '已撤回'
  }
  return m[st] || st || ''
}
function appStClass(st: string) {
  const base = { display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: '11px', borderRadius: '6px', padding: '2px 8px', fontWeight: '600' as const }
  const map: Record<string, { background: string; color: string }> = {
    submitted: { background: 'rgba(107,122,147,.12)', color: 'var(--muted)' },
    viewed: { background: 'rgba(107,122,147,.12)', color: 'var(--muted)' },
    interview_invited: { background: 'rgba(245,158,11,.16)', color: 'var(--warn)' },
    hired: { background: 'rgba(23,178,106,.14)', color: 'var(--ok)' },
    rejected: { background: 'rgba(229,72,77,.12)', color: 'var(--danger)' },
    withdrawn: { background: 'rgba(107,122,147,.12)', color: 'var(--muted)' }
  }
  return { ...base, ...(map[st] || { background: 'var(--panel2)', color: 'var(--muted)' }) }
}
function needWithdraw(a: any) {
  return a.status === 'submitted' || a.status === 'viewed'
}

async function loadApplies() {
  if (!userStore.token) return
  loading.value = true
  try {
    const q = `/market/applies/mine?status=${encodeURIComponent(statusSel.value)}&page=${page.value}&size=12`
    const data = await http.get(q)
    records.value = data.records || []
    totalPages.value = Math.max(1, Math.ceil((data.total || 0) / 12))
  } catch (e: any) {
    records.value = []
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
function setStatus(s: string) {
  statusSel.value = s
  page.value = 1
  loadApplies()
}
function flip(delta: number) {
  page.value = Math.max(1, page.value + delta)
  loadApplies()
}
async function withdraw(id: number) {
  try {
    await ElMessageBox.confirm('确定撤销该投递？撤回后企业将无法再看到你的资料。', '撤销投递', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/applies/' + id + '/withdraw')
    ElMessage.success('已撤销投递')
    loadApplies()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function openJob(id: number) {
  openMarketJob(router, id)
}

onMounted(() => {
  if (userStore.token) loadApplies()
})

defineExpose({ refresh: () => { if (userStore.token) loadApplies() } })
</script>