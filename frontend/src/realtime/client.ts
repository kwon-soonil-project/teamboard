import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs'
import { ref } from 'vue'

/**
 * 앱 전체가 함께 쓰는 STOMP 연결 하나.
 *
 * - 접속 주소: 같은 출처의 /ws (개발 중에는 Vite 프록시가 Spring 8080 으로 넘김)
 * - 인증: CONNECT 프레임의 Authorization: Bearer <액세스 토큰>
 * - 끊기면 자동 재연결하고, 구독은 다시 붙을 때 자동으로 되살립니다.
 */

type TokenProvider = () => string | null | undefined | Promise<string | null | undefined>

/** startRealtime() 이 로그인 스토어의 액세스 토큰으로 정합니다. */
let tokenProvider: TokenProvider = () => null

export function setRealtimeTokenProvider(provider: TokenProvider) {
  tokenProvider = provider
}

export const realtimeConnected = ref(false)

type Handler = (body: unknown, message: IMessage) => void

interface Registration {
  destination: string
  handler: Handler
  stomp?: StompSubscription
}

const registrations = new Set<Registration>()
const reconnectListeners = new Set<() => void>()
let client: Client | null = null
let connectedOnce = false

function brokerUrl(): string {
  const configured = import.meta.env.VITE_WS_URL as string | undefined
  if (configured) return configured
  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws'
  return `${scheme}://${window.location.host}/ws`
}

function attach(reg: Registration) {
  if (!client?.connected) return
  reg.stomp = client.subscribe(reg.destination, (message) => {
    let body: unknown = message.body
    try {
      body = JSON.parse(message.body)
    } catch {
      // JSON 이 아니면 문자열 그대로 넘깁니다.
    }
    reg.handler(body, message)
  })
}

/** 연결을 시작합니다. 이미 연결 중이면 아무것도 하지 않습니다. 로그인 직후 한 번 부르면 됩니다. */
export function connectRealtime() {
  if (client?.active) return
  client = new Client({
    brokerURL: brokerUrl(),
    reconnectDelay: 5_000,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    beforeConnect: async (c) => {
      const token = await tokenProvider()
      c.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {}
    },
    onConnect: () => {
      realtimeConnected.value = true
      registrations.forEach(attach)
      if (connectedOnce) reconnectListeners.forEach((fn) => fn())
      connectedOnce = true
    },
    onWebSocketClose: () => {
      realtimeConnected.value = false
    },
    onStompError: (frame) => {
      console.warn('[realtime] STOMP 오류:', frame.headers.message)
    },
  })
  client.activate()
}

/** 로그아웃 때 연결을 끊습니다. */
export async function disconnectRealtime() {
  connectedOnce = false
  realtimeConnected.value = false
  // 먼저 참조를 떼고 끊습니다. 끊는 동안 다시 로그인해서 새 연결이 생겨도 그 연결을 잃지 않게요.
  // (예전에는 끊기가 끝난 뒤 client = null 로 새 연결까지 놓쳐서, 다음 로그아웃 때 그 연결이 남아
  //  로그아웃한 사람이 접속자로 계속 보였습니다.)
  const closing = client
  client = null
  await closing?.deactivate()
}

/** 구독. 돌려받은 함수를 부르면 해제됩니다. 연결 전에 불러도 연결되면 구독합니다. */
export function subscribe<T = unknown>(
  destination: string,
  handler: (body: T, message: IMessage) => void,
) {
  const reg: Registration = { destination, handler: handler as Handler }
  registrations.add(reg)
  attach(reg)
  return () => {
    registrations.delete(reg)
    reg.stomp?.unsubscribe()
  }
}

/** 서버로 보내기 (/app/...). 연결 전이면 보내지 않고 false. */
export function publish(destination: string, body: unknown): boolean {
  if (!client?.connected) return false
  client.publish({ destination, body: JSON.stringify(body) })
  return true
}

/** 끊겼다가 다시 연결될 때 불립니다. 화면 데이터를 REST 로 다시 불러올 때 씁니다. */
export function onRealtimeReconnect(listener: () => void) {
  reconnectListeners.add(listener)
  return () => reconnectListeners.delete(listener)
}
