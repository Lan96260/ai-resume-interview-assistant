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
    <label class="agree-card" :class="{ 'is-checked': agree }" for="f-agree">
      <span class="agree-check-wrap">
        <input id="f-agree" v-model="agree" type="checkbox" class="agree-input">
        <span class="agree-check" aria-hidden="true">
          <svg viewBox="0 0 16 16" width="12" height="12">
            <path d="M3.2 8.4l3.1 3.1 6.5-7" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </span>
      </span>
      <span class="agree-text">
        <span class="agree-main">我已确认内容真实，并承诺不泄露他人隐私、不散布未经证实的信息</span>
        <span class="agree-sub">（发布可能需经 AI 审核，高风险内容将进入人工审核）</span>
      </span>
    </label>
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

/* 真实性承诺勾选框：整卡可点击 + 自绘对勾动效 */
.agree-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin: 14px 0 0;
  padding: 11px 14px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--panel2);
  cursor: pointer;
  user-select: none;
  transition: border-color 0.18s ease, background 0.18s ease, box-shadow 0.18s ease;
}
.agree-card:hover {
  border-color: var(--accent);
}
.agree-card.is-checked {
  border-color: var(--accent);
  background: color-mix(in srgb, var(--accent) 8%, var(--panel));
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 14%, transparent);
}
.agree-check-wrap {
  position: relative;
  width: 18px;
  height: 18px;
  flex: none;
  margin-top: 1px;
}
.agree-input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  opacity: 0;
  cursor: pointer;
  z-index: 1;
}
.agree-check {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1.5px solid color-mix(in srgb, var(--muted) 50%, transparent);
  border-radius: 5px;
  background: var(--panel);
  color: #fff;
  transition: background 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease, transform 0.15s ease;
}
.agree-check svg {
  opacity: 0;
  transform: scale(0.4);
  transition: opacity 0.15s ease, transform 0.18s cubic-bezier(0.34, 1.56, 0.64, 1);
}
.agree-input:checked + .agree-check {
  background: linear-gradient(135deg, var(--accent), var(--accent2));
  border-color: transparent;
  box-shadow: 0 2px 6px rgba(47, 124, 246, 0.32);
}
.agree-input:checked + .agree-check svg {
  opacity: 1;
  transform: scale(1);
}
.agree-input:focus-visible + .agree-check {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.agree-card:active .agree-check {
  transform: scale(0.92);
}
.agree-text {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.agree-main {
  font-size: 13px;
  font-weight: 500;
  line-height: 1.55;
  color: var(--text);
}
.agree-sub {
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--muted);
}
</style>