<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">用户管理</h2>
        <div class="row" style="gap:6px;">
          <span class="pill" :class="{ active: roleFilter === '' }" @click="setRole('')">全部</span>
          <span class="pill" :class="{ active: roleFilter === 'user' }" @click="setRole('user')">求职者</span>
          <span class="pill" :class="{ active: roleFilter === 'company' }" @click="setRole('company')">企业</span>
          <span class="pill" :class="{ active: banFilter === 'banned' }" @click="setBan('banned')">已封禁</span>
          <span class="pill" :class="{ active: banFilter === 'active' }" @click="setBan('active')">正常</span>
        </div>
      </div>
      <div class="row" style="gap:8px;margin-top:10px;">
        <input v-model.trim="kw" type="text" placeholder="搜索邮箱 / 昵称 / 企业名称" style="flex:1;" @keyup.enter="search()">
        <button class="ghost sm" @click="search()">搜索</button>
        <button class="ghost sm" @click="reset()">重置</button>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!list.length" class="empty" style="margin-top:10px;"><span>暂无用户</span></div>
      <div v-else style="display:grid; gap:10px;margin-top:10px;">
        <div v-for="u in list" :key="u.id" class="job-card" style="cursor:default;">
          <div class="row">
            <span class="logo" :title="userName(u)" :style="{ background: 'var(--' + (u.avatarColor || 'accent') + ')' }">{{ logoText(userName(u)) }}</span>
            <div style="flex:1;min-width:0;">
              <div class="row" style="gap:6px;">
                <span style="font-size:14px;font-weight:600;">{{ userName(u) }}</span>
                <span class="st-tag" style="background:var(--panel2);color:var(--muted);">{{ roleLabel(u.role) }}</span>
                <span v-if="u.status === 'banned'" class="st-tag st-danger">已封禁</span>
                <span v-if="u.status === 'deleted'" class="st-tag st-danger">已删除</span>
              </div>
              <div class="t2">{{ u.email || '' }}<template v-if="u.role === 'company'"> · {{ u.industry || '' }}</template><template v-else> · {{ u.school || '' }} {{ u.major || '' }}</template></div>
            </div>
            <template v-if="u.role === 'admin'">
              <span style="font-size:11px;color:var(--muted);">系统角色</span>
            </template>
            <template v-else-if="u.status === 'deleted'">
              <span style="font-size:11px;color:var(--muted);">账号已删除</span>
            </template>
            <template v-else>
              <div class="row" style="gap:6px;">
                <button class="sm" @click="userChat(u.id)">💬 会话</button>
                <button v-if="u.status === 'banned'" class="sm" @click="userAction(u.id, 'unban')">解封</button>
                <button v-else class="ghost sm danger" @click="userAction(u.id, 'ban')">封禁</button>
                <button class="sm" @click="resetPwd(u.id)">重置密码</button>
                <button class="ghost sm danger" @click="userAction(u.id, 'delete')">删除</button>
              </div>
            </template>
          </div>
          <div class="meta" style="font-size:11px;color:var(--muted);">注册时间 {{ fmtTime(u.createdAt) }}</div>
        </div>
      </div>
      <div class="pagination" style="margin-top:10px;">
        <button class="ghost sm" :disabled="page <= 1" @click="flip(-1)">‹</button>
        <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
        <button class="ghost sm" :disabled="page >= totalPages" @click="flip(1)">›</button>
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
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const roleFilter = ref('')
const banFilter = ref('')
const kw = ref('')
const page = ref(1)
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / 12)))

function logoText(txt: string) {
  return esc((txt || '').trim() || '用').charAt(0)
}
function userName(u: any) {
  return u.role === 'company' ? (u.companyName || u.nickname || '企业') : (u.nickname || '-')
}
function roleLabel(r: string) {
  return r === 'company' ? '企业' : r === 'admin' ? '管理员' : '求职者'
}

async function load(lp = 1) {
  if (!userStore.token) return
  loading.value = true
  page.value = lp
  try {
    const qs = new URLSearchParams()
    if (roleFilter.value) qs.set('role', roleFilter.value)
    if (banFilter.value) qs.set('status', banFilter.value)
    if (kw.value) qs.set('keyword', kw.value)
    qs.set('page', String(lp))
    qs.set('size', '12')
    const d = await http.get('/market/admin/users?' + qs.toString())
    list.value = d.records || []
    total.value = d.total || 0
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
function setRole(r: string) {
  roleFilter.value = r
  load(1)
}
function setBan(s: string) {
  banFilter.value = s
  load(1)
}
function search() {
  load(1)
}
function reset() {
  kw.value = ''
  load(1)
}
function flip(d: number) {
  load(Math.max(1, page.value + d))
}
async function userAction(id: number, action: string) {
  const tip = action === 'ban'
    ? '封禁后该账号无法登录且在招岗位将被下架，确定封禁？'
    : action === 'delete'
      ? '删除后该账号将无法再登录（数据软删除保留，可用于追溯），确定删除该账号？'
      : '确定解除该账号封禁？'
  const title = action === 'ban' ? '封禁' : action === 'delete' ? '删除账号' : '解封'
  try {
    await ElMessageBox.confirm(tip, title, {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/admin/users/' + id + '/action?action=' + action)
    ElMessage.success(action === 'ban' ? '已封禁' : action === 'unban' ? '已解封' : '已删除该账号')
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function resetPwd(id: number) {
  let pwd = ''
  try {
    const r = await ElMessageBox.prompt('请输入要为用户设置的新密码（6-64 位）：', '重置密码', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputType: 'password',
      inputValidator: (v: string) => {
        if (!v || v.length < 6 || v.length > 64) return '密码长度需在 6-64 位之间'
        return true
      }
    })
    pwd = (r as any).value || ''
  } catch (e) {
    return
  }
  try {
    await ElMessageBox.confirm('确定将该用户密码重置为「' + pwd + '」？重置后原密码立即失效。', '确认重置', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/admin/users/' + id + '/reset-password', { newPassword: pwd })
    ElMessage.success('密码已重置，用户可使用新密码登录')
    load(page.value)
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function userChat(userId: number) {
  try {
    const r = await http.post('/market/notice/official/ensure?userId=' + userId)
    const convId = r && r.conversationId
    if (!convId) {
      ElMessage.warning('暂无法建立官方会话')
      return
    }
    router.push({ path: '/forum', query: { view: 'chat', official: String(convId) } })
  } catch (e: any) {
    ElMessage.error('无法建立会话：' + (e.message || e))
  }
}

onMounted(() => {
  load(1)
})
defineExpose({ refresh: () => load(page.value) })
</script>