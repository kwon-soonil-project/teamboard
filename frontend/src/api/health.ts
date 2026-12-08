import axios from 'axios'
import { http } from './http'

export interface BackendHealth {
  status: string
  service: string
  time: string
}

export interface CollabHealth {
  status: string
  service: string
  documents: number
  connections: number
}

export async function fetchBackendHealth(): Promise<BackendHealth> {
  const { data } = await http.get<BackendHealth>('/api/health')
  return data
}

/** collab(Hocuspocus) 서버 상태. 개발 중에는 Vite 프록시가 /collab 을 1234 포트로 넘깁니다. */
export async function fetchCollabHealth(): Promise<CollabHealth> {
  const base = import.meta.env.VITE_COLLAB_HTTP_URL ?? '/collab'
  const { data } = await axios.get<CollabHealth>(`${base}/health`, { timeout: 5_000 })
  return data
}
