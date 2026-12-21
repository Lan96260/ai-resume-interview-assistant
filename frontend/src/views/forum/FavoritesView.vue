<template>
  <div>
    <div class="row" style="gap:6px;margin-bottom:10px;">
      <span class="pill" :class="{ active: sub === 'posts' }" @click="setSub('posts')">帖子收藏</span>
      <span class="pill" :class="{ active: sub === 'jobs' }" @click="setSub('jobs')">岗位收藏</span>
    </div>

    <!-- 帖子收藏 -->
    <template v-if="sub === 'posts'">
      <div class="card">
        <h2>帖子收藏</h2>
        <div style="font-size:12px;color:var(--muted);margin-bottom:10px;">帖子已删除时可在此看到占位提示。</div>
        <div class="row" style="gap:6px;margin-bottom:10px;flex-wrap:wrap;">
          <span class="pill" :class="{ active: tagSel === '' }" @click="setTag('')">全部</span>
          <span class="pill" :class="{ active: tagSel === 'avoid' }" @click="setTag('avoid')">🛡 避雷</span>
          <span class="pill" :class="{ active: tagSel === 'interview' }" @click="setTag('interview')">📝 面经</span>
          <span class="pill" :class="{ active: tagSel === 'ask' }" @click="setTag('ask')">💬 提问</span>
          <span style="margin-left:auto;display:flex;gap:6px;flex:1;min-width:220px;">
            <el-input v-model="kw" placeholder="搜索收藏的帖子（至少 2 个字）" clearable @keyup.enter="favSearch" />
            <button class="ghost sm" style="flex:none;" @click="favSearch">搜索</button>
          </span>
        </div>
        <div v-if="!userStore.token" class="empty">
          <span>登录后查看你的收藏</span>
          <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
        </div>
        <template v-else>
          <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
          <div v-else-if="!records.length" class="empty">
            <span>还没有收藏帖子</span>
            <button class="ghost sm" @click="$router.push('/forum?view=list')">去逛逛讨论区</button>
          </div>
          <div v-else style="display:grid;gap:10px;">
            <div v-for="f in records" :key="f.postId" class="post-card fade-in" @click="openDetail(f.postId)">
              <div class="top">
                <span class="tag" :class="f.postTag">{{ tagLabel(f.postTag) }}</span>
                <span style="font-size:11px;color:var(--accent);">{{ f.companyName || '未绑定公司' }}</span>
                <span class="pill" style="cursor:default;padding:2px 8px;">{{ shortCity(f.city) || '全国' }}</span>
              </div>
              <div class="title">
                <span v-if="statusVisible(f) === 'deleted'" style="color:var(--warn);">该帖子已删除</span>
                <span v-else>{{ f.postTitle }}</span>
              </div>
              <div class="meta">
                <span>💬 {{ f.commentCount || 0 }} · 👍 {{ f.likeCount || 0 }}</span>
                <span>🕐 收藏于 {{ fmtTime(f.collectedAt) }}</span>
              </div>
              <div class="post-foot">
                <span></span>
                <button class="ghost sm" @click.stop="unfav(f.postId)">取消收藏</button>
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

    <!-- 岗位收藏 -->
    <template v-else>
      <div class="card">
        <h2>岗位收藏</h2>
        <div style="font-size:12px;color:var(--muted);margin-bottom:10px;">你收藏的在招岗位，可快速发起投递。</div>
        <div class="row" style="gap:6px;margin-bottom:10px;flex-wrap:wrap;">
          <span class="pill" :class="{ active: jCatSel === '' }" @click="setJCat('')">全部分类</span>
          <span
            v-for="c in categories"
            :key="c.category"
            class="pill"
            :class="{ active: jCatSel === c.category }"
            @click="setJCat(c.category)"
          >{{ c.category }} ({{ c.count }})</span>
        </div>
        <div class="row" style="gap:6px;margin-bottom:10px;">
          <el-input v-model="jKw" placeholder="搜索收藏的岗位（标题/描述/公司名）" clearable @keyup.enter="jSearch" />
          <button class="ghost sm" style="flex:none;" @click="jSearch">搜索</button>
        </div>
        <div v-if="!userStore.token" class="empty">
          <span>登录后查看收藏的岗位</span>
          <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
        </div>
        <template v-else>
          <div v-if="jLoading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
          <div v-else-if="!jRecords.length" class="empty">
            <span>还没有收藏岗位</span>
            <button class="ghost sm" @click="$router.push('/forum?view=market')">去逛逛岗位</button>
          </div>
          <div v-else class="job-grid">
            <div v-for="j in jRecords" :key="j.id" class="job-card" @click="openJob(j.id)">
              <div class="top">
                <span class="logo" :style="{ background: 'var(--' + (j.logoColor || 'accent') + ')' }">{{ logoText(j) }}</span>
                <div style="flex:1;min-width:0;">
                  <div class="t1">{{ j.title }}</div>
                  <div class="t2">{{ workTypeLabel(j.workType) }} · {{ j.category || '' }} · {{ j.city || '' }}{{ j.district ? ' · ' + j.district : '' }}</div>
                </div>
                <span class="price">{{ j.salaryText || '-' }}</span>
              </div>
              <div v-if="(j.tags || []).length" class="row" style="gap:6px;">
                <span
                  v-for="t in j.tags.slice(0, 4)"
                  :key="t"
                  class="st-tag"
                  style="background:var(--panel2);color:var(--muted);"
                >{{ t }}</span>
              </div>
              <div class="foot">
                <span style="font-size:11px;color:var(--muted);">📮 {{ j.applyCount || 0 }} 投递 · ⭐ {{ j.favoriteCount || 0 }} 收藏 · 👁 {{ j.viewCount || 0 }} 浏览</span>
                <button class="ghost sm danger" @click.stop="jUnfav(j.id)">取消收藏</button>
              </div>
            </div>
          </div>
        </template>
        <div v-if="userStore.token && !jLoading" class="pagination" style="margin-top:12px;">
          <button class="ghost sm" :disabled="jPage <= 1" @click="jFlip(-1)">‹</button>
          <span>第 {{ jPage }} 页 / 共 {{ jTotalPages }} 页</span>
          <button class="ghost sm" :disabled="jPage >= jTotalPages" @click="jFlip(1)">›</button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { openMarketJob } from '@/utils/jobNav'
