// 이 브라우저가 WebGL로 그릴 수 있는지 (3D 장면 heroScene.js를 불러오기 전에 본다). 히어로 · 추천 카드가 함께 쓴다
export function hasWebGL() {
  if (typeof window === 'undefined' || !window.WebGLRenderingContext) return false
  try {
    const canvas = document.createElement('canvas')
    return Boolean(canvas.getContext('webgl2') || canvas.getContext('webgl'))
  } catch {
    return false
  }
}
