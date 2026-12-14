/** 全局 tooltip 提示（跟随鼠标的浮层，复用原 .chart-tip-global 样式） */
export function chartTipShow(html: string, e: MouseEvent) {
  let tip = document.querySelector('.chart-tip-global') as HTMLElement | null
  if (!tip) {
    tip = document.createElement('div')
    tip.className = 'chart-tip chart-tip-global'
    document.body.appendChild(tip)
  }
  tip.innerHTML = html
  tip.style.display = 'block'
  const r = tip.getBoundingClientRect()
  let x = e.clientX + 14, y = e.clientY + 16
  if (x + r.width > window.innerWidth - 8) x = e.clientX - r.width - 14
  if (y + r.height > window.innerHeight - 8) y = e.clientY - r.height - 16
  tip.style.left = x + 'px'
  tip.style.top = y + 'px'
}
export function chartTipHide() {
  const tip = document.querySelector('.chart-tip-global') as HTMLElement | null
  if (tip) tip.style.display = 'none'
}

/** 近 7 天投递折线图（企业工作台数据看板） */
export function renderLineChart(el: HTMLElement | null, points: { label: string; value: number }[]) {
  if (!el) return
  if (!points || !points.length) {
    el.innerHTML = '<div class="empty"><span>暂无数据</span></div>'
    el.classList.remove('line-chart')
    return
  }
  el.classList.add('line-chart')
  const max = Math.max(1, ...points.map((p) => p.value))
  const w = 640, h = 220, padL = 34, padB = 26, padT = 16, padR = 10
  const iw = w - padL - padR, ih = h - padT - padB
  const n = points.length
  const x = (i: number) => padL + (n === 1 ? iw / 2 : (iw * i) / (n - 1))
  const y = (v: number) => padT + ih - (ih * v) / max
  const coords = points.map((p, i) => [x(i), y(p.value)])
  const path = coords.map((c, i) => (i === 0 ? 'M' : 'L') + c[0].toFixed(1) + ',' + c[1].toFixed(1)).join(' ')
  const area = path + ' L' + coords[n - 1][0].toFixed(1) + ',' + (padT + ih) + ' L' + coords[0][0].toFixed(1) + ',' + (padT + ih) + ' Z'
  const dots = coords.map((c, i) =>
    `<circle cx="${c[0].toFixed(1)}" cy="${c[1].toFixed(1)}" r="3.5" fill="var(--accent)"><title>${points[i].label}：${points[i].value}</title></circle>`).join('')
  const labelStep = n > 16 ? 4 : n > 8 ? 2 : 1
  const labels = points.map((p, i) =>
    i % labelStep === 0 || i === n - 1
      ? `<text x="${x(i).toFixed(1)}" y="${h - 8}" font-size="10" text-anchor="middle" fill="var(--muted)">${p.label}</text>` : '').join('')
  const grid = [0, 0.25, 0.5, 0.75, 1].map((f) => {
    const gy = padT + ih - ih * f
    return `<line x1="${padL}" y1="${gy.toFixed(1)}" x2="${w - padR}" y2="${gy.toFixed(1)}" stroke="var(--line, #e5e7eb)" stroke-dasharray="3 3"/>
      <text x="${padL - 5}" y="${(gy + 3).toFixed(1)}" font-size="10" text-anchor="end" fill="var(--muted)">${Math.round(max * f)}</text>`
  }).join('')
  el.innerHTML = `<svg viewBox="0 0 ${w} ${h}" style="width:100%;height:auto;display:block;">
    ${grid}
    <path d="${area}" fill="var(--accent)" opacity="0.10"></path>
    <path d="${path}" fill="none" stroke="var(--accent)" stroke-width="2" stroke-linejoin="round" stroke-linecap="round"></path>
    ${dots}${labels}
    <circle id="${'lc-hl'}" cx="0" cy="0" r="5" fill="var(--panel)" stroke="var(--accent)" stroke-width="2" style="opacity:0" pointer-events="none"></circle>
    <rect x="${padL}" y="${padT}" width="${iw}" height="${ih}" fill="transparent"></rect>
  </svg>`
  const svg = el.querySelector('svg')
  const hl = svg ? svg.querySelector('#' + 'lc-hl') : null
  el.onmousemove = (e) => {
    if (!svg || !hl) return
    const sr = svg.getBoundingClientRect()
    const sx = ((e.clientX - sr.left) / sr.width) * w
    let i = Math.round(((sx - padL) / iw) * (n - 1))
    i = Math.max(0, Math.min(n - 1, i))
    const p = points[i], c = coords[i]
    hl.setAttribute('cx', c[0].toFixed(1))
    hl.setAttribute('cy', c[1].toFixed(1))
    hl.setAttribute('style', 'opacity:1')
    chartTipShow(`<b>${p.label}</b>：${p.value}`, e)
  }
  el.onmouseleave = () => {
    chartTipHide()
    if (hl) hl.setAttribute('style', 'opacity:0')
  }
}

