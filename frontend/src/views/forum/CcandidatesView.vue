<template>
  <div>
    <div class="card">
      <h2>候选人管理</h2>
      <div class="row" style="gap:6px;">
        <span
          v-for="s in STATUSES"
          :key="s[0]"
          class="pill"
          :class="{ active: status === s[0] }"
          @click="setStatus(s[0])"
        >{{ s[1] }}</span>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!list.length" class="empty" style="margin-top:10px;"><span>暂无候选人</span></div>
      <div v-else style="display:grid; gap:10px;margin-top:10px;">
        <div v-for="a in list" :key="a.id" class="job-card" style="cursor:default;">
          <div class="top">
            <div style="flex:1;min-width:0;">
              <div class="row" style="gap:6px;">
                <span style="font-size:14px;font-weight:600;">{{ a.studentName || '-' }}</span>
                <span v-html="apSt(a.status)"></span>
              </div>
              <div class="t2">投递「{{ a.jobTitle || '-' }}」 · {{ a.companyName || '' }} · {{ a.salaryText || '-' }}</div>
            </div>
            <button class="ghost sm" @click="chatWithStudent(a.userId)">💬 沟通</button>
          </div>
          <div class="meta" style="font-size:11px;color:var(--muted);display:flex;flex-wrap:wrap;gap:8px;">
            <span>🎓 {{ a.school || '未填写学校' }} {{ a.major || '' }}</span>
            <span>📞 {{ a.phone || '-' }}</span>
            <span>投递 {{ fmtTime(a.applyAt) }}</span>
          </div>
          <div v-if="a.note" class="snippet" style="color:var(--accent);">备注：{{ a.note }}</div>
          <div v-if="a.status === 'interview_invited'" class="snippet" style="color:var(--warn);">📅 已发面试邀请，记得跟进候选人</div>
          <div class="foot">
            <span style="font-size:11px;color:var(--muted);">上次更新 {{ fmtTime(a.lastUpdateAt) }}</span>
            <div v-if="a.status === 'submitted' || a.status === 'viewed' || a.status === 'interview_invited'" class="row" style="gap:6px;">
              <template v-if="a.status === 'submitted'">
                <button class="sm" @click="confirmAction(a.id, 'viewed')">👁 查看资料</button>
              </template>
              <template v-if="a.status === 'submitted' || a.status === 'viewed'">
                <button class="ghost sm" @click="interview(a.id)">📅 约面试</button>
              </template>
              <button class="ghost sm" @click="confirmAction(a.id, 'hired')">✅ 录用</button>
              <button class="ghost sm danger" @click="confirmAction(a.id, 'rejected')">🚫 拒绝</button>
            </div>
          </div>
        </div>
      </div>
      <div class="pagination" style="margin-top:10px;">
        <button class="ghost sm" :disabled="page <= 1" @click="flip(-1)">‹</button>
        <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
        <button class="ghost sm" :disabled="page >= totalPages" @click="flip(1)">›</button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const STATUSES: [string, string][] = [
  ['', '全部'], ['submitted', '新投递'], ['viewed', '已查看'],
  ['interview_invited', '约面试'], ['hired', '录用'], ['rejected', '拒绝']
]

const status = ref('')
const page = ref(1)
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / 12)))

function apSt(st: string) {
  const m: Record<string, [string, string]> = {
    submitted: ['待查看', 'ap-submitted'],
    viewed: ['已查看', 'ap-viewed'],
    interview_invited: ['约面试', 'ap-interview_invited'],
    hired: ['已录用', 'ap-hired'],
    rejected: ['未通过', 'ap-rejected'],
    withdrawn: ['已撤回', 'ap-withdrawn']
  }
  const x = m[st] || [st || '', '']
  return `<span class="st-tag ${x[1]}">${x[0]}${st === 'interview_invited' ? ' 📅' : ''}</span>`
}

async function load(lp = 1) {
  if (!userStore.token) return
  loading.value = true
  page.value = lp
  try {
    const d = await http.get('/market/company/candidates?status=' + encodeURIComponent(status.value) + '&page=' + lp + '&size=12')
    list.value = d.records || []
    total.value = d.total || 0
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
function setStatus(s: string) {
  status.value = s
  load(1)
}
function flip(d: number) {
  load(Math.max(1, page.value + d))
}
function refresh() {
  load(page.value)
}
async function candAction(id: number, st: string, note: string) {
  try {
    await http.put('/market/company/candidates/' + id + '/status', { status: st, note: note || '' })
    ElMessage.success('操作成功')
    refresh()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function interview(id: number) {
  const note = await promptInterview()
  if (note == null) return
  await candAction(id, 'interview_invited', note.trim())
}
function promptInterview(): Promise<string | null> {
  return new Promise((resolve) => {
    const v = window.prompt('填写面试安排（如：今天 14:00 线下 / 明天 10:00 视频面试）：')
    resolve(v)
  })
}
async function confirmAction(id: number, st: string) {
  const tip = {
    viewed: '确认已查看该候选人资料？',
    hired: '确认录用该候选人？',
    rejected: '确认拒绝该候选人？（候选人可见）'
  }[st] || '确认执行该操作？'
  try {
    await ElMessageBox.confirm(tip, '候选人操作', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  await candAction(id, st, '')
}
function chatWithStudent(uid: number) {
  if (!userStore.token) {
    ElMessage.warning('登录后进入消息')
    return
  }
  router.push({ path: '/forum', query: { view: 'chat', student: String(uid) } })
}

onMounted(() => {
  load(1)
})
defineExpose({ refresh })
</script>

<style scoped>
/* 操作按钮通过 v-html 渲染，需全局样式补充 */
</style>