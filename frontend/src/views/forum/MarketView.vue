<template>
  <div>
    <div class="row" style="gap:6px;align-items:center;">
      <span class="pill" :class="{ active: sub === 'jobs' }" @click="setSub('jobs')">在招岗位</span>
      <span class="pill" :class="{ active: sub === 'fav' }" @click="setSub('fav')">岗位收藏</span>
      <span class="pill" :class="{ active: sub === 'follow' }" @click="setSub('follow')">我关注的企业</span>
      <span style="font-size:11px;color:var(--muted);margin-left:auto;">筛选结果即平台最新在招岗位，投递后即可与企业线上沟通</span>
    </div>

    <!-- 在招岗位 -->
    <template v-if="sub === 'jobs'">
      <div class="card">
        <h2>岗位筛选</h2>
        <div class="row" style="gap:6px;flex-wrap:wrap;">
          <span class="pill" :class="{ active: catSel === '' }" @click="setCat('')">全部分类</span>
          <span
            v-for="c in categories"
            :key="c.category"
            class="pill"
            :class="{ active: catSel === c.category }"
            @click="setCat(c.category)"
          >{{ c.category }} ({{ c.count }})</span>
        </div>
        <div style="margin-top:10px;">
          <select v-model="workSel" class="wide" style="flex:1;width:100%;" @change="doFilter()">
            <option value="">全部工作类型</option>
            <option value="part_time">兼职</option>
            <option value="internship">实习</option>
            <option value="project">项目制</option>
            <option value="full_time">全职</option>
          </select>
        </div>
        <div class="row" style="margin-top:10px;">
          <input v-model.trim="city" type="text" placeholder="城市（如：杭州）" style="flex:1;" @keyup.enter="doSearch()">
          <input v-model.trim="kw" type="text" placeholder="搜索岗位关键词" style="flex:2;" @keyup.enter="doSearch()">
          <button class="ghost sm" @click="doSearch()">搜索</button>
        </div>
      </div>
      <div v-if="loadingJobs" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!jobs.length" class="empty"><span>没有符合条件的在招岗位，换个条件试试</span></div>
      <div v-else class="job-grid" style="margin-bottom:10px;">
        <div
          v-for="j in jobs"
          :key="j.id"
          class="job-card"
          @click="openJob(j.id)"
        >
          <div class="top">
            <span class="logo" :title="j.companyName" :style="{ background: 'var(--' + (j.logoColor || 'accent') + ')' }">{{ logoText(j.logoText || j.companyName) }}</span>
            <div style="flex:1;min-width:0;">
              <div class="t1">{{ j.title }}</div>
              <div class="t2">{{ workTypeLabel(j.workType) }} · {{ j.category || '' }} · {{ j.city || '' }}{{ j.district ? ' · ' + j.district : '' }}</div>
            </div>
            <span class="price">{{ j.salaryText || '-' }}</span>
          </div>
          <div v-if="(j.tags || []).length" class="row" style="gap:6px;">
            <span v-for="t in j.tags.slice(0, 4)" :key="t" class="st-tag" style="background:var(--panel2);color:var(--muted);">{{ t }}</span>
          </div>
          <div class="foot">
            <span style="font-size:11px;color:var(--muted);">📮 {{ j.applyCount || 0 }} 投递 · ⭐ {{ j.favoriteCount || 0 }} 收藏 · 👁 {{ j.viewCount || 0 }} 浏览</span>
          </div>
        </div>
      </div>
      <div class="pagination">
        <button class="ghost sm" :disabled="page <= 1" @click="reloadJobs(page - 1)">‹ 上一页</button>
        <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
        <button class="ghost sm" :disabled="page >= totalPages" @click="reloadJobs(page + 1)">下一页 ›</button>
      </div>
    </template>

    <!-- 岗位收藏 -->
    <template v-else-if="sub === 'fav'">
      <div class="card">
        <h2>我的收藏</h2>
        <div style="font-size:12px;color:var(--muted);margin-bottom:10px;">你收藏的在招岗位，可在这里快速投递。</div>
        <div v-if="!userStore.token" class="empty"><span>登录后可查看收藏的岗位</span><button class="ghost sm" @click="$router.push('/login')">立即登录</button></div>
        <template v-else>
          <div v-if="favLoading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
          <div v-else-if="!favJobs.length" class="empty"><span>还没有收藏岗位</span><button class="ghost sm" @click="setSub('jobs')">去逛逛岗位</button></div>
          <div v-else class="job-grid">
            <div v-for="j in favJobs" :key="j.id" class="job-card" @click="openJob(j.id)">
              <div class="top">
                <span class="logo" :title="j.companyName" :style="{ background: 'var(--' + (j.logoColor || 'accent') + ')' }">{{ logoText(j.logoText || j.companyName) }}</span>
                <div style="flex:1;min-width:0;">
                  <div class="t1">{{ j.title }}</div>
                  <div class="t2">{{ workTypeLabel(j.workType) }} · {{ j.category || '' }} · {{ j.city || '' }}</div>
                </div>
                <span class="price">{{ j.salaryText || '-' }}</span>
              </div>
              <div class="foot">
                <span style="font-size:11px;color:var(--muted);">📮 {{ j.applyCount || 0 }} 投递 · ⭐ {{ j.favoriteCount || 0 }} 收藏</span>
                <button class="ghost sm danger" style="flex:none;" @click.stop="unfav(j.id)">取消收藏</button>
              </div>
            </div>
          </div>
        </template>
        <div v-if="userStore.token && !favLoading" class="pagination" style="margin-top:12px;">
          <button class="ghost sm" :disabled="favPage <= 1" @click="favFlip(-1)">‹</button>
          <span>第 {{ favPage }} 页 / 共 {{ favTotalPages }} 页</span>
          <button class="ghost sm" :disabled="favPage >= favTotalPages" @click="favFlip(1)">›</button>
        </div>
      </div>
    </template>

    <!-- 我关注的企业 -->
    <template v-else>
      <div class="card">
        <h2>我关注的企业</h2>
        <div style="font-size:12px;color:var(--muted);margin-bottom:10px;">关注的企业的在招岗位状态变化也会体现在这里的企业主页。</div>
        <div v-if="!userStore.token" class="empty"><span>登录后可查看关注的企业</span><button class="ghost sm" @click="$router.push('/login')">立即登录</button></div>
        <template v-else>
          <div v-if="followLoading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
          <div v-else-if="!follows.length" class="empty"><span>还没有关注企业</span><button class="ghost sm" @click="setSub('jobs')">去逛逛岗位</button></div>
          <div v-else style="display:grid;gap:10px;">
            <div v-for="c in follows" :key="c.id" class="job-card" @click="openCompany(c.id)">
              <div class="top">
                <span class="logo" :title="c.companyName" :style="{ background: 'var(--' + (c.avatarColor || 'accent') + ')' }">{{ logoText(c.logoText || c.companyName) }}</span>
                <div style="flex:1;min-width:0;">
                  <div class="t1">{{ c.companyName || '-' }}</div>
                  <div class="t2">{{ c.industry || '未填写行业' }} · {{ c.activeJobCount || 0 }} 个在招 · {{ c.followerCount || 0 }} 人关注</div>
                </div>
                <button class="ghost sm" style="flex:none;" @click.stop="toggleFollow(c.id, true)">取消关注</button>
              </div>
            </div>
          </div>
        </template>
        <div v-if="userStore.token && !followLoading" class="pagination" style="margin-top:12px;">
          <button class="ghost sm" :disabled="followPage <= 1" @click="followFlip(-1)">‹</button>
          <span>第 {{ followPage }} 页 / 共 {{ followTotalPages }} 页</span>
          <button class="ghost sm" :disabled="followPage >= followTotalPages" @click="followFlip(1)">›</button>
        </div>
      </div>
    </template>

    <!-- 岗位/企业详情弹窗 -->
    <div v-if="detOpen" class="modal-mask" id="mk-det-modal">
      <div class="modal modal-wide">
        <div class="detail-head" style="margin-bottom:12px;">
          <span class="back-link" @click="closeDet">← 返回</span>
          <div v-if="detJob" class="row" style="gap:6px;">
            <button v-if="userStore.user?.role === 'user' || userStore.user?.role === 'company'" class="ghost sm" style="flex:none;" @click="toggleFav(detJob.id)">{{ detJob.favorited ? '★ 已收藏' : '☆ 收藏' }}</button>
            <button v-if="userStore.user?.role === 'user'" class="ghost sm" style="flex:none;color:var(--danger);border-color:var(--danger);" @click="openReport(detJob.id)">🚩 举报</button>
            <button v-if="userStore.user?.role === 'admin'" class="ghost sm" style="flex:none;color:var(--danger);border-color:var(--danger);" @click="adminOffline(detJob.id)">⛔ 下架岗位</button>
          </div>
          <div v-if="detCompany" class="row" style="gap:6px;">
            <template v-if="userStore.user?.role === 'user'">
              <button class="ghost sm" style="flex:none;" @click="toggleFollow(detCompany.id, false)">{{ detCompany.followed ? '✓ 已关注' : '＋ 关注' }}</button>
              <button class="ghost sm" style="flex:none;color:var(--danger);border-color:var(--danger);" @click="toggleBlacklist(detCompany.id, detCompany.blacklisted)">{{ detCompany.blacklisted ? '✓ 已拉黑' : '⛔ 拉黑' }}</button>
            </template>
          </div>
        </div>

        <!-- 岗位详情 -->
        <div v-if="detJob" id="mk-det-body">
          <div class="detail-head" style="margin-bottom:12px;">
            <div class="row" style="gap:10px;">
              <span class="logo" :title="detJob.companyName" :style="{ background: 'var(--' + (detJob.logoColor || 'accent') + ')' }">{{ logoText(detJob.logoText || detJob.companyName) }}</span>
              <div>
                <div class="detail-title" style="font-size:17px;">{{ detJob.title }} <span v-html="jobSt(detJob.status)"></span></div>
                <div class="meta" style="font-size:12px;color:var(--muted);word-break:keep-all;overflow-wrap:anywhere;">{{ workTypeLabel(detJob.workType) }} · {{ detJob.category || '' }} · 发布于 {{ fmtTime(detJob.publishedAt || detJob.createdAt) }}</div>
              </div>
              <div style="margin-left:auto;text-align:right;">
                <div class="price" style="font-size:18px;">{{ detJob.salaryText || '-' }}</div>
                <div style="font-size:11px;color:var(--muted);">招 {{ detJob.hiringCount || 1 }} 人</div>
              </div>
            </div>
          </div>
          <div class="meta" style="font-size:12px;color:var(--muted);margin-bottom:10px;word-break:keep-all;overflow-wrap:anywhere;">
            <span>📍 {{ detJob.city || '-' }}{{ detJob.district ? ' · ' + detJob.district : '' }}{{ detJob.locationText ? ' · ' + detJob.locationText : '' }}</span>
            <span>📮 {{ detJob.applyCount || 0 }} 投递 · ⭐ {{ detJob.favoriteCount || 0 }} 收藏 · 👁 {{ detJob.viewCount || 0 }} 浏览</span>
          </div>
          <div class="post-card" style="cursor:pointer;" @click="openCompany(detJob.companyId)">
            <div class="row" style="gap:10px;">
              <span class="logo" :title="detJob.companyName" :style="{ background: 'var(--' + (detJob.logoColor || 'accent') + ')' }">{{ logoText(detJob.logoText || detJob.companyName) }}</span>
              <div style="flex:1;">
                <div style="font-size:13px;font-weight:600;">{{ detJob.companyName || '该企业' }}</div>
                <div style="font-size:11px;color:var(--muted);">查看企业主页 →</div>
              </div>
              <button class="ghost sm" style="flex:none;" @click.stop="toggleFollow(detJob.companyId, false)">
                <span>{{ detJob.followed ? '✓ 已关注' : '＋ 关注' }}</span>
              </button>
            </div>
          </div>
          <div v-if="(detJob.tags || []).length" class="card" style="margin-top:12px;"><h2>标签</h2><div class="row" style="gap:6px;"><span v-for="t in detJob.tags" :key="t" class="st-tag" style="background:var(--panel2);color:var(--muted);">{{ t }}</span></div></div>
          <div v-if="(detJob.requirements || []).length" class="card" style="margin-top:12px;"><h2>任职要求</h2><div style="font-size:13px;line-height:1.9;"><template v-for="(r, i) in detJob.requirements" :key="i">• {{ r }}<br></template></div></div>
          <div class="card" style="margin-top:12px;"><h2>岗位描述</h2><div class="detail-content" style="font-size:13px;white-space:pre-wrap;">{{ detJob.description || '-' }}</div></div>
          <div v-if="userStore.user?.role === 'user' && detJob.status === 'published'" class="row" style="justify-content:flex-end;margin-top:14px;gap:8px;flex-wrap:wrap;align-items:center;">
              <template v-if="!detJob.applied">
                <span style="font-size:12px;color:var(--muted);flex:none;">投递简历：</span>
                <el-select
                  v-model="applyResumeId"
                  placeholder="请选择用于投递的简历"
                  size="small"
                  style="width:240px;"
                  :loading="resumeLoading"
                  no-data-text="暂无简历，请先上传简历"
                >
                  <el-option
                    v-for="r in myResumes"
                    :key="r.id"
                    :label="'#' + r.id + ' ' + (r.fileName || '未命名简历')"
                    :value="r.id"
                  />
                </el-select>
                <button v-if="!resumeLoading && !myResumes.length" class="ghost sm" style="flex:none;" @click="goMyResume">📄 去上传简历</button>
              </template>
              <button class="sm" style="flex:none;" :disabled="!!detJob.applied || applying" @click="apply(detJob.id)">{{ detJob.applied ? '✅ 已投递' : (applying ? '投递中…' : '📮 立即投递') }}</button>
              <button class="ghost sm" style="flex:none;" @click="chatWithCompany(detJob.companyId, detJob.applied)">💬 和企业聊聊</button>
          </div>
        </div>

        <!-- 企业主页 -->
        <div v-else-if="detCompany" id="mk-det-body">
          <div class="detail-head" style="margin-bottom:12px;">
            <div class="row" style="gap:10px;">
              <span class="logo" :title="detCompany.companyName" :style="{ background: 'var(--' + (detCompany.avatarColor || 'accent') + ')' }">{{ logoText(detCompany.logoText || detCompany.companyName) }}</span>
              <div>
                <div class="detail-title" style="font-size:17px;">{{ detCompany.companyName || '-' }}</div>
                <div class="meta" style="font-size:12px;color:var(--muted);">{{ (detCompany.industryList || []).join(' / ') || detCompany.industry || '未填写行业' }} · {{ detCompany.activeJobCount || 0 }} 个在招 · {{ detCompany.followerCount || 0 }} 人关注</div>
                <div v-if="detCompany.auditStatus === 'approved'" style="font-size:11px;color:var(--ok);">✅ 已认证企业</div>
              </div>
            </div>
          </div>
          <div v-if="detCompany.companyDesc" class="card" style="margin-top:12px;"><h2>企业简介</h2><div class="detail-content" style="font-size:13px;white-space:pre-wrap;">{{ detCompany.companyDesc }}</div></div>
          <div class="card" style="margin-top:12px;">
            <h2>在招岗位</h2>
            <div v-if="companyJobs.length" class="job-grid">
              <div v-for="j in companyJobs" :key="j.id" class="job-card" @click="openJob(j.id)">
                <div class="top">
                  <span class="logo" :title="j.companyName" :style="{ background: 'var(--' + (j.logoColor || 'accent') + ')' }">{{ logoText(j.logoText || j.companyName) }}</span>
                  <div style="flex:1;min-width:0;">
                    <div class="t1">{{ j.title }}</div>
                    <div class="t2">{{ workTypeLabel(j.workType) }} · {{ j.category || '' }} · {{ j.city || '' }}</div>
                  </div>
                  <span class="price">{{ j.salaryText || '-' }}</span>
                </div>
                <div class="foot">
                  <span style="font-size:11px;color:var(--muted);">📮 {{ j.applyCount || 0 }} 投递</span>
                </div>
              </div>
            </div>
            <div v-else class="empty"><span>该企业暂无在招岗位</span></div>
          </div>
        </div>
      </div>
    </div>

    <!-- 岗位举报弹窗 -->
    <div v-if="reportOpen" class="modal-mask" @click.self="closeReport">
      <div class="modal">
        <h3>举报该岗位</h3>
        <p style="font-size:12px;color:var(--muted);margin-bottom:12px;">举报将提交给管理员人工审核处理，确认违规将直接下架</p>
        <select v-model="reportReason" style="width:100%;">
          <option value="false_info">虚假信息 / 不实内容</option>
          <option value="attack">人身攻击 / 辱骂</option>
          <option value="privacy">泄露个人隐私</option>
          <option value="ad">广告营销</option>
          <option value="illegal">违法违规内容</option>
          <option value="other">其他问题</option>
        </select>
        <textarea v-model.trim="reportDetail" rows="3" placeholder="补充说明（可选，500 字内）" style="width:100%;margin:10px 0;"></textarea>
        <div class="row" style="justify-content:flex-end;">
          <button class="ghost sm" @click="closeReport">取消</button>
          <button class="sm" style="background:var(--danger);" @click="submitReport">提交举报</button>
        </div>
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
import { consumePendingMarketJob } from '@/utils/jobNav'
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const WORKTYPE: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
const workTypeLabel = (wt: string) => WORKTYPE[wt] || wt || ''

