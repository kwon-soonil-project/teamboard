import { describe, expect, it } from 'vitest'
import { findMentionIds, splitMentions, type CommentUser } from '@/api/comments'

const user = (userId: number, name: string): CommentUser => ({
  userId,
  name,
  profileImageUrl: null,
  accountType: 'HUMAN',
})

describe('findMentionIds', () => {
  const members = [
    { userId: 1, name: '김철' },
    { userId: 2, name: '김철수' },
    { userId: 3, name: '리뷰 봇' },
    { userId: 4, name: null },
  ]

  it('본문의 @이름 을 멤버 id 로 바꾸고, 긴 이름을 먼저 맞춘다', () => {
    expect(findMentionIds('@김철수 님, @리뷰 봇 확인해 주세요', members).sort()).toEqual([2, 3])
  })

  it('짧은 이름도 따로 쓰였으면 함께 잡는다', () => {
    expect(findMentionIds('@김철수 @김철', members).sort()).toEqual([1, 2])
  })

  it('@ 없이 이름만 쓰면 멘션이 아니다', () => {
    expect(findMentionIds('김철수 님 확인', members)).toEqual([])
  })
})

describe('splitMentions', () => {
  it('멘션된 사람의 @이름 만 강조 조각으로 나눈다', () => {
    expect(splitMentions('@김철수 확인, @모르는사람 은 그대로', [user(2, '김철수')])).toEqual([
      { text: '@김철수', mention: true },
      { text: ' 확인, @모르는사람 은 그대로', mention: false },
    ])
  })

  it('멘션이 없으면 통째로 돌려준다', () => {
    expect(splitMentions('그냥 댓글', [])).toEqual([{ text: '그냥 댓글', mention: false }])
  })
})
