<template>
  <div class="list-view">
    <!-- 城市筛选 -->
    <div class="card">
      <h2>城市筛选</h2>
      <div class="row">
        <span class="pill active" @click="clearCityFilter()">全部城市</span>
        <span v-for="c in followCities" :key="c" class="pill active" @click="removeCity(c)">
          {{ shortCity(c) }}<span class="x">×</span>
        </span>
        <span v-if="!followCities.length" class="hint" style="color:var(--muted);font-size:12px;">未设置，浏览全部</span>
        <button class="ghost sm" @click="openCityModal">＋ 添加城市</button>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="card">
      <h2>搜索讨论</h2>
      <el-input
        v-model="keywordInput"
        placeholder="按标题/正文/公司名搜索，至少 2 个字（如：加班）"
        clearable
        @input="onSearchInput"
        @keyup.enter="triggerSearch(true)"
      />
      <div class="row" style="margin-top:8px;">
        <span class="pill" :class="{ active: currentTag === '' }" @click="filterTag('')">全部</span>
        <span class="pill" :class="{ active: currentTag === 'avoid' }" @click="filterTag('avoid')">🛡 避雷</span>
        <span class="pill" :class="{ active: currentTag === 'interview' }" @click="filterTag('interview')">📝 面经</span>
        <span class="pill" :class="{ active: currentTag === 'ask' }" @click="filterTag('ask')">💬 提问</span>
      </div>
    </div>

    <!-- 帖子列表 -->
    <div class="card" style="display:grid; gap:10px;">
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!records.length" class="empty">
        <span>{{ keyword ? '没有找到相关帖子' : '该城市暂无讨论' }}</span>
        <p style="font-size:12px;color:var(--muted);">{{ keyword ? '可尝试：去掉部分筛选条件 / 换个关键词 / 清除城市筛选' : '成为第一个分享的人吧' }}</p>
        <button class="sm" @click="goPost">去发第一条</button>
      </div>
      <template v-else>
        <div v-for="p in records" :key="p.id" class="post-card fade-in" @click="openDetail(p.id)">
          <div class="top">
            <span class="tag" :class="p.tag">{{ tagLabel(p.tag) }}</span>
            <span style="font-size:11px;color:var(--accent);">{{ p.companyName || '未绑定公司' }}</span>
            <span class="pill" style="cursor:default;padding:2px 8px;">{{ shortCity(p.city) || '全国' }}</span>
            <span v-if="p.claimType" class="pill" style="cursor:default;padding:2px 8px;">{{ claimLabel(p.claimType) }}</span>
          </div>
          <div class="title" v-html="highlight(p.title, keywordWs)"></div>
          <div v-if="p.snippet" class="snippet" v-html="highlight(p.snippet, keywordWs)"></div>
          <div class="meta">
            <span>👤 <b>{{ p.authorNickname || '匿名' }}</b></span>
            <span>💬 {{ p.commentCount || 0 }}</span>
            <span>👍 {{ p.likeCount || 0 }}</span>
            <span>🕐 {{ fmtTime(p.createdAt) }}</span>
            <span v-if="p.status !== 'published'" style="color:var(--warn);">{{ p.status }}</span>
          </div>
          <div class="post-foot">
            <span style="font-size:11px;color:var(--muted);">{{ p.jobTitle || '' }}</span>
            <span style="font-size:11px;color:var(--muted);">🏢 {{ p.companyName || '未绑定公司' }}</span>
            <button
              class="fav-btn"
              :class="{ on: p.favorited }"
              title="收藏"
              @click.stop="toggleFav(p.id, p)"
            >{{ p.favorited ? '★' : '☆' }}</button>
          </div>
        </div>
      </template>
    </div>

    <div class="pagination">
      <button class="ghost sm" :disabled="page <= 1" @click="pagePrev">‹ 上一页</button>
      <span>第 {{ page }} / {{ totalPages }} 页 · 共 {{ total }} 条</span>
      <button class="ghost sm" :disabled="page >= totalPages" @click="pageNext">下一页 ›</button>
    </div>

    <!-- 城市选择弹窗 -->
    <div
      v-if="cityModalOpen"
      class="modal-mask"
      @click.self="closeCityModal"
    >
      <div class="modal" style="max-width:560px;">
        <div class="detail-head" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">关注城市 <span style="font-size:12px;color:var(--muted);">已选 {{ draftCities.length }} 个</span></h3>
          <button class="ghost sm" @click="closeCityModal">✕</button>
        </div>
        <p style="font-size:12px;color:var(--muted);margin-bottom:12px;">最多关注 5 个城市，用于帖子与岗位的默认筛选</p>
        <div :style="{ maxHeight: '45vh', overflow: 'auto' }">
          <div v-for="g in cityTree" :key="g.p" class="prov-group" style="margin-bottom:10px;">
            <div style="font-size:12px;font-weight:600;color:var(--accent);margin-bottom:4px;">{{ g.p }}</div>
            <div class="row" style="gap:6px;">
              <span
                v-for="c in g.c"
                :key="c"
                class="pill"
                :class="{ active: draftCities.includes(c) }"
                @click="toggleDraftCity(c)"
              >{{ shortCity(c) }}</span>
            </div>
          </div>
        </div>
        <div class="row" style="justify-content:flex-end;margin-top:14px;">
          <button class="ghost sm" @click="closeCityModal">跳过</button>
          <button class="sm" @click="applyCities">确定</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { esc, fmtTime, tagLabel, claimLabel, shortCity, highlight } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const records = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const totalPages = ref(1)
const loading = ref(false)
const keyword = ref('')
const keywordInput = ref('')
const currentTag = ref('')
let lastLoaded = ''
let searchDebounce = 0

