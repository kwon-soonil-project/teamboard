export interface Config {
  /** 예: https://teamboard.example.com (뒤의 / 는 없어도 됨) */
  baseUrl: string
  apiKey: string
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const baseUrl = env.TEAMBOARD_URL?.trim()
  const apiKey = env.TEAMBOARD_API_KEY?.trim()
  const missing = [!baseUrl && 'TEAMBOARD_URL', !apiKey && 'TEAMBOARD_API_KEY'].filter(Boolean)
  if (missing.length > 0) {
    throw new Error(`환경 변수가 없습니다: ${missing.join(', ')}`)
  }
  return { baseUrl: baseUrl!.replace(/\/+$/, ''), apiKey: apiKey! }
}
