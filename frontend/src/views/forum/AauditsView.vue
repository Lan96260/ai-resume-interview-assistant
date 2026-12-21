<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">企业管理</h2>
        <div class="row" style="gap:6px;margin-left:auto;">
          <span class="pill" :class="{ active: status === 'pending' }" @click="setStatus('pending')">待审核</span>
          <span class="pill" :class="{ active: status === 'done' }" @click="setStatus('done')">已处理</span>
        </div>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!list.length" class="empty" style="margin-top:10px;"><span>暂无审核记录</span></div>
      <div v-else style="display:grid; gap:10px;margin-top:10px;">
        <div v-for="a in list" :key="a.id" class="job-card" style="cursor:default;">
          <div class="top">
            <span v-if="a.status === 'done' && a.result === 'approved'" class="st-tag st-ok">✅ 已通过</span>
            <span v-else-if="a.status === 'done'" class="st-tag st-danger">🚫 已驳回</span>
            <span v-else class="st-tag st-warn">待审核</span>
            <div style="flex:1;min-width:0;">
              <div class="t1" style="font-size:14px;">{{ a.title || '-' }}</div>
              <div class="t2">{{ a.companyName || '' }} · {{ a.category || '' }} · 提交 {{ fmtTime(a.submitAt) }}</div>
            </div>
            <span v-if="riskOf(a)" class="st-tag" :class="riskOf(a)[1]">{{ riskOf(a)[0] }}</span>
          </div>
          <div v-if="a.riskReason" style="font-size:11px;color:var(--warn);margin-top:6px;">🤖 AI 判定理由：{{ a.riskReason }}</div>
          <div v-if="a.job" class="meta" style="font-size:12px;color:var(--muted);">
            <span>{{ workTypeLabel(a.job.workType) }} · {{ a.job.salaryText || '-' }} · {{ a.job.city || '' }} · 📮 {{ a.job.applyCount || 0 }}</span>
          </div>
          <div v-if="a.job" class="snippet" style="-webkit-line-clamp:3;display:-webkit-box;-webkit-box-orient:vertical;overflow:hidden;">{{ a.job.description || '' }}</div>
          <template v-if="a.status === 'done'">
            <div class="meta" style="font-size:11px;color:var(--muted);">处理时间 {{ fmtTime(a.checkedAt) }}<template v-if="a.description"> · 说明：{{ a.description }}</template></div>
          </template>
          <div v-else class="foot">
            <span style="font-size:11px;color:var(--muted);">审核通过后岗位立即上架</span>
            <div class="row" style="gap:6px;">
              <button class="sm" @click="auditAction(a.id, 'approved')">✅ 通过上架</button>
              <button class="ghost sm danger" @click="auditReject(a.id)">🚫 驳回</button>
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

    <div class="card">
      <h2>企业资料审核</h2>
      <div style="font-size:12px;color:var(--muted);margin-bottom:8px;">企业保存资料后需管理员审核；审核通过后企业才能发布岗位招聘。</div>
      <div v-if="companyAudit.length === 0" class="empty"><span>🎉 暂无企业资料待审核</span></div>
      <div v-else style="display:grid; gap:10px;">
        <div v-for="c in companyAudit" :key="c.userId" class="post-card" style="cursor:default;">
          <div class="top">
            <span class="tag ask">企业资料</span>
            <span style="font-size:14px;font-weight:600;">{{ c.companyName || '-' }}</span>
          </div>
          <div class="meta">
            <span>联系人 <b>{{ c.contactName || '-' }}</b></span>
            <span>电话 <b>{{ c.contactPhone || '-' }}</b></span>
            <span>邮箱 <b>{{ c.email || '-' }}</b></span>
            <span>行业 <b>{{ c.industryList || c.industry || '-' }}</b></span>
            <span>注册 <b>{{ fmtTime(c.createdAt) }}</b></span>
          </div>
          <div class="meta">
            <span>状态 <b>{{ c.auditStatus === 'pending' ? '⏳ 待审核' : c.auditStatus === 'approved' ? '✅ 已通过' : '🚫 已驳回' }}</b></span>
            <span v-if="c.auditReason" style="color:var(--warn);">原因：{{ c.auditReason }}</span>
          </div>
          <div v-if="c.companyDesc" style="font-size:12px;color:var(--muted);"><span class="hint">简介：</span>{{ c.companyDesc }}</div>
          <div v-if="c.businessLicenseUrl" style="font-size:12px;color:var(--muted);margin-top:4px;">
            <span class="hint">附件：</span>
            <a :href="c.businessLicenseUrl" target="_blank" rel="noopener" @click.stop>📎 查看营业执照/证明</a>
          </div>
          <div v-if="c.avatarUrl" style="font-size:12px;color:var(--muted);margin-top:4px;">
            <span class="hint">头像：</span>
            <a :href="c.avatarUrl" target="_blank" rel="noopener" @click.stop>查看头像附件</a>
          </div>
          <div class="row" style="justify-content:flex-end;">
            <button class="sm" @click="companyAuditAction(c.userId, 'approve')">✅ 通过</button>
            <button class="ghost sm danger" @click="companyAuditReject(c.userId)">🚫 驳回</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime } from '@/utils/format'

const userStore = useUserStore()

const RISK: Record<string, [string, string]> = {
  low: ['低风险', 'st-ok'],
  medium: ['中风险', 'st-warn'],
  high: ['高风险', 'st-danger']
}
const WORKTYPE: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
const workTypeLabel = (wt: string) => WORKTYPE[wt] || wt || ''

const status = ref('pending')
const page = ref(1)
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const companyAudit = ref<any[]>([])

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / 12)))
const riskOf = (a: any) => (RISK[a.risk] || null)

async function load(lp = 1) {
  if (!userStore.token) return
  loading.value = true
  page.value = lp
  try {
    const d = await http.get('/market/admin/audits?status=' + encodeURIComponent(status.value) + '&page=' + lp + '&size=12')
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
async function loadCompanyAudits() {
  try {
    const d = await http.get('/market/admin/company-audits')
    const list2 = d.records || d || []
    companyAudit.value = Array.isArray(list2) ? list2 : []
  } catch (e) {
    /* ignore */
  }
}
async function auditAction(id: number, result: string, description = '') {
  try {
    await http.post('/market/admin/audits/' + id + '/action', { result, description })
    ElMessage.success(result === 'approved' ? '已通过上架' : '已驳回')
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function auditReject(id: number) {
  const desc = window.prompt('填写驳回理由（企业端可见）：')
  if (desc == null) return
  if (!desc.trim()) {
    ElMessage.warning('驳回理由不能为空')
    return
  }
  await auditAction(id, 'rejected', desc.trim())
}
async function companyAuditAction(userId: number, result: string, reason = '') {
  try {
    const qs = new URLSearchParams({ action: result })
    if (reason) qs.set('reason', reason)
    await http.post('/market/admin/company-audits/' + userId + '/action?' + qs.toString())
    ElMessage.success(result === 'approve' ? '企业资料已通过，可发布岗位' : '已驳回企业资料')
    loadCompanyAudits()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function companyAuditReject(userId: number) {
  const reason = window.prompt('填写驳回原因（企业端可见）：')
  if (reason == null) return
  if (!reason.trim()) {
    ElMessage.warning('驳回原因不能为空')
    return
  }
  companyAuditAction(userId, 'reject', reason.trim())
}

onMounted(() => {
  Promise.all([load(1), loadCompanyAudits()])
})
defineExpose({ refresh: () => Promise.all([load(page.value), loadCompanyAudits()]) })
</script>