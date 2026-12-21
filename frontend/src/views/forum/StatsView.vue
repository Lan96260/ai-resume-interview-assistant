<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">AI 调用成本看板</h2>
        <span style="font-size:11px;color:var(--muted);">{{ updatedText }}</span>
      </div>
      <div class="kpis">
        <div class="kpi"><div class="n">{{ stats.totalCalls || 0 }}</div><div class="l">总调用次数</div></div>
        <div class="kpi"><div class="n">{{ stats.totalSuccess || 0 }}</div><div class="l">成功次数</div></div>
        <div class="kpi"><div class="n" style="color:var(--ok);">{{ stats.successRate || '0.00%' }}</div><div class="l">成功率</div></div>
        <div class="kpi"><div class="n" style="color:var(--warn);">¥ {{ fmtMoney(stats.totalAmountYuan) }}</div><div class="l">累计估算金额（官方刊例价）</div></div>
        <div class="kpi" style="cursor:default;">
          <div class="n" :style="{ color: balDeep && balTotalNum !== '' ? 'var(--ok)' : 'var(--muted)' }">
            {{ balDeep && balTotalNum !== '' ? '¥ ' + balTotalNum : '未配置' }}
          </div>
          <div class="l">DeepSeek 账号余额<template v-if="!balDeep">（未配置 API Key）</template></div>
        </div>
      </div>
      <div style="margin-top:12px;">
        <div style="display:flex;align-items:center;gap:10px;">
          <h3 style="margin:0;font-size:14px;">模型成本构成</h3>
          <span style="font-size:11px;color:var(--muted);margin-left:auto;">共 {{ byModel.length }} 个模型 · 金额均按阿里云百炼官方刊例价由实际用量计算</span>
        </div>
        <div style="font-size:12px;color:var(--muted);margin-top:4px;">按各模型累计估算金额占比排列，色点与下方趋势图颜色一一对应。</div>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <template v-else>
        <div class="stats-models" v-if="modelCards.length || summaryCards.length">
          <div v-for="mc in modelCards" :key="mc.model" class="stat-card">
            <div class="sc-top">
              <span class="sc-ico" :style="{ color: mc.color }">{{ mc.icon }}</span>
              <span class="sc-name" :title="mc.model">{{ mc.model }}</span>
              <span class="sc-pct" :style="{ color: mc.color }">{{ mc.percent.toFixed(1) }}%</span>
            </div>
            <div class="sc-main">
              <div class="sc-amt">¥ {{ fmtMoney(mc.amountYuan) }}</div>
              <div class="sc-meta">{{ mc.calls }} 次调用 · 成功 {{ mc.success }}</div>
            </div>
            <div class="sc-bar"><i :style="{ width: Math.max(2, Math.min(100, mc.pctBar)) + '%', background: mc.color }"></i></div>
            <div class="sc-foot">
              <span>成功率 {{ mc.rate }}</span>
              <span>↓{{ mc.promptTokens }} / ↑{{ mc.completionTokens }} tokens</span>
            </div>
          </div>
          <div v-for="sc in summaryCards" :key="sc.key" class="stat-card is-summary">
            <div class="sc-top">
              <span class="sc-ico" :style="{ color: sc.color }">{{ sc.icon }}</span>
              <span class="sc-name" :title="sc.name">{{ sc.name }}</span>
              <span class="sc-tag">汇总</span>
              <span class="sc-pct" :style="{ color: sc.color }">{{ sc.percent.toFixed(1) }}%</span>
            </div>
            <div class="sc-main">
              <div class="sc-amt">¥ {{ fmtMoney(sc.amountYuan) }}</div>
              <div class="sc-meta">{{ sc.calls }} 次调用 · 成功 {{ sc.success }}</div>
            </div>
            <div class="sc-bar"><i :style="{ width: Math.max(2, Math.min(100, sc.pctBar)) + '%', background: sc.color }"></i></div>
            <div class="sc-foot">
              <span>成功率 {{ sc.rate }}</span>
              <span>↓{{ sc.promptTokens }} / ↑{{ sc.completionTokens }} tokens</span>
            </div>
          </div>
        </div>
        <div v-else class="empty" style="grid-column:1/-1;"><span>暂无调用记录</span></div>

        <div class="card" style="margin-top:14px;padding:12px 14px;">
          <div class="detail-head">
            <h3 style="margin:0;font-size:14px;">各模型调用趋势（近 14 天）</h3>
            <div class="row" style="gap:12px;flex-wrap:wrap;">
              <span v-for="(s, i) in trendSeries" :key="s" class="row" style="gap:5px;font-size:11px;color:var(--muted);">
                <i :style="{ width: '12px', height: '3px', borderRadius: '2px', background: trendColor(i), display: 'inline-block' }"></i>{{ s }} · 调用数
              </span>
            </div>
          </div>
          <div v-html="trendSvg"></div>
        </div>

        <div style="margin-top:12px; overflow:auto;">
          <table class="stats"><thead>
            <tr><th>#</th><th>场景</th><th>模型</th><th>输入 tokens</th><th>输出 tokens</th><th>耗时 ms</th><th>成功</th><th>估算金额(元)</th><th>时间</th></tr>
          </thead><tbody>
            <tr v-for="r in rows" :key="r.id">
              <td>{{ r.id }}</td>
              <td>{{ esc(r.scene) }}</td>
              <td>{{ esc(r.model) }}</td>
              <td>{{ r.promptTokens || 0 }}</td>
              <td>{{ r.completionTokens || 0 }}</td>
              <td>{{ r.latencyMs || 0 }}</td>
              <td>{{ r.success === 1 ? '✓' : '✗' }}</td>
              <td>{{ r.amountYuan != null ? r.amountYuan : '' }}</td>
              <td>{{ fmtTime(r.createdAt) }}</td>
            </tr>
            <tr v-if="!rows.length">
              <td colspan="9" style="text-align:center;color:var(--muted);">暂无调用记录</td>
            </tr>
          </tbody></table>
        </div>
        <p style="font-size:11px;color:var(--muted);margin-top:10px;">
          定价约定（阿里云百炼官方刊例价）：deepseek-chat 输入 ¥2/M、输出 ¥8/M；deepseek-reasoner 输入 ¥4/M、输出 ¥16/M；
          deepseek-v4-pro 输入 ¥12/M、输出 ¥24/M；ASR(paraformer-realtime-v2) ¥0.00024/秒、
          TTS cosyvoice-v2 ¥0.0002/字符、cosyvoice-v3.5-flash ¥0.00008/字符。金额 = 刊例价 × 实际用量（估算）。
        </p>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { esc, fmtTime } from '@/utils/format'

