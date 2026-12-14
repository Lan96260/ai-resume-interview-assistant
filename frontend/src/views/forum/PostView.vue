<template>
  <div class="card">
    <h2>发布分享</h2>
    <label>分享类型（避雷 / 面经 / 提问）</label>
    <div class="row" id="tag-pick">
      <span class="pill" :class="{ active: selectedTag === 'avoid' }" @click="pickTag('avoid')">🛡 避雷 · 真实问题</span>
      <span class="pill" :class="{ active: selectedTag === 'interview' }" @click="pickTag('interview')">📝 面经 · 面试流程与题目</span>
      <span class="pill" :class="{ active: selectedTag === 'ask' }" @click="pickTag('ask')">💬 提问 · 求职疑问</span>
    </div>

    <label>公司（下拉联想，可留空）</label>
    <div style="position:relative;">
      <input
        v-model="companyInput"
        type="text"
        class="post-input"
        placeholder="输入公司关键词，至少 2 个字（如：XX科技）"
        @input="onCompanyInput"
      >
      <div v-if="companySuggest.length" class="company-suggest">
        <template v-if="companySuggest.length">
          <div
            v-for="c in companySuggest"
            :key="c.id"
            @click="pickCompany(c.id, c.name)"
          >
            {{ c.name }}<span style="color:var(--muted);margin-left:8px;">{{ c.industry || '' }}</span><span style="color:var(--accent);margin-left:4px;">{{ c.city || '' }}</span>
          </div>
        </template>
        <div style="font-size:12px;color:var(--muted);">暂无匹配公司，可直接输入公司名发布</div>
      </div>
    </div>
    <label>岗位</label>
    <input v-model="jobTitle" type="text" class="post-input" placeholder="如：后端开发">
    <label>所在城市（默认预填你关注的第一个城市）</label>
    <div class="row">
      <select v-model="province" class="wide" style="flex:1;" @change="syncCityOptions">
        <option v-for="g in cityTree" :key="g.p" :value="g.p">{{ g.p }}</option>
      </select>
      <select v-model="city" class="wide" style="flex:1;" @change="syncPostCity">
        <option v-for="c in provinceCities" :key="c" :value="c">{{ shortCity(c) }}</option>
      </select>
    </div>
    <label>标题</label>
    <input v-model="title" type="text" maxlength="120" class="post-input" placeholder="一句话说清主题（120 字内）">
    <label>正文（5000 字内，AI 审核会自动脱敏手机号/身份证）</label>
    <textarea v-model="content" maxlength="5000" rows="6" style="width:100%;box-sizing:border-box;resize:vertical;" placeholder="写清楚事实，如时间、环节、结果…"></textarea>

    <label>陈述类型（合规必选）</label>
    <div class="row">
      <span class="pill" :class="{ active: selectedClaim === 'firsthand' }" @click="pickClaim('firsthand')">亲历</span>
      <span class="pill" :class="{ active: selectedClaim === 'heard' }" @click="pickClaim('heard')">听说</span>
      <span class="pill" :class="{ active: selectedClaim === 'rumor' }" @click="pickClaim('rumor')">传闻</span>
    </div>
    <div class="chk-row" style="margin-top:12px;">
      <input v-model="agree" type="checkbox" id="f-agree">
      <label style="margin:0;color:var(--muted);">我已确认内容真实，并承诺不泄露他人隐私、不散布未经证实的信息（发布可能需经 AI 审核，高风险内容将进入人工审核）</label>
    </div>
    <div class="row" style="margin-top:14px;">
      <button :disabled="publishing" class="big" @click="publishPost">{{ publishing ? '发布中（AI 审核）…' : '发布' }}</button>
      <button class="ghost sm" @click="$emit('cancel')">取消</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { shortCity } from '@/utils/format'

const emit = defineEmits<{
  (e: 'cancel'): void
  (e: 'published', id: number): void
}>()

const userStore = useUserStore()

const selectedTag = ref('')
const selectedClaim = ref('')
const companyInput = ref('')
const companySuggest = ref<any[]>([])
const jobTitle = ref('')
const title = ref('')
const content = ref('')
const agree = ref(false)
const publishing = ref(false)
const pickedCompanyId = ref<number | null>(null)

const cityTree = ref<any[]>([])
const followCities = ref<string[]>([])
const province = ref('')
const city = ref('')
let suggestTimer = 0

const provinceCities = computed(() => {
  const g = cityTree.value.find((x) => x.p === province.value)
  return g ? g.c : []
})

function pickTag(t: string) {
  selectedTag.value = t
}
function pickClaim(c: string) {
  selectedClaim.value = c
}
function syncPostCity() {
  /* only keep current values in refs */
}
function syncCityOptions() {
  city.value = provinceCities.value[0] || ''
}
function fillCityOptions() {
  if (cityTree.value.length) {
    const g = cityTree.value[0]
    province.value = g.p
    syncCityOptions()
  }
  const names = followCities.value
  if (names.length) preselectCity(names[0])
  else syncCityOptions()
}
function preselectCity(fullName: string) {
  if (!fullName) return
  const g = cityTree.value.find((x) => (x.c || []).includes(fullName))
  if (!g) return
  province.value = g.p
  syncCityOptions()
  city.value = fullName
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
      if (Array.isArray(arr) && arr.length) followCities.value = arr.slice(0, 5)
    }
  } catch (e) {
    /* ignore */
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

function onCompanyInput() {
  window.clearTimeout(suggestTimer)
  const v = companyInput.value.trim()
  if (v.length < 2) {
    companySuggest.value = []
    return
  }
  suggestTimer = window.setTimeout(async () => {
    try {
      const list = await http.get('/companies/search?keyword=' + encodeURIComponent(v))
      companySuggest.value = list || []
    } catch (e) {
      companySuggest.value = []
    }
  }, 300)
}
function pickCompany(id: number, name: string) {
  pickedCompanyId.value = id
  companyInput.value = name
  companySuggest.value = []
}

async function publishPost() {
  if (!userStore.token) {
    ElMessage.warning('发帖需要登录')
    return
  }
  const t = title.value.trim()
  const c = content.value.trim()
  if (!selectedTag.value) { ElMessage.warning('请选择分享类型'); return }
  if (!selectedClaim.value) { ElMessage.warning('请选择陈述类型（亲历/听说/传闻）'); return }
  if (!t) { ElMessage.warning('标题不能为空'); return }
  if (t.length > 120) { ElMessage.warning('标题不能超过 120 字'); return }
  if (!c) { ElMessage.warning('正文不能为空'); return }
  if (!agree.value) { ElMessage.warning('请勾选真实性承诺后发布'); return }
  const body = {
    companyId: pickedCompanyId.value,
    companyName: companyInput.value.trim() || null,
    jobTitle: jobTitle.value.trim() || null,
    tag: selectedTag.value,
    title: t,
    content: c,
    province: province.value,
    city: city.value,
    claimType: selectedClaim.value
  }
  publishing.value = true
  try {
    const p = await http.post('/forum/posts', body)
    if (p.status === 'pending') ElMessage.success('已进入人工审核，通过后可见')
    else if (p.status === 'masked') ElMessage.success('已发布（自动脱敏敏感信息）')
    else ElMessage.success('发布成功')
    emit('published', p.id)
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    publishing.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadCityTree(), loadMyCities()])
  fillCityOptions()
})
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