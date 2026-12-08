import {
  deletePushSubscription,
  fetchPushPublicKey,
  savePushSubscription,
} from '@/api/notifications'

/**
 * 탭이 닫혀 있어도 받는 브라우저 알림(Web Push).
 * 서비스 워커(public/sw.js)를 등록하고 서버의 VAPID 공개키로 구독한 뒤 서버에 저장합니다.
 * 브라우저 알림 권한이 'granted' 일 때만 동작합니다.
 */

export function pushSupported(): boolean {
  return (
    typeof window !== 'undefined' &&
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window
  )
}

function keyBytes(base64url: string): Uint8Array<ArrayBuffer> {
  const pad = '='.repeat((4 - (base64url.length % 4)) % 4)
  const raw = atob((base64url + pad).replace(/-/g, '+').replace(/_/g, '/'))
  const out = new Uint8Array(new ArrayBuffer(raw.length))
  for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i)
  return out
}

function sameKey(a: ArrayBuffer | null | undefined, b: Uint8Array): boolean {
  if (!a) return false
  const x = new Uint8Array(a)
  return x.length === b.length && x.every((v, i) => v === b[i])
}

/** 권한이 있으면 이 기기를 푸시 받을 기기로 등록합니다. 이미 등록돼 있어도 서버에 다시 알립니다(계정이 바뀌었을 수 있음). */
export async function registerPush(): Promise<boolean> {
  if (!pushSupported() || Notification.permission !== 'granted') return false
  const { enabled, publicKey } = await fetchPushPublicKey()
  if (!enabled || !publicKey) return false

  const registration = await navigator.serviceWorker.register('/sw.js')
  await navigator.serviceWorker.ready
  const serverKey = keyBytes(publicKey)
  let subscription = await registration.pushManager.getSubscription()
  if (subscription && !sameKey(subscription.options.applicationServerKey, serverKey)) {
    await subscription.unsubscribe() // 서버 키가 바뀌었으면 다시 구독
    subscription = null
  }
  subscription ??= await registration.pushManager.subscribe({
    userVisibleOnly: true,
    applicationServerKey: serverKey,
  })
  await savePushSubscription(subscription.toJSON())
  return true
}

/** 로그아웃할 때: 이 기기로 더 이상 푸시가 오지 않게 합니다. */
export async function unregisterPush(): Promise<void> {
  if (!pushSupported()) return
  const registration = await navigator.serviceWorker.getRegistration('/sw.js')
  const subscription = await registration?.pushManager.getSubscription()
  if (!subscription) return
  await deletePushSubscription(subscription.endpoint).catch(() => {})
  await subscription.unsubscribe()
}