function logoText(txt: string) {
  return esc((txt || '').trim() || '企').substring(0, 1)
}
function jobSt(st: string) {
  const m: Record<string, [string, string]> = {
    draft: ['草稿', 'st-draft'],
    pending: ['审核中', 'st-pending'],
    published: ['在招', 'st-published'],
    offline: ['已下架', 'st-offline'],
    rejected: ['被驳回', 'st-rejected']
  }
  const x = m[st] || [st || '', '']
  return `<span class="st-tag ${x[1]}">${x[0]}</span>`
}

const sub = ref<'jobs' | 'fav' | 'follow'>('jobs')
const categories = ref<any[]>([])
let categoriesLoaded = false

const catSel = ref('')
const workSel = ref('')
const city = ref('')
const kw = ref('')
const page = ref(1)
const totalPages = ref(1)
const jobs = ref<any[]>([])
const loadingJobs = ref(false)

const favPage = ref(1)
const favTotalPages = ref(1)
const favJobs = ref<any[]>([])
const favLoading = ref(false)

const followPage = ref(1)
const followTotalPages = ref(1)
const follows = ref<any[]>([])
const followLoading = ref(false)

const detOpen = ref(false)
const detJob = ref<any>(null)
const detCompany = ref<any>(null)
const companyJobs = ref<any[]>([])
let currentJobId: number | null = null

