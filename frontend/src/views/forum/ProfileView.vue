<template>
  <div>
    <!-- 普通用户面板：我的个人信息 + 我的简历 -->
    <template v-if="role === 'user'">
      <div class="card">
        <h2>我的个人信息</h2>
        <div style="font-size:12px;color:var(--muted);margin-bottom:12px;">完善个人资料，投递时同步展示给企业；支持上传自定义头像。</div>
        <div class="row" style="gap:10px;align-items:center;margin-bottom:10px;">
          <span class="avatar-upload" :style="avatarBoxStyle" style="width:56px;height:56px;">
            <img v-if="avatarUrl" :src="avatarUrl" alt="头像" />
            <span v-else>{{ avatarText }}</span>
          </span>
          <div>
            <button class="ghost sm" @click="openAvatarPick">📷 上传头像</button>
            <input ref="avatarFile" type="file" accept="image/*" class="hidden" style="display:none;" @change="avatarUpload" />
            <div style="font-size:11px;color:var(--muted);margin-top:4px;">支持 jpg/png/gif/webp，≤5MB</div>
          </div>
        </div>
        <div class="row">
          <el-input v-model="nick" placeholder="昵称" style="flex:1;" />
          <el-input v-model="school" placeholder="学校" style="flex:1;" />
        </div>
        <div class="row" style="margin-top:8px;">
          <el-input v-model="major" placeholder="专业" style="flex:1;" />
          <el-input v-model="phone" placeholder="联系电话" style="flex:1;" />
        </div>
        <div class="row" style="margin-top:8px;">
          <span style="flex:1;font-size:12px;color:var(--muted);">头像底色：</span>
          <el-select v-model="avatarColor" style="flex:2;">
            <el-option label="蓝" value="accent" />
            <el-option label="绿" value="green" />
            <el-option label="橙" value="orange" />
            <el-option label="紫" value="purple" />
            <el-option label="青" value="cyan" />
            <el-option label="粉" value="pink" />
          </el-select>
          <button class="sm" @click="saveProfile">保存资料</button>
        </div>
      </div>

      <!-- 我的简历 -->
      <div class="card">
        <h2>我的简历</h2>
        <div v-if="!userStore.token" class="empty">
          <span>登录后管理你的简历</span>
          <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
        </div>
        <template v-else>
          <div v-if="!resumes.length" class="empty">
            <span>还没有简历：上传一份 PDF / Word，即可使用 ✨ AI 优化 与 ✏️ 在线编辑</span>
            <div class="row" style="justify-content:center;gap:6px;margin-top:10px;">
              <button class="ghost sm" @click="openResumePick">📄 上传简历</button>
              <button class="ghost sm" @click="ElMessage.info('请先上传一份简历，再点击 ✨ AI 优化')">✨ AI 优化</button>
              <button class="ghost sm" @click="ElMessage.info('请先上传一份简历，即可在线编辑')">✏️ 在线编辑</button>
            </div>
          </div>
          <template v-else>
            <div
              v-for="r in resumes"
              :key="r.id"
              class="post-card fade-in"
              style="cursor:pointer;"
              @click="openResumeModal(r.id)"
            >
              <div class="meta">
                <span>简历 #<b>{{ r.id }}</b></span>
                <span>文件名 <b>{{ r.fileName || '-' }}</b></span>
                <span>上传 <b>{{ fmtTime(r.createdAt) }}</b></span>
              </div>
              <div class="post-foot">
                <span style="font-size:12px;color:var(--accent);">📄 点击查看 / 优化简历</span>
                <div class="row" style="gap:6px;">
                  <button class="ghost sm" style="flex:none;" @click.stop="quickOptimize(r.id)">✨ AI 优化</button>
                  <button class="ghost sm danger" style="flex:none;" @click.stop="deleteResume(r.id)">🗑 删除简历</button>
                </div>
              </div>
            </div>
          </template>
          <div style="margin-top:12px;">
            <input ref="resumeFile" type="file" accept=".pdf,.docx" style="display:none;" @change="uploadResume" />
            <button class="ghost sm" @click="openResumePick">📄 上传简历（PDF / Word）</button>
          </div>
        </template>
      </div>
    </template>

    <!-- 管理员/企业：个人中心仪表已迁移到独立视图 -->
    <div v-else class="empty">
      <span>你的角色为{{ role === 'admin' ? '系统管理员' : '企业账号' }}，个人中心数据看板已迁移到对应独立视图。</span>
    </div>

    <!-- 简历弹窗 -->
    <div v-if="modalOpen" class="modal-mask" @click.self="closeResumeModal">
      <div class="modal modal-wide" style="max-height:88vh;display:flex;flex-direction:column;">
        <div class="detail-head" style="margin-bottom:12px;">
          <span class="back-link" @click="closeResumeModal">← 返回</span>
          <h3 style="margin:0;">{{ curTitle }}</h3>
          <span style="font-size:12px;color:var(--ok);">{{ curCorrected ? '（已校正）' : '' }}</span>
          <div class="row" style="gap:6px;">
            <button class="ghost sm" style="flex:none;" @click="toggleResumeEdit">✏️ 在线编辑</button>
            <button class="ghost sm" style="flex:none;" :disabled="optRunning" @click="runOptimize">✨ AI 优化</button>
          </div>
        </div>
        <!-- 原文只读区 -->
        <div
          v-if="bodyHtml"
          ref="resumeBodyEl"
          class="detail-content"
          style="flex:1;overflow:auto;background:var(--panel);border:1px solid var(--line);border-radius:10px;padding:16px;white-space:pre-wrap;font-size:13px;line-height:1.9;"
          v-html="bodyHtml"
        ></div>
        <div
          v-else
          class="detail-content"
          style="flex:1;display:flex;align-items:center;justify-content:center;background:var(--panel);border:1px solid var(--line);border-radius:10px;padding:16px;font-size:13px;color:var(--muted);"
        >（暂无内容）</div>
        <!-- 在线编辑区 -->
        <div v-if="editOpen" style="margin-top:12px;border-top:1px solid var(--line);padding-top:12px;">
          <div style="font-size:12px;color:var(--muted);margin-bottom:6px;">✏️ 校正原始文本（保存后可用于重新抽取与优化）</div>
          <el-input v-model="editText" type="textarea" :rows="8" placeholder="" />
          <div class="row" style="justify-content:flex-end;gap:8px;margin-top:8px;">
            <button class="ghost sm" style="flex:none;" @click="editOpen = false">取消</button>
            <button class="sm" style="flex:none;" :disabled="savingEdit" @click="saveResumeEdit">{{ savingEdit ? '保存中…' : '💾 保存修改' }}</button>
          </div>
        </div>
        <!-- AI 优化区 -->
        <div v-if="optOpen" style="margin-top:12px;border-top:1px solid var(--line);padding-top:12px;max-height:42vh;overflow:auto;">
          <div class="detail-head" style="margin-bottom:8px;">
            <span style="font-size:13px;font-weight:700;">🤖 AI 优化建议</span>
            <span style="font-size:12px;color:var(--muted);">{{ optStatus }}</span>
          </div>
          <div style="display:grid;gap:8px;">
            <div v-if="!suggestions.length" class="empty" style="padding:16px 0;">
              <span>{{ optRunning ? '准备中…' : '暂无建议' }}</span>
            </div>
            <div
              v-for="(s, i) in suggestions"
              :key="s.id"
              class="issue-item fade-in"
              :data-orig="s.type === 'rewrite' ? s.originalText : ''"
              @mouseenter="sugHover(s)"
              @mouseleave="sugLeave"
            >
              <span v-if="s.status === 'accepted'" style="color:var(--accent);font-size:11px;">✅ 已采纳</span>
              <span v-else-if="s.status === 'rejected'" style="color:var(--muted);font-size:11px;">❌ 已拒绝</span>
              <span v-else-if="s.status === 'edited'" style="color:var(--warn);font-size:11px;">✏️ 已修改</span>
              <span v-else style="color:#d97706;font-size:11px;">⏳ 待确认</span>
              <div style="margin-top:4px;">
                <template v-if="s.type === 'dropped'">
                  <div style="font-size:11px;color:var(--warn);margin-bottom:4px;">⛔ 拦截无依据改写（幻觉校验不通过）</div>
                  <div style="color:var(--muted);"><s>{{ s.original }}</s></div>
                  <div style="font-size:11px;color:var(--warn);margin-top:4px;">细节：{{ String((s.assertions || []).join('、')) }}</div>
                </template>
                <template v-else-if="s.type === 'rewrite'">
                  <div style="color:var(--muted);font-size:12px;">
                    <span class="diff-label">原文</span><span v-html="diffOrigHtml(s)"></span>
                  </div>
                  <div style="margin-top:4px;font-size:12px;">
                    <span class="diff-label add">优化</span><span v-html="diffSuggHtml(s)"></span>
                  </div>
                  <div v-if="diffNoChange(s) && s.status === 'pending'" style="font-size:11px;color:var(--warn);margin-top:4px;">⚠️ 无实质改动</div>
                  <div v-else-if="s.reason" style="font-size:11px;color:var(--muted);margin-top:4px;">💡 {{ s.reason }}</div>
                </template>
                <template v-else>
                  <div style="font-size:11px;color:var(--warn);">🔍 补充建议（缺少 {{ s.missingField || '' }}）</div>
                  <div style="margin-top:4px;">✨ {{ s.hint || s.suggestedText }}</div>
                </template>
              </div>
              <div
                v-if="s.status === 'pending'"
                class="row"
                style="margin-top:6px;gap:6px;justify-content:flex-start;"
              >
                <button v-if="s.type === 'rewrite'" class="ghost sm" style="flex:none;" @click.stop="editSug(s.id)">✏️ 修改</button>
                <button class="ghost sm danger" style="flex:none;" @click.stop="disposeSug(s.id, 'rejected')">拒绝</button>
                <button class="sm" style="flex:none;" @click.stop="disposeSug(s.id, 'accepted')">采纳</button>
              </div>
              <div v-if="optLive" style="font-size:11px;color:var(--muted);margin-top:6px;">⏳ 已生成，待确认…</div>
            </div>
            <div v-if="optRunning" class="issue-item">
              <span>⏳ 正在生成优化建议…</span>
            </div>
          </div>
          <div class="row" style="justify-content:flex-end;gap:8px;margin-top:10px;">
            <button class="ghost sm" style="flex:none;" :disabled="optRunning" @click="runOptimize">↻ 重新优化</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http, { api } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, esc, diffHtml } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const role = computed(() => userStore.role)

