<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">企业工作台</h2>
        <span class="st-tag" :class="auditTagCls" style="margin-left:auto;">{{ auditTagText }}</span>
      </div>
      <div class="row" id="mk-company-info" style="font-size:12px;color:var(--muted);margin-top:6px;">
        <span>企业：<b>{{ companyInfo.companyName || '-' }}</b></span>
        <span>行业：<b>{{ companyInfo.industry || '-' }}</b></span>
        <span>粉丝：<b>{{ stats.followers || 0 }}</b></span>
        <span>在招：<b>{{ stats.published || 0 }}</b></span>
      </div>
      <div class="kpis" style="margin-top:10px;">
        <div class="kpi"><div class="n">{{ stats.draft || 0 }}</div><div class="l">草稿</div></div>
        <div class="kpi"><div class="n">{{ stats.pending || 0 }}</div><div class="l">审核中</div></div>
        <div class="kpi"><div class="n">{{ stats.published || 0 }}</div><div class="l">在招中</div></div>
        <div class="kpi"><div class="n">{{ stats.offline || 0 }}</div><div class="l">已下架</div></div>
        <div class="kpi"><div class="n">{{ stats.totalApplies || 0 }}</div><div class="l">收到投递</div></div>
        <div class="kpi"><div class="n">{{ stats.todayApplies || 0 }}</div><div class="l">今日新投递</div></div>
      </div>
    </div>

    <!-- 数据看板 -->
    <div class="card">
      <h2>数据看板 · 近 7 天收到投递</h2>
      <div style="font-size:12px;color:var(--muted);margin-bottom:12px;">按照每天收到的投递数量绘制折线图，帮助判断招聘热度。</div>
      <div ref="trendEl" class="line-chart"></div>
      <div v-if="!trend.length" class="empty"><span>暂无投递数据</span></div>
    </div>

    <!-- 待办提醒 -->
    <div class="card">
      <h2>待办提醒</h2>
      <div style="font-size:12px;color:var(--muted);margin-bottom:8px;">维护好企业资料后由管理员审核，审核通过才能发布岗位招聘；岗位提交审核通过后自动上架。</div>
    </div>

    <!-- 编辑企业资料 -->
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">编辑企业资料</h2>
        <span class="st-tag" :class="editAuditCls" style="margin-left:auto;">{{ editAuditText }}</span>
      </div>
      <div style="font-size:12px;color:var(--muted);margin-bottom:12px;">保存即提交给系统管理员审核；行业最多选择 3 项，头像支持上传图片，附件栏可上传营业执照及证明文件。</div>
      <div class="row" style="gap:10px;align-items:center;margin-bottom:10px;">
        <span class="avatar-upload" style="width:56px;height:56px;">
          <img v-if="form.avatarUrl" :src="form.avatarUrl" alt="头像" style="width:100%;height:100%;object-fit:cover;border-radius:50%;">
          <span v-else style="line-height:56px;">企</span>
        </span>
        <div>
          <button class="ghost sm" @click="avatarFile?.click()">📷 上传头像</button>
          <input ref="avatarFile" type="file" accept="image/*" class="hidden" @change="uploadAvatar($event)">
          <div style="font-size:11px;color:var(--muted);margin-top:4px;">支持 jpg/png/gif/webp，≤5MB</div>
        </div>
      </div>
      <div class="row">
        <input v-model.trim="form.companyName" type="text" placeholder="企业名称" style="flex:1;">
      </div>
      <div class="row" style="margin-top:8px;">
        <label style="flex:0 0 80px;">行业（最多3项）：</label>
        <div class="pill-grid" style="flex:2;">
          <span
            v-for="i in INDUSTRIES"
            :key="i"
            class="pill"
            :class="{ active: form.industryList.includes(i) }"
            @click="toggleIndustry(i)"
          >{{ i }}</span>
        </div>
      </div>
      <div class="row" style="margin-top:8px;">
        <label style="flex:0 0 80px;">联系人：</label>
        <input v-model.trim="form.contactName" type="text" placeholder="联系人姓名" style="flex:1;">
        <input v-model.trim="form.contactPhone" type="text" placeholder="联系电话" style="flex:1;">
      </div>
      <div class="row" style="margin-top:8px;">
        <label style="flex:0 0 80px;">头像底色：</label>
        <select v-model="form.avatarColor" style="flex:1;">
          <option value="accent">蓝</option>
          <option value="green">绿</option>
          <option value="orange">橙</option>
          <option value="purple">紫</option>
          <option value="cyan">青</option>
          <option value="pink">粉</option>
        </select>
      </div>
      <div style="margin-top:8px;">
        <label>营业执照 / 证明：</label>
        <div class="row" style="gap:6px;">
          <input ref="licenseFile" type="file" accept=".pdf,.jpg,.jpeg,.png" class="hidden" @change="uploadLicense($event)">
          <button class="ghost sm" @click="licenseFile?.click()">📎 上传附件</button>
          <span style="font-size:12px;color:var(--muted);">{{ licenseText }}</span>
        </div>
      </div>
      <div style="margin-top:10px;">
        <label>企业简介：</label>
        <textarea v-model="form.companyDesc" rows="4" placeholder="介绍企业概况、业务方向、招聘优势等" style="width:100%;"></textarea>
      </div>
      <div class="row" style="margin-top:12px;justify-content:flex-end;gap:8px;">
        <button class="ghost sm" @click="$emit('cancel')">取消</button>
        <button class="sm" @click="saveCompany()">保存并提交审核</button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { renderLineChart } from '@/utils/charts'

