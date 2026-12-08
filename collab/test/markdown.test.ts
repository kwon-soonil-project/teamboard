import { test } from 'node:test'
import assert from 'node:assert/strict'
import * as Y from 'yjs'
import { FRAGMENT_NAME, fragmentToJSON, markdownToFragment, replaceFragment, ydocToMarkdown } from '../src/markdown.ts'

const sample = `# 회의록

* 일시: 12/8
* 참석자: **철수**, *영희*

## 결정 사항

1. 문서는 ~~마크다운~~ 동시 편집
2. [설계 문서](https://example.com) 참고

> 인용

\`\`\`java
int a = 1;
\`\`\`

---

끝에 \`코드\`
`

test('Markdown → Yjs 는 Tiptap 노드 이름으로 만든다', () => {
  const doc = new Y.Doc()
  markdownToFragment(sample, doc.getXmlFragment(FRAGMENT_NAME))
  const json = fragmentToJSON(doc.getXmlFragment(FRAGMENT_NAME))
  const types = json.content!.map((n) => n.type)
  assert.deepEqual(types, [
    'heading', 'bulletList', 'heading', 'orderedList', 'blockquote', 'codeBlock', 'horizontalRule', 'paragraph',
  ])
  assert.deepEqual(json.content![0]!.attrs, { level: 1 })
  assert.deepEqual(json.content![5]!.attrs, { language: 'java' })
  const item = json.content![1]!.content![1]!.content![0]!.content!
  assert.deepEqual(item[1], { type: 'text', text: '철수', marks: [{ type: 'bold', attrs: {} }] })
})

test('Markdown → Yjs → Markdown 왕복', () => {
  const doc = new Y.Doc()
  markdownToFragment(sample, doc.getXmlFragment(FRAGMENT_NAME))
  assert.equal(ydocToMarkdown(doc).trim(), sample.trim())
})

test('버전 복원: 다른 문서의 내용으로 통째로 바꾸고, 접속자에게도 업데이트로 전달된다', () => {
  const live = new Y.Doc()
  markdownToFragment('# 지금 내용\n\n바뀐 문단\n', live.getXmlFragment(FRAGMENT_NAME))
  const peer = new Y.Doc()
  Y.applyUpdate(peer, Y.encodeStateAsUpdate(live))
  live.on('update', (u: Uint8Array) => Y.applyUpdate(peer, u))

  const old = new Y.Doc()
  markdownToFragment('# 예전 내용\n\n- 항목\n', old.getXmlFragment(FRAGMENT_NAME))
  live.transact(() => replaceFragment(live.getXmlFragment(FRAGMENT_NAME), old.getXmlFragment(FRAGMENT_NAME)))

  assert.equal(ydocToMarkdown(live), '# 예전 내용\n\n* 항목')
  assert.equal(ydocToMarkdown(peer), '# 예전 내용\n\n* 항목')
})

test('빈 문서는 빈 Markdown', () => {
  assert.equal(ydocToMarkdown(new Y.Doc()), '')
})
