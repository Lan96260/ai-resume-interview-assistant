<template>
  <div>
    <div class="card">
      <div class="row" style="gap:6px;flex-wrap:wrap;">
        <span class="pill" :class="{ active: tab === 'post' }" @click="setTab('post')">📄 帖子收藏</span>
        <span class="pill" :class="{ active: tab === 'job' }" @click="setTab('job')">💼 岗位 / 企业收藏</span>
        <span class="pill" :class="{ active: tab === 'cand' }" @click="setTab('cand')">🧑‍💼 候选人收藏</span>
      </div>

      <!-- 帖子收藏 -->
      <template v-if="tab === 'post'">
        <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:32px;">加载中…</div>
        <div v-else-if="!posts.length" class="empty" style="margin-top:10px;"><span>暂无帖子收藏</span></div>
        <div v-else class="job-grid" style="margin-top:10px;">
          <div v-for="f in posts" :key="f.postId" class="post-card fade-in" style="cursor:pointer;" @click="openDetail(f.postId)">
            <div class="top">
              <span class="tag" :class="f.postTag">{{ tagLabel(f.postTag) }}</span>
              <span style="font-size:11px;color:var(--accent);">{{ f.companyName || '未绑定公司' }}</span>
            </div>
            <div class="title">{{ f.postTitle }}</div>
            <div class="meta"><span>💬 {{ f.commentCount || 0 }} · 👍 {{ f.likeCount || 0 }}</span></div>
            <div class="post-foot"><span></span></div>
          </div>
        </div>
      </template>

      <!-- 岗位 / 企业收藏 -->
      <template v-else-if="tab === 'job'">
        <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:32px;">加载中…</div>
        <div v-else-if="!jobs.length && !follows.length" class="empty" style="margin-top:10px;"><span>暂无岗位 / 企业收藏</span></div>
        <div v-else class="job-grid" style="margin-top:10px;">
          <div v-for="j in jobs" :key="'j' + j.id" class="job-card" style="cursor:pointer;" @click="openJob(j.id)">
            <div class="top">
              <span class="logo" :title="j.companyName" :style="{ background: 'var(--' + (j.logoColor || 'accent') + ')' }">{{ logoText(j.logoText || j.companyName) }}</span>
              <div style="flex:1;min-width:0;">
                <div class="t1">{{ j.title }}</div>
                <div class="t2">{{ workTypeLabel(j.workType) }} · {{ j.city || '' }} · {{ j.salaryText || '-' }}</div>
              </div>
              <span class="price">{{ j.salaryText || '-' }}</span>
            </div>
            <div class="foot">
              <span style="font-size:11px;color:var(--muted);">📮 {{ j.applyCount || 0 }} 投递</span>
              <button class="ghost sm danger" style="flex:none;" @click.stop="unfav(j.id)">取消收藏</button>
            </div>
          </div>
          <div v-for="c in follows" :key="'f' + c.id" class="job-card" style="cursor:pointer;" @click="openCompany(c.id)">
            <div class="top">
              <span class="logo" :title="c.companyName" :style="{ background: 'var(--' + (c.avatarColor || 'accent') + ')' }">{{ logoText(c.logoText || c.companyName) }}</span>
              <div style="flex:1;min-width:0;">
                <div class="t1">{{ c.companyName || '-' }}</div>
                <div class="t2">{{ c.industry || '未填写行业' }} · {{ c.activeJobCount || 0 }} 个在招 · {{ c.followerCount || 0 }} 人关注</div>
              </div>
              <button class="ghost sm" style="flex:none;" @click.stop="unfollow(c.id)">取消关注</button>
            </div>
          </div>
        </div>
      </template>

      <!-- 候选人收藏 -->
      <template v-else>
        <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:32px;">加载中…</div>
        <div v-else-if="!cands.length" class="empty" style="margin-top:10px;"><span>暂无候选人收藏</span></div>
        <div v-else class="job-grid" style="margin-top:10px;">
          <div v-for="c in cands" :key="c.id" class="job-card" style="cursor:pointer;" @click="openCandidate(c.id)">
            <div class="top">
              <span class="logo" :title="c.nickname" :style="{ background: 'var(--' + (c.avatarColor || 'accent') + ')' }">{{ logoText(c.nickname || c.phone) }}</span>
              <div style="flex:1;min-width:0;">
                <div class="t1">{{ c.nickname || '求职者' }}</div>
                <div class="t2">{{ c.school || '未填写学校' }} · {{ c.major || '未填写专业' }}</div>
              </div>
              <button class="ghost sm danger" style="flex:none;" @click.stop="toggleCandFav(c.id)">取消收藏</button>
            </div>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, tagLabel, esc } from '@/utils/format'