const emit = defineEmits<{ (e: 'cancel'): void }>()
const userStore = useUserStore()

const INDUSTRIES = ['互联网', '教育培训', '餐饮美食', '生活服务', '零售电商', '物流仓储',
  '房产建筑', '金融保险', '医疗健康', '文化传媒', '旅游出行', '制造业', '农林牧渔', '能源环保', '其他']

const stats = ref<any>({})
const trend = ref<any[]>([])
const trendEl = ref<HTMLElement | null>(null)

const form = reactive({
  companyName: '',
  companyDesc: '',
  avatarColor: 'accent',
  avatarUrl: '',
  businessLicenseUrl: '',
  contactName: '',
  contactPhone: '',
  industryList: [] as string[]
})
const licenseText = ref('未上传')
const avatarFile = ref<HTMLInputElement | null>(null)
const licenseFile = ref<HTMLInputElement | null>(null)

const auditTagCls = ref('st-warn')
const auditTagText = ref('⏳ 企业资料审核中')
const editAuditCls = ref('st-warn')
const editAuditText = ref('')

function companySubmitted(p: any) {
  return !!(p.companyName || p.businessLicenseUrl || p.contactName || p.contactPhone || p.companyDesc)
}

async function loadStats() {
  try {
    const d: any = await http.get('/market/company/stats')
    // 接口把岗位统计嵌套在 jobs 下，这里展开成模板使用的平铺字段
    const j = (d && d.jobs) || {}
    stats.value = {
      ...d,
      draft: j.draft || 0,
      pending: j.pending || 0,
      published: j.published || 0,
      offline: j.offline || 0
    }
    const p = d.profile || {}
    // 企业信息行由 stats 中的 profile 渲染，若缺失则回退到 store
    if (!p.companyName) {
      const me = userStore.user?.companyName
      if (me) {
        stats.value.companyInfo = { companyName: me, industry: userStore.user?.industry || '' }
      }
    }
  } catch (e) {
    /* ignore */
  }
}

async function loadTrend() {
  try {
    const list = await http.get('/market/company/apply-trend')
    trend.value = list || []
    await nextTick()
    renderLineChart(trendEl.value, (list || []).map((t: any) => ({ label: t.date, value: t.count || 0 })))
  } catch (e) {
    // ignore
  }
}

async function loadTalentDigest() {
  try {
    const p = await http.get('/market/company/me')
    const st = p.auditStatus
    if (!companySubmitted(p)) {
      auditTagCls.value = 'st-warn'
      auditTagText.value = '⚠️ 企业资料未提交'
    } else if (st === 'approved') {
      auditTagCls.value = 'st-ok'
      auditTagText.value = '✅ 企业资料已通过审核'
    } else if (st === 'pending' || !st) {
      auditTagCls.value = 'st-warn'
      auditTagText.value = '⏳ 企业资料审核中'
    } else if (st === 'rejected') {
      auditTagCls.value = 'st-danger'
      auditTagText.value = '🚫 企业资料未通过：' + (p.auditReason || '见审核结果')
    } else {
      auditTagCls.value = 'st-danger'
      auditTagText.value = '⚠️ 审核状态异常'
    }
  } catch (e) {
    /* ignore */
  }
}

