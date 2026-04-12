import request from './request'

let buffer = []
let timer = null

export function track(eventName, params = {}) {
  buffer.push({
    type: 'event',
    eventType: 'CLICK',
    eventName,
    pagePath: window.location.pathname,
    eventParams: JSON.stringify(params),
    eventTarget: eventName,
    timestamp: Date.now()
  })
  scheduleFlush()
}

export function trackPageView(pagePath, pageName, fromPath) {
  buffer.push({
    type: 'page_view',
    pagePath,
    pageName: pageName || pagePath,
    fromPath: fromPath || '',
    deviceType: window.innerWidth < 768 ? 'H5' : 'PC',
    duration: 0,
    timestamp: Date.now()
  })
  scheduleFlush()
}

export function updatePageDuration(pagePath, duration) {
  const item = [...buffer].reverse().find(b => b.type === 'page_view' && b.pagePath === pagePath)
  if (item) item.duration = duration
}

function scheduleFlush() {
  if (timer) return
  timer = setTimeout(() => {
    flush()
    timer = null
  }, 30000)
  if (buffer.length >= 10) {
    flush()
    if (timer) { clearTimeout(timer); timer = null }
  }
}

function flush() {
  if (buffer.length === 0) return
  const items = [...buffer]
  buffer = []
  request.post('/analytics/batch', items).catch(() => {
    buffer.push(...items)
  })
}

if (typeof window !== 'undefined') {
  window.addEventListener('beforeunload', () => {
    if (buffer.length > 0 && navigator.sendBeacon) {
      const blob = new Blob([JSON.stringify(buffer)], { type: 'application/json' })
      navigator.sendBeacon('/api/analytics/batch', blob)
    }
  })
}
