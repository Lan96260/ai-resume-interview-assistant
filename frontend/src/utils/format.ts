export function esc(s: unknown): string {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;')
}

export function fmtTime(s: string | null | undefined): string {
  if (!s) return '-'
  return s.replace('T', ' ').substring(0, 19)
}

export function tagLabel(t: string): string {
  return t === 'avoid' ? '🛡 避雷' : t === 'interview' ? '📝 面经' : '💬 提问'
}

export function claimLabel(c: string): string {
  return c === 'firsthand' ? '亲历' : c === 'heard' ? '听说' : c === 'rumor' ? '传闻' : c || ''
}

export function shortCity(c: string | null | undefined): string {
  return c && c.endsWith('市') ? c.slice(0, -1) : (c || '')
}

export function postStatusBadge(p: { status?: string }): string {
  switch (p.status) {
    case 'published': return `<span class="pill" style="color:var(--ok,#2eb872);">✓ 发布成功</span>`
    case 'pending': return `<span class="pill" style="color:var(--warn,#f59e0b);">⏳ 待审核</span>`
    case 'rejected': return `<span class="pill" style="color:var(--danger,#e5484d);">✕ 被驳回</span>`
    case 'deleted': return `<span class="pill" style="color:var(--muted);">🗑 已删除</span>`
    default: return `<span class="pill">${esc(p.status || '未知')}</span>`
  }
}

/**
 * 搜索高亮：先整体转义，再给命中词包 <em>（严禁直接渲染后端 snippet，防 XSS）
 */
export function highlight(text: string, words: string[] = []): string {
  let html = esc(text)
  if (!words || !words.length) return html
  try {
    for (const w of words) {
      const safe = w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
      html = html.replace(new RegExp(safe, 'gi'), (m) => '<em>' + m + '</em>')
    }
  } catch (e) { /* ignore */ }
  return html
}

/**
 * 词级 diff：把原文/建议拆成 token，LCS 求出「删除 / 新增 / 相同」三段
 */
export function diffWords(a: string, b: string): { v: string; t: 'eq' | 'del' | 'add' }[] {
  const t = (s: string) => String(s == null ? '' : s).match(/[\p{L}\p{N}_]+|[^\p{L}\p{N}_]+/gu) || []
  const ta = t(a), tb = t(b)
  const n = ta.length, m = tb.length
  const dp: number[][] = Array.from({ length: n + 1 }, () => new Array(m + 1).fill(0))
  for (let i = n - 1; i >= 0; i--)
    for (let j = m - 1; j >= 0; j--)
      dp[i][j] = ta[i] === tb[j] ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1])
  const ops: { v: string; t: 'eq' | 'del' | 'add' }[] = []
  let i = 0, j = 0
  while (i < n && j < m) {
    if (ta[i] === tb[j]) { ops.push({ v: ta[i], t: 'eq' }); i++; j++ }
    else if (dp[i + 1][j] >= dp[i][j + 1]) { ops.push({ v: ta[i], t: 'del' }); i++ }
    else { ops.push({ v: tb[j], t: 'add' }); j++ }
  }
  while (i < n) ops.push({ v: ta[i++], t: 'del' })
  while (j < m) ops.push({ v: tb[j++], t: 'add' })
  const merged: { v: string; t: 'eq' | 'del' | 'add' }[] = []
  for (const op of ops) {
    const last = merged[merged.length - 1]
    if (last && last.t === op.t) last.v += op.v; else merged.push({ ...op })
  }
  return merged
}

export type DiffResult = { origHtml: string; suggHtml: string; noChange: boolean }

/**
 * 渲染 diff：原文行标删除、建议行标新增
 */
export function diffHtml(original: string, suggested: string): DiffResult {
  const ops = diffWords(original, suggested)
  let origHtml = '', suggHtml = '', changed = false
  for (const op of ops) {
    const v = esc(op.v)
    if (op.t === 'eq') { origHtml += v; suggHtml += v }
    else if (op.t === 'del') { origHtml += `<span class="diff-del">${v}</span>`; changed = true }
    else { suggHtml += `<span class="diff-add">${v}</span>`; changed = true }
  }
  return { origHtml, suggHtml, noChange: !changed }
}