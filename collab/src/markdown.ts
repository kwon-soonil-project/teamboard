/**
 * Yjs 문서(Tiptap 편집기 내용) ↔ Markdown 변환.
 *
 * - 저장할 때: Yjs → Markdown 스냅샷을 만들어 Spring 에 함께 보냅니다(검색·미리보기·버전 비교·내보내기용).
 * - 처음 열 때: 아직 편집한 적 없는 문서(템플릿으로 만든 문서 등)는 Markdown 으로 Yjs 내용을 만듭니다.
 *
 * 편집기는 Tiptap StarterKit 노드 이름(paragraph, heading, bulletList, codeBlock ...)을 쓰고,
 * 변환은 prosemirror-markdown 을 씁니다. 두 쪽 이름이 달라 아래 표로 바꿔 줍니다.
 * Yjs 필드 이름은 Tiptap Collaboration 기본값 'default' 입니다.
 */
import * as Y from 'yjs'
import { Schema, Node as PMNode } from 'prosemirror-model'
import {
  MarkdownParser,
  MarkdownSerializer,
  defaultMarkdownParser,
  defaultMarkdownSerializer,
  schema as mdBaseSchema,
} from 'prosemirror-markdown'

export const FRAGMENT_NAME = 'default'

interface PMJSON {
  type: string
  attrs?: Record<string, unknown>
  content?: PMJSON[]
  text?: string
  marks?: { type: string; attrs?: Record<string, unknown> }[]
}

// prosemirror-markdown 기본 스키마 + 취소선(~~)
const mdSchema = new Schema({
  nodes: mdBaseSchema.spec.nodes,
  marks: mdBaseSchema.spec.marks.addToEnd('strike', {
    parseDOM: [{ tag: 's' }],
    toDOM: () => ['s', 0],
  }),
})

const parser = new MarkdownParser(mdSchema, defaultMarkdownParser.tokenizer, {
  ...defaultMarkdownParser.tokens,
  s: { mark: 'strike' },
})
parser.tokenizer.enable('strikethrough')

const serializer = new MarkdownSerializer(defaultMarkdownSerializer.nodes, {
  ...defaultMarkdownSerializer.marks,
  strike: { open: '~~', close: '~~', mixable: true, expelEnclosingWhitespace: true },
})

/** Tiptap 이름 → prosemirror-markdown 이름 */
const NODE_TO_MD: Record<string, string> = {
  doc: 'doc',
  paragraph: 'paragraph',
  heading: 'heading',
  blockquote: 'blockquote',
  horizontalRule: 'horizontal_rule',
  codeBlock: 'code_block',
  bulletList: 'bullet_list',
  orderedList: 'ordered_list',
  listItem: 'list_item',
  hardBreak: 'hard_break',
  image: 'image',
  text: 'text',
}
const MARK_TO_MD: Record<string, string> = {
  bold: 'strong',
  italic: 'em',
  code: 'code',
  link: 'link',
  strike: 'strike',
}
const NODE_FROM_MD = Object.fromEntries(Object.entries(NODE_TO_MD).map(([k, v]) => [v, k]))
const MARK_FROM_MD = Object.fromEntries(Object.entries(MARK_TO_MD).map(([k, v]) => [v, k]))

// ---------------------------------------------------------------------------
// Yjs → Markdown

/** Y.XmlFragment → ProseMirror JSON (Tiptap 이름 그대로) */
export function fragmentToJSON(fragment: Y.XmlFragment): PMJSON {
  return { type: 'doc', content: childrenToJSON(fragment) }
}

function childrenToJSON(parent: Y.XmlFragment | Y.XmlElement): PMJSON[] {
  const out: PMJSON[] = []
  for (const child of parent.toArray()) {
    if (child instanceof Y.XmlText) {
      for (const op of child.toDelta() as { insert: unknown; attributes?: Record<string, unknown> }[]) {
        if (typeof op.insert !== 'string' || op.insert.length === 0) continue
        const marks = Object.entries(op.attributes ?? {}).map(([type, attrs]) => ({
          type,
          attrs: (attrs ?? {}) as Record<string, unknown>,
        }))
        out.push(marks.length ? { type: 'text', text: op.insert, marks } : { type: 'text', text: op.insert })
      }
    } else if (child instanceof Y.XmlElement) {
      const attrs = child.getAttributes() as Record<string, unknown>
      const node: PMJSON = { type: child.nodeName }
      if (Object.keys(attrs).length) node.attrs = attrs
      const content = childrenToJSON(child)
      if (content.length) node.content = content
      out.push(node)
    }
  }
  return out
}

