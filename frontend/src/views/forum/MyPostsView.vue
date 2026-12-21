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
        <button class="ghost sm" @click="emit('go-post')">去发布第一帖 →</button>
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
          <div v-if="p.status === 'rejected'" style="font-size:12px;color:var(--warn);margin-top:4px;">
            ⚠ 驳回原因：{{ p.auditReason || '未通过审核' }}（可点击「编辑」修改后重新提交审核）
          </div>
          <div v-if="p.status === 'pending' && p.auditReason" style="font-size:12px;color:var(--muted);margin-top:4px;">ℹ {{ p.auditReason }}</div>
          <div v-if="p.status === 'offline'" style="font-size:12px;color:var(--muted);margin-top:4px;">⛔ 已下架{{ p.auditReason ? '：' + p.auditReason : '' }}（可点击「编辑」修改后重新提交审核）</div>
          <div class="post-foot">
            <span></span>
            <div class="row" style="gap:6px;margin-left:auto;">
              <button class="ghost sm" style="flex:none;" @click="openDetail(p.id)">查看详情</button>
              <button v-if="p.status === 'offline' || p.status === 'rejected'" class="ghost sm" style="flex:none;" @click="openEdit(p)">✏️ 编辑</button>
              <button v-if="p.status === 'published'" class="ghost sm" style="flex:none;" @click="offlinePost(p.id)">⛔ 下架</button>
              <button v-if="p.status !== 'deleted'" class="ghost sm danger" style="flex:none;" @click="deletePost(p.id)">🗑 删除</button>
            </div>
          </div>
        </div>
      </div>
    </template>
    <div v-if="userStore.token && !loading" class="pagination" style="margin-top:12px;">
      <button class="ghost sm" :disabled="page <= 1" @click="flip(-1)">‹</button>
      <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
      <button class="ghost sm" :disabled="page >= totalPages" @click="flip(1)">›</button>
    </div>

    <!-- 编辑已下架 / 被驳回的帖子 -->
    <div v-if="editOpen" class="modal-mask" @click.self="closeEdit">
      <div class="modal" style="max-width:620px;">
        <div class="detail-head" style="margin-bottom:12px;">
          <span class="back-link" @click="closeEdit">← 返回</span>
          <h3 style="margin:0;">编辑帖子</h3>
        </div>
        <div v-if="editLoading" class="empty" style="padding:24px 0;"><span>加载中…</span></div>
        <template v-else>
          <label>分享类型（避雷 / 面经 / 提问）</label>
          <div class="row">
            <span class="pill" :class="{ active: editForm.tag === 'avoid' }" @click="editForm.tag = 'avoid'">🛡 避雷</span>
            <span class="pill" :class="{ active: editForm.tag === 'interview' }" @click="editForm.tag = 'interview'">📝 面经</span>
            <span class="pill" :class="{ active: editForm.tag === 'ask' }" @click="editForm.tag = 'ask'">💬 提问</span>
          </div>
          <label>公司（输入关键词联想选择，或直接填写公司名）</label>
          <div style="position:relative;">
            <input
              v-model="editForm.companyName"
              type="text"
              maxlength="60"
              class="post-input"
              placeholder="如：XX科技（至少 2 个字联想，或直接填写公司名）"
              @input="onEditCompanyInput"
            >
            <div v-if="editCompanySuggest.length" class="company-suggest">
              <div
                v-for="c in editCompanySuggest"
                :key="c.id"
                @click="pickEditCompany(c.id, c.name)"
              >
                {{ c.name }}<span style="color:var(--muted);margin-left:8px;">{{ c.industry || '' }}</span><span style="color:var(--accent);margin-left:4px;">{{ c.city || '' }}</span>
              </div>
            </div>
          </div>
          <label>标题</label>
          <input v-model="editForm.title" type="text" maxlength="120" class="post-input" placeholder="一句话说清主题（120 字内）">
          <label>正文（5000 字内，AI 审核会自动脱敏手机号/身份证）</label>
          <textarea v-model="editForm.content" maxlength="5000" rows="8" style="width:100%;box-sizing:border-box;resize:vertical;" placeholder="写清楚事实，如时间、环节、结果…"></textarea>
          <div style="font-size:12px;color:var(--muted);margin-top:8px;">保存后将按修改后的内容重新进行 AI 审核：通过则重新发布，高风险内容进入人工审核。</div>
          <div class="row" style="justify-content:flex-end;gap:8px;margin-top:12px;">
            <button class="ghost sm" style="flex:none;" @click="closeEdit">取消</button>
            <button class="sm" style="flex:none;" :disabled="editSaving" @click="saveEdit">{{ editSaving ? '保存中…' : '保存并提交审核' }}</button>
          </div>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, tagLabel, shortCity } from '@/utils/format'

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