/** 个人信息 */
const nick = ref('')
const school = ref('')
const major = ref('')
const phone = ref('')
const avatarColor = ref('accent')
const avatarUrl = ref('')
const avatarText = ref('我')
const avatarFile = ref<HTMLInputElement | null>(null)
const resumeFile = ref<HTMLInputElement | null>(null)

const avatarBoxStyle = computed(() => {
  if (avatarUrl.value) return { background: 'none' }
  const c = avatarColor.value || 'accent'
  if (['accent', 'green', 'orange', 'purple', 'cyan', 'pink'].includes(c)) {
    return { background: `linear-gradient(135deg, var(--${c}), var(--${c === 'accent' ? 'accent2' : c}))` }
  }
  return { background: 'linear-gradient(135deg, var(--accent), var(--accent2))' }
})

function openAvatarPick() {
  avatarFile.value?.click()
}
function openResumePick() {
  resumeFile.value?.click()
}

async function loadProfile() {
  try {
    const u: any = await http.get('/market/profile')
    nick.value = u.nickname || ''
    school.value = u.school || ''
    major.value = u.major || ''
    phone.value = u.phone || ''
    avatarColor.value = u.avatarColor || 'accent'
    avatarUrl.value = u.avatarUrl || ''
    avatarText.value = (u.nickname || u.email || '我').trim().charAt(0).toUpperCase()
  } catch (e) {
    /* ignore */
  }
}
async function avatarUpload(evt: Event) {
  const input = evt.target as HTMLInputElement
  const file = input.files && input.files[0]
  input.value = ''
  if (!file) return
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
    const form = new FormData()
    form.append('file', file)
    const u: any = await api('/market/avatar', { method: 'POST', body: form })
    avatarUrl.value = u.avatarUrl || ''
    avatarColor.value = u.avatarColor || 'accent'
    avatarText.value = (u.nickname || u.email || '我').trim().charAt(0).toUpperCase()
    userStore.user = u
    ElMessage.success('头像已上传')
  } catch (e: any) {
    ElMessage.error('头像上传失败：' + e.message)
  }
}
async function saveProfile() {
  if (!userStore.token) {
    ElMessage.warning('登录后保存求职资料')
    return
  }
  const body = {
    nickname: nick.value.trim(),
    school: school.value.trim(),
    major: major.value.trim(),
    phone: phone.value.trim(),
    avatarColor: avatarColor.value
  }
  try {
    const u: any = await http.post('/market/profile', body)
    avatarUrl.value = u.avatarUrl || ''
    avatarColor.value = u.avatarColor || 'accent'
    avatarText.value = (u.nickname || u.email || '我').trim().charAt(0).toUpperCase()
    userStore.user = u
    ElMessage.success('求职资料已保存')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

/** 简历列表 */
const resumes = ref<any[]>([])
let meResumes: any[] = []

async function loadResumes() {
  if (!userStore.token) return
  try {
    const list: any = await http.get('/resumes')
    meResumes = list
    resumes.value = list
  } catch (e) {
    resumes.value = []
    ElMessage.error('简历列表加载失败')
  }
}
async function uploadResume(evt: Event) {
  const input = evt.target as HTMLInputElement
  const file = input.files && input.files[0]
  input.value = ''
  if (!file) return
  const lower = file.name.toLowerCase()
  if (!/\.(pdf|docx)$/.test(lower)) {
    ElMessage.warning('仅支持 PDF / Word 文件')
    return
  }
  if (!userStore.token) {
    ElMessage.warning('请先登录后再上传简历')
    return
  }
  try {
    await api('/resumes/upload', { method: 'POST', body: fileToForm(file) })
    ElMessage.success('上传成功：' + file.name + '（已解析，可进入面试页使用）')
    await Promise.all([loadResumes(), loadProfile()])
  } catch (e: any) {
    ElMessage.error('上传失败：' + e.message)
  }
}
function fileToForm(file: File) {
  const fd = new FormData()
  fd.append('file', file)
  return fd
}
async function deleteResume(id: number) {
  const ok = await ElMessageBoxConfirm('确定删除这份简历？删除后不可恢复。')
  if (!ok) return
  try {
    await http.delete('/resumes/' + id)
    ElMessage.success('简历已删除')
    await loadResumes()
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}
async function ElMessageBoxConfirm(msg: string): Promise<boolean> {
  try {
    await ElMessageBox.confirm(msg, '提示', { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' })
    return true
  } catch (e) {
    return false
  }
}

/** 简历弹窗 */
const modalOpen = ref(false)
const curResumeId = ref<number | null>(null)
const curTitle = ref('简历内容')
const curCorrected = ref(false)
const bodyHtml = ref('')
const editOpen = ref(false)
const editText = ref('')
const savingEdit = ref(false)
const suggestions = ref<any[]>([])
const optOpen = ref(false)
const optStatus = ref('')
const optRunning = ref(false)
const optLive = ref(false)
let optAbort: AbortController | null = null
const resumeBodyEl = ref<HTMLElement | null>(null)
let prevBodyScroll: number | null = null

/** 空白折叠：返回规范化文本 + 每个规范化字符对应的原文下标（-1 表示由折叠补出的空格） */
function collapseWhitespace(raw: string) {
  let s = ''
  const map: number[] = []
  for (let i = 0; i < raw.length; i++) {
    const c = raw[i]
    if (/\s/.test(c)) {
      if (s.length && s[s.length - 1] !== ' ') {
        s += ' '
        map.push(-1)
      }
    } else {
      s += c
      map.push(i)
    }
  }
  return { s, map }
}

/** 宽松折叠：忽略空白、换行、列表符号与常见标点，返回规范化串 + 每个字符对应的原文下标。
 *  用于建议原文与简历正文因换行/分号/项目符号不同（如多行要点合并成一条建议）时的定位。 */
function looseFold(raw: string) {
  let s = ''
  const map: number[] = []
  for (let i = 0; i < raw.length; i++) {
    const c = raw[i]
    if (/[\s，,。.；;、：:！!？?\-—–·「」『』（）()【】\[\]“”"'‘’]/.test(c)) continue
    s += c
    map.push(i)
  }
  return { s, map }
}

/** 在简历原文中定位高亮片段，返回 [起始下标, 结束下标)，定位失败返回 null */
function locateRange(raw: string, hl?: string): [number, number] | null {
  const text = String(raw || '')
  const h = String(hl || '').trim()
  if (!text || !h) return null
  // 1) 空白折叠后精确匹配
  const { s, map } = collapseWhitespace(text)
  const hs = collapseWhitespace(h).s
  const idx = s.indexOf(hs)
  if (idx >= 0) {
    const last = idx + hs.length - 1
    let start = idx
    while (start <= last && map[start] < 0) start++
    let end = last
    while (end >= start && map[end] < 0) end--
    if (start <= end) return [map[start], map[end] + 1]
  }
  // 2) 宽松匹配：忽略空白/列表符号/标点差异
  const lr = looseFold(text)
  const lh = looseFold(h).s
  if (lh.length >= 2) {
    const li = lr.s.indexOf(lh)
    if (li >= 0) {
      return [lr.map[li], lr.map[li + lh.length - 1] + 1]
    }
    // 3) 退化：取可命中的最长前缀（至少 8 字），尽量高亮已对应的前半段
    const maxProbe = Math.min(lh.length, 40)
    for (let len = maxProbe; len >= 8; len--) {
      const p = lh.slice(0, len)
      const k = lr.s.indexOf(p)
      if (k >= 0) return [lr.map[k], lr.map[k + len - 1] + 1]
    }
  }
  return null
}

function hlToHtml(raw: string, hl?: string): string {
  const text = String(raw || '')
  const range = locateRange(text, hl)
  if (!range) return esc(text)
  const [rawIdx, endIdx] = range
  return (
    esc(text.slice(0, rawIdx)) +
    '<mark class="resume-hl">' + esc(text.slice(rawIdx, endIdx)) + '</mark>' +
    esc(text.slice(endIdx))
  )
}

/** 为建议挑选可在当前正文中定位的高亮文本：
 *  优先原建议原文；若原文已被采纳/修改替换，则退回到修改后/建议文本（当前正文中对应片段） */
function pickHlText(raw: string, s: any): string {
  if (!raw || s.type !== 'rewrite') return ''
  const cands: string[] = []
  if (s.originalText) cands.push(s.originalText)
  if (s.editedText) cands.push(s.editedText)
  if (s.suggestedText) cands.push(s.suggestedText)
  for (const c of cands) {
    if (locateRange(raw, c)) return c
  }
  return cands[0] || ''
}

function renderResumeText(r: any, hlText?: string) {
  const warn = r.parseWarning
    ? '<div style="font-size:12px;color:var(--warn);margin-bottom:10px;">⚠ ' + esc(r.parseWarning) + '</div>'
    : ''
  bodyHtml.value = warn + hlToHtml(r.rawText, hlText)
}

function openResumeModal(id: number) {
  const r = meResumes.find((x) => x.id === id)
  if (!r) {
    ElMessage.warning('未找到该简历')
    return
  }
  curResumeId.value = id
  curTitle.value = r.fileName || '简历 #' + r.id
  curCorrected.value = r.corrected === 1
  optOpen.value = false
  editOpen.value = false
  hlActiveId.value = null
  prevBodyScroll = null
  renderResumeText(r)
  modalOpen.value = true
  refreshSuggestions(id)
}
function closeResumeModal() {
  modalOpen.value = false
  hlActiveId.value = null
  prevBodyScroll = null
  if (optAbort) {
    optAbort.abort()
    optAbort = null
  }
}
function toggleResumeEdit() {
  const r = meResumes.find((x) => x.id === curResumeId.value)
  if (!r) return
  if (!editOpen.value) {
    editText.value = r.rawText || ''
    editOpen.value = true
  } else {
    editOpen.value = false
  }
}
async function saveResumeEdit() {
  const txt = editText.value.trim()
  if (!txt) {
    ElMessage.warning('校正文本不能为空')
    return
  }
  savingEdit.value = true
  try {
    await http.put('/resumes/' + curResumeId.value + '/text', { rawText: txt })
    const r = meResumes.find((x) => x.id === curResumeId.value)
    if (r) {
      r.rawText = txt
      r.corrected = 1
    }
    renderResumeText(r)
    curCorrected.value = true
    editOpen.value = false
    ElMessage.success('校正文本已保存')
  } catch (e: any) {
    ElMessage.error('保存失败：' + e.message)
  } finally {
    savingEdit.value = false
  }
}
function quickOptimize(id: number) {
  openResumeModal(id)
  setTimeout(() => {
    if (curResumeId.value === id) runOptimize()
  }, 100)
}

/** AI 优化：SSE 流式 */
async function runOptimize() {
  const id = curResumeId.value
  if (!id) {
    ElMessage.warning('请先打开一份简历')
    return
  }
  if (optAbort) {
    optAbort.abort()
    optAbort = null
  }
  optOpen.value = true
  suggestions.value = []
  optLive.value = false
  optRunning.value = true
  optStatus.value = '① 提取简历经历（LLM-1）…'
  try {
    await api('/resumes/' + id + '/extract', { method: 'POST' })
    optStatus.value = '② DeepSeek 正在生成逐条优化建议（LLM-2）…'
    optAbort = new AbortController()
    await consumeSse(id)
    optStatus.value = '✅ 优化完成，请逐条确认'
  } catch (e: any) {
    if (e && e.name === 'AbortError') {
      optStatus.value = '已取消'
    } else {
      optStatus.value = '优化失败：' + e.message
    }
  } finally {
    optRunning.value = false
    optAbort = null
  }
}
async function consumeSse(id: number) {
  const token = sessionStorage.getItem('ai_token') || ''
  const resp = await fetch('/api/resumes/' + id + '/optimize', {
    method: 'POST',
    headers: token ? { Authorization: 'Bearer ' + token } : {},
    signal: optAbort?.signal
  })
  if (!resp.ok || !resp.body) {
    let msg = resp.statusText
    try {
      const j: any = await resp.json()
      if (j && j.message) msg = j.message
    } catch (e) {
      /* ignore */
    }
    throw new Error(msg)
  }
  const reader = resp.body.getReader()
  const dec = new TextDecoder('utf-8')
  let buf = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buf += dec.decode(value, { stream: true })
    let idx
    while ((idx = buf.indexOf('\n\n')) >= 0) {
      const block = buf.slice(0, idx)
      buf = buf.slice(idx + 2)
      handleSseBlock(block)
    }
  }
}
function handleSseBlock(block: string) {
  let evName = 'message'
  const dataLines: string[] = []
  block.split('\n').forEach((line) => {
    if (line.startsWith('event:')) evName = line.slice(6).trim()
    else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
  })
  if (!dataLines.length) return
  let data: any
  try {
    data = JSON.parse(dataLines.join('\n'))
  } catch (e) {
    return
  }
  if (evName === 'suggestion') renderLiveSuggestion(data)
  else if (evName === 'dropped') renderLiveDropped(data)
  else if (evName === 'done') {
    if (curResumeId.value) refreshSuggestions(curResumeId.value)
  } else if (evName === 'error' && data && data.message) {
    suggestions.value.push({ type: 'badge', text: '⚠️ ' + (data.message || '') })
  }
}
function renderLiveSuggestion(d: any) {
  suggestions.value.push({
    id: 'live-' + Date.now() + '-' + Math.random(),
    type: d.type,
    originalText: d.original,
    suggestedText: d.suggested,
    reason: d.reason,
    missingField: d.missingField,
    status: 'pending',
    live: true
  })
  optLive.value = true
}
function renderLiveDropped(d: any) {
  suggestions.value.push({ id: 'dropped-' + Date.now() + '-' + Math.random(), type: 'dropped', original: d.original, assertions: d.assertions || [], status: 'dropped' })
}

/** 建议列表 */
async function refreshSuggestions(id: number) {
  if (!id) return
  try {
    const list: any[] = await api('/resumes/' + id + '/suggestions')
    renderSuggestions(list)
  } catch (e) {
    /* 打开弹窗时不打扰 */
  }
}
function renderSuggestions(list: any[]) {
  if (!list.length) {
    optStatus.value = '还没有优化建议，点击「✨ AI 优化」开始'
    suggestions.value = []
    return
  }
  const accepted = list.filter((s) => s.status === 'accepted').length
  optStatus.value = `共 ${list.length} 条 · 已采纳 ${accepted}`
  suggestions.value = list
}

/** diff 渲染辅助 */
function diffOrigHtml(s: any): string {
  return diffHtml(s.originalText, s.suggestedText).origHtml || esc(s.originalText)
}
function diffSuggHtml(s: any): string {
  return diffHtml(s.originalText, s.suggestedText).suggHtml || esc(s.suggestedText)
}
function diffNoChange(s: any): boolean {
  return diffHtml(s.originalText, s.suggestedText).noChange
}

/** 悬浮高亮：在正文中定位对应片段；等 DOM 更新后再滚动到高亮处（否则取不到 <mark>） */
const hlActiveId = ref<string | null>(null)
async function sugHover(s: any) {
  if (!s || s.type !== 'rewrite') return
  const key = String(s.id)
  if (hlActiveId.value === key) return
  const r = meResumes.find((x) => x.id === curResumeId.value)
  const body = resumeBodyEl.value
  if (!r || !body) return
  if (hlActiveId.value == null && prevBodyScroll == null) prevBodyScroll = body.scrollTop
  hlActiveId.value = key
  const hl = pickHlText(r.rawText || '', s)
  if (!hl) return
  renderResumeText(r, hl)
  await nextTick()
  if (hlActiveId.value !== key) return
  const bodyEl = resumeBodyEl.value
  const mk = bodyEl?.querySelector('.resume-hl') as HTMLElement | null
  if (bodyEl && mk && mk.isConnected) {
    const br = bodyEl.getBoundingClientRect()
    const mr = mk.getBoundingClientRect()
    if (mr.height > 0) {
      bodyEl.scrollTop += (mr.top + mr.height / 2) - (br.top + br.height / 2)
    }
  }
}
async function sugLeave() {
  if (hlActiveId.value == null) return
  hlActiveId.value = null
  const r = meResumes.find((x) => x.id === curResumeId.value)
  if (r) renderResumeText(r)
  await nextTick()
  // 已直接切到另一条建议：保留进入时的基准滚动位置，交由新的悬浮态继续使用
  if (hlActiveId.value != null) return
  const target = prevBodyScroll
  prevBodyScroll = null
  if (target != null && resumeBodyEl.value) resumeBodyEl.value.scrollTop = target
}

/** 采纳 / 拒绝 / 编辑建议 */
async function disposeSug(id: number, status: string) {
  try {
    const r = meResumes.find((x) => x.id === curResumeId.value)
    if (status === 'accepted') {
      const list: any[] = await api('/resumes/' + curResumeId.value + '/suggestions')
      const sg = list.find((s) => s.id === id)
      if (sg && r && r.rawText) {
        if (sg.type === 'rewrite' && sg.originalText && r.rawText.includes(sg.originalText)) {
          const applied = r.rawText.replace(sg.originalText, sg.suggestedText)
          await http.put('/resumes/' + curResumeId.value + '/text', { rawText: applied })
          r.rawText = applied
          r.corrected = 1
          renderResumeText(r)
          curCorrected.value = true
        } else if (sg.type === 'missing' && (sg.suggestedText || sg.reason)) {
          const note = '【补充建议】' + (sg.reason ? sg.reason + '：' : '') + (sg.suggestedText || '')
          const applied = r.rawText.trimEnd() + '\n' + note + '\n'
          await http.put('/resumes/' + curResumeId.value + '/text', { rawText: applied })
          r.rawText = applied
          r.corrected = 1
          renderResumeText(r)
          curCorrected.value = true
        }
      }
    }
    await http.patch('/resumes/suggestions/' + id, { status })
    ElMessage.success(status === 'accepted' ? '✅ 已采纳建议并写入简历' : '🚫 已拒绝建议')
    if (curResumeId.value) refreshSuggestions(curResumeId.value)
  } catch (e: any) {
    ElMessage.error('操作失败：' + (e.message || e))
  }
}
async function editSug(id: number) {
  try {
    const list: any[] = await api('/resumes/' + curResumeId.value + '/suggestions')
    const sg = list.find((s) => s.id === id)
    if (!sg) return
    const edited = window.prompt(
      '为「采纳后保留的手写内容」：\n\n请粘贴你修改后的文本（留空 = 拒绝）',
      sg.suggestedText || sg.originalText || ''
    )
    if (edited === null) return
    if (!edited.trim()) {
      disposeSug(id, 'rejected')
      return
    }
    await api('/resumes/suggestions/' + id, {
      method: 'PATCH',
      body: JSON.stringify({ status: 'edited', editedText: edited })
    })
    const r = meResumes.find((x) => x.id === curResumeId.value)
    if (r && sg.type === 'rewrite' && sg.originalText && r.rawText && r.rawText.includes(sg.originalText)) {
      const applied = r.rawText.replace(sg.originalText, edited)
      await http.put('/resumes/' + curResumeId.value + '/text', { rawText: applied })
      r.rawText = applied
      r.corrected = 1
      renderResumeText(r)
      curCorrected.value = true
    }
    ElMessage.success('✅ 已保存修改')
    if (curResumeId.value) refreshSuggestions(curResumeId.value)
  } catch (e: any) {
    ElMessage.error('操作失败：' + (e.message || e))
  }
}

/** watch role 变化 */
watch(
  () => userStore.token,
  (v) => {
    if (v) {
      loadProfile()
      loadResumes()
    }
  },
  { immediate: true }
)
onMounted(() => {
  if (userStore.token) {
    loadProfile()
    loadResumes()
  }
})

defineExpose({ refresh: () => { if (userStore.token) { loadProfile(); loadResumes() } } })
</script>