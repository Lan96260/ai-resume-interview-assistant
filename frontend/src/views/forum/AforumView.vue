<template>
  <div>
    <div class="card">
      <h2>⏳ 待审核帖子</h2>
      <div style="font-size:11px;color:var(--muted);margin-bottom:10px;">发帖经 AI 审核判定为高风险后进入此列表，由管理员人工审核通过或驳回；详情页可直接下架帖子。</div>
      <div v-if="pendingLoading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!pendingPosts.length" class="empty"><span>🎉 暂无待审核帖子</span></div>
      <div v-else style="display:grid;gap:10px;">
        <div v-for="p in pendingPosts" :key="p.id" class="post-card" style="cursor:default;">
          <div class="top">
            <span class="tag ask">待审核</span>
            <span class="title">{{ p.title }}</span>
          </div>
          <div class="meta">
            <span>作者 <b>{{ p.authorNickname || '-' }}</b></span>
            <span>公司 <b>{{ p.companyName || '-' }}</b></span>
            <span>城市 <b>{{ p.city || '-' }}</b></span>
            <span>岗位 <b>{{ p.jobTitle || '-' }}</b></span>
            <span>发布 <b>{{ fmtTime(p.createdAt) }}</b></span>
            <span v-if="p.auditReason" style="color:var(--warn);">AI: {{ p.auditReason }}</span>
          </div>
          <div class="row" style="justify-content:flex-end;">
            <button class="sm" @click="reviewPost(p.id, 'approved')">✅ 通过</button>
            <button class="ghost sm danger" @click="reviewPost(p.id, 'rejected')">🚫 驳回</button>
          </div>
        </div>
        <div class="pagination" style="margin-top:6px;">
          <button class="ghost sm" :disabled="pendingPage <= 1" @click="pendingPage--; loadPending()">‹</button>
          <span>第 {{ pendingPage }} 页</span>
          <button class="ghost sm" :disabled="pendingPosts.length < 10" @click="pendingPage++; loadPending()">›</button>
        </div>
      </div>
    </div>

    <div class="card">
      <h2>🚩 待处理举报</h2>
      <div style="font-size:11px;color:var(--muted);margin-bottom:10px;">用户举报帖子和评论，由管理员人工核实处理。</div>
      <div v-if="reportLoading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!reports.length" class="empty"><span>🎉 暂无待处理举报</span></div>
      <div v-else style="display:grid;gap:10px;">
        <div v-for="r in reports" :key="r.id" class="post-card" style="cursor:default;">
          <div class="top">
            <span class="tag avoid">举报</span>
            <span class="title">{{ r.targetTitle || '-' }}</span>
          </div>
          <div class="meta">
            <span>对象 <b>{{ r.targetType === 'comment' ? '评论' : '帖子' }}</b> #{{ r.targetId }}</span>
            <span>理由 <b>{{ r.reasonLabel || '-' }}</b></span>
            <span>举报人 <b>{{ r.reporterNickname || '-' }}</b></span>
            <span>时间 <b>{{ fmtTime(r.createdAt) }}</b></span>
          </div>
          <div v-if="r.targetSnippet" style="font-size:12px;color:var(--muted);"><span class="hint">内容：</span>{{ r.targetSnippet }}</div>
          <div v-if="r.detail" style="font-size:12px;color:var(--muted);"><span class="hint">补充说明：</span>{{ r.detail }}</div>
          <div class="row" style="justify-content:flex-end;">
            <button class="sm" @click="handleReport(r.id, 'ok')">✅ 举报通过</button>
            <button class="ghost sm danger" @click="handleReport(r.id, 'ignore')">🚫 举报不通过</button>
          </div>
        </div>
        <div class="pagination" style="margin-top:6px;">
          <button class="ghost sm" :disabled="reportPage <= 1" @click="reportPage--; loadReports()">‹</button>
          <span>第 {{ reportPage }} 页</span>
          <button class="ghost sm" :disabled="reports.length < 10" @click="reportPage++; loadReports()">›</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime } from '@/utils/format'

const userStore = useUserStore()

const pendingPosts = ref<any[]>([])
const pendingLoading = ref(false)
const pendingPage = ref(1)
const reports = ref<any[]>([])
const reportLoading = ref(false)
const reportPage = ref(1)

async function loadPending() {
  if (!userStore.token) return
  pendingLoading.value = true
  try {
    const d = await http.get('/admin/posts/pending?page=' + pendingPage.value + '&size=10')
    pendingPosts.value = d.records || []
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    pendingLoading.value = false
  }
}
async function loadReports() {
  if (!userStore.token) return
  reportLoading.value = true
  try {
    const d = await http.get('/admin/reports?status=open&page=' + reportPage.value + '&size=10')
    reports.value = d.records || []
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    reportLoading.value = false
  }
}
async function reviewPost(id: number, action: string) {
  let reason = ''
  if (action === 'rejected') {
    const input = window.prompt('请输入驳回原因（可留空）：')
    if (input == null) return
    reason = input.trim()
  }
  try {
    await http.post('/admin/posts/' + id + '/review', { action, reason })
    ElMessage.success(action === 'approved' ? '帖子已通过审核' : '帖子已驳回')
    pendingPage.value = 1
    loadPending()
  } catch (e: any) {
    ElMessage.error('操作失败：' + e.message)
  }
}
async function handleReport(id: number, action: string) {
  let reason = ''
  if (action === 'ignore') {
    const input = window.prompt('请输入举报不通过的理由（将告知举报方）：')
    if (input == null) return
    reason = (input || '').trim()
    if (!reason) {
      ElMessage.warning('请填写举报不通过的理由')
      return
    }
  }
  try {
    const qs = reason ? '&reason=' + encodeURIComponent(reason) : ''
    await http.post('/admin/reports/' + id + '/action?action=' + action + qs)
    ElMessage.success(action === 'ok' ? '举报通过，内容已下架' : '举报不通过，内容继续保留')
    reportPage.value = 1
    loadReports()
  } catch (e: any) {
    ElMessage.error('操作失败：' + e.message)
  }
}

onMounted(() => {
  Promise.all([loadPending(), loadReports()])
})
defineExpose({ refresh: () => Promise.all([loadPending(), loadReports()]) })
</script>