import { useUserStore } from '@/stores/user'
import { fmtTime, tagLabel, shortCity } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const emit = defineEmits<{
  (e: 'open-detail', id: number): void
}>()

const sub = ref<'posts' | 'jobs'>('posts')

/** 帖子收藏 */
const records = ref<any[]>([])
const loading = ref(false)
const page = ref(1)
const totalPages = ref(1)
const tagSel = ref('')
const kw = ref('')

/** 岗位收藏 */
const jRecords = ref<any[]>([])
const jLoading = ref(false)
const jPage = ref(1)
const jTotalPages = ref(1)
const jCatSel = ref('')
const jKw = ref('')
const categories = ref<any[]>([])
let categoriesLoaded = false

const WORKTYPE: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
function workTypeLabel(wt: string) {
  return WORKTYPE[wt] || wt || ''
}
function logoText(j: any) {
  const t = ((j.logoText || j.companyName || '企') as string).trim()
  return (t.charAt(0) || '企')
}
function statusVisible(f: any) {
  return f.status
}

function setSub(s: 'posts' | 'jobs') {
  sub.value = s
  if (s === 'posts') {
    if (page.value < 1) page.value = 1
    loadFavorites()
  } else {
    if (jPage.value < 1) jPage.value = 1
    loadCategories()
    loadMffav()
  }
}
function setTag(t: string) {
  tagSel.value = t
  page.value = 1
  loadFavorites()
}
function favSearch() {
  page.value = 1
  loadFavorites()
}
async function loadFavorites() {
  if (!userStore.token) return
  loading.value = true
  try {
    const q = new URLSearchParams()
    q.set('page', String(page.value))
    q.set('size', '10')
    if (tagSel.value) q.set('tag', tagSel.value)
    const v = kw.value.trim()
    if (v) {
      if (v.length < 2) {
        ElMessage.warning('至少 2 个字的搜索词')
        loading.value = false
        return
      }
      q.set('keyword', v)
    }
    const data = await http.get('/user/favorites?' + q.toString())
    records.value = data.records || []
    totalPages.value = Math.max(1, Math.ceil((data.total || 0) / data.size))
  } catch (e: any) {
    records.value = []
    ElMessage.error('加载失败：' + e.message)
  } finally {
    loading.value = false
  }
}
function flip(delta: number) {
  page.value = Math.max(1, page.value + delta)
  loadFavorites()
}
async function unfav(id: number) {
  try {
    await http.request({ url: `/forum/posts/${id}/favorite`, method: 'DELETE' })
    ElMessage.success('已取消收藏')
    loadFavorites()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

/** 岗位收藏 */
async function loadCategories() {
  if (categoriesLoaded) return
  try {
    const list = await http.get('/market/categories')
    categoriesLoaded = true
    categories.value = list || []
  } catch (e) {
    /* optional */
  }
}
function setJCat(c: string) {
  jCatSel.value = c
  jPage.value = 1
  loadMffav()
}
function jSearch() {
  jPage.value = 1
  loadMffav()
}
async function loadMffav() {
  if (!userStore.token) return
  jLoading.value = true
  try {
    const q = new URLSearchParams()
    q.set('page', String(jPage.value))
    q.set('size', '12')
    if (jCatSel.value) q.set('category', jCatSel.value)
    const v = jKw.value.trim()
    if (v) q.set('keyword', v)
    const data = await http.get('/market/favorites?' + q.toString())
    jRecords.value = data.records || []
    jTotalPages.value = Math.max(1, Math.ceil((data.total || 0) / 12))
  } catch (e: any) {
    jRecords.value = []
    ElMessage.error('加载失败：' + e.message)
  } finally {
    jLoading.value = false
  }
}
function jFlip(delta: number) {
  jPage.value = Math.max(1, jPage.value + delta)
  loadMffav()
}
async function jUnfav(id: number) {
  try {
    await http.request({ url: `/market/jobs/${id}/favorite`, method: 'PUT' })
    ElMessage.success('已取消收藏')
    loadMffav()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

function openDetail(id: number) {
  emit('open-detail', id)
}
function openJob(id: number) {
  openMarketJob(router, id)
}

onMounted(() => {
  if (sub.value === 'posts') loadFavorites()
  else {
    loadCategories()
    loadMffav()
  }
})

defineExpose({ refresh: () => { if (sub.value === 'posts') loadFavorites(); else loadMffav() } })
</script>