/** 横向柱状图（管理员数据看板：访问量 / AI 调用数） */
export function renderBarChart(el: HTMLElement | null, trend: any[], key: string, valKey: string, tipPrefix: string, barClass = 'perf-bar') {
  if (!el) return
  const max = Math.max(1, ...trend.map((t) => t[valKey] || 0))
  el.innerHTML = trend.map((t) => `
    <div class="col" data-day="${t[key] || ''}" data-count="${t[valKey] || 0}">
      <div class="bar ${barClass}" style="height:${Math.max(3, Math.round(((t[valKey] || 0) / max) * 100))}%"></div>
      <div class="lbl">${(t[key] || '').toString().slice(5)}</div>
    </div>`).join('')
  el.querySelectorAll('.col').forEach((col) => {
    const cEl = col as HTMLElement
    cEl.onmousemove = (e) => chartTipShow(`<b>${cEl.dataset.day}</b> ${tipPrefix}<b>${cEl.dataset.count}</b> 次`, e)
    cEl.onmouseleave = chartTipHide
  })
}

/** 指针式半圆仪表盘（性能看板） */
export function renderGauge(el: HTMLElement | null, max: number, unit: string, value: number, color: string) {
  if (!el) return
  const cx = 100, cy = 118, r = 88
  const pR = (f: number, R: number) => {
    const a = Math.PI * (1 - f)
    return [cx + R * Math.cos(a), cy - R * Math.sin(a)]
  }
  const ticksMarkup = (m: number) => {
    let s = ''
    for (let i = 0; i <= 10; i++) {
      const f = i / 10
      const major = i % 5 === 0
      const [x1, y1] = pR(f, r - 2)
      const [x2, y2] = pR(f, major ? r - 10 : r - 5)
      s += `<line x1="${x1.toFixed(1)}" y1="${y1.toFixed(1)}" x2="${x2.toFixed(1)}" y2="${y2.toFixed(1)}" stroke="${major ? 'var(--muted)' : 'var(--line)'}" stroke-width="${major ? 1.6 : 1}"></line>`
      if (major) {
        const [lx, ly] = pR(f, r - 20)
        s += `<text x="${lx.toFixed(1)}" y="${(ly + 3).toFixed(1)}" font-size="10" text-anchor="middle" fill="var(--muted)">${Math.round(f * m)}</text>`
      }
    }
    return s
  }
  const nv = +value
  const frac = max > 0 ? Math.max(0, Math.min(1, (isFinite(nv) ? nv : 0) / max)) : 0
  const ok = isFinite(nv) && nv >= 0
  const prevMax = el.dataset.mkMax ? +el.dataset.mkMax : -1
  el.dataset.mkMax = String(max)
  let svg = el.querySelector('svg')
  if (!svg) {
    svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg')
    svg.setAttribute('viewBox', '0 0 200 128')
    svg.style.cssText = 'width:100%;height:auto;display:block;'
    svg.innerHTML = `
      <circle cx="100" cy="118" r="88" pathLength="100" fill="none" stroke="var(--line)" stroke-width="9" stroke-linecap="round" stroke-dasharray="50 50" stroke-dashoffset="-50"></circle>
      <circle id="${'g-arc'}" cx="100" cy="118" r="88" pathLength="100" fill="none" stroke="${color}" stroke-width="9" stroke-linecap="round" stroke-dasharray="0.0001 99.9999" stroke-dashoffset="-50"></circle>
      <g id="${'g-ticks'}">${ticksMarkup(max)}</g>
      <g id="${'g-needle'}" style="transform: rotate(-90deg); transform-origin: 100px 118px; transform-box: view-box; transition: transform .6s cubic-bezier(.22,1,.36,1);">
        <polygon points="96,118 104,118 100,50" fill="var(--text)"></polygon>
      </g>
      <circle cx="100" cy="118" r="9" fill="var(--panel)" stroke="var(--line)" stroke-width="2"></circle>
      <circle cx="100" cy="118" r="3.5" fill="var(--text)"></circle>
      <text id="${'g-val'}" x="100" y="86" text-anchor="middle" font-size="22" font-weight="700" fill="var(--text)">--</text>
      <text id="${'g-unit'}" x="100" y="102" text-anchor="middle" font-size="10" fill="var(--muted)">${unit || ''}</text>`
    el.appendChild(svg)
  } else if (prevMax >= 0 && Math.abs(max - prevMax) > 0.001) {
    const ticks = svg.querySelector('#g-ticks')
    if (ticks) ticks.innerHTML = ticksMarkup(max)
  }
  const arc = svg.querySelector('#g-arc')
  const needle = svg.querySelector('#g-needle')
  const val = svg.querySelector('#g-val')
  if (arc) {
    const L = frac > 0 ? frac * 50 : 0.0001
    arc.setAttribute('stroke-dasharray', L + ' ' + (100 - L))
    arc.setAttribute('stroke-dashoffset', '-50')
    arc.setAttribute('stroke', color)
  }
  if (needle) {
    needle.setAttribute('style', 'transform: rotate(' + Math.round(-90 + frac * 180) + 'deg); transform-origin: 100px 118px; transform-box: view-box; transition: transform .6s cubic-bezier(.22,1,.36,1);')
  }
  if (val) val.textContent = ok ? String(Math.round(nv)) : '--'
}

