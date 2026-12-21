<template>
  <div v-if="modelValue" class="modal-mask" @click.self="closeAll">
    <div class="modal modal-wide" style="max-width:640px;max-height:88vh;display:flex;flex-direction:column;">
      <div class="detail-head">
        <span class="back-link" @click="$emit('update:modelValue', false)">← 返回列表</span>
        <div class="row" style="gap:6px;">
          <button
            v-if="userStore.isLogin"
            class="ghost sm"
            :class="{ on: detail?.favorited }"
            @click="toggleDetailFav"
          >{{ detail?.favorited ? '★ 已收藏' : '☆ 收藏' }}</button>
          <button
            v-if="userStore.isLogin && detail?.status === 'published'"
            class="ghost sm danger"
            @click="openReportModal"
          >举报</button>
          <button
            v-if="userStore.user?.role === 'admin'"
            class="ghost sm danger"
            @click="adminOfflinePost"
          >下架</button>
        </div>
      </div>

      <div ref="bodyEl" class="detail-body" style="flex:1;overflow:auto;padding-right:4px;">
        <div v-if="loading" style="padding:40px;text-align:center;color:var(--muted);font-size:13px;">加载中…</div>
        <template v-else-if="detail">
          <div class="top" style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-bottom:10px;">
            <span class="tag" :class="detail.tag">{{ tagLabel(detail.tag) }}</span>
            <span class="pill" style="cursor:default;padding:2px 8px;">{{ detail.companyName || '未绑定公司' }}{{ detail.industry ? ' · ' + detail.industry : '' }}</span>
            <span class="pill" style="cursor:default;padding:2px 8px;">{{ detail.province || '' }} {{ shortCity(detail.city) }}</span>
            <span class="pill" style="cursor:default;padding:2px 8px;">{{ claimLabel(detail.claimType) }}陈述</span>
          </div>
          <div class="detail-title" style="font-size:17px;font-weight:600;line-height:1.5;">{{ detail.title }}</div>
          <div class="meta" style="margin:8px 0 12px;">
            <span>作者 <b>{{ detail.authorNickname || '匿名' }}</b></span>
            <span>岗位 <b>{{ detail.jobTitle || '-' }}</b></span>
            <span>🕐 {{ fmtTime(detail.createdAt) }}</span>
            <span>💬 {{ detail.commentCount || 0 }} · 👍 {{ detail.likeCount || 0 }}</span>
          </div>
          <p
            v-if="detail.status !== 'published'"
            style="color:var(--warn);font-size:12px;"
          >该帖当前状态：{{ statusLabel(detail.status) }}{{ detail.auditReason ? '（' + detail.auditReason + '）' : '' }}</p>
          <div class="detail-content" style="white-space:pre-wrap;">{{ detail.content }}</div>
        </template>

        <!-- 公司问题聚合摘要 -->
        <div v-if="companySummary && companySummary.issues?.length" class="card" style="margin-top:14px;">
          <h2>AI 公司问题聚合摘要 · {{ companySummary.companyName }}</h2>
          <p style="font-size:11px;color:var(--muted);margin-bottom:8px;">共 {{ companySummary.postCount }} 篇相关帖 · AI 归纳高频问题（{{ fmtTime(companySummary.generatedAt) }} 生成）</p>
          <div class="issue-list">
            <div
              v-for="i in companySummary.issues"
              :key="i.name"
              class="issue-item"
            >{{ i.name }}<span class="cnt">被提及 {{ i.mentionCount || 0 }} 次</span></div>
          </div>
        </div>

        <!-- 评论 -->
        <div class="detail-head" style="margin-top:16px;">
          <h3 style="margin:0;">评论</h3>
        </div>
        <div style="margin-top:4px;">
          <div v-if="commentsLoading" style="font-size:12px;color:var(--muted);padding:8px 0;">加载评论…</div>
          <template v-else-if="comments.length">
            <div v-for="c in comments" :key="c.id" class="comment-item">
              <div class="who"><b>{{ c.authorNickname }}</b> · {{ fmtTime(c.createdAt) }}</div>
              <div>{{ c.content }}</div>
              <p v-if="c.status !== 'published'" style="font-size:11px;color:var(--warn);">状态：{{ c.status }}</p>
            </div>
          </template>
          <p v-else style="font-size:12px;color:var(--muted);padding:8px 0;">暂无评论，抢沙发～</p>
        </div>
        <p v-if="detail && detail.status && detail.status !== 'published'" style="font-size:12px;color:var(--muted);margin-top:10px;">
          该帖当前状态为「{{ statusLabel(detail.status) }}」，仅作者可查看，暂不支持评论。
        </p>
        <div v-else-if="detail" class="row" style="margin-top:10px;">
          <el-input
            v-model="commentInput"
            placeholder="友善发言，AI 审核通过后展示（1000 字内）"
            maxlength="1000"
            :disabled="commenting"
            @keyup.enter="postComment"
          />
          <button class="primary" style="margin-left:8px;flex:none;" :disabled="commenting" @click="postComment">{{ commenting ? '发表中…' : '发表' }}</button>
        </div>
      </div>
    </div>

    <!-- 举报弹窗 -->
    <div v-if="reportOpen" class="modal-mask" style="position:fixed;inset:0;z-index:60;" @click.self="reportOpen = false">
      <div class="modal" style="max-width:440px;">
        <h3 style="margin:0 0 10px;">举报该帖子</h3>
        <el-select v-model="reportReason" style="width:100%;">
          <el-option label="虚假信息 / 不实内容" value="false_info" />
          <el-option label="人身攻击 / 辱骂" value="attack" />
          <el-option label="泄露个人隐私" value="privacy" />
          <el-option label="广告营销" value="ad" />
          <el-option label="违法违规内容" value="illegal" />
          <el-option label="其他问题" value="other" />
        </el-select>
        <textarea
          v-model="reportDetail"
          rows="3"
          placeholder="补充说明（可选，500 字内）"
          maxlength="500"
          style="width:100%;box-sizing:border-box;margin:10px 0;resize:vertical;"
        ></textarea>
        <div class="row" style="justify-content:flex-end;">
          <button class="ghost sm" @click="reportOpen = false">取消</button>
          <button class="sm" style="background:var(--danger);" @click="submitReport">提交举报</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, tagLabel, claimLabel, shortCity } from '@/utils/format'

function statusLabel(s: string): string {
  const map: Record<string, string> = {
    published: '已发布',
    pending: '审核中',
    auditing: '审核中',
    rejected: '已被驳回',
    offline: '已下架'
  }
  return map[s] || s
}

const props = defineProps<{ modelValue: boolean; postId: number | null }>()
const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'changed'): void
}>()

const userStore = useUserStore()

const detail = ref<any>(null)
const loading = ref(false)
const comments = ref<any[]>([])
const commentsLoading = ref(false)
const commentInput = ref('')
const commenting = ref(false)
const companySummary = ref<any>(null)
const reportOpen = ref(false)
const reportReason = ref('false_info')
const reportDetail = ref('')

watch(
  () => props.modelValue,
  (open) => {
    if (open && props.postId != null) {
      loadDetail(props.postId)
    } else if (!open) {
      detail.value = null
      comments.value = []
      companySummary.value = null
    }
  }
)

async function loadDetail(id: number) {
  loading.value = true
  try {
    detail.value = await http.get('/forum/posts/' + id)
    loadComments(id)
    loadCompanySummary(detail.value.companyId)
  } catch (e: any) {
    ElMessage.error('详情加载失败：' + e.message)
  } finally {
    loading.value = false
  }
}
async function loadCompanySummary(companyId: number | null) {
  if (!companyId) return
  try {
    companySummary.value = await http.get('/companies/' + companyId + '/summary')
  } catch (e) {
    companySummary.value = null
  }
}
async function loadComments(id: number) {
  commentsLoading.value = true
  try {
    const data = await http.get(`/forum/posts/${id}/comments?page=1&size=50`)
    comments.value = data.records || []
  } catch (e: any) {
    comments.value = []
    ElMessage.error('评论加载失败：' + e.message)
  } finally {
    commentsLoading.value = false
  }
}
async function postComment() {
  if (!userStore.token) {
    ElMessage.warning('评论需要登录')
    return
  }
  const text = commentInput.value.trim()
  if (!text) { ElMessage.warning('请输入评论内容'); return }
  commenting.value = true
  try {
    await http.post(`/forum/posts/${props.postId}/comments`, { content: text })
    commentInput.value = ''
    loadComments(props.postId!)
    ElMessage.success('评论已提交（AI 审核通过后展示）')
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    commenting.value = false
  }
}
async function toggleDetailFav() {
  if (!userStore.token) { ElMessage.warning('收藏需要登录'); return }
  if (!detail.value) return
  const isOn = detail.value.favorited
  try {
    await http.request({ url: `/forum/posts/${props.postId}/favorite`, method: isOn ? 'DELETE' : 'PUT' })
    detail.value.favorited = !isOn
    ElMessage.success(isOn ? '已取消收藏' : '已收藏')
    emit('changed')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function adminOfflinePost() {
  if (userStore.user?.role !== 'admin' || !props.postId) return
  try {
    const reason = (await ElMessageBox.prompt('请输入下架原因（该原因会展示给用户）：', '下架帖子', {
      inputValue: '管理员下架',
      inputValidator: (v) => (v && v.trim() ? true : '原因不能为空')
    })).value.trim() || '管理员下架'
    await http.post(`/forum/admin/posts/${props.postId}/offline?reason=${encodeURIComponent(reason)}`)
    ElMessage.success('帖子已下架')
    emit('changed')
    emit('update:modelValue', false)
  } catch (e: any) {
    if (e !== 'cancel') ElMessage.error(e.message || e)
  }
}
function openReportModal() {
  if (!userStore.token) { ElMessage.warning('举报需要登录'); return }
  if (detail.value && detail.value.status !== 'published') { ElMessage.warning('该帖子当前状态不可举报'); return }
  reportDetail.value = ''
  reportReason.value = 'false_info'
  reportOpen.value = true
}
async function submitReport() {
  try {
    await http.post('/forum/reports', {
      targetType: 'post',
      targetId: props.postId,
      reason: reportReason.value,
      detail: reportDetail.value.trim() || null
    })
    ElMessage.success('举报已提交，感谢反馈')
    reportOpen.value = false
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function closeAll() {
  if (reportOpen.value) { reportOpen.value = false; return }
  emit('update:modelValue', false)
}
</script>

<style scoped>
.detail-body::-webkit-scrollbar {
  width: 8px;
}
.detail-body::-webkit-scrollbar-thumb {
  background: var(--line);
  border-radius: 4px;
}
</style>