const emit = defineEmits<{ (e: 'open-detail', id: number): void }>()
const router = useRouter()
const userStore = useUserStore()

const WORKTYPE: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
const workTypeLabel = (wt: string) => WORKTYPE[wt] || wt || ''

const tab = ref<'post' | 'job' | 'cand'>('post')
const loading = ref(false)
const posts = ref<any[]>([])
const jobs = ref<any[]>([])
const follows = ref<any[]>([])
const cands = ref<any[]>([])

function logoText(txt: string) {
  return esc((txt || '').trim() || '企').charAt(0)
}
function openDetail(id: number) {
  emit('open-detail', id)
}
function openJob(id: number) {
  router.push({ path: '/forum', query: { view: 'market', job: String(id) } })
}
function openCompany(id: number) {
  router.push({ path: '/forum', query: { view: 'market' } })
  // 企业主页由 MarketView 通过 query 联动打开，这里简单回跳岗位列表
  ElMessage.info('已切换到岗位市场')
}

async function loadPosts() {
  try {
    const data = await http.get('/user/favorites?page=1&size=50')
    posts.value = (data.records || []).filter((f: any) => f.postId)
  } catch (e) {
    /* ignore */
  }
}
async function loadJobs() {
  try {
    const d = await http.get('/market/favorites?page=1&size=50')
    jobs.value = d.records || []
  } catch (e) {
    /* ignore */
  }
  try {
    const fl = await http.get('/market/follows?page=1&size=50')
    follows.value = (fl.records || []).filter((c: any) => c.id)
  } catch (e) {
    /* ignore */
  }
}
async function loadCands() {
  try {
    const d = await http.get('/market/company/candidate-favorites?page=1&size=50')
    cands.value = d.records || []
  } catch (e) {
    /* ignore */
  }
}
function setTab(t: 'post' | 'job' | 'cand') {
  tab.value = t
  load()
}
async function load() {
  loading.value = true
  try {
    if (tab.value === 'post') await loadPosts()
    else if (tab.value === 'job') await loadJobs()
    else await loadCands()
  } finally {
    loading.value = false
  }
}
async function unfav(jobId: number) {
  try {
    await http.post('/market/favorites/' + jobId + '/toggle')
    jobs.value = jobs.value.filter((j) => j.id !== jobId)
    ElMessage.success('已取消收藏')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function unfollow(companyId: number) {
  try {
    await http.post('/market/follows/' + companyId + '/toggle')
    follows.value = follows.value.filter((c) => c.id !== companyId)
    ElMessage.success('已取消关注')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function toggleCandFav(id: number) {
  try {
    await http.post('/market/company/candidate-favorites/' + id + '/toggle')
    cands.value = cands.value.filter((c) => c.id !== id)
    ElMessage.success('已取消收藏')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function openCandidate(id: number) {
  // 候选人详情复用人才市场，跳到 talent 视图后由该视图打开详情
  router.push({ path: '/forum', query: { view: 'talent', candidate: String(id) } })
}

onMounted(() => {
  load()
})
defineExpose({ refresh: load })
</script>