function aperfPad(n: number) {
  return (n < 10 ? '0' : '') + n
}

/** 性能看板采样历史多序列折线图（CPU/GPU/内存/磁盘/延迟/在线），还原原 forum.html mkRenderPerfLines */
export function renderMultiLineChart(
  boxEl: HTMLElement | null,
  legendEl: HTMLElement | null,
  hist: { t: Date; cpu: number; gpu: number; mem: number; disk: number; net: number; online: number }[]
) {
  if (!boxEl) return
  const legend = legendEl
  if (!legend) return
  const n = hist.length
  if (n < 2) {
    boxEl.innerHTML = '<div style="font-size:12px;color:var(--muted);text-align:center;padding:32px 0;">折线图将随自动刷新累积采样点（每 5 秒 1 点，保留最近 10 分钟）…</div>'
    legend.innerHTML = ''
    return
  }
  const series = [
    { k: 'cpu', l: 'CPU', c: 'var(--accent)', m: 100, s: '%' },
    { k: 'gpu', l: 'GPU', c: '#8b7cf8', m: 100, s: '%' },
    { k: 'mem', l: '内存', c: 'var(--ok)', m: 100, s: '%' },
    { k: 'disk', l: '磁盘', c: 'var(--warn)', m: 100, s: '%' },
    { k: 'net', l: '延迟', c: '#4aa8e8', m: 300, s: 'ms' },
    { k: 'online', l: '在线', c: 'var(--danger)', m: 0, s: '' }
  ]
  series[5].m = Math.max(10, Math.max.apply(null, hist.map((d) => d.online || 0)))
  const last = hist[n - 1]
  legend.innerHTML = series.map((sr) => {
    const v = (last as any)[sr.k]
    const val = (typeof v === 'number' && isFinite(v)) ? Math.round(v) : '--'
    return '<span style="display:inline-flex;align-items:center;gap:5px;font-size:11px;color:var(--muted);">'
      + '<i style="width:12px;height:3px;border-radius:2px;background:' + sr.c + ';display:inline-block;"></i>'
      + sr.l + ' ' + val + sr.s + '</span>'
  }).join('')
  const w = 680, h = 230, pl = 40, pr = 12, pt = 12, pb = 24
  const iw = w - pl - pr, ih = h - pt - pb
  let g = ''
  const yv = [0, 0.5, 1]
  for (let i = 0; i < yv.length; i++) {
    const y = pt + ih - ih * yv[i]
    g += '<line x1="' + pl + '" y1="' + y.toFixed(1) + '" x2="' + (w - pr) + '" y2="' + y.toFixed(1) + '" stroke="var(--line)" stroke-width="1"></line>'
      + '<text x="' + (pl - 7) + '" y="' + (y + 3).toFixed(1) + '" font-size="10" text-anchor="end" fill="var(--muted)">' + Math.round(yv[i] * 100) + '%</text>'
  }
  const step = Math.max(1, Math.round(n / 6))
  for (let i = 0; i < n; i += step) {
    const t = hist[i].t
    if (!t) continue
    const x = pl + iw * (i / (n - 1))
    g += '<text x="' + x.toFixed(1) + '" y="' + (pt + ih + 14) + '" font-size="10" text-anchor="middle" fill="var(--muted)">'
      + aperfPad(t.getHours()) + ':' + aperfPad(t.getMinutes()) + ':' + aperfPad(t.getSeconds()) + '</text>'
  }
  let paths = ''
  for (let j = 0; j < series.length; j++) {
    const sr = series[j]
    let dstr = ''
    for (let i = 0; i < n; i++) {
      const v = Math.max(0, Math.min(1, ((hist[i] as any)[sr.k] || 0) / sr.m))
      const x = pl + iw * (i / (n - 1))
      const y = pt + ih - ih * v
      dstr += (i === 0 ? 'M' : ' L') + x.toFixed(1) + ' ' + y.toFixed(1)
    }
    const lx = pl + iw
    const ly = pt + ih - ih * Math.max(0, Math.min(1, ((last as any)[sr.k] || 0) / sr.m))
    paths += '<path d="' + dstr + '" fill="none" stroke="' + sr.c + '" stroke-width="1.6" stroke-linejoin="round"></path>'
      + '<circle cx="' + lx.toFixed(1) + '" cy="' + ly.toFixed(1) + '" r="2.5" fill="' + sr.c + '"></circle>'
  }
  boxEl.innerHTML = '<svg viewBox="0 0 ' + w + ' ' + h + '" style="width:100%;height:auto;display:block;margin-top:8px;">'
    + g + paths + '</svg>'
}