const reportOpen = ref(false)
const reportJobId = ref<number | null>(null)
const reportReason = ref('false_info')
const reportDetail = ref('')

/** 投递时选择简历 */
const myResumes = ref<any[]>([])
const resumeLoading = ref(false)
const applyResumeId = ref<number | null>(null)
const applying = ref(false)

async function loadMyResumes() {
  if (!userStore.token || (userStore.user && userStore.user.role !== 'user')) {
    myResumes.value = []
    applyResumeId.value = null
    return
  }
  resumeLoading.value = true
  try {
    const list: any[] = await http.get('/resumes')
    myResumes.value = Array.isArray(list) ? list : []
    if (!myResumes.value.some((r) => r.id === applyResumeId.value)) {
      applyResumeId.value = myResumes.value.length ? myResumes.value[0].id : null
    }
  } catch (e) {
    myResumes.value = []
    applyResumeId.value = null
  } finally {
    resumeLoading.value = false
  }
}
function goMyResume() {
  closeDet()
  router.push({ path: '/forum', query: { view: 'me' } })
}

async function loadCategories() {
  if (categoriesLoaded) return
  try {
    const list = await http.get('/market/categories')
    categoriesLoaded = true
    categories.value = list || []
  } catch (e) {
    /* 分类加载失败不阻塞 */
  }
}

