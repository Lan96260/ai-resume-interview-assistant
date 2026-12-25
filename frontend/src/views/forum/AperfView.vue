<template>
  <div>
    <div class="card">
      <div class="detail-head">
        <h2 style="margin:0;">性能看板 · 系统运行指标</h2>
        <div class="row" style="gap:10px;margin-left:auto;flex-wrap:wrap;">
          <span style="font-size:12px;color:var(--muted);">{{ updateText }}</span>
          <span
            style="font-size:12px;color:var(--muted);cursor:help;"
            @mousemove="hwTip"
            @mouseleave="chartTipHide()"
          >🖥 硬件信息</span>
          <button class="ghost sm" @click="renderDash()">↻ 刷新</button>
        </div>
      </div>
      <div class="perf-grid">
        <div class="card perf-card">
          <div class="perf-title">CPU 使用率</div>
          <div ref="gCpuEl"></div>
        </div>
        <div class="card perf-card">
          <div class="perf-title">GPU 使用率</div>
          <div ref="gGpuEl"></div>
        </div>
        <div class="card perf-card">
          <div class="perf-title">内存使用率</div>
          <div ref="gMemEl"></div>
        </div>
        <div class="card perf-card">
          <div class="perf-title">磁盘 I/O</div>
          <div ref="gDiskEl"></div>
        </div>
        <div class="card perf-card">
          <div class="perf-title">网络延迟</div>
          <div ref="gNetEl"></div>
        </div>
        <div class="card perf-card">
          <div class="perf-title">在线连接数</div>
          <div ref="gOnlineEl"></div>
        </div>
      </div>
      <div class="card" style="margin-top:14px;">
        <div class="detail-head">
          <h3 style="margin:0;font-size:14px;">采样历史趋势</h3>
          <div ref="legendEl" id="mk-aperf-legend" class="row" style="gap:10px;margin-left:auto;flex-wrap:wrap;"></div>
        </div>
        <div ref="linesEl"></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { renderGauge, renderMultiLineChart, chartTipShow, chartTipHide } from '@/utils/charts'

const userStore = useUserStore()

type PerfSample = { t: Date; cpu: number; gpu: number; mem: number; disk: number; net: number; online: number }

const updateText = ref('最后更新 --:--:-- · 自动刷新 5 秒')
const gCpuEl = ref<HTMLElement | null>(null)
const gGpuEl = ref<HTMLElement | null>(null)
const gMemEl = ref<HTMLElement | null>(null)
const gDiskEl = ref<HTMLElement | null>(null)
const gNetEl = ref<HTMLElement | null>(null)
const gOnlineEl = ref<HTMLElement | null>(null)
const linesEl = ref<HTMLElement | null>(null)
const legendEl = ref<HTMLElement | null>(null)

let aperfHist: PerfSample[] = []
let aperfHistSeeded = false
let mkAperfHw = ''
let timer: ReturnType<typeof setInterval> | null = null

function aperfPad(n: number) {
  return (n < 10 ? '0' : '') + n
}

function hwTip(e: MouseEvent) {
  chartTipShow('<b>本机硬件</b><br>' + (mkAperfHw || '正在获取…'), e)
}

function gaugeColor(v: number, soft: number, hard: number) {
  return v >= hard ? 'var(--danger)' : v >= soft ? 'var(--warn)' : 'var(--accent)'
}

function stopPolling() {
  if (timer) clearInterval(timer)
  timer = null
}

let lastErrToastAt = 0
function isAdmin() {
  return !!userStore.user && userStore.user.role === 'admin'
}

async function renderDash() {
  if (!userStore.token) return
  // 仅管理员可查看：非管理员不轮询，避免产生无意义的 403 提示
  if (!isAdmin()) { stopPolling(); return }
  try {
    const t0 = performance.now()
    await http.get('/admin/ping')
    const netMs = Math.round(performance.now() - t0)
    const d = await http.get('/admin/perf')
    const hw = (d && d.hw) || {}
    renderGauge(gCpuEl.value, 100, '%', d.cpu, gaugeColor(d.cpu, 60, 90))
    renderGauge(gGpuEl.value, 100, '%', d.gpu, gaugeColor(d.gpu, 60, 90))
    renderGauge(gMemEl.value, 100, '%', d.mem, gaugeColor(d.mem, 75, 92))
    renderGauge(gDiskEl.value, 100, '%', d.disk, gaugeColor(d.disk, 75, 92))
    renderGauge(gNetEl.value, 300, 'ms', netMs, gaugeColor(netMs, 120, 260))
    const online = (typeof d.online === 'number' && !isNaN(d.online)) ? Math.max(0, d.online) : 0
    renderGauge(gOnlineEl.value, Math.max(10, Math.ceil(online / 10) * 10), '', online, 'var(--accent)')
    const now = new Date()
    updateText.value = '最后更新 ' + aperfPad(now.getHours()) + ':' + aperfPad(now.getMinutes()) + ':' + aperfPad(now.getSeconds()) + ' · 自动刷新 5 秒'
    mkAperfHw = (hw.cpuName || '未知 CPU') + ' · ' + (hw.cores ? hw.cores + ' 核' : '') + ' · '
      + (hw.gpuName || '未知 GPU') + ' · ' + (hw.ramGb ? +hw.ramGb + ' GB 内存' : '') + ' · '
      + (hw.os || '未知系统')
    if (!aperfHistSeeded) {
      try {
        const hist = await http.get('/admin/perf/history')
        if (Array.isArray(hist) && hist.length) {
          aperfHist = hist.map((p: any) => ({
            t: new Date(p.t),
            cpu: p.cpu,
            gpu: p.gpu,
            mem: p.mem,
            disk: p.disk,
            net: 0,
            online: p.online
          }))
          if (aperfHist.length > 120) aperfHist = aperfHist.slice(-120)
        }
      } catch (e) {
        // 历史加载失败不阻塞首帧采样，后续轮询会继续累积
      } finally {
        aperfHistSeeded = true
      }
    }
    aperfHist.push({ t: now, cpu: d.cpu, gpu: d.gpu, mem: d.mem, disk: d.disk, net: netMs, online })
    if (aperfHist.length > 120) aperfHist.shift()
    await nextTick()
    renderMultiLineChart(linesEl.value, legendEl.value, aperfHist)
  } catch (e: any) {
    const msg = String(e?.message || e || '')
    // 权限不足（被后端判定非管理员）：停止轮询且不反复弹错
    if (!isAdmin() || msg.includes('仅管理员')) { stopPolling(); return }
    // 同一条错误 15 秒内只提示一次，避免每 5 秒轮询刷屏
    const now = Date.now()
    if (now - lastErrToastAt > 15000) {
      lastErrToastAt = now
      ElMessage.error('性能指标获取失败：' + msg)
    }
  }
}

let disposed = false
onMounted(async () => {
  await renderDash()
  if (disposed || !isAdmin()) return
  if (timer) clearInterval(timer)
  timer = setInterval(renderDash, 5000)
})
onUnmounted(() => {
  disposed = true
  stopPolling()
})
defineExpose({ refresh: renderDash })
</script>