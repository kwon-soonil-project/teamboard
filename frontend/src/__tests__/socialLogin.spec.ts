import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import SocialLoginButtons from '@/components/auth/SocialLoginButtons.vue'

describe('SocialLoginButtons', () => {
  it('켠 것만 로그인 링크가 되고 나머지는 준비 중으로 막힌다', () => {
    const wrapper = mount(SocialLoginButtons, {
      props: { enabled: 'google' },
      global: { plugins: [ElementPlus] },
    })
    const google = wrapper.get('[data-test="social-google"]')
    expect(google.element.tagName).toBe('A')
    expect(google.attributes('href')).toBe('/oauth2/authorization/google')
    const kakao = wrapper.get('[data-test="social-kakao"]')
    expect(kakao.element.tagName).toBe('SPAN')
    expect(kakao.attributes('aria-disabled')).toBe('true')
  })
})
