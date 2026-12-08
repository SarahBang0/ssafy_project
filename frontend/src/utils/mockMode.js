// 가짜 데이터(목) 구역을 켜고 끄는 스위치.
// VITE_USE_MOCK=true면 켜고, false면 끈다. 값이 없으면 개발 서버(npm run dev)·테스트에서만 켜지고
// 배포 빌드(npm run build)에서는 꺼진다. 꺼지면 목 구역은 「준비 중입니다」로 보인다.
export function isMockEnabled(env) {
  if (env.VITE_USE_MOCK === 'true') return true
  if (env.VITE_USE_MOCK === 'false') return false
  return Boolean(env.DEV)
}

export const USE_MOCK = isMockEnabled(import.meta.env)