async function reloadJobs(p: number) {
  page.value = Math.max(1, p || 1)
  loadingJobs.value = true
  try {
    const qs = new URLSearchParams()
    if (catSel.value) qs.set('category', catSel.value)
    if (workSel.value) qs.set('workType', workSel.value)
    if (city.value) qs.set('city', city.value)
    if (kw.value) qs.set('keyword', kw.value)
    qs.set('page', String(page.value))
    qs.set('size', '12')
    const d = await http.get('/market/jobs?' + qs.toString())
    jobs.value = d.records || []
    totalPages.value = Math.max(1, Math.ceil((d.total || 0) / 12))
  } catch (e: any) {
    jobs.value = []
    ElMessage.error(e.message)
  } finally {
    loadingJobs.value = false
  }
}
function setCat(c: string) {
  catSel.value = c
  reloadJobs(1)
}
function doFilter() {
  reloadJobs(1)
}
function doSearch() {
  reloadJobs(1)
}

async function reloadFav() {
  if (!userStore.token) return
  favLoading.value = true
  try {
    const d = await http.get('/market/favorites?page=' + favPage.value + '&size=12')
    favJobs.value = d.records || []
    favTotalPages.value = Math.max(1, Math.ceil((d.total || 0) / 12))
  } catch (e: any) {
    favJobs.value = []
    ElMessage.error(e.message)
  } finally {
    favLoading.value = false
  }
}
function favFlip(delta: number) {
  favPage.value = Math.max(1, favPage.value + delta)
  reloadFav()
}
async function unfav(id: number) {
  try {
    await http.put('/market/jobs/' + id + '/favorite')
    ElMessage.success('已取消收藏')
    if (detJob.value && detJob.value.id === id) {
      detJob.value.favorited = false
      detJob.value.favoriteCount = Math.max(0, (detJob.value.favoriteCount || 0) - 1)
    }
    reloadFav()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

async function reloadFollow() {
  if (!userStore.token) return
  followLoading.value = true
  try {
    const d = await http.get('/market/follows?page=' + followPage.value + '&size=10')
    follows.value = d.records || []
    followTotalPages.value = Math.max(1, Math.ceil((d.total || 0) / 10))
  } catch (e: any) {
    follows.value = []
    ElMessage.error(e.message)
  } finally {
    followLoading.value = false
  }
}
function followFlip(delta: number) {
  followPage.value = Math.max(1, followPage.value + delta)
  reloadFollow()
}

async function setSub(s: 'jobs' | 'fav' | 'follow') {
  sub.value = s
  if (s === 'jobs') reloadJobs(page.value)
  else if (s === 'fav') {
    if (!userStore.token) {
      ElMessage.warning('登录后可查看收藏的岗位')
      return
    }
    reloadFav()
  } else {
    if (!userStore.token) {
      ElMessage.warning('登录后可查看关注的企业')
      return
    }
    reloadFollow()
  }
}

async function openJob(id: number) {
  try {
    const j = await http.get('/market/jobs/' + id)
    detJob.value = j
    detCompany.value = null
    detOpen.value = true
    loadMyResumes()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function openCompany(id: number) {
  try {
    const d = await http.get('/market/companies/' + id)
    detCompany.value = d.company || {}
    companyJobs.value = d.jobs || []
    detJob.value = null
    detOpen.value = true
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function closeDet() {
  detOpen.value = false
}

async function toggleFav(id: number) {
  if (!userStore.token) {
    ElMessage.warning('登录后可收藏岗位')
    return
  }
  try {
    const fav = await http.put('/market/jobs/' + id + '/favorite')
    ElMessage.success(fav ? '已收藏 ⭐' : '已取消收藏')
    if (detJob.value && detJob.value.id === id) {
      detJob.value.favorited = fav
      detJob.value.favoriteCount = Math.max(0, (detJob.value.favoriteCount || 0) + (fav ? 1 : -1))
    }
    reloadJobs(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function toggleFollow(cid: number, reloadList: boolean) {
  if (!userStore.token) {
    ElMessage.warning('登录后可关注企业')
    return
  }
  try {
    const f = await http.put('/market/companies/' + cid + '/follow')
    ElMessage.success(f ? '已关注企业' : '已取消关注')
    if (detJob.value && detJob.value.companyId === cid) detJob.value.followed = f
    if (detCompany.value && detCompany.value.id === cid) detCompany.value.followed = f
    if (reloadList) reloadFollow()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function toggleBlacklist(cid: number, currentlyBlacklisted: boolean) {
  if (!userStore.token) {
    ElMessage.warning('登录后可拉黑企业')
    return
  }
  try {
    const on = await http.put('/market/companies/' + cid + '/blacklist')
    ElMessage.success(on ? '已拉黑该企业，其岗位与消息将不再推送给你' : '已取消拉黑')
    if (detCompany.value && detCompany.value.id === cid) {
      detCompany.value.blacklisted = on
      detCompany.value.followed = false
    }
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function apply(jobId: number) {
  if (!userStore.token) {
    ElMessage.warning('登录后即可投递岗位')
    return
  }
  if (resumeLoading.value) {
    ElMessage.info('正在加载简历列表，请稍候')
    return
  }
  if (!myResumes.value.length) {
    await loadMyResumes()
  }
  if (!myResumes.value.length) {
    ElMessage.warning('你还没有简历，请先到「个人中心 → 我的简历」上传简历后再投递')
    return
  }
  if (!applyResumeId.value) {
    ElMessage.warning('请先选择用于投递的简历')
    return
  }
  applying.value = true
  try {
    await http.post('/market/applies', { jobId, resumeId: applyResumeId.value })
    ElMessage.success('投递成功！可在「我的消息」与企业在线沟通')
    if (detJob.value && detJob.value.id === jobId) detJob.value.applied = true
    reloadJobs(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    applying.value = false
  }
}
function chatWithCompany(cid: number, applied: boolean) {
  if (!userStore.token) {
    ElMessage.warning('登录后进入消息')
    return
  }
  if (!applied) {
    ElMessage.warning('投递该岗位后，即可与企业在线沟通')
    return
  }
  router.push({ path: '/forum', query: { view: 'chat', company: String(cid) } })
}

function openReport(jobId: number) {
  if (!userStore.token) {
    ElMessage.warning('举报需要登录')
    return
  }
  reportJobId.value = jobId
  reportReason.value = 'false_info'
  reportDetail.value = ''
  reportOpen.value = true
}
function closeReport() {
  reportOpen.value = false
}
async function submitReport() {
  const item = reportReason.value
  const detail = reportDetail.value.trim() || null
  try {
    await http.post(
      '/market/jobs/' + (reportJobId.value || (detJob.value && detJob.value.id)) + '/report?reason=' + encodeURIComponent(item) + (detail ? '&detail=' + encodeURIComponent(detail) : '')
    )
    ElMessage.success('举报已提交，管理员审核后将处理')
    closeReport()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function adminOffline(jobId: number) {
  try {
    await ElMessageBox.confirm('确定下架该岗位？下架后求职者将无法投递。', '下架岗位', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/admin/jobs/' + jobId + '/offline?reason=' + encodeURIComponent('管理员下架'))
    ElMessage.success('岗位已下架')
    if (detJob.value && detJob.value.id === jobId) detJob.value.status = 'offline'
    closeDet()
    reloadJobs(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  loadCategories()
  reloadJobs(1)
  loadMyResumes()
  // 仅处理 SPA 内「查看岗位」的一次性跳转；刷新时 pendingJobId 已清空，只展示岗位市场列表
  const pendingId = consumePendingMarketJob()
  if (pendingId != null && Number.isFinite(pendingId) && pendingId > 0) {
    openJob(pendingId)
    router.replace({ path: '/forum', query: { view: 'market' } })
  }
})

defineExpose({ refresh: () => { loadCategories(); reloadJobs(page.value) } })
</script>