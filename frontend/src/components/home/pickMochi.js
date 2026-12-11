// 홈 추천 공고 카드 위에 앉는 찰떡 그림 (FR-BID-01.21).
// 투명 배경 찰떡 public/hero/hero-mochi-alpha.png (800×679). 그림 경로는 이 한 줄이다.
const pickMochi = '/hero/hero-mochi-alpha.png'

// FR-BID-01.37 L1: 3D 찰떡(heroScene 작은 찰떡 모드)을 그림자까지 그 캔버스 칸(.pick__stage) 그대로 찍은 투명 그림 (732×590, 1920 화면 3배).
// 3D가 뜨기 전 · 3D를 안 쓰는 화면에서 이 그림을 보이고, 3D가 뜨면 같은 자리 · 크기에서 겹쳐 바꾼다. 위 PNG는 칸 크기 · 3D 자리 기준(frame)으로만 쓴다.
export const pickMochiPoster = '/hero/pick-mochi-3d.png'

export default pickMochi