async function loadProfile() {
  try {
    const p = await http.get('/market/company/me')
    form.companyName = p.companyName || ''
    form.industryList = p.industryList || (p.industry ? [p.industry] : [])
    form.contactName = p.contactName || ''
    form.contactPhone = p.contactPhone || ''
    form.companyDesc = p.companyDesc || ''
    form.avatarColor = p.avatarColor || 'accent'
    form.avatarUrl = p.avatarUrl || ''
    form.businessLicenseUrl = p.businessLicenseUrl || ''
    licenseText.value = form.businessLicenseUrl ? '已上传（' + (form.businessLicenseUrl.split('/').pop() || '附件') + '）' : '未上传'
    const st = p.auditStatus
    if (!companySubmitted(p)) {
      editAuditCls.value = 'st-warn'
      editAuditText.value = '⚠️ 企业资料未提交'
    } else if (st === 'approved') {
      editAuditCls.value = 'st-ok'
      editAuditText.value = '✅ 审核已通过'
    } else if (st === 'pending' || !st) {
      editAuditCls.value = 'st-warn'
      editAuditText.value = '⏳ 待管理员审核'
    } else if (st === 'rejected') {
      editAuditCls.value = 'st-danger'
      editAuditText.value = '🚫 未通过：' + (p.auditReason || '')
    } else {
      editAuditCls.value = 'st-danger'
      editAuditText.value = '⚠️ 审核状态异常'
    }
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

function toggleIndustry(i: string) {
  if (form.industryList.includes(i)) {
    form.industryList = form.industryList.filter((x) => x !== i)
    return
  }
  if (form.industryList.length >= 3) {
    ElMessage.warning('行业最多选择 3 项')
    return
  }
  form.industryList.push(i)
}

async function uploadAvatar(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (event.target) (event.target as HTMLInputElement).value = ''
  if (!file) {
    ElMessage.warning('请选择头像图片')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片大小不能超过 5MB')
    return
  }
  const allow = ['image/jpeg', 'image/png', 'image/gif', 'image/webp']
  if (!allow.includes(file.type)) {
    ElMessage.warning('仅支持 jpg / png / gif / webp 图片')
    return
  }
  try {
    const fd = new FormData()
    fd.append('file', file)
    const u = await http.post('/market/avatar', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
    form.avatarUrl = u.avatarUrl || ''
    ElMessage.success('头像已上传，保存后生效')
  } catch (e: any) {
    ElMessage.error('头像上传失败：' + e.message)
  }
}

async function uploadLicense(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (event.target) (event.target as HTMLInputElement).value = ''
  if (!file) {
    ElMessage.warning('请选择营业执照/证明文件')
    return
  }
  const fd = new FormData()
  fd.append('file', file)
  try {
    const r = await http.post('/market/company/license', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
    form.businessLicenseUrl = r.url || ''
    licenseText.value = '已上传：' + (r.fileName || form.businessLicenseUrl.split('/').pop() || '附件')
    ElMessage.success('附件已上传，保存后随资料提交审核')
  } catch (e: any) {
    ElMessage.error('附件上传失败：' + e.message)
  }
}

async function saveCompany() {
  if (!userStore.token) {
    ElMessage.warning('请先登录')
    return
  }
  if (!form.companyName) {
    ElMessage.warning('请填写企业名称')
    return
  }
  if (!form.industryList.length) {
    ElMessage.warning('请至少选择一个行业')
    return
  }
  const body = {
    companyName: form.companyName,
    industryList: form.industryList,
    companyDesc: form.companyDesc,
    avatarColor: form.avatarColor,
    avatarUrl: form.avatarUrl,
    businessLicenseUrl: form.businessLicenseUrl,
    contactName: form.contactName,
    contactPhone: form.contactPhone
  }
  try {
    await http.post('/market/company/me', body)
    ElMessage.success('资料已保存，已提交管理员审核')
    if (userStore.user) {
      userStore.user.companyName = body.companyName
      userStore.user.avatarColor = body.avatarColor
    }
    await Promise.all([loadStats(), loadTalentDigest(), loadProfile()])
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

const companyInfo = computed(() => {
  const s = stats.value
  const p = s.profile || {}
  const me = userStore.user
  return {
    companyName: p.companyName || me?.companyName || '-',
    industry: p.industry || me?.industry || '-'
  }
})

onMounted(() => {
  Promise.all([loadStats(), loadTrend(), loadTalentDigest(), loadProfile()])
})
defineExpose({ refresh: () => Promise.all([loadStats(), loadTrend(), loadTalentDigest(), loadProfile()]) })
</script>