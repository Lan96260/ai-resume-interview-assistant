<template>
  <div class="card">
    <h2>面试记录</h2>
    <div style="font-size:12px;color:var(--muted);margin-bottom:10px;">你在模拟面试中完成的所有面试场次，点击可查看详情。</div>
    <div v-if="!userStore.token" class="empty">
      <span>登录后查看面试记录</span>
      <button class="ghost sm" @click="$router.push('/login')">立即登录</button>
    </div>
    <template v-else>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else-if="!sessions.length" class="empty">
        <span>还没有面试记录</span>
        <button class="ghost sm" @click="$router.push('/rooms/demo')">去模拟面试 →</button>
      </div>
      <div v-else style="display:grid;gap:10px;">
        <div
          v-for="s in sessions"
          :key="s.id"
          class="post-card fade-in"
          style="cursor:pointer;"
          @click="openDetail(s.id)"
        >
          <div class="meta">
            <span>会话 #<b>{{ s.id }}</b></span>
            <span>模式 <b>{{ s.mode === 'voice' ? '语音' : '文字' }}</b></span>
            <span>状态 <b :style="{ color: s.status === 'finished' ? 'var(--ok)' : 'var(--warn)' }">{{ s.status === 'finished' ? '已结束' : '进行中' }}</b></span>
            <span>总分 <b>{{ s.totalScore != null ? s.totalScore : '-' }}</b></span>
            <span>开始 <b>{{ fmtTime(s.startedAt) }}</b></span>
          </div>
          <div class="post-foot">
            <span style="font-size:11px;color:var(--muted);"></span>
            <span style="font-size:12px;color:var(--accent);">查看会话详情 →</span>
          </div>
        </div>
      </div>
    </template>

    <!-- 会话详情弹窗 -->
    <div v-if="detailOpen" class="modal-mask" @click.self="closeDetail">
      <div class="modal modal-wide" style="max-height:88vh;overflow:auto;">
        <div v-html="detailHtml" class="detail-content" style="font-size:14px;line-height:1.9;white-space:normal;"></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { fmtTime, esc } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()

const sessions = ref<any[]>([])
const loading = ref(false)
const detailOpen = ref(false)
const detailHtml = ref('')

async function loadSessions() {
  if (!userStore.token) return
  loading.value = true
  try {
    const list: any = await http.get('/interviews')
    sessions.value = list || []
  } catch (e) {
    sessions.value = []
    ElMessage.error('面试记录加载失败')
  } finally {
    loading.value = false
  }
}

function closeDetail() {
  detailOpen.value = false
}

const DIM_CN: Record<string, string> = {
  relevance: '岗位相关性',
  structure: '结构逻辑',
  evidence: '成果量化',
  clarity: '表达清晰',
  reflection: '深度与反思'
}
function scoreTags(sJson: string): string {
  try {
    const j = JSON.parse(sJson || '{}')
    if (!j || typeof j !== 'object') return ''
    const tags: string[] = []
    if (j.total != null) tags.push(`<span class="st-tag" style="background:rgba(251,146,60,.12);color:var(--warn);">总分 ${esc(String(j.total))} 分</span>`)
    Object.entries(j.scores || {}).forEach(([dim, v]: [string, any]) => {
      const sc = v && typeof v === 'object' ? v.score : v
      tags.push(`<span class="st-tag" style="background:var(--panel2);color:var(--muted);">${esc(DIM_CN[dim] || dim)}${sc != null ? ' ' + esc(String(sc)) + ' 分' : ''}</span>`)
    })
    if (!j.scores && !j.total) {
      Object.keys(j)
        .filter((k) => !['questionId', 'question_id', 'scoreStd', 'lowConfidence', 'comment'].includes(k))
        .forEach((k) => tags.push(`<span class="st-tag" style="background:var(--panel2);color:var(--muted);">${esc(DIM_CN[k] || k)} ${esc(String(j[k]))} 分</span>`))
    }
    if (j.comment) tags.push(`<span class="st-tag" style="background:var(--panel2);color:var(--muted);">评语：${esc(j.comment)}</span>`)
    if (j.lowConfidence) tags.push(`<span class="st-tag" style="background:rgba(251,146,60,.12);color:var(--warn);">置信度低</span>`)
    return tags.join('')
  } catch (e) {
    return ''
  }
}

