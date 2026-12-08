import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { loadConfig } from '../src/config.ts'
import { createCollabServer } from '../src/server.ts'

const server = createCollabServer({ ...loadConfig({}), port: 0 })

before(async () => {
  await server.listen()
})

after(async () => {
  await server.destroy()
})

test('/health 는 서버 상태를 JSON 으로 돌려준다', async () => {
  const res = await fetch(`${server.httpURL}/health`)
  assert.equal(res.status, 200)
  const body = await res.json()
  assert.equal(body.status, 'UP')
  assert.equal(body.service, 'teamboard-collab')
  assert.equal(body.documents, 0)
})
