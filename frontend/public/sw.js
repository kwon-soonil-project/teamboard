/* TeamBoard 서비스 워커: 탭이 닫혀 있어도 오는 브라우저 알림(Web Push)을 보여 줍니다. */

self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()))

self.addEventListener('push', (event) => {
  let data = {}
  try {
    data = event.data ? event.data.json() : {}
  } catch {
    data = { body: event.data ? event.data.text() : '' }
  }
  event.waitUntil(
    self.registration.showNotification(data.title || 'TeamBoard', {
      body: data.body || '새 알림이 있습니다.',
      tag: data.tag,
      icon: '/favicon.ico',
      data: { url: data.url || '/notifications' },
    }),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = new URL(event.notification.data?.url || '/', self.location.origin).href
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windows) => {
      // 이미 열린 TeamBoard 탭이 있으면 그 탭에서 열고, 없으면 새 탭
      const tab = windows.find((w) => new URL(w.url).origin === self.location.origin)
      if (tab) return tab.navigate(url).then((w) => (w || tab).focus())
      return self.clients.openWindow(url)
    }),
  )
})