async function openDetail(id: number) {
  if (!userStore.token) {
    ElMessage.warning('请先登录后查看面试详情')
    return
  }
  detailOpen.value = true
  detailHtml.value = '<div style="color:var(--muted);padding:18px;">加载详情…</div>'
  try {
    const d: any = await http.get('/interviews/' + id)
    const s = d.session || {}
    const items = d.items || []
    const qHtml = items.length
      ? items
          .map((it: any) => {
            const q = it.question || {}
            const a = it.answer
            const answerText = a && a.asrText ? esc(a.asrText) : '<span style="color:var(--muted);">未作答</span>'
            let qTotal: number | null = null
            if (a && a.scoreJson) {
              try {
                qTotal = JSON.parse(a.scoreJson).total
              } catch (e) {
                /* ignore */
              }
            }
            const followup = q.isFollowup ? ' <span class="st-tag" style="background:rgba(251,146,60,.12);color:var(--warn);">追问</span>' : ''
            return `<div class="card" style="margin-top:10px;padding:12px;">
        <div class="row" style="gap:6px;flex-wrap:wrap;align-items:center;">
          <span style="font-weight:700;font-size:13px;">Q${q.seq != null ? q.seq : '?'}. ${esc(DIM_CN[q.dimension] || q.dimension || '综合')}</span>
          ${followup}
          ${a && qTotal != null ? `<span class="st-tag" style="background:rgba(16,163,127,.12);color:var(--ok);">本题得分 ${esc(String(qTotal))} 分</span>` : ''}
        </div>
        <div style="font-size:13px;line-height:1.8;margin-top:6px;">${esc(q.content || '')}</div>
        <div style="font-size:13px;line-height:1.8;margin-top:8px;padding:8px 10px;background:var(--panel);border-radius:8px;"><span style="color:var(--muted);font-size:12px;">我的回答：</span><br>${answerText}</div>
        ${a && a.scoreJson ? `<div class="row" style="gap:6px;flex-wrap:wrap;margin-top:8px;">${scoreTags(a.scoreJson)}</div>` : ''}
      </div>`
          })
          .join('')
      : '<div class="empty"><span>该会话暂无问答记录</span></div>'
    detailHtml.value = `
      <div class="detail-head" style="margin-bottom:10px;">
        <div class="row" style="gap:8px;flex-wrap:wrap;">
          <span class="st-tag" style="background:rgba(16,163,127,.12);color:var(--ok);">会话 #${s.id}</span>
          <span class="st-tag" style="background:var(--panel2);color:var(--muted);">${s.mode === 'voice' ? '🎤 语音' : '💬 文字'}</span>
          <span class="st-tag" style="background:var(--panel2);color:var(--muted);">${s.status === 'finished' ? '✅ 已结束' : '⏳ 进行中'}</span>
          <span class="st-tag" style="background:rgba(251,146,60,.12);color:var(--warn);">总分 ${s.totalScore != null ? esc(String(s.totalScore)) : '-'}</span>
        </div>
        <div style="font-size:12px;color:var(--muted);margin-top:6px;">🕐 ${fmtTime(s.startedAt)}${s.finishedAt ? ' → ' + fmtTime(s.finishedAt) : ''} · 共 ${items.length} 题</div>
      </div>
      ${qHtml}`
    detailOpen.value = true
  } catch (e: any) {
    detailHtml.value = `<div class="empty"><span>详情加载失败：${esc(e.message)}</span></div>`
  }
}

onMounted(() => {
  if (userStore.token) loadSessions()
})

defineExpose({ refresh: () => { if (userStore.token) loadSessions() } })
</script>