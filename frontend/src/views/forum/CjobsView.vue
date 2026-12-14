<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">岗位管理</h2>
        <button class="sm" @click="newJob()">＋ 新建岗位</button>
      </div>
      <div class="row" style="gap:6px;">
        <span
          v-for="s in STATUSES"
          :key="s[0]"
          class="pill"
          :class="{ active: status === s[0] }"
          @click="setStatus(s[0])"
        >{{ s[1] }}</span>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!list.length" class="empty" style="margin-top:10px;"><span>暂无岗位</span></div>
      <div v-else style="display:grid; gap:10px;margin-top:10px;">
        <div v-for="j in list" :key="j.id" class="job-card" style="cursor:default;">
          <div class="top">
            <div style="flex:1;min-width:0;">
              <div class="row" style="gap:6px;">
                <span style="font-size:14px;font-weight:600;">{{ j.title }}</span>
                <span v-html="jobSt(j.status)"></span>
              </div>
              <div class="t2">{{ workTypeLabel(j.workType) }} · {{ j.category || '' }} · {{ j.city || '' }} · {{ j.salaryText || '-' }} · 📮 {{ j.applyCount || 0 }}</div>
            </div>
            <span style="font-size:11px;color:var(--muted);">创建 {{ fmtTime(j.createdAt) }}</span>
          </div>
          <div v-if="j.auditReason" class="snippet" style="color:var(--danger);">🚫 驳回原因：{{ j.auditReason }}</div>
          <div class="foot">
            <span style="font-size:11px;color:var(--muted);">{{ j.status === 'pending' ? '正在人工审核，通过后立即上架' : '' }}</span>
            <div class="row" style="gap:6px;">
              <button class="ghost sm" @click="openJob(j.id)">查看</button>
              <button v-if="editable(j)" class="ghost sm" @click="editJob(j.id)">编辑</button>
              <button v-if="submittable(j)" class="sm" @click="submitJob(j.id)">提交审核</button>
              <button v-if="j.status === 'published'" class="ghost sm danger" @click="offlineJob(j.id)">下架</button>
            </div>
          </div>
        </div>
      </div>
      <div class="pagination" style="margin-top:10px;">
        <button class="ghost sm" :disabled="page <= 1" @click="flip(-1)">‹</button>
        <span>第 {{ page }} 页 / 共 {{ totalPages }} 页</span>
        <button class="ghost sm" :disabled="page >= totalPages" @click="flip(1)">›</button>
      </div>
    </div>

    <!-- 岗位编辑弹窗 -->
    <div v-if="editOpen" class="modal-mask">
      <div class="modal modal-wide" style="max-height:88vh;overflow:auto;">
        <div class="detail-head" style="margin-bottom:12px;">
          <h3 style="margin:0;">{{ editTitle }}</h3>
          <button class="ghost sm" @click="closeEdit()">关闭</button>
        </div>
        <div class="form-grid">
          <div>
            <label>岗位名称</label>
            <input v-model.trim="form.title" type="text" placeholder="如：店员兼职">
          </div>
          <div>
            <label>岗位分类</label>
            <select v-model="form.category">
              <option v-for="c in categories" :key="c.category" :value="c.category">{{ c.category }}</option>
            </select>
          </div>
          <div>
            <label>工作类型</label>
            <select v-model="form.workType">
              <option value="part_time">兼职</option>
              <option value="internship">实习</option>
              <option value="project">项目制</option>
              <option value="full_time">全职</option>
            </select>
          </div>
          <div>
            <label>工作城市</label>
            <input v-model.trim="form.city" type="text" placeholder="如：杭州">
          </div>
          <div>
            <label>区/详细地址</label>
            <input v-model.trim="form.district" type="text" placeholder="如：西湖区">
          </div>
          <div>
            <label>招聘人数</label>
            <input v-model.trim="form.hiringCount" type="number" min="1" placeholder="1">
          </div>
          <div>
            <label>薪资下限</label>
            <input v-model.trim="form.salaryMin" type="number" placeholder="如：150">
          </div>
          <div>
            <label>薪资上限</label>
            <input v-model.trim="form.salaryMax" type="number" placeholder="如：200">
          </div>
          <div>
            <label>结算单位</label>
            <select v-model="form.payUnit">
              <option value="/天">/天</option>
              <option value="/小时">/小时</option>
              <option value="/月">/月</option>
              <option value="/单">/单</option>
              <option value="/次">/次</option>
            </select>
          </div>
        </div>
        <div style="margin-top:10px;">
          <label>岗位标签（逗号分隔）</label>
          <input v-model.trim="form.tagsStr" type="text" placeholder="如：日结,包吃,地铁口">
        </div>
        <div style="margin-top:10px;">
          <label>岗位要求（逗号分隔）</label>
          <textarea v-model.trim="form.reqStr" rows="2" placeholder="如：性格开朗,能吃苦"></textarea>
        </div>
        <div style="margin-top:10px;">
          <label>岗位描述</label>
          <textarea v-model.trim="form.description" rows="5" placeholder="详细介绍工作内容、待遇与要求"></textarea>
        </div>
        <div class="row" style="justify-content:flex-end;gap:8px;margin-top:12px;">
          <button class="ghost sm" @click="closeEdit()">取消</button>
          <button class="sm" @click="saveJob()">保存</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const STATUSES: [string, string][] = [
  ['', '全部'], ['draft', '草稿'], ['pending', '审核中'],
  ['published', '在招'], ['offline', '下架'], ['rejected', '被驳回']
]
const WORKTYPE: Record<string, string> = { part_time: '兼职', internship: '实习', project: '项目制', full_time: '全职' }
const workTypeLabel = (wt: string) => WORKTYPE[wt] || wt || ''