const keywordWs = computed(() => keyword.value ? keyword.value.split(/\s+/) : [])

/** 城市 */
const followCities = ref<string[]>([])
const cityTree = ref<any[]>([])
const cityModalOpen = ref(false)
const draftCities = ref<string[]>([])

function cityNames() {
  return followCities.value
}
function currentCityFilter() {
  const list = cityNames()
  return list.length ? list.join(',') : ''
}

async function loadCityTree() {
  try {
    cityTree.value = await http.get('/forum/cities')
  } catch (e: any) {
    ElMessage.error('城市列表加载失败：' + e.message)
  }
}
function applyGuestCitiesFromStorage() {
  try {
    const raw = localStorage.getItem('forum_guest_cities')
    if (raw) {
      const arr = JSON.parse(raw)
      if (Array.isArray(arr) && arr.length) {
        followCities.value = arr.slice(0, 5)
      }
    }
  } catch (e) {
    /* ignore */
  }
}
async function persistCities() {
  if (userStore.token) {
    try {
      const saved = await http.put('/user/cities', cityNames())
      followCities.value = saved.map((c: any) => c.city || c)
    } catch (e: any) {
      ElMessage.error('保存城市失败：' + e.message)
    }
  } else {
    localStorage.setItem('forum_guest_cities', JSON.stringify(cityNames()))
  }
}
async function loadMyCities() {
  if (!userStore.token) {
    applyGuestCitiesFromStorage()
    return
  }
  try {
    const saved = await http.get('/user/cities')
    followCities.value = saved.map((c: any) => c.city || c)
  } catch (e) {
    followCities.value = []
  }
}
function openCityModal() {
  if (!cityTree.value.length) {
    ElMessage.warning('城市列表未加载')
    return
  }
  draftCities.value = [...cityNames()]
  cityModalOpen.value = true
}
function toggleDraftCity(c: string) {
  const idx = draftCities.value.indexOf(c)
  if (idx >= 0) draftCities.value.splice(idx, 1)
  else {
    if (draftCities.value.length >= 5) {
      ElMessage.warning('最多关注 5 个城市，请先移除再添加')
      return
    }
    draftCities.value.push(c)
  }
}
function closeCityModal() {
  cityModalOpen.value = false
}
async function applyCities() {
  if (!draftCities.value.length) {
    if (!cityNames().length) ElMessage.warning('请至少选择一个城市或点「跳过」')
    closeCityModal()
    return
  }
  followCities.value = [...draftCities.value]
  closeCityModal()
  await persistCities()
  reload()
}
function clearCityFilter() {
  reload()
}
function removeCity(name: string) {
  followCities.value = followCities.value.filter((c) => c !== name)
  persistCities()
  reload()
}

function maybeFirstGuide() {
  try {
    if (localStorage.getItem('forum_guided') === '1') return
    localStorage.setItem('forum_guided', '1')
  } catch (e) {
    return
  }
  if (!cityNames().length) {
    setTimeout(() => openCityModal(), 500)
  }
}

/** 加载帖子 */
async function loadPosts() {
  const params = new URLSearchParams()
  const cities = currentCityFilter()
  if (cities) params.set('cities', cities)
  if (currentTag.value) params.set('tag', currentTag.value)
  if (keyword.value) params.set('keyword', keyword.value)
  params.set('page', String(page.value))
  params.set('size', String(pageSize))
  const q = params.toString()
  if (lastLoaded === q) return
  lastLoaded = q
  loading.value = true
  try {
    const data = await http.get('/forum/posts?' + q)
    totalPages.value = Math.max(1, Math.ceil((data.total || 0) / data.size))
    total.value = data.total || 0
    records.value = data.records || []
  } catch (e: any) {
    records.value = []
    ElMessage.error('加载失败：' + e.message)
  } finally {
    loading.value = false
  }
}
function reload() {
  page.value = 1
  lastLoaded = ''
  loadPosts()
}
function pagePrev() {
  if (page.value > 1) {
    page.value--
    lastLoaded = ''
    loadPosts()
  }
}
function pageNext() {
  if (page.value < totalPages.value) {
    page.value++
    lastLoaded = ''
    loadPosts()
  }
}
function filterTag(t: string) {
  currentTag.value = t
  reload()
}
function onSearchInput() {
  clearTimeout(searchDebounce)
  searchDebounce = window.setTimeout(() => triggerSearch(false), 300)
}
function triggerSearch(manual: boolean) {
  const v = keywordInput.value.trim()
  if (v && v.length < 2) {
    if (manual) ElMessage.warning('至少输入 2 个字的搜索词')
    keyword.value = ''
    reload()
    return
  }
  keyword.value = v
  reload()
}

/** 收藏 */
async function toggleFav(postId: number, p: any) {
  if (!userStore.token) {
    ElMessage.warning('收藏需要登录')
    router.push('/login')
    return
  }
  const isOn = p.favorited
  try {
    await http.request({ url: `/forum/posts/${postId}/favorite`, method: isOn ? 'DELETE' : 'PUT' })
    p.favorited = !isOn
    ElMessage.success(isOn ? '已取消收藏' : '已收藏')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

function goPost() {
  router.push('/forum?view=post')
}

const emit = defineEmits<{
  (e: 'open-detail', id: number): void
}>()

function openDetail(id: number) {
  emit('open-detail', id)
}

onMounted(async () => {
  await Promise.all([loadCityTree(), loadMyCities()])
  loadPosts()
  maybeFirstGuide()
})

defineExpose({ refresh: () => reload(), setKeyword: (k: string) => { keywordInput.value = k; keyword.value = k; reload() } })
</script>

<style scoped>
.x {
  margin-left: 2px;
  opacity: 0.7;
  font-weight: 700;
}
</style>