const userStore = useUserStore()

const stats = ref<any>({})
const rows = ref<any[]>([])
const loading = ref(false)

const MODEL_COLORS = ['var(--accent)', 'var(--cyan)', 'var(--ok)', 'var(--orange)', 'var(--purple)', 'var(--pink)', 'var(--accent2)', 'var(--warn)']
const MODEL_ICONS: Record<string, string> = {
  'deepseek-chat': '🧠',
  'deepseek-reasoner': '🔎',
  'deepseek-v4-pro': '⚡',
  'cosyvoice-v2': '🎙️',
  'cosyvoice-v3.5-flash': '🗣️',
  'paraformer-realtime-v2': '🎧',
  'unknown': '❔'
}

function modelIcon(m: string) {
  return MODEL_ICONS[(m || '').toLowerCase()] || '🤖'
}
function fmtMoney(v: any) {
  if (v === null || v === undefined || v === '' || isNaN(v)) return '—'
  const n = Number(v)
  if (n >= 1000) return n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  return n.toFixed(4).replace(/0+$/, '').replace(/\.$/, '')
}

const byModel = computed<any[]>(() => stats.value.byModel || [])
const total = computed(() => Number(stats.value.totalAmountYuan || 0))
const updatedText = computed(() => '更新于 ' + (stats.value.updatedAt ? fmtTime(stats.value.updatedAt) : '--'))

const balDeep = computed<any | null>(() => (stats.value.balance || []).find((b: any) => (b.provider || '') !== 'bailian') || null)
const balTotalNum = computed(() => {
  const b = balDeep.value
  return (b && b.totalBalance != null && b.totalBalance !== '') ? b.totalBalance : ''
})

/* 趋势模型排序：deepseek-chat / deepseek-reasoner 优先，其余按字典序，与折线图颜色一一对应 */
const trendModels = computed<string[]>(() => {
  const arr: string[] = []
  for (const t of (stats.value.trend || [])) {
    for (const mk in (t.models || {})) {
      if (!arr.includes(mk)) arr.push(mk)
    }
  }
  arr.sort((a, b) => {
    const pa = a.indexOf('deepseek-chat') === 0 ? 0 : a.indexOf('deepseek-reasoner') === 0 ? 1 : 10
    const pb = b.indexOf('deepseek-chat') === 0 ? 0 : b.indexOf('deepseek-reasoner') === 0 ? 1 : 10
    return pa !== pb ? pa - pb : a.localeCompare(b)
  })
  return arr
})
function colorOf(m: string) {
  const idx = trendModels.value.indexOf(m)
  return MODEL_COLORS[idx >= 0 ? idx % MODEL_COLORS.length : (byModel.value.findIndex((x) => x.model === m) + 10) % MODEL_COLORS.length]
}
function trendColor(i: number) {
  return MODEL_COLORS[i % MODEL_COLORS.length]
}

const modelCards = computed(() => {
  const sorted = byModel.value.slice().sort((a, b) => (Number(b.amountYuan) || 0) - (Number(a.amountYuan) || 0))
  const maxCost = Math.max(...sorted.map((m) => Number(m.amountYuan) || 0))
  return sorted.map((m) => {
    const amt = Number(m.amountYuan) || 0
    const calls = m.calls || 0
    const success = m.success || 0
    return {
      model: m.model,
      icon: modelIcon(m.model),
      color: colorOf(m.model),
      amountYuan: amt,
      percent: total.value > 0 ? (amt / total.value) * 100 : 0,
      pctBar: (amt / (maxCost || 1)) * 100,
      calls,
      success,
      rate: m.successRate != null ? m.successRate : (calls ? ((success / calls) * 100).toFixed(1) + '%' : '0.00%'),
      promptTokens: m.promptTokens || 0,
      completionTokens: m.completionTokens || 0
    }
  })
})