const status = ref('')
const page = ref(1)
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const categories = ref<any[]>([])

const editOpen = ref(false)
const editTitle = ref('新建岗位')
let editId: number | null = null
const form = reactive({
  title: '',
  category: '',
  workType: 'part_time',
  city: '',
  district: '',
  hiringCount: '1',
  salaryMin: '',
  salaryMax: '',
  payUnit: '/天',
  tagsStr: '',
  reqStr: '',
  description: ''
})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / 12)))

function editable(j: any) {
  return j.status === 'draft' || j.status === 'rejected'
}
function submittable(j: any) {
  return editable(j) || j.status === 'offline'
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

async function load(lp = 1) {
  if (!userStore.token) return
  loading.value = true
  page.value = lp
  try {
    const d = await http.get('/market/company/jobs?status=' + encodeURIComponent(status.value) + '&page=' + lp + '&size=12')
    list.value = d.records || []
    total.value = d.total || 0
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
function setStatus(s: string) {
  status.value = s
  load(1)
}
function flip(d: number) {
  load(Math.max(1, page.value + d))
}
function refresh() {
  load(page.value)
}

async function loadCategories() {
  if (categories.value.length) return
  try {
    categories.value = await http.get('/market/categories')
  } catch (e) {
    /* ignore */
  }
}

function parseList(v: string) {
  return String(v || '').split(/[,，]/).map((s) => s.trim()).filter(Boolean)
}
function newJob() {
  editId = null
  editTitle.value = '新建岗位'
  Object.assign(form, {
    title: '', category: '', workType: 'part_time', city: '', district: '',
    hiringCount: '1', salaryMin: '', salaryMax: '', payUnit: '/天',
    tagsStr: '', reqStr: '', description: ''
  })
  loadCategories()
  editOpen.value = true
}
async function editJob(id: number) {
  try {
    const j = await http.get('/market/company/jobs/' + id)
    editId = id
    editTitle.value = '编辑岗位'
    Object.assign(form, {
      title: j.title || '',
      description: j.description || '',
      tagsStr: (j.tags || []).join(','),
      reqStr: (j.requirements || []).join(','),
      district: j.locationText || j.district || '',
      workType: j.workType || 'part_time',
      category: j.category || '',
      salaryMin: j.salaryMin == null ? '' : String(j.salaryMin),
      salaryMax: j.salaryMax == null ? '' : String(j.salaryMax),
      payUnit: j.payUnit || '/天',
      city: j.city || '',
      hiringCount: j.hiringCount == null ? '1' : String(j.hiringCount)
    })
    loadCategories()
    editOpen.value = true
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function closeEdit() {
  editOpen.value = false
}
const num = (v: string) => (v === '' || v == null ? null : Number(v))
async function saveJob() {
  const title = form.title.trim()
  if (!title) { ElMessage.warning('请填写岗位名称'); return }
  if (!form.category) { ElMessage.warning('请选择岗位分类'); return }
  if (!form.city.trim()) { ElMessage.warning('请填写工作城市'); return }
  if (!form.description.trim()) { ElMessage.warning('请填写岗位描述'); return }
  const body = {
    title,
    category: form.category,
    workType: form.workType,
    city: form.city.trim(),
    district: form.district.trim(),
    locationText: form.district.trim(),
    salaryMin: num(form.salaryMin),
    salaryMax: num(form.salaryMax),
    payUnit: form.payUnit,
    tags: parseList(form.tagsStr),
    requirements: parseList(form.reqStr),
    description: form.description.trim(),
    hiringCount: num(form.hiringCount) || 1
  }
  try {
    if (editId) {
      await http.put('/market/company/jobs/' + editId, body)
    } else {
      await http.post('/market/company/jobs', body)
    }
    ElMessage.success('已保存为草稿，可提交审核后上架')
    closeEdit()
    refresh()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function submitJob(id: number) {
  try {
    await ElMessageBox.confirm('提交人工审核？审核通过后岗位将立即上架展示。', '提交审核', {
      confirmButtonText: '确定提交',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/company/jobs/' + id + '/submit')
    ElMessage.success('已提交审核')
    refresh()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function offlineJob(id: number) {
  try {
    await ElMessageBox.confirm('下架后岗位停止展示，候选人与会话保留，确定下架？', '下架岗位', {
      confirmButtonText: '确定下架',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await http.post('/market/company/jobs/' + id + '/offline')
    ElMessage.success('已下架')
    refresh()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
function openJob(id: number) {
  router.push({ path: '/forum', query: { view: 'market', job: String(id) } })
}

onMounted(() => {
  load(1)
})
defineExpose({ refresh })
</script>

<style scoped>
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.form-grid label {
  display: block;
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 4px;
}
.form-grid input,
.form-grid select {
  width: 100%;
  box-sizing: border-box;
}
textarea {
  width: 100%;
  box-sizing: border-box;
  resize: vertical;
  font-size: 13px;
  line-height: 1.7;
}
</style>