/** Tiptap JSON → prosemirror-markdown 스키마 노드. 모르는 노드는 글자만 남기고, 모르는 표시(밑줄 등)는 버립니다. */
function toMdNode(json: PMJSON): PMNode | PMNode[] {
  if (json.type === 'text') {
    const marks = (json.marks ?? [])
      .filter((m) => MARK_TO_MD[m.type])
      .map((m) => {
        const type = mdSchema.marks[MARK_TO_MD[m.type]!]!
        return m.type === 'link'
          ? type.create({ href: m.attrs?.href ?? '', title: m.attrs?.title ?? null })
          : type.create()
      })
    return json.text ? mdSchema.text(json.text, marks) : []
  }
  const children = (json.content ?? []).flatMap((c) => toMdNode(c))
  const mdName = NODE_TO_MD[json.type]
  const attrs = json.attrs ?? {}
  switch (mdName) {
    case undefined: {
      // 알 수 없는 블록: 안의 글자만 문단으로
      const inline = children.filter((c) => c.isInline)
      const blocks = children.filter((c) => !c.isInline)
      return inline.length ? [mdSchema.nodes.paragraph!.create(null, inline), ...blocks] : blocks
    }
    case 'heading':
      return mdSchema.nodes.heading!.create({ level: Number(attrs.level ?? 1) }, children)
    case 'code_block':
      return mdSchema.nodes.code_block!.create({ params: String(attrs.language ?? '') }, children)
    case 'ordered_list':
      return mdSchema.nodes.ordered_list!.create({ order: Number(attrs.start ?? 1), tight: true }, children)
    case 'bullet_list':
      return mdSchema.nodes.bullet_list!.create({ tight: true }, children)
    case 'image':
      return mdSchema.nodes.image!.create({ src: attrs.src ?? '', alt: attrs.alt ?? null, title: attrs.title ?? null })
    default:
      return mdSchema.nodes[mdName]!.createAndFill(null, children) ?? mdSchema.nodes[mdName]!.create(null, children)
  }
}

export function fragmentToMarkdown(fragment: Y.XmlFragment): string {
  const doc = toMdNode(fragmentToJSON(fragment)) as PMNode
  return serializer.serialize(doc, { tightLists: true })
}

export function ydocToMarkdown(ydoc: Y.Doc): string {
  return fragmentToMarkdown(ydoc.getXmlFragment(FRAGMENT_NAME))
}

// ---------------------------------------------------------------------------
// Markdown → Yjs

/** prosemirror-markdown 노드 → Tiptap JSON */
function fromMdNode(node: PMNode): PMJSON[] {
  if (node.isText) {
    const marks = node.marks
      .filter((m) => MARK_FROM_MD[m.type.name])
      .map((m) =>
        m.type.name === 'link'
          ? { type: 'link', attrs: { href: m.attrs.href } }
          : { type: MARK_FROM_MD[m.type.name]! },
      )
    return [marks.length ? { type: 'text', text: node.text!, marks } : { type: 'text', text: node.text! }]
  }
  const content: PMJSON[] = []
  node.forEach((child) => content.push(...fromMdNode(child)))
  const name = node.type.name
  if (name === 'image') {
    // 기본 편집기에는 이미지 노드가 없어 링크 글자로 남깁니다.
    const alt = String(node.attrs.alt || node.attrs.src)
    return [{ type: 'text', text: alt, marks: [{ type: 'link', attrs: { href: node.attrs.src } }] }]
  }
  const json: PMJSON = { type: NODE_FROM_MD[name] ?? 'paragraph' }
  if (name === 'heading') json.attrs = { level: node.attrs.level }
  if (name === 'code_block') json.attrs = { language: node.attrs.params || null }
  if (name === 'ordered_list') json.attrs = { start: node.attrs.order }
  if (content.length) json.content = content
  return [json]
}

/** Tiptap JSON 블록들을 fragment 에 넣습니다. Yjs 타입은 문서에 붙은 뒤에만 내용을 넣을 수 있어 두 단계로 나눕니다. */
function insertJSON(target: Y.XmlFragment | Y.XmlElement, nodes: PMJSON[]): void {
  const texts = new Map<Y.XmlText, [string, Record<string, unknown>][]>()
  const children = new Map<Y.XmlElement, PMJSON[]>()
  const items: (Y.XmlElement | Y.XmlText)[] = []
  let currentText: Y.XmlText | null = null
  for (const node of nodes) {
    if (node.type === 'text') {
      if (!currentText) {
        currentText = new Y.XmlText()
        texts.set(currentText, [])
        items.push(currentText)
      }
      const attrs = Object.fromEntries((node.marks ?? []).map((m) => [m.type, m.attrs ?? {}]))
      texts.get(currentText)!.push([node.text ?? '', attrs])
      continue
    }
    currentText = null
    const el = new Y.XmlElement(node.type)
    for (const [k, v] of Object.entries(node.attrs ?? {})) {
      if (v !== null && v !== undefined) el.setAttribute(k, v as string)
    }
    children.set(el, node.content ?? [])
    items.push(el)
  }
  target.insert(target.length, items)
  for (const item of items) {
    if (item instanceof Y.XmlText) {
      for (const [text, attrs] of texts.get(item)!) item.insert(item.length, text, attrs)
    } else {
      insertJSON(item, children.get(item)!)
    }
  }
}

/** Markdown 으로 fragment 내용을 만듭니다(기존 내용 뒤에 붙임). */
export function markdownToFragment(markdown: string, fragment: Y.XmlFragment): void {
  const doc = parser.parse(markdown)
  const blocks: PMJSON[] = []
  doc.forEach((child) => blocks.push(...fromMdNode(child)))
  insertJSON(fragment, blocks)
}

/** fragment 내용을 다른 fragment 의 내용으로 통째로 바꿉니다(버전 복원). */
export function replaceFragment(target: Y.XmlFragment, source: Y.XmlFragment): void {
  if (target.length) target.delete(0, target.length)
  const clones = source.toArray().map((n) => (n as Y.XmlElement | Y.XmlText).clone())
  target.insert(0, clones)
}