const SUM_GROUPS = [
  { key: 'llm', name: '文本对话', color: 'var(--accent)', ico: '💬', match: (m: string) => /deepseek/i.test(m) },
  { key: 'asr', name: '语音识别', color: 'var(--cyan)', ico: '🎧', match: (m: string) => /paraformer/i.test(m) },
  { key: 'tts', name: '语音合成', color: 'var(--orange)', ico: '🔊', match: (m: string) => /cosyvoice/i.test(m) }
]

const summaryCards = computed(() => {
  const maxCost = Math.max(...modelCards.value.map((m) => Number(m.amountYuan) || 0))
  return SUM_GROUPS.map((g) => {
    const list = byModel.value.filter((m) => g.match(m.model || ''))
    const calls = list.reduce((a: number, m: any) => a + (m.calls || 0), 0)
    const success = list.reduce((a: number, m: any) => a + (m.success || 0), 0)
    const amt = list.reduce((a: number, m: any) => a + (Number(m.amountYuan) || 0), 0)
    return {
      key: g.key,
      name: g.name,
      color: g.color,
      icon: g.ico,
      amountYuan: amt,
      percent: total.value > 0 ? (amt / total.value) * 100 : 0,
      pctBar: (amt / (maxCost || 1)) * 100,
      calls,
      success,
      rate: calls ? ((success / calls) * 100).toFixed(1) + '%' : '0.00%',
      promptTokens: list.reduce((a: number, m: any) => a + (m.promptTokens || 0), 0),
      completionTokens: list.reduce((a: number, m: any) => a + (m.completionTokens || 0), 0)
    }
  })
})

const trendSeries = computed<string[]>(() => {
  const s: string[] = []
  for (const mk of trendModels.value) s.push(mk)
  return s
})

const trendSvg = computed(() => {
  const trend = stats.value.trend || []
  if (!trend || !trend.length) return '<div style="font-size:12px;color:var(--muted);padding:8px 0;">暂无趋势数据</div>'
  const n = trend.length
  let maxCalls = 0
  for (const t of trend) {
    for (const mk of trendModels.value) maxCalls = Math.max(maxCalls, ((t.models || {})[mk] || {}).calls || 0)
  }
  if (maxCalls < 1) maxCalls = 1
  const w = 680, h = 216, pl = 44, pr = 14, pt = 14, pb = 24
  const iw = w - pl - pr, ih = h - pt - pb
  let g = ''
  const yv = [0, 0.5, 1]
  for (let i = 0; i < yv.length; i++) {
    const y = pt + ih - ih * yv[i]
    g += '<line x1="' + pl + '" y1="' + y.toFixed(1) + '" x2="' + (w - pr) + '" y2="' + y.toFixed(1) + '" stroke="var(--line)" stroke-width="1"></line>'
      + '<text x="' + (pl - 7) + '" y="' + (y + 3).toFixed(1) + '" font-size="10" text-anchor="end" fill="var(--muted)">' + Math.round(yv[i] * maxCalls) + '</text>'
  }
  const step = Math.max(1, Math.round(n / 6))
  for (let i = 0; i < n; i += step) {
    const t = trend[i]
    if (!t) continue
    const x = pl + iw * (i / (n - 1))
    g += '<text x="' + x.toFixed(1) + '" y="' + (pt + ih + 14) + '" font-size="10" text-anchor="middle" fill="var(--muted)">' + esc(t.day) + '</text>'
  }
  let paths = ''
  const last = trend[n - 1] || {}
  for (let j = 0; j < trendModels.value.length; j++) {
    const mk = trendModels.value[j]
    let dstr = ''
    for (let i = 0; i < n; i++) {
      const v = Math.max(0, Math.min(1, (((trend[i].models || {})[mk] || {}).calls || 0) / maxCalls))
      const x = pl + iw * (i / (n - 1))
      const y = pt + ih - ih * v
      dstr += (i === 0 ? 'M' : ' L') + x.toFixed(1) + ' ' + y.toFixed(1)
    }
    const lx = pl + iw
    const ly = pt + ih - ih * Math.max(0, Math.min(1, (((last.models || {})[mk] || {}).calls || 0) / maxCalls))
    const c = trendColor(j)
    paths += '<path d="' + dstr + '" fill="none" stroke="' + c + '" stroke-width="1.6" stroke-linejoin="round"></path>'
      + '<circle cx="' + lx.toFixed(1) + '" cy="' + ly.toFixed(1) + '" r="2.5" fill="' + c + '"></circle>'
  }
  return '<svg viewBox="0 0 ' + w + ' ' + h + '" style="width:100%;height:auto;display:block;margin-top:8px;">' + g + paths + '</svg>'
})

async function load() {
  if (!userStore.token) return
  loading.value = true
  try {
    const s = await http.get('/ai/stats')
    stats.value = s || {}
    rows.value = (s && (s.rows || [])).slice(0, 50)
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
})
defineExpose({ refresh: load })
</script>