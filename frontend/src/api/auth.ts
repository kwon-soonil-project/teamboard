import { http } from './http'

/** HUMAN 은 사람, AGENT 는 AI 에이전트 팀원 (화면에서 "AI" 배지) */
export type AccountType = 'HUMAN' | 'AGENT'

export interface User {
  id: number
  email: string
  name: string
  profileImageUrl: string | null
  accountType: AccountType
}

export interface TokenResponse {
  accessToken: string
  tokenType: 'Bearer'
  /** 액세스 토큰 유효 시간(초) */
  expiresIn: number
  user: User
}

export interface SignupPayload {
  email: string
  password: string
  name: string
}

export interface LoginPayload {
  email: string
  password: string
}

export async function signup(payload: SignupPayload): Promise<TokenResponse> {
  const { data } = await http.post<TokenResponse>('/api/v1/auth/signup', payload)
  return data
}

export async function login(payload: LoginPayload): Promise<TokenResponse> {
  const { data } = await http.post<TokenResponse>('/api/v1/auth/login', payload)
  return data
}

/** 리프레시 토큰은 HttpOnly 쿠키로 자동 전송됩니다. */
export async function refresh(): Promise<TokenResponse> {
  const { data } = await http.post<TokenResponse>('/api/v1/auth/refresh')
  return data
}

export async function logout(): Promise<void> {
  await http.post('/api/v1/auth/logout')
}

export async function fetchMe(): Promise<User> {
  const { data } = await http.get<User>('/api/v1/users/me')
  return data
}