/** 删除 / 下架 / 编辑（下架后编辑） */
async function deletePost(id: number) {
  try {
    await ElMessageBox.confirm('确定删除这条帖子吗？删除后其他用户将无法看到，该操作不可恢复。', '删除帖子', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.delete('/forum/posts/' + id)
    ElMessage.success('帖子已删除')
    await loadMyPosts()
  } catch (e: any) {
    ElMessage.error('删除失败：' + (e.message || e))
  }
}
async function offlinePost(id: number) {
  try {
    await ElMessageBox.confirm('确定下架这条帖子吗？下架后其他用户将无法看到，你可以在「我发布的」中编辑后重新提交审核。', '下架帖子', {
      confirmButtonText: '下架',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/forum/posts/' + id + '/offline')
    ElMessage.success('帖子已下架，可点击「编辑」修改后重新提交审核')
    await loadMyPosts()
  } catch (e: any) {
    ElMessage.error('下架失败：' + (e.message || e))
  }
}

const editOpen = ref(false)
const editLoading = ref(false)
const editSaving = ref(false)
const editId = ref<number | null>(null)
const editDetail = ref<any>(null)
const editForm = ref({ tag: 'ask', title: '', content: '', companyName: '' })
const editCompanySuggest = ref<any[]>([])
const editPickedCompanyId = ref<number | null>(null)
let editSuggestTimer = 0

async function openEdit(p: any) {
  editId.value = p.id
  editDetail.value = null
  editForm.value = { tag: p.tag || 'ask', title: p.title || '', content: '', companyName: p.companyName || '' }
  editPickedCompanyId.value = p.companyId ?? null
  editCompanySuggest.value = []
  editOpen.value = true
  editLoading.value = true
  try {
    const d: any = await http.get('/forum/posts/' + p.id)
    editDetail.value = d
    editForm.value = { tag: d.tag || 'ask', title: d.title || '', content: d.content || '', companyName: d.companyName || '' }
    editPickedCompanyId.value = d.companyId ?? null
  } catch (e: any) {
    ElMessage.error('加载帖子内容失败：' + (e.message || e))
    editOpen.value = false
  } finally {
    editLoading.value = false
  }
}
function onEditCompanyInput() {
  // 文本发生变化后需重新从联想中选定公司，否则按公司名提交由服务端解析
  editPickedCompanyId.value = null
  window.clearTimeout(editSuggestTimer)
  const v = editForm.value.companyName.trim()
  if (v.length < 2) {
    editCompanySuggest.value = []
    return
  }
  editSuggestTimer = window.setTimeout(async () => {
    try {
      const list = await http.get('/companies/search?keyword=' + encodeURIComponent(v))
      editCompanySuggest.value = (list || []).slice(0, 8)
    } catch (e) {
      editCompanySuggest.value = []
    }
  }, 300)
}
function pickEditCompany(id: number, name: string) {
  editPickedCompanyId.value = id
  editForm.value.companyName = name
  editCompanySuggest.value = []
}
function closeEdit() {
  window.clearTimeout(editSuggestTimer)
  editCompanySuggest.value = []
  editOpen.value = false
  editLoading.value = false
  editSaving.value = false
}
async function saveEdit() {
  if (editId.value == null) return
  const title = editForm.value.title.trim()
  const content = editForm.value.content.trim()
  const companyName = editForm.value.companyName.trim()
  if (!title) {
    ElMessage.warning('标题不能为空')
    return
  }
  if (title.length > 120) {
    ElMessage.warning('标题不能超过 120 字')
    return
  }
  if (!content) {
    ElMessage.warning('正文不能为空')
    return
  }
  if (editPickedCompanyId.value == null && !companyName) {
    ElMessage.warning('请选择公司或填写公司名')
    return
  }
  const d = editDetail.value || {}
  editSaving.value = true
  try {
    const res: any = await http.put('/forum/posts/' + editId.value, {
      companyId: editPickedCompanyId.value,
      companyName: companyName || null,
      jobTitle: d.jobTitle || null,
      tag: editForm.value.tag,
      title,
      content: editForm.value.content,
      province: d.province || null,
      city: d.city || null,
      claimType: d.claimType || 'firsthand'
    })
    if (res && res.status === 'pending') {
      ElMessage.success('已保存并提交人工审核，审核结果将在「我发布的」中展示')
    } else {
      ElMessage.success('已保存修改，帖子已重新发布')
    }
    editOpen.value = false
    await loadMyPosts()
  } catch (e: any) {
    ElMessage.error('保存失败：' + (e.message || e))
  } finally {
    editSaving.value = false
  }
}

const emit = defineEmits<{
  (e: 'open-detail', id: number): void
  (e: 'go-post'): void
}>()

onMounted(() => {
  loadMyPosts()
})

defineExpose({ refresh: () => loadMyPosts() })
</script>

<style scoped>
.post-input {
  width: 100%;
  box-sizing: border-box;
}
.company-suggest {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  z-index: 30;
  max-height: 220px;
  overflow: auto;
  background: var(--panel);
  border: 1px solid var(--line);
  border-radius: 8px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.08);
  padding: 4px;
}
.company-suggest > div {
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
}
.company-suggest > div:hover {
  background: var(--hover);
}
</style>