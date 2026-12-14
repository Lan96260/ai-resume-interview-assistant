<template>
  <div class="card">
    <h2>我发布的</h2>
    <div style="font-size:12px;color:var(--muted);margin-bottom:10px;">展示你所有已发布 / 待审核 / 被驳回 / 已下架的帖子动态（已删除的不再展示）。</div>
    <div class="row" style="gap:6px;margin-bottom:10px;flex-wrap:nowrap;">
      <span style="flex:1;min-width:0;display:flex;">
        <el-input
          v-model="kw"
          placeholder="搜索我发布的帖子（标题/内容，至少 2 个字）"
          clearable
          @keyup.enter="mineSearch"
        />
      </span>
      <button class="ghost sm" style="flex:none;" @click="mineSearch">搜索</button>
    </div>
    <div v-if="!userStore.token" class="empty">
      <span>登录后查看你发布的帖子</span>
      <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
    </div>
    <template v-else>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!records.length" class="empty">
        <span>还没有发布过帖子</span>
        <button class="ghost sm" @click="$router.push('/forum?view=post')">去发布第一帖 →</button>
      </div>
      <div v-else style="display:grid;gap:10px;">
        <div v-for="p in records" :key="p.id" class="post-card fade-in">
          <div class="top">
            <span class="tag" :class="p.tag">{{ tagLabel(p.tag) }}</span>
            <span style="font-size:11px;color:var(--accent);">{{ p.companyName || '未绑定公司' }}</span>
            <span class="pill" style="cursor:default;padding:2px 8px;">{{ shortCity(p.city) || '全国' }}</span>
            <span class="pill" :style="badgeStyle(p.status)">{{ badgeText(p.status) }}</span>
          </div>
          <div class="title" style="cursor:pointer;" @click="openDetail(p.id)">{{ p.title }}</div>
          <div style="font-size:12px;color:var(--muted);margin-top:4px;">💬 {{ p.commentCount || 0 }} · 👍 {{ p.likeCount || 0 }} · 🕐 发布于 {{ fmtTime(p.createdAt) }}</div>
          <div v-if="p.status === 'rejected' && p.auditReason" style="font-size:12px;color:var(--warn);margin-top:4px;">⚠ 驳回原因：{{ p.auditReason }}</div>
          <div v-if="p.status === 'pending' && p.auditReason" style="font-size:12px;color:var(--muted);margin-top:4px;">ℹ {{ p.auditReason }}</div>
          <div class="post-foot">
            <span></span>
            <button class="ghost sm" @click="openDetail(p.id)">查看详情</button>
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
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, tagLabel, shortCity } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const records = ref<any[]>([])
const loading = ref(false)
const page = ref(1)
const totalPages = ref(1)
const kw = ref('')

function badgeStyle(status: string) {
  if (status === 'published') return { color: 'var(--ok,#2eb872)' }
  if (status === 'pending') return { color: 'var(--warn,#f59e0b)' }
  if (status === 'rejected') return { color: 'var(--danger,#e5484d)' }
  if (status === 'offline') return { color: 'var(--warn,#f59e0b)' }
  if (status === 'deleted') return { color: 'var(--muted)' }
  return {}
}
function badgeText(status: string) {
  if (status === 'published') return '✓ 发布成功'
  if (status === 'pending') return '⏳ 待审核'
  if (status === 'rejected') return '✕ 被驳回'
  if (status === 'offline') return '⛔ 已下架'
  if (status === 'deleted') return '🗑 已删除'
  return status || '未知'
}

async function loadMyPosts() {
  if (!userStore.token) {
    records.value = []
    return
  }
  loading.value = true
  try {
    const q = new URLSearchParams()
    q.set('page', String(page.value))
    q.set('size', '10')
    if (kw.value.trim()) q.set('keyword', kw.value.trim())
    const data = await http.get('/forum/posts/mine?' + q.toString())
    records.value = data.records || []
    totalPages.value = Math.max(1, Math.ceil((data.total || 0) / data.size))
  } catch (e: any) {
    records.value = []
    ElMessage.error('加载失败：' + e.message)
  } finally {
    loading.value = false
  }
}
function mineSearch() {
  const v = kw.value.trim()
  if (v && v.length < 2) {
    ElMessage.warning('至少 2 个字的搜索词')
    return
  }
  page.value = 1
  loadMyPosts()
}
function flip(delta: number) {
  page.value = Math.max(1, page.value + delta)
  loadMyPosts()
}
function openDetail(id: number) {
  emit('open-detail', id)
}
const emit = defineEmits<{
  (e: 'open-detail', id: number): void
}>()

onMounted(() => {
  loadMyPosts()
})

defineExpose({ refresh: () => loadMyPosts() })
</script>