<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">人才市场</h2>
        <div style="font-size:12px;color:var(--muted);margin-right:auto;margin-left:10px;">浏览求职者公开资料，可收藏、沟通并主动发出岗位邀请</div>
      </div>
      <div class="row" style="gap:8px;margin-top:10px;">
        <input v-model.trim="kw" type="text" placeholder="搜索昵称 / 学校 / 专业关键词" style="flex:2;" @keyup.enter="search()">
        <span class="pill" :class="{ active: onlyFav }" @click="toggleFavOnly()">⭐ 仅看已收藏</span>
        <button class="ghost sm" @click="search()">搜索</button>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!list.length" class="empty" style="margin-top:10px;"><span>暂未找到求职者</span></div>
      <div v-else style="display:grid; gap:10px;margin-top:10px;">
        <div
          v-for="c in list"
          :key="c.id"
          class="job-card"
          style="cursor:pointer;"
          @click="openCandidate(c.id)"
        >
          <div class="top">
            <span class="logo" :title="c.nickname" :style="{ background: 'var(--' + (c.avatarColor || 'accent') + ')' }">{{ logoText(c.nickname || c.phone) }}</span>
            <div style="flex:1;min-width:0;">
              <div class="t1">{{ c.nickname || '求职者' }}<span v-if="c.favorited" style="font-size:11px;color:var(--ok);"> ⭐</span></div>
              <div class="t2">{{ c.school || '未填写学校' }} · {{ c.major || '未填写专业' }}<template v-if="c.applyCount"> · 📮 投递 {{ c.applyCount }} 次</template></div>
            </div>
            <span style="font-size:11px;color:var(--muted);">{{ fmtTime(c.createdAt).slice(0, 10) }}</span>
          </div>
          <div class="foot">
            <span style="font-size:11px;color:var(--muted);">Talent · 点击查看详情</span>
            <span class="row" style="gap:4px;">
              <button class="ghost sm" @click.stop="toggleFav(c.id)">{{ c.favorited ? '⭐ 已收藏' : '☆ 收藏' }}</button>
              <button class="sm" @click.stop="openInvite(c.id)">✉️ 发邀请</button>
            </span>
          </div>
        </div>
      </div>
      <div class="pagination" style="margin-top:10px;">
        <button class="ghost sm" :disabled="page <= 1" @click="flip(-1)">‹</button>
        <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
        <button class="ghost sm" :disabled="page >= totalPages" @click="flip(1)">›</button>
      </div>
    </div>

    <!-- 候选人详情弹窗 -->
    <div v-if="detOpen" class="modal-mask" @click.self="detOpen = false">
      <div class="modal modal-wide">
        <div class="detail-head" style="margin-bottom:12px;">
          <span class="back-link" @click="detOpen = false">← 返回</span>
          <h3 style="margin:0;">求职者详情</h3>
          <div class="row" style="gap:6px;margin-left:auto;">
            <button class="ghost sm" @click="toggleFavFromModal">{{ detFavorited ? '⭐ 已收藏' : '☆ 收藏' }}</button>
            <button class="sm" @click="openInvite(detCandidate.id)">✉️ 发邀请</button>
            <button v-if="detBlacklisted" class="ghost sm" @click="removeFromBlacklist">✅ 移出黑名单</button>
            <button v-else class="ghost sm danger" @click="addToBlacklist">🖤 加入黑名单</button>
          </div>
        </div>
        <div class="detail-head" style="margin-bottom:12px;">
          <div class="row" style="gap:10px;">
            <span class="logo" :style="{ background: 'var(--' + (detCandidate.avatarColor || 'accent') + ')' }">{{ logoText(detCandidate.nickname || detCandidate.phone) }}</span>
            <div>
              <div class="detail-title" style="font-size:17px;">{{ detCandidate.nickname || '求职者' }}<span v-if="detBlacklisted" style="font-size:11px;color:var(--danger);"> 🖤 黑名单</span></div>
              <div class="meta" style="font-size:12px;color:var(--muted);">{{ detFavorited ? '已被你收藏 ⭐' : '未收藏' }}</div>
            </div>
          </div>
        </div>
        <div v-if="detCandidate.phone" class="meta" style="font-size:12px;color:var(--muted);margin-bottom:10px;">
          <span>📱 {{ detCandidate.phone }}</span>
        </div>
        <div class="meta" style="font-size:12px;color:var(--muted);margin-bottom:10px;">
          <span>🏫 {{ detCandidate.school || '未填写学校' }}</span>
          <span>🎓 {{ detCandidate.major || '未填写专业' }}</span>
        </div>
        <div v-if="detAppliedJobs" class="card" style="margin-top:12px;">
          <h2>与该求职者的交互</h2>
          <div class="detail-content" style="font-size:13px;">已收到该求职者 <b>{{ detAppliedJobs }}</b> 次投递，可在「候选人管理」中跟进状态</div>
        </div>
        <div class="row" style="justify-content:flex-end;margin-top:14px;gap:8px;">
          <button class="ghost sm" @click="detOpen = false">关闭</button>
        </div>
      </div>
    </div>

    <!-- 邀请弹窗 -->
    <div v-if="inviteOpen" class="modal-mask">
      <div class="modal">
        <h3>邀请求职者</h3>
        <p style="font-size:12px;color:var(--muted);margin-bottom:12px;">选择已上架的岗位并发起邀请，求职者将在「我的消息」中收到</p>
        <select v-model="inviteJobId" style="width:100%;">
          <option v-for="j in inviteJobs" :key="j.id" :value="j.id">{{ j.title }}{{ j.salaryText ? '（' + j.salaryText + '）' : '' }}</option>
          <option v-if="!inviteJobs.length" value="">您还没有已上架的岗位（企业资料需通过审核后才能发布）</option>
        </select>
        <textarea v-model="inviteMsg" rows="3" placeholder="邀请语（可选）" style="width:100%;margin:10px 0;box-sizing:border-box;"></textarea>
        <div class="row" style="justify-content:flex-end;gap:8px;">
          <button class="ghost sm" @click="inviteOpen = false">取消</button>
          <button class="sm" @click="sendInvite()">发送邀请</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const kw = ref('')
const onlyFav = ref(false)
const page = ref(1)
const list = ref<any[]>([])
const loading = ref(false)

const detOpen = ref(false)
const detCandidate = ref<any>({})
const detFavorited = ref(false)
const detBlacklisted = ref(false)
const detAppliedJobs = ref(0)

const inviteOpen = ref(false)
const inviteJobId = ref<number | null>(null)
const inviteJobs = ref<any[]>([])
const inviteMsg = ref('')
let inviteStudentId: number | null = null

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / 12)))
const total = ref(0)

function logoText(txt: string) {
  return esc((txt || '').trim() || '求').charAt(0)
}

async function load(lp = 1) {
  if (!userStore.token) return
  loading.value = true
  page.value = lp
  try {
    const jq = onlyFav.value ? '&onlyFavorites=true' : ''
    const d = await http.get('/market/company/talent-market?page=' + lp + '&size=12'
      + (kw.value ? '&keyword=' + encodeURIComponent(kw.value) : '') + jq)
    list.value = d.records || []
    total.value = d.total || 0
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
function search() {
  load(1)
}
function flip(d: number) {
  load(Math.max(1, page.value + d))
}
function toggleFavOnly() {
  onlyFav.value = !onlyFav.value
  load(1)
}
async function toggleFav(id: number) {
  try {
    const on = await http.post('/market/company/candidate-favorites/' + id + '/toggle')
    ElMessage.success(on ? '已收藏该候选人 ⭐' : '已取消收藏')
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function openCandidate(id: number) {
  try {
    const d = await http.get('/market/company/talent-market/' + id)
    detCandidate.value = d.candidate || {}
    detFavorited.value = !!d.favorited
    detBlacklisted.value = !!d.blacklisted
    detAppliedJobs.value = d.appliedJobs || 0
    detOpen.value = true
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function toggleFavFromModal() {
  const id = detCandidate.value && detCandidate.value.id
  if (!id) return
  try {
    const on = await http.post('/market/company/candidate-favorites/' + id + '/toggle')
    detFavorited.value = !!on
    ElMessage.success(on ? '已收藏该候选人 ⭐' : '已取消收藏')
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function addToBlacklist() {
  const id = detCandidate.value && detCandidate.value.id
  if (!id) return
  try {
    await ElMessageBox.confirm('确定将该求职者加入黑名单？加入后其信息将不再出现在本企业的人才市场中。', '加入黑名单', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/company/talent-market/' + id + '/blacklist')
    ElMessage.success('已加入黑名单 🖤')
    detBlacklisted.value = true
    detOpen.value = false
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function removeFromBlacklist() {
  const id = detCandidate.value && detCandidate.value.id
  if (!id) return
  try {
    await http.post('/market/company/blacklist/remove', [id])
    ElMessage.success('已移出黑名单')
    detBlacklisted.value = false
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function openInvite(studentId: number) {
  if (!userStore.token) {
    ElMessage.warning('企业账号登录后可发送邀请')
    return
  }
  inviteStudentId = studentId
  inviteMsg.value = ''
  try {
    const jobs = await http.get('/market/company/jobs?status=published&page=1&size=100')
    const list2 = jobs.records || jobs || []
    inviteJobs.value = list2
    inviteJobId.value = list2.length ? list2[0].id : null
    inviteOpen.value = true
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function sendInvite() {
  if (!inviteJobId.value) {
    ElMessage.warning('请选择邀请岗位')
    return
  }
  if (!inviteStudentId) {
    ElMessage.warning('缺少目标求职者')
    return
  }
  try {
    await http.post('/market/chat/invite?studentId=' + inviteStudentId + '&jobId=' + inviteJobId.value, {
      content: inviteMsg.value
    })
    ElMessage.success('邀请已发送，求职者将在「我的消息」中收到')
    inviteOpen.value = false
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  load(1)
})

/** 从企业我的收藏跳转：按 ?candidate=ID 打开候选人详情 */
watch(
  () => route.query.candidate,
  (v) => {
    if (v && typeof v === 'string' && Number.isFinite(Number(v))) {
      openCandidate(Number(v))
    }
  },
  { immediate: true }
)

defineExpose({ refresh: () => load(page.value) })
</script>