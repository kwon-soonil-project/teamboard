import axios from 'axios'

/** 서버 에러 응답 {code, message} 에서 보여 줄 메시지를 꺼냅니다. */
export function apiMessage(err: unknown, fallback = '요청을 처리하지 못했습니다.'): string {
  if (axios.isAxiosError<{ message?: string }>(err)) return err.response?.data?.message ?? fallback
  return fallback
}

export function apiCode(err: unknown): string | undefined {
  if (axios.isAxiosError<{ code?: string }>(err)) return err.response?.data?.code
  return undefined
}
