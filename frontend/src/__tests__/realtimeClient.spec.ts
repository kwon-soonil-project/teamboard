import { describe, expect, it, vi } from 'vitest'

// 끊기(deactivate)가 끝나기 전에 다시 연결해도 새 연결을 잃지 않는지 봅니다.
const created: FakeClient[] = []
class FakeClient {
  active = false
  connected = false
  resolveDeactivate: () => void = () => {}
  constructor() {
    created.push(this)
  }
  activate() {
    this.active = true
  }
  deactivate() {
    this.active = false
    return new Promise<void>((r) => (this.resolveDeactivate = r))
  }
}
vi.mock('@stomp/stompjs', () => ({ Client: FakeClient }))

describe('realtime client', () => {
  it('로그아웃 중 다시 로그인해도 다음 로그아웃 때 새 연결을 끊는다', async () => {
    const { connectRealtime, disconnectRealtime } = await import('@/realtime/client')
    connectRealtime() // tester1
    const first = created[0]!
    const closing = disconnectRealtime() // 로그아웃 (아직 안 끝남)
    connectRealtime() // 바로 tester2 로그인
    const second = created[1]!
    first.resolveDeactivate()
    await closing

    const closing2 = disconnectRealtime() // tester2 로그아웃
    expect(second.active).toBe(false)
    second.resolveDeactivate()
    await closing2
  })
})
