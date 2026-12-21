// 홈 히어로 찰떡 3D 장면 (FR-BID-01.26, D-98). HomeHeroVisual.vue가 import()로만 부른다:
// 이 파일과 three · 모델은 3D를 쓸 수 있는 화면(960px 이상 · 움직임 줄이기 아님 · WebGL)에서만 내려받는다.
// 3D 그림 자체는 테스트하지 않는다 (D-98 4). 모델은 블렌더 hero.blend 1.7초 자세에서 내보낸 glb로,
// 모양 변형 6개(Basis · Squash · Cube · Plate · Slab · Blob)를 morph target으로 담았다.
// 움직임(지시 17): hero.blend의 17초(408프레임 · 24fps) 키 애니메이션을 glb에 함께 담아 AnimationMixer로 계속 돌린다
// (숨쉬기 → 네모 → 뛰어 한 바퀴 → 흰 판 → 종이 28장이 쌓임 → 큐브에서 머묾 → 다시 찰떡, 빠르기는 heroTimeline.js). glTF가 못 담는 재질 값(유리 → 흰 종이 paper_mix ·
// 키 조명 세기 · 껍질 높이)은 뿌리 노드 extras(heroAnim)에 프레임마다 있어 같은 시각으로 읽는다. 잡으면 움직임을
// 0.35초에 걸쳐 쉬는 자세(돔)로 내려놓고 멈추며, 놓으면 출렁인 뒤 찰떡 구간이면 그 자리에서, 아니면 316프레임(찰떡이 다시
// 된 곳)부터 이어 간다.
// 잡아당기기(지시 10-3 추가-3): 누른 채 끌면 누른 자리 가까이의 껍질 · 속살 · 눈 정점이 거리에 따라 마우스 쪽으로
// 끌려온다(정점 셰이더 heroPull). 바닥은 붙어 있고, 많이 끌수록 가늘어지며, 놓으면 스프링으로 출렁이다 멈춘다.
// 뒤 빛(지시 10-3 추가): 히어로 구역 전체를 덮는 캔버스에 옅은 빛 덩어리 셋 · 궤도 선 다섯 · 빛 점 54개 ·
// 첫 고리를 따라 도는 작은 빛(껍질 반사가 바뀐다). 3D를 못 쓰는 화면의 빛 덩어리는 HomeHeroVisual.vue의 CSS.
// 질감(지시 10-4): 블렌더 poster와 같게. 반사 · 주변광은 hero.blend의 조명 · 월드를 찰떡 자리에서 구운 환경 맵,
// 껍질은 투과 유리(블렌더 값: 거칠기 0.03 · IOR 1.45 · 가장자리에만 얇은 막 무지갯빛), 속살은 하얀 무광,
// 바닥 그림자는 같은 장면을 위에서 구운 그림자 받이 그림. 블렌더 Standard 보기처럼 톤 매핑 없이 그린다.
import * as THREE from 'three'
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js'
import { HDRLoader } from 'three/addons/loaders/HDRLoader.js'
import { ANIM_FPS, stepTimeline } from './heroTimeline.js'

const MODEL_SRC = '/hero/hero-mochi.glb'
const ENV_SRC = '/hero/hero-env.hdr' // 1024×512 등장방형, 찰떡 가운데(높이 0.7)에서 본 hero.blend 조명 · 바닥 · 월드
// 위에서 본 바닥 그림자 · 빛 얼룩 5m × 5m (블렌더 그림자 받이, 1024px). 모양마다 하나: 돔 · 네모 · 흰 판 · 종이 더미 (지시 17)
const SHADOW_SRCS = ['dome', 'cube', 'plate', 'stack'].map(
  (name) => `/hero/hero-shadow-${name}.webp`,
)
const SHADOW_CENTER = [0.43, -0.06] // 그림자 그림 가운데 (three x · z)
const SHADOW_SIZE = 5
// 그림 가장자리 알파가 0이 아니라 판 경계가 선으로 보여서(BUG-1602), 판 가장자리 바깥 띠(판 크기의 18%)에서 알파를 0으로 줄인다
export const SHADOW_FADE_BAND = 0.18

const smoothstep01 = (edge1, x) => {
  const t = Math.min(Math.max(x / edge1, 0), 1)
  return t * t * (3 - 2 * t)
}

// 그림자 판 위 한 점(uv 0~1)의 알파 배율: 가장자리 0 · 띠 안쪽부터 1. 셰이더(createShadowMaterial)와 같은 식
export function shadowEdgeFade(u, v) {
  const edge = (t) => smoothstep01(SHADOW_FADE_BAND, Math.min(t, 1 - t))
  return edge(u) * edge(v)
}

// BUG-1694: 크기 조절 중 캔버스 크기 맞춤을 묶는 시간(ms)
export const RESIZE_DEBOUNCE_MS = 120

// 부를 때마다 기다리는 시간을 새로 세어, 마지막 호출 뒤 wait ms에 fn을 한 번만 부른다
export function debounceResize(fn, wait) {
  let timer = null
  return {
    schedule() {
      clearTimeout(timer)
      timer = setTimeout(() => {
        timer = null
        fn()
      }, wait)
    },
    cancel() {
      clearTimeout(timer)
      timer = null
    },
  }
}

// 바닥 그림자 머티리얼: 그림 그대로 + 가장자리 페이드. 가운데 영역은 알파 1배라 그림자 모양 · 진하기는 그대로다
export function createShadowMaterial(texture) {
  const material = new THREE.MeshBasicMaterial({
    map: texture,
    blending: THREE.CustomBlending,
    blendSrc: THREE.SrcAlphaFactor,
    blendDst: THREE.OneMinusSrcAlphaFactor,
    blendSrcAlpha: THREE.OneFactor,
    blendDstAlpha: THREE.OneMinusSrcAlphaFactor,
    depthWrite: false,
  })
  material.onBeforeCompile = (shader) => {
    const band = Number.isInteger(SHADOW_FADE_BAND)
      ? `${SHADOW_FADE_BAND}.0`
      : `${SHADOW_FADE_BAND}`
    shader.fragmentShader = shader.fragmentShader.replace(
      '#include <map_fragment>',
      `#include <map_fragment>
      vec2 shadowEdge = min(vMapUv, 1.0 - vMapUv);
      diffuseColor.a *= smoothstep(0.0, ${band}, shadowEdge.x) * smoothstep(0.0, ${band}, shadowEdge.y);`,
    )
  }
  return material
}

// 마우스 쪽으로 돌리는 최대 각도(라디안)와 따라가는 빠르기(1초에 남은 거리의 몇 배를 줄이나)
const MAX_YAW = (15 * Math.PI) / 180
const MAX_PITCH = (8 * Math.PI) / 180
const MAX_ROLL = (5 * Math.PI) / 180
const FOLLOW_RATE = 5
const RETURN_RATE = 1.2
// 블렌더 움직임 (지시 17): 24fps, 쉬는 자세는 42프레임, 놓은 뒤 이어 갈 찰떡 구간, 잡고 놓을 때 넘어가는 빠르기
// 빠르기(바뀌는 구간 1.75배 · 큐브에서 머묾 · 큐브 → 찰떡 천천히)는 heroTimeline.js가 계산한다 (FR-BID-01.30)
const ANIM_REST = 42
const ANIM_MOCHI = [
  [1, 95],
  [316, 408],
]
const ANIM_RESUME = 316
const ANIM_GRAB_RATE = 9 // 잡을 때: 약 0.35초에 움직임이 멈추고 돔으로
const ANIM_RESUME_RATE = 4 // 놓은 뒤: 약 0.7초에 다시 움직임으로
const ANIM_RESUME_DELAY = 0.9 // 놓고 이만큼(초) 출렁인 뒤 움직임을 되살린다
const KEY_LIGHT_BOOST = 0.25 // 블렌더 키 조명 248 → 450(흰 판 구간)일 때 환경 빛을 더 밝히는 비율

// 잡아당기기 (스프링: 진동수 Hz, 감쇠비 ζ. ζ가 작을수록 더 출렁인다). 길이는 찰떡 키(h) · 반폭(r) 기준
const PULL_RADIUS = 0.42 // 끌려오는 범위(가우스 반경, r 비율): 누른 곳 가까이는 많이, 멀수록 적게
const PULL_MAX = 0.4 // 가장 많이 늘어나는 길이(h 비율). 넘으면 더 늘지 않는다
const PULL_THIN = 0.5 // 가장 많이 끌었을 때 늘어난 부분이 가늘어지는 비율
const DRAG_SPRING = { hz: 7, zeta: 0.85 } // 끄는 동안: 마우스를 바로 따라온다
const RELEASE_SPRING = { hz: 3.2, zeta: 0.16 } // 놓으면: 고무줄처럼 돌아와 몇 번 출렁이고 멈춘다
const HOVER_PULL = 0.04 // 누르지 않고 가까이 오면 그쪽 껍질이 끌려오는 길이(h 비율)
const HOVER_REACH = 0.6 // 껍질 바깥 이만큼(r 비율) 안으로 오면 끌리기 시작한다
const HOVER_SPRING = { hz: 3, zeta: 0.7 }
const SHIFT_MAX = 0.1 // 마우스 쪽으로 몸이 옮겨 가는 거리(m). 뒤 빛은 이보다 적게 움직인다
// 작은 찰떡 모드 (FR-BID-01.31, 로그인 후 홈 추천 카드): 찰떡 그림(hero-mochi-alpha.png 800×679)에서 찰떡이 차지하는 자리
// (불투명 부분: 왼쪽 57 · 오른쪽 743 · 아래 597px)에 3D 찰떡을 맞추고, 쉬는 자세에서 천천히 숨쉬기만 한다
const MINI_FIT = { left: 57 / 800, right: 743 / 800, bottom: 597 / 679 }
const MINI_BREATH = { seconds: 3.6, amount: 0.018 } // 한 번 숨쉬는 초, 키가 늘고 주는 비율
const HALO_FOLLOW = 0.35 // 선 · 빛 점이 찰떡 회전을 따라가는 비율 (깊이감: 찰떡보다 적게)
const GLOW_SHIFT = 0.006 // 빛 덩어리가 마우스에 따라 움직이는 거리(칸 폭 비율) — 찰떡(약 0.015)보다 적게
const ENV_SWAY = 0.35 // 반사 환경이 천천히 흔들리는 폭(라디안, 32초에 한 번)

// 궤도 선 (찰떡 반폭 r · 키 h 기준, 중심은 찰떡). 1920에서 r ≈ 200px라 가장 큰 고리는 히어로 높이를 넘는다.
// spin: 한 바퀴 초(음수면 반대로), head: 선 위 짧은 빛이 한 바퀴 도는 초
// FR-BID-01.61 6번(12/18 예진 정정): 가장 안쪽 0번은 그리지 않는다(hidden, 고리 길은 껍질 반사 빛 glint가 그대로 쓴다).
// 그다음 1 · 2번은 진하기 절반(0.42 → 0.21, 0.38 → 0.19). 바깥 3 · 4번은 그대로.
// 7번(12/18 14:38 예진 캡처 표시 ②): 큐브 위를 지나는 1번도 그리지 않는다.
export const RINGS = [
  {
    rx: 1.6,
    rz: 1.3,
    y: 0.5,
    tilt: [0.22, -0.14],
    spin: 120,
    head: 13,
    color: [0.62, 0.69, 0.73],
    opacity: 0.5,
    hidden: true,
  },
  {
    rx: 2.5,
    rz: 2.0,
    y: 0.62,
    tilt: [0.36, 0.16],
    spin: -160,
    head: 19,
    color: [0.33, 0.69, 0.76],
    opacity: 0.21,
    hidden: true,
  },
  {
    rx: 3.6,
    rz: 2.9,
    y: 0.35,
    tilt: [0.14, -0.08],
    spin: 210,
    head: 26,
    color: [0.68, 0.74, 0.78],
    opacity: 0.19,
  },
  {
    rx: 5.0,
    rz: 4.0,
    y: 0.75,
    tilt: [0.42, 0.1],
    spin: -260,
    head: 34,
    color: [0.45, 0.75, 0.8],
    opacity: 0.32,
  },
  {
    rx: 6.8,
    rz: 5.4,
    y: 0.2,
    tilt: [0.26, -0.2],
    spin: 320,
    head: 45,
    color: [0.7, 0.75, 0.79],
    opacity: 0.28,
  },
]
const GLINT_POWER = 1.4 // 첫 고리를 따라 도는 작은 빛의 세기
const FREE_DOTS = 40 // 히어로 전체에 떠다니는 빛 점
export const RING_DOTS = [0, 0, 3, 3, 2] // 궤도 선을 따라 움직이는 빛 점 (그리지 않는 0 · 1번 위에는 없다)
// 가만히 있을 때는 30fps, 마우스 · 출렁임이 있을 때는 60fps로 그린다 (120Hz 화면에서도 더 그리지 않는다)
const IDLE_FPS = 30
// 질감 (지시 10-4): 해 세기(블렌더 W/m²), 속살이 스스로 밝히는 정도, 그리는 해상도 상한, 투과 그림 크기
const SUN_POWER = 1.6
const FLESH_GLOW = 0.03
const PIXEL_RATIO_MAX = 2 // 레티나에서도 흐리지 않게 (지시 17)
const TRANSMISSION_SCALE = 1
// 껍질 가장자리 유리 빛깔 (poster에서 잰 테두리 색 ÷ 바탕색 0.7~0.78에서, 지시 15로 잿빛을 덜어 밝게)
const RIM_TINT = [0.86, 0.88, 0.92]
// 가장자리 무지갯빛 (지시 15): poster 테두리의 보라 · 파랑 · 노랑 기운을 얇은 막 두께 물결에 따라 비친 빛에 입히는 세기
const RIM_RAINBOW = 0.22
const CUBE_THICKNESS = 0.9 // 네모 · 덩어리 모양일 때 더하는 투과 두께 (지시 18)
const SHELL_THICKNESS = 0.03 // 아주 얇은 벽: 분산(dispersion)이 보일 만큼만, 속살은 거의 부풀지 않는다
// 글 · 검색창 뒤 옅게 (지시 10-4): 선 · 점은 20%, 빛 덩어리는 20%만 남기고, 묶음 밖 96px에 걸쳐 되살린다
const GUARD_LINE = 0.2
const GUARD_GLOW = 0.2
const GUARD_SOFT = 96
const ACTIVE_FPS = 60
const ACTIVE_HOLD = 1.5 // 마지막 마우스 움직임 뒤 60fps를 유지하는 초

// 감쇠 스프링 한 단계 (반암시적 오일러, 3차원). s = { x: Vector3, v: Vector3 }
const springForce = new THREE.Vector3()
function springStep(s, target, { hz, zeta }, dt) {
  const w = 2 * Math.PI * hz
  springForce
    .subVectors(s.x, target)
    .multiplyScalar(-w * w)
    .addScaledVector(s.v, -2 * zeta * w)
  s.v.addScaledVector(springForce, dt)
  s.x.addScaledVector(s.v, dt)
}

// three 장면을 host 안에 만들고 정리 함수를 돌려준다. 어느 단계에서든 실패하면 throw → 부른 쪽이 영상으로.
// host: 캔버스를 넣을 칸(히어로 구역 전체), frame: 찰떡을 그릴 16:9 칸(poster · 영상과 같은 자리 · 크기),
// area: 마우스를 듣는 히어로 영역, guard: 글 · 검색창 묶음(그 뒤의 빛 · 선 · 점을 옅게), isCancelled: 그사이 컴포넌트가 사라졌는지,
// onLost: 그리는 중 WebGL 문맥을 잃었을 때(정리는 여기서 끝낸 뒤 부른다).
// mini(FR-BID-01.31): 작은 찰떡 모드. frame은 찰떡 그림(PNG) 칸이고 찰떡을 그 자리 · 크기에 그린다. 뒤 빛 · 궤도 선 · 변신 움직임은 없고
// 쉬는 자세에서 숨쉬기 · 잡아당기기만 한다. host는 잡아당긴 모양이 잘리지 않게 frame보다 조금 넓은 칸, area는 눌림을 받는 칸이다.
export async function startHeroScene({
  host,
  frame = host,
  area,
  guard = null,
  mini = false,
  isCancelled = () => false,
  onLost = () => {},
}) {
  const textureLoader = new THREE.TextureLoader()
  const [gltf, envMap, ...shadowTextures] = await Promise.all([
    new GLTFLoader().loadAsync(MODEL_SRC),
    new HDRLoader().loadAsync(ENV_SRC),
    ...SHADOW_SRCS.map((src) => textureLoader.loadAsync(src)),
  ])
  if (isCancelled()) {
    disposeScene(gltf.scene)
    envMap.dispose()
    shadowTextures.forEach((texture) => texture.dispose())
    return null
  }

  let renderer
  try {
    renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true })
  } catch (error) {
    disposeScene(gltf.scene)
    envMap.dispose()
    shadowTextures.forEach((texture) => texture.dispose())
    throw error
  }
  renderer.setClearColor(0x000000, 0)
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, PIXEL_RATIO_MAX))
  // 블렌더 보기 변환이 Standard(곡선 없이 자름)라 톤 매핑을 쓰지 않는다
  renderer.toneMapping = THREE.NoToneMapping
  // 껍질 너머(속살 · 눈 · 뒤 빛)를 그리는 투과용 그림 크기 (눈이 흐려지지 않게 화면과 같게)
  renderer.transmissionResolutionScale = TRANSMISSION_SCALE
  const canvas = renderer.domElement
  canvas.setAttribute('aria-hidden', 'true')
  canvas.className = 'hero-visual__canvas'

  const scene = new THREE.Scene()
  const pmrem = new THREE.PMREMGenerator(renderer)
  envMap.mapping = THREE.EquirectangularReflectionMapping
  const envTexture = pmrem.fromEquirectangular(envMap).texture
  envMap.dispose()
  scene.environment = envTexture

  // 블렌더 카메라와 같은 각도 (블렌더 Z 위 → three Y 위: (x, y, z) → (x, z, -y)).
  // 블렌더는 50mm · 센서 폭 36mm를 가로에 맞춘다 → 16:9에서 세로 화각 22.9도.
  const camera = new THREE.PerspectiveCamera(22.9, 16 / 9, 0.1, 50)
  camera.position.set(0, 2.793, 8.999)
  camera.rotation.set(-(Math.PI / 2 - 1.3614), 0, 0)

  // 빛: area 조명 세 개(키 · 채움 · 테두리)와 월드는 환경 맵에 들어 있다. 해(Sun_Window 1.5 + 속살만 받는 Sun_Flesh 0.27)만
  // 따로 둔다 (블렌더 회전 (0.89, 0, -135°) → 왼쪽 뒤 위에서 온다)
  const sun = new THREE.DirectionalLight(0xffffff, SUN_POWER)
  sun.position.set(-0.55, 0.63, -0.55).multiplyScalar(10)
  scene.add(sun)

  const materials = {
    // 유리 껍질 (블렌더 M_Shell: 투과 1 · 거칠기 0.03 · IOR 1.45, R/G/B를 1.444/1.45/1.456으로 나눠 퍼뜨림,
    // 가장자리에만 두께 200~800nm · IOR 1.33 얇은 막 → 아래 glassShell)
    Chaltteok: new THREE.MeshPhysicalMaterial({
      color: 0xffffff,
      metalness: 0,
      roughness: 0.03,
      ior: 1.45,
      transmission: 1,
      thickness: SHELL_THICKNESS,
      dispersion: 0.6,
      // 두꺼운 곳(네모일 때 두께를 늘림)을 지나는 빛은 유리처럼 살짝 푸른 잿빛으로 (얇은 껍질에서는 거의 0)
      attenuationColor: new THREE.Color().setRGB(0.78, 0.84, 0.88),
      attenuationDistance: 1.2,
      iridescence: 1,
      iridescenceIOR: 1.33,
      iridescenceThicknessMinimum: 200,
      iridescenceThicknessMaximum: 800,
      specularIntensity: 1,
      // 껍질 너머가 빈 곳(속살 밖 테두리)은 투과 그림이 반투명이라, 캔버스(premultiplied)에 맞게 색에 알파를 곱해 내보낸다.
      // 안 곱하면 바탕과 더해져 테두리가 하얗게 타 버린다
      premultipliedAlpha: true,
    }),
    // 속살 (블렌더 M_Flesh: (1, 0.975, 0.95) · 거칠기 0.45 · 속 산란 0.4 · 결 0.15). 속 산란 대신 같은 색을 조금 스스로 밝혀
    // 그늘이 회색으로 가라앉지 않게 한다
    Flesh: new THREE.MeshPhysicalMaterial({
      color: new THREE.Color().setRGB(1, 0.975, 0.95),
      roughness: 0.45,
      sheen: 0.15,
      sheenColor: 0xffffff,
      emissive: new THREE.Color().setRGB(1, 0.975, 0.95),
      emissiveIntensity: FLESH_GLOW,
    }),
    // 종이 (블렌더 M_Paper: 흰 종이, 변신 중 판 위로 날아와 쌓인다)
    Paper: new THREE.MeshStandardMaterial({
      color: new THREE.Color().setRGB(0.96, 0.96, 0.95),
      roughness: 0.6,
    }),
    // 눈 (블렌더 M_Eye: 거의 검정 · 거칠기 0.12 · 코트 1)
    Eye: new THREE.MeshPhysicalMaterial({
      color: new THREE.Color().setRGB(0.008, 0.008, 0.01),
      roughness: 0.12,
      clearcoat: 1,
      clearcoatRoughness: 0.03,
    }),
  }
  glassShell(materials.Chaltteok)
  // 잡아당기기: 세 재질이 같은 값(잡은 점 · 끌린 길이)을 함께 쓴다
  const pull = {
    uGrab: { value: new THREE.Vector3(0, 0.7, 1) },
    uPull: { value: new THREE.Vector3() },
    uPullRadius: { value: PULL_RADIUS },
    uPullThin: { value: 0 },
  }
  // 종이는 잡아당기지 않는다 (잡으면 움직임이 내려놓여 종이는 사라진다)
  for (const [name, material] of Object.entries(materials)) {
    if (name !== 'Paper') pullable(material, pull, name)
  }
  const model = gltf.scene
  const unused = []
  model.traverse((obj) => {
    if (!obj.isMesh) return
    obj.material?.dispose()
    if (obj.name === 'AirPocket') {
      // 블렌더에서도 거의 투명한 층이라 three에서는 그리지 않는다
      unused.push(obj)
    } else if (obj.name.startsWith('Eye')) {
      obj.material = materials.Eye
    } else if (obj.name.startsWith('Paper')) {
      obj.material = materials.Paper
    } else {
      obj.material = materials[obj.name] ?? materials.Flesh
    }
  })
  for (const obj of unused) {
    obj.geometry.dispose()
    obj.removeFromParent()
  }
  // 모양 변형은 모두 0(Basis 돔)에서 시작한다. 이 상태가 움직임을 내려놓았을 때(가중치 0)의 쉬는 자세다
  model.traverse((obj) => {
    if (obj.isMesh && obj.morphTargetInfluences) obj.morphTargetInfluences.fill(0)
  })
  // 블렌더 움직임: 물체마다 나뉜 클립을 한 클립으로 합쳐 같은 시각으로 돌린다
  const mixer = new THREE.AnimationMixer(model)
  const clip = new THREE.AnimationClip(
    'hero',
    -1,
    gltf.animations.flatMap((c) => c.tracks),
  )
  const action = mixer.clipAction(clip)
  action.play()
  const anim = mini
    ? { weight: 0, speed: 0, toWeight: 0, toSpeed: 0, rate: ANIM_RESUME_RATE, resumeAt: 0 }
    : { weight: 1, speed: 1, toWeight: 1, toSpeed: 1, rate: ANIM_RESUME_RATE, resumeAt: 0 }
  let timelinePhase = null // 큐브에서 머묾 · 큐브 → 찰떡 천천히 (heroTimeline.js)
  const frames = readHeroFrames(model)
  // 모델 원점은 바닥 가운데. pivot: 마우스 쪽으로 돌리기 · 옮기기
  const pivot = new THREE.Group()
  pivot.add(model)
  scene.add(pivot)
  // 찰떡 위에 포인터가 있는지 (껍질에 광선을 쏴서 본다). 크기(r · h)는 껍질 기본 모양으로 잰다
  const shell = model.getObjectByName('Chaltteok')
  const raycaster = new THREE.Raycaster()
  const ndc = new THREE.Vector2()
  const shellBox = shell
    ? new THREE.Box3().setFromBufferAttribute(shell.geometry.attributes.position)
    : new THREE.Box3(new THREE.Vector3(-1, 0, -1), new THREE.Vector3(1, 1.4, 1))
  const mochiR = (shellBox.max.x - shellBox.min.x) / 2
  const mochiH = shellBox.max.y - shellBox.min.y
  pull.uPullRadius.value = PULL_RADIUS * mochiR

  // 바닥 그림자: 블렌더 그림자 받이를 위에서 구운 그림 (해 · area 조명이 만든 부드럽고 긴 그림자 + 껍질이 모은 빛 얼룩).
  // 불투명 목록에서 빛 덩어리 다음 · 찰떡 앞에 섞어 그려, 껍질 너머로 비쳐 보이는 그림에도 들어가게 한다.
  // 모양(돔 · 네모 · 흰 판 · 종이 더미)마다 구운 넷을 지금 모양 가중치만큼 겹친다 (지시 17)
  const shadowGeometry = new THREE.PlaneGeometry(SHADOW_SIZE, SHADOW_SIZE)
  const shadows = shadowTextures.map((texture) => {
    texture.colorSpace = THREE.SRGBColorSpace
    const mesh = new THREE.Mesh(shadowGeometry, createShadowMaterial(texture))
    mesh.rotation.x = -Math.PI / 2
    mesh.position.set(SHADOW_CENTER[0], 0.001, SHADOW_CENTER[1])
    mesh.renderOrder = -5
    scene.add(mesh)
    return mesh
  })
  const morphIndex = (name) => shell?.morphTargetDictionary?.[name] ?? -1
  const shapeIndex = ['Cube', 'Plate', 'Slab', 'Blob'].map(morphIndex)
  let mochiness = 1 // 지금 모양이 찰떡(돔)에 얼마나 가까운지: 가까이 올 때 끌리는 정도에 곱한다

  // 뒤 빛: 빛 덩어리(맨 먼저 그린다) · 궤도 선 · 빛 점 · 선을 따라 도는 작은 빛
  // 글 · 검색창 묶음 자리 (빛 · 선 · 점을 그 뒤에서 옅게): resize에서 잰다
  const veil = {
    uGuard: { value: new THREE.Vector4(-1e5, -1e5, -1e5, -1e5) },
    uGuardSoft: { value: 1 },
  }
  const glow = mini ? null : createGlow(veil)
  if (glow) scene.add(glow.mesh)
  const halo = mini ? null : createHalo(model, veil)
  if (halo) scene.add(halo.group)
  // 작은 찰떡: 16:9 카메라 칸에서 찰떡 왼쪽 · 오른쪽 · 앞 아래 끝이 있는 자리(칸 폭 · 높이 비율)
  const miniSpan = mini ? measureMochi(camera, mochiR, mochiH) : null

  host.appendChild(canvas)

  // 크기 맞추기
  const bufferSize = new THREE.Vector2()
  // 캔버스는 히어로 구역 전체, 카메라는 frame 칸을 기준으로 둔다 (setViewOffset: 칸 밖까지 넓혀 그린다)
  function resize() {
    const w = host.clientWidth
    const h = host.clientHeight
    if (!w || !h) return
    const hostBox = host.getBoundingClientRect()
    const frameBox = frame.getBoundingClientRect()
    const fw = frameBox.width || w
    const fh = frameBox.height || h
    renderer.setSize(w, h, false)
    if (miniSpan) {
      // 찰떡 그림의 찰떡 폭 · 아래 끝에 맞도록 16:9 카메라 칸을 정한다
      const cw = ((MINI_FIT.right - MINI_FIT.left) * fw) / (miniSpan.right - miniSpan.left)
      const ch = (cw * 9) / 16
      const cl = frameBox.left + MINI_FIT.left * fw - miniSpan.left * cw
      const ct = frameBox.top + MINI_FIT.bottom * fh - miniSpan.bottom * ch
      camera.setViewOffset(cw, ch, hostBox.left - cl, hostBox.top - ct, w, h)
      return
    }
    camera.setViewOffset(fw, fh, hostBox.left - frameBox.left, hostBox.top - frameBox.top, w, h)
    renderer.getDrawingBufferSize(bufferSize)
    halo.resize((fh * bufferSize.y) / h, camera.fov)
    glow.resize(bufferSize, w, h)
    const scale = bufferSize.x / w
    const g = guard?.getBoundingClientRect()
    if (g?.width) {
      const bottom = hostBox.top + h
      veil.uGuard.value.set(
        (g.left - hostBox.left) * scale,
        (bottom - g.bottom) * scale,
        (g.right - hostBox.left) * scale,
        (bottom - g.top) * scale,
      )
    }
    veil.uGuardSoft.value = GUARD_SOFT * scale
  }
  resize()
  // BUG-1694: 크기 조절 중에는 120ms 묶어 마지막에 한 번만 맞춘다 (첫 맞춤은 위에서 바로)
  const resizeDebounce = debounceResize(resize, RESIZE_DEBOUNCE_MS)
  const scheduleResize = () => resizeDebounce.schedule()
  const resizeObserver =
    typeof window.ResizeObserver === 'function' ? new window.ResizeObserver(scheduleResize) : null
  resizeObserver?.observe(host)
  if (frame !== host) resizeObserver?.observe(frame)
  if (guard) resizeObserver?.observe(guard)
  if (!resizeObserver) window.addEventListener('resize', scheduleResize)

  // 마우스: 히어로 영역 안에서 포인터 쪽으로 돌리고 기울인다. 찰떡을 누른 채 끌면 잡아당긴다
  const zone = area ?? host
  const target = { yaw: 0, pitch: 0, roll: 0 }
  const current = { yaw: 0, pitch: 0, roll: 0 }
  let pointerInside = false
  let lastPointer = -Infinity
  // 끌린 길이(모델 좌표) 스프링과 목표, 지금 쓰는 스프링
  const pullState = { x: new THREE.Vector3(), v: new THREE.Vector3() }
  const pullTarget = new THREE.Vector3()
  let pullSpring = HOVER_SPRING
  let drag = null // { plane } 끄는 중
  let releasing = false // 놓은 뒤 출렁이는 중 (잡은 점을 옮기지 않는다)
  const camDir = new THREE.Vector3()
  const hitPoint = new THREE.Vector3()
  const local = new THREE.Vector3()
  const mochiCenter = new THREE.Vector3(0, mochiH * 0.32, 0) // 껍질을 타원체로 볼 때 가운데 (모델 좌표)
  const mochiSemi = new THREE.Vector3(mochiR, mochiH * 0.68, mochiR)
  const centerPlane = new THREE.Plane()
  const maxPull = PULL_MAX * mochiH

  function aimRay(event) {
    const box = host.getBoundingClientRect()
    if (!box.width || !box.height) return false
    ndc.set(
      ((event.clientX - box.left) / box.width) * 2 - 1,
      -((event.clientY - box.top) / box.height) * 2 + 1,
    )
    pivot.updateMatrixWorld(true)
    raycaster.setFromCamera(ndc, camera)
    return true
  }
  function hitMochi(event) {
    if (!shell || !aimRay(event)) return null
    return raycaster.intersectObject(shell, false)[0] ?? null
  }
  // 끌 때: 잡은 점을 지나 카메라를 보는 평면 위로 포인터를 옮기고, 잡은 점에서 그곳까지(최대 maxPull)
  function dragTo(event) {
    if (!aimRay(event) || !raycaster.ray.intersectPlane(drag.plane, hitPoint)) return
    shell.worldToLocal(local.copy(hitPoint))
    pullTarget.subVectors(local, pull.uGrab.value)
    const length = pullTarget.length()
    // 한계에 가까울수록 덜 늘어나고, 넘으면 더 늘지 않는다
    if (length > 1e-6) pullTarget.setLength(maxPull * Math.tanh(length / maxPull))
  }
  // 누르지 않고 가까이 올 때: 찰떡 가운데를 지나는 평면에서 포인터 쪽 껍질을 살짝 끌어온다
  function hoverTo(event) {
    if (!aimRay(event)) return
    camera.getWorldDirection(camDir)
    centerPlane.setFromNormalAndCoplanarPoint(camDir, shell.localToWorld(local.copy(mochiCenter)))
    if (!raycaster.ray.intersectPlane(centerPlane, hitPoint)) return
    shell.worldToLocal(local.copy(hitPoint)).sub(mochiCenter)
    const reach = local.clone().divide(mochiSemi).length() // 1이면 껍질 가장자리
    if (reach < 1e-3) {
      pullTarget.set(0, 0, 0)
      return
    }
    const strength =
      (1 - THREE.MathUtils.smoothstep(reach - 1, 0, HOVER_REACH)) *
      THREE.MathUtils.smoothstep(reach, 0.35, 0.85)
    if (!releasing) pull.uGrab.value.copy(local).divideScalar(reach).add(mochiCenter)
    pullTarget
      .copy(local)
      .normalize()
      .multiplyScalar(HOVER_PULL * mochiH * strength * mochiness)
  }

  function onPointerMove(event) {
    const isMouse =
      !event.pointerType || event.pointerType === 'mouse' || event.pointerType === 'pen'
    if (!isMouse) return
    pointerInside = true
    lastPointer = performance.now()
    if (drag) {
      dragTo(event)
      return
    }
    const box = frame.getBoundingClientRect()
    const areaBox = zone.getBoundingClientRect()
    const cx = box.left + box.width / 2
    const cy = box.top + box.height / 2
    const nx = Math.max(-1, Math.min(1, (event.clientX - cx) / (areaBox.width / 2 || 1)))
    const ny = Math.max(-1, Math.min(1, (event.clientY - cy) / (areaBox.height / 2 || 1)))
    target.yaw = nx * MAX_YAW
    target.pitch = ny * MAX_PITCH
    target.roll = -nx * MAX_ROLL
    hoverTo(event)
    zone.style.cursor = hitMochi(event) ? 'grab' : ''
  }
  function onPointerLeave() {
    if (drag) return
    target.yaw = target.pitch = target.roll = 0
    pointerInside = false
    pullTarget.set(0, 0, 0)
    zone.style.cursor = ''
  }
  function onPointerDown(event) {
    if (event.button !== undefined && event.button !== 0) return
    const hit = hitMochi(event)
    if (!hit) return
    // 끄는 동안 글자가 선택되거나 페이지가 움직이지 않게
    event.preventDefault()
    zone.setPointerCapture?.(event.pointerId)
    document.documentElement.style.userSelect = 'none'
    zone.style.cursor = 'grabbing'
    camera.getWorldDirection(camDir)
    drag = { plane: new THREE.Plane().setFromNormalAndCoplanarPoint(camDir, hit.point) }
    releasing = false
    pull.uGrab.value.copy(shell.worldToLocal(local.copy(hit.point)))
    pullState.x.set(0, 0, 0)
    pullTarget.set(0, 0, 0)
    // 끄는 동안 몸은 그 자세에서 멈춘다 (잡은 자리가 손을 따라가게)
    Object.assign(target, current)
    pullSpring = DRAG_SPRING
    // 블렌더 움직임은 멈추며 쉬는 자세(돔)로 내려놓는다 (큐브 머묾 · 천천히 가기도 그만둔다)
    Object.assign(anim, { toWeight: 0, toSpeed: 0, rate: ANIM_GRAB_RATE, resumeAt: 0 })
    timelinePhase = null
  }
  function onPointerUp(event) {
    if (!drag) return
    drag = null
    if (event?.pointerId !== undefined) zone.releasePointerCapture?.(event.pointerId)
    document.documentElement.style.userSelect = ''
    zone.style.cursor = ''
    // 놓으면 고무줄처럼 제자리로 돌아오며 몇 번 출렁이다 멈춘다
    releasing = true
    pullSpring = RELEASE_SPRING
    pullTarget.set(0, 0, 0)
    if (!mini) anim.resumeAt = performance.now() + ANIM_RESUME_DELAY * 1000
  }
  zone.addEventListener('pointermove', onPointerMove)
  zone.addEventListener('pointerleave', onPointerLeave)
  zone.addEventListener('pointerdown', onPointerDown)
  window.addEventListener('pointerup', onPointerUp)
  window.addEventListener('pointercancel', onPointerUp)

  // 그리기: 화면 안이고 탭이 보일 때만
  let raf = 0
  let last = 0
  let visible = true
  const startedAt = performance.now()
  // 블렌더 움직임 한 단계: 가중치 · 빠르기를 목표로 부드럽게 옮기고, 재질 · 그림자를 같은 프레임 값으로 맞춘다
  function stepAnimation(now, dt) {
    if (anim.resumeAt && now >= anim.resumeAt && !drag) {
      anim.resumeAt = 0
      // 찰떡 구간이면 멈춘 자리에서, 변신 중이었으면 다시 찰떡이 된 곳부터
      const frame = action.time * ANIM_FPS
      if (!ANIM_MOCHI.some(([a, b]) => frame >= a && frame <= b))
        action.time = ANIM_RESUME / ANIM_FPS
      timelinePhase = null
      Object.assign(anim, { toWeight: 1, toSpeed: 1, rate: ANIM_RESUME_RATE })
    }
    const k = 1 - Math.exp(-anim.rate * dt)
    anim.weight += (anim.toWeight - anim.weight) * k
    anim.speed += (anim.toSpeed - anim.speed) * k
    action.setEffectiveWeight(anim.weight)
    const frameNow = action.time * ANIM_FPS
    // 잡은 동안(놓고 다시 움직이기 전 포함)은 큐브 머묾 · 천천히 가기를 시작하지 않는다
    const grabbed = Boolean(drag) || anim.toSpeed === 0
    const next = stepTimeline(frameNow, dt, timelinePhase, anim.speed, grabbed)
    if (next.phase || timelinePhase) {
      // 큐브에서 머무는 동안 · 큐브 → 찰떡을 천천히 가는 동안은 프레임을 직접 정한다
      action.time = next.frame / ANIM_FPS
      mixer.update(0)
    } else {
      mixer.update((next.frame - frameNow) / ANIM_FPS)
    }
    timelinePhase = next.phase
    const w = anim.weight
    const at = (list) => {
      const rest = list[ANIM_REST - 1]
      return rest + (sampleFrames(list, action.time * ANIM_FPS) - rest) * w
    }
    if (frames) {
      paperLook(materials.Chaltteok, at(frames.paperMix))
      const key = at(frames.keyLight)
      const keyRest = frames.keyLight[ANIM_REST - 1]
      scene.environmentIntensity = 1 + (KEY_LIGHT_BOOST * (key - keyRest)) / keyRest
    }
    // 그림자: 돔 · 네모 · 판(판 위 종이가 쌓인 만큼 종이 더미)으로 나누고, 뛰어오르면 옅게
    const morph = shell?.morphTargetInfluences ?? []
    const [cube, plate, slab, blob] = shapeIndex.map((i) => (i >= 0 ? morph[i] : 0))
    const flat = Math.min(1, plate + slab)
    const stacked = frames ? at(frames.stack) : 0
    const dome = Math.max(0, 1 - cube - flat)
    const lift = frames ? Math.max(0, (at(frames.shellZ) - frames.shellZ[ANIM_REST - 1]) / 0.45) : 0
    const fade = 1 - 0.4 * Math.min(1, lift)
    const weights = [dome, cube, flat * (1 - stacked), flat * stacked]
    shadows.forEach((mesh, i) => {
      mesh.visible = weights[i] > 0.01
      mesh.material.opacity = Math.min(1, weights[i]) * fade
    })
    mochiness = Math.max(0, 1 - cube - flat - blob)
    // 네모일 때는 블렌더처럼 두꺼운 유리 덩어리: 투과 두께를 늘려 뒤(바닥 · 그림자)가 굴절돼 비치고 가장자리가 갈라져 보이게 (지시 18)
    materials.Chaltteok.thickness = SHELL_THICKNESS + CUBE_THICKNESS * Math.min(1, cube + blob)
  }
  function tick(now) {
    raf = window.requestAnimationFrame(tick)
    const moving =
      Boolean(drag) ||
      now - lastPointer < ACTIVE_HOLD * 1000 ||
      pullState.v.lengthSq() + pullState.x.lengthSq() > 1e-6
    const interval = 1000 / (moving ? ACTIVE_FPS : IDLE_FPS)
    // 화면 주사율보다 적게 그린다 (조금 이르게 와도 그리도록 여유 2ms)
    if (last && now - last < interval - 2) return
    const dt = Math.min((now - (last || now)) / 1000, 0.05)
    last = now
    const rate = pointerInside || drag ? FOLLOW_RATE : RETURN_RATE
    const k = 1 - Math.exp(-rate * dt)
    for (const axis of ['yaw', 'pitch', 'roll']) {
      current[axis] += (target[axis] - current[axis]) * k
    }

    // 잡아당기기: 스프링으로 따라가고, 다 돌아오면 출렁임을 끝낸다
    springStep(pullState, pullTarget, pullSpring, dt)
    if (releasing && pullState.x.lengthSq() + pullState.v.lengthSq() < 1e-7) {
      releasing = false
      pullSpring = HOVER_SPRING
    }
    stepAnimation(now, dt)
    pull.uPull.value.copy(pullState.x)
    pull.uPullThin.value = PULL_THIN * Math.min(1, pullState.x.length() / maxPull) ** 1.5

    const lean = current.yaw / MAX_YAW
    pivot.rotation.set(current.pitch, current.yaw, current.roll, 'YXZ')
    pivot.position.set(lean * SHIFT_MAX, 0, 0)
    for (const mesh of shadows) mesh.position.x = SHADOW_CENTER[0] + lean * SHIFT_MAX

    // 뒤 빛: 시간에 따라 흐르고 돌고 반짝이며, 마우스에는 찰떡보다 적게 따라온다
    const t = (now - startedAt) / 1000
    if (halo) {
      halo.group.rotation.y = current.yaw * HALO_FOLLOW
      halo.group.position.x = lean * SHIFT_MAX * HALO_FOLLOW
      halo.update(t)
    }
    glow?.update(
      t,
      lean * GLOW_SHIFT * frame.clientWidth,
      (current.pitch / MAX_PITCH) * GLOW_SHIFT * 0.5 * frame.clientWidth,
    )
    if (mini) {
      // 숨쉬기: 바닥은 붙인 채 키가 조금 늘고 줄며, 그만큼 옆으로 조금 줄고 는다
      const breath = Math.sin((t / MINI_BREATH.seconds) * Math.PI * 2) * MINI_BREATH.amount
      pivot.scale.set(1 - breath / 2, 1 + breath, 1 - breath / 2)
    }
    scene.environmentRotation.y = Math.sin((t / 32) * Math.PI * 2) * ENV_SWAY
    renderer.render(scene, camera)
  }
  function updateLoop() {
    const run = visible && !document.hidden
    if (run && !raf) {
      last = 0
      raf = window.requestAnimationFrame(tick)
    } else if (!run && raf) {
      window.cancelAnimationFrame(raf)
      raf = 0
    }
  }
  const viewObserver =
    typeof window.IntersectionObserver === 'function'
      ? new window.IntersectionObserver(([entry]) => {
          visible = entry.isIntersecting
          updateLoop()
        })
      : null
  viewObserver?.observe(host)
  document.addEventListener('visibilitychange', updateLoop)

  let cleanup = null
  function onContextLost(event) {
    event.preventDefault()
    cleanup?.()
    onLost()
  }
  canvas.addEventListener('webglcontextlost', onContextLost)

  cleanup = () => {
    if (raf) window.cancelAnimationFrame(raf)
    raf = 0
    viewObserver?.disconnect()
    resizeObserver?.disconnect()
    if (!resizeObserver) window.removeEventListener('resize', scheduleResize)
    resizeDebounce.cancel()
    document.removeEventListener('visibilitychange', updateLoop)
    zone.removeEventListener('pointermove', onPointerMove)
    zone.removeEventListener('pointerleave', onPointerLeave)
    zone.removeEventListener('pointerdown', onPointerDown)
    window.removeEventListener('pointerup', onPointerUp)
    window.removeEventListener('pointercancel', onPointerUp)
    if (drag) document.documentElement.style.userSelect = ''
    zone.style.cursor = ''
    canvas.removeEventListener('webglcontextlost', onContextLost)
    mixer.stopAllAction()
    mixer.uncacheRoot(model)
    disposeScene(scene)
    Object.values(materials).forEach((m) => m.dispose())
    shadowTextures.forEach((texture) => texture.dispose())
    envTexture.dispose()
    pmrem.dispose()
    renderer.dispose()
    renderer.forceContextLoss()
    canvas.remove()
    cleanup = null
  }

  // 첫 장면을 그려 본 뒤에 영상과 바꾼다 (셰이더 오류면 정리하고 실패로 넘긴다)
  try {
    renderer.render(scene, camera)
  } catch (error) {
    cleanup()
    throw error
  }
  updateLoop()
  return cleanup
}

// 작은 찰떡 모드: 쉬는 자세 찰떡의 왼쪽 · 오른쪽 끝(가운데 높이)과 앞 아래 끝이 16:9 카메라 칸의 어디에 오는지 (0~1, 위에서부터)
function measureMochi(camera, r, h) {
  camera.updateMatrixWorld(true)
  const at = (x, y, z) => {
    const p = new THREE.Vector3(x, y, z).project(camera)
    return { u: (p.x + 1) / 2, v: (1 - p.y) / 2 }
  }
  return { left: at(-r, h * 0.3, 0).u, right: at(r, h * 0.3, 0).u, bottom: at(0, 0, r).v }
}

// 정해진 씨앗으로 같은 배치를 만드는 작은 난수 (mulberry32)
function seeded(seed) {
  let a = seed >>> 0
  return () => {
    a = (a + 0x6d2b79f5) >>> 0
    let t = a
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

// 빛 · 선 · 점은 히어로 전체를 덮되, 글 · 검색창 묶음(uGuard) 뒤에서는 inside 비율로 옅게. 묶음 밖 uGuardSoft 픽셀에 걸쳐 되살아난다
const VEIL = `
uniform vec4 uGuard; // 캔버스 픽셀(아래에서 위로): 왼쪽 · 아래 · 오른쪽 · 위
uniform float uGuardSoft;
const float GUARD_LINE = ${GUARD_LINE.toFixed(2)};
const float GUARD_GLOW = ${GUARD_GLOW.toFixed(2)};
float heroVeil(float inside) {
  vec2 q = max(max(uGuard.xy - gl_FragCoord.xy, gl_FragCoord.xy - uGuard.zw), 0.0);
  return mix(inside, 1.0, smoothstep(0.0, uGuardSoft, length(q)));
}`
const RING_VERTEX = `
attribute float aT;
varying float vT;
varying vec3 vWorld;
void main() {
  vT = aT;
  vec4 world = modelMatrix * vec4(position, 1.0);
  vWorld = world.xyz;
  gl_Position = projectionMatrix * viewMatrix * world;
}`
// 궤도 선: 찰떡 앞(얼굴 자리)을 지나는 부분만 지운다. 선 위를 짧은 빛이 지나간다.
const RING_FRAGMENT = `
uniform vec3 uColor;
uniform float uOpacity;
uniform float uHead;
uniform vec3 uFace; // 찰떡 가운데 x · z, 반폭 r
${VEIL}
varying float vT;
varying vec3 vWorld;
void main() {
  float front = smoothstep(uFace.y + uFace.z * 0.15, uFace.y + uFace.z * 1.1, vWorld.z);
  front *= 1.0 - smoothstep(uFace.z * 1.5, uFace.z * 2.2, abs(vWorld.x - uFace.x));
  float comet = exp(-fract(uHead - vT) * 22.0);
  vec3 color = mix(uColor, vec3(0.93, 0.99, 1.0), comet * 0.6);
  float alpha = (uOpacity + comet * 0.45) * (1.0 - 0.92 * front) * heroVeil(GUARD_LINE);
  gl_FragColor = vec4(color, alpha);
}`
const DOT_VERTEX = `
attribute float aSize;
attribute float aPhase;
attribute float aRate;
uniform float uTime;
uniform float uScale;
varying float vSpark;
void main() {
  vec4 mv = modelViewMatrix * vec4(position, 1.0);
  // 가끔 짧게 반짝 (sin의 꼭대기만 남긴다)
  vSpark = pow(max(sin(uTime * aRate + aPhase), 0.0), 28.0);
  gl_PointSize = aSize * uScale * (1.0 + vSpark * 1.3) / -mv.z;
  gl_Position = projectionMatrix * mv;
}`
const DOT_FRAGMENT = `
${VEIL}
varying float vSpark;
void main() {
  float d = length(gl_PointCoord - 0.5) * 2.0;
  if (d > 1.0) discard;
  float core = 1.0 - smoothstep(0.0, 0.45, d);
  float glow = 1.0 - smoothstep(0.15, 1.0, d);
  vec3 color = mix(vec3(0.42, 0.76, 0.82), vec3(1.0), core * (0.35 + 0.65 * vSpark));
  gl_FragColor = vec4(color, glow * (0.4 + 0.55 * vSpark) * heroVeil(GUARD_LINE));
}`

// 궤도 선 · 빛 점 · 첫 고리를 따라 도는 작은 빛. 찰떡 크기에 맞춰 놓고, update(t)로 움직인다.
function createHalo(model, veil) {
  // 크기는 껍질의 기본 모양으로 잰다 (Box3.setFromObject는 모양 변형 Plate · Slab까지 넣어 넓게 잡힌다)
  const shellMesh = model.getObjectByName('Chaltteok')
  const bounds = shellMesh
    ? new THREE.Box3().setFromBufferAttribute(shellMesh.geometry.attributes.position)
    : new THREE.Box3().setFromObject(model)
  const size = bounds.getSize(new THREE.Vector3())
  const center = bounds.getCenter(new THREE.Vector3())
  const r = Math.max(size.x, size.z) / 2
  const h = size.y
  const group = new THREE.Group()

  const rings = RINGS.map((def) => {
    const segments = Math.round(160 + def.rx * 40)
    const positions = new Float32Array(segments * 3)
    const ts = new Float32Array(segments)
    for (let i = 0; i < segments; i += 1) {
      const a = (i / segments) * Math.PI * 2
      positions.set([Math.cos(a) * def.rx * r, 0, Math.sin(a) * def.rz * r], i * 3)
      ts[i] = i / segments
    }
    const geometry = new THREE.BufferGeometry()
    geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3))
    geometry.setAttribute('aT', new THREE.BufferAttribute(ts, 1))
    const material = new THREE.ShaderMaterial({
      vertexShader: RING_VERTEX,
      fragmentShader: RING_FRAGMENT,
      uniforms: {
        uColor: { value: new THREE.Vector3(...def.color) },
        uOpacity: { value: def.opacity },
        uHead: { value: 0 },
        uFace: { value: new THREE.Vector3(center.x, center.z, r) },
        ...veil,
      },
      transparent: true,
      depthWrite: false,
    })
    const tilt = new THREE.Group()
    tilt.position.set(center.x, bounds.min.y + def.y * h, center.z)
    tilt.rotation.set(def.tilt[0], 0, def.tilt[1])
    const spin = new THREE.LineLoop(geometry, material)
    spin.frustumCulled = false
    spin.visible = !def.hidden
    tilt.add(spin)
    group.add(tilt)
    return { def, spin, material }
  })

  // 빛 점: 히어로 전체(찰떡 왼쪽 7r · 오른쪽 4r · 위 4.5r · 뒤 4r)에 흩어 두고, 얼굴 앞은 피한다
  const random = seeded(1206)
  const total = FREE_DOTS + RING_DOTS.reduce((sum, n) => sum + n, 0)
  const base = []
  while (base.length < FREE_DOTS) {
    const x = center.x + r * (-7.5 + random() * 11.5)
    const y = bounds.min.y + r * (-0.8 + random() * 5.3)
    const z = center.z + r * (-4 + random() * 5.5)
    if (Math.abs(x - center.x) < r * 1.4 && y < bounds.max.y * 1.3 && z > center.z - r * 1.2) {
      continue
    }
    base.push({
      x,
      y,
      z,
      amp: r * (0.05 + random() * 0.12),
      f: 0.04 + random() * 0.07,
      p: random() * Math.PI * 2,
    })
  }
  const riders = []
  RING_DOTS.forEach((count, ring) => {
    for (let i = 0; i < count; i += 1) riders.push({ ring, offset: (i + random() * 0.4) / count })
  })
  const positions = new Float32Array(total * 3)
  const sizes = new Float32Array(total)
  const phases = new Float32Array(total)
  const rates = new Float32Array(total)
  for (let i = 0; i < total; i += 1) {
    // 작은 점이 많고 큰 점은 드물게
    sizes[i] = 0.014 + random() ** 2 * 0.05
    phases[i] = random() * Math.PI * 2
    rates[i] = 0.3 + random() * 0.45
  }
  const dotGeometry = new THREE.BufferGeometry()
  const positionAttribute = new THREE.BufferAttribute(positions, 3)
  positionAttribute.setUsage(THREE.DynamicDrawUsage)
  dotGeometry.setAttribute('position', positionAttribute)
  dotGeometry.setAttribute('aSize', new THREE.BufferAttribute(sizes, 1))
  dotGeometry.setAttribute('aPhase', new THREE.BufferAttribute(phases, 1))
  dotGeometry.setAttribute('aRate', new THREE.BufferAttribute(rates, 1))
  const dotMaterial = new THREE.ShaderMaterial({
    vertexShader: DOT_VERTEX,
    fragmentShader: DOT_FRAGMENT,
    uniforms: { uTime: { value: 0 }, uScale: { value: 1 }, ...veil },
    transparent: true,
    depthWrite: false,
  })
  const dots = new THREE.Points(dotGeometry, dotMaterial)
  dots.frustumCulled = false
  group.add(dots)

  // 첫 고리를 따라 도는 작은 빛: 지나가는 쪽 껍질 반사가 바뀐다
  const glint = new THREE.PointLight(0xf4fdff, GLINT_POWER, r * 2.6, 2)
  group.add(glint)

  const point = new THREE.Vector3()
  const toGroup = new THREE.Matrix4()
  function ringPoint(ring, turn, out) {
    const { def, spin } = rings[ring]
    const a = turn * Math.PI * 2
    out.set(Math.cos(a) * def.rx * r, 0, Math.sin(a) * def.rz * r)
    // 선 → group 좌표 (group 자신의 회전은 빼고)
    toGroup.multiplyMatrices(spin.parent.matrix, spin.matrix)
    return out.applyMatrix4(toGroup)
  }

  function update(t) {
    for (const { def, spin, material } of rings) {
      spin.rotation.y = (t / def.spin) * Math.PI * 2
      spin.updateMatrix()
      spin.parent.updateMatrix()
      material.uniforms.uHead.value = (t / def.head) % 1
    }
    base.forEach((d, i) => {
      positions[i * 3] = d.x + Math.sin(t * d.f * 6.283 + d.p) * d.amp
      positions[i * 3 + 1] = d.y + Math.sin(t * d.f * 4.7 + d.p * 1.7) * d.amp * 1.4
      positions[i * 3 + 2] = d.z + Math.cos(t * d.f * 5.3 + d.p) * d.amp
    })
    riders.forEach((d, j) => {
      // 큰 고리일수록 천천히 돈다 (선 위 빠르기가 비슷하게)
      ringPoint(d.ring, d.offset + t / (45 * RINGS[d.ring].rx), point)
      positions.set([point.x, point.y, point.z], (FREE_DOTS + j) * 3)
    })
    positionAttribute.needsUpdate = true
    dotMaterial.uniforms.uTime.value = t
    // 옆 · 뒤를 지날 때만 켠다 (앞을 지나면 얼굴 위에 둥근 얼룩이 생긴다) → 껍질 가장자리 반사가 바뀐다
    ringPoint(0, (t / rings[0].def.head) % 1, glint.position)
    const front = THREE.MathUtils.smoothstep(glint.position.z - center.z, -r * 0.1, r * 0.7)
    glint.intensity = GLINT_POWER * (1 - front)
  }

  // 빛 점 크기(1m가 깊이 1에서 몇 픽셀인지: frame 칸 높이가 세로 화각)
  function resize(framePixels, fov) {
    dotMaterial.uniforms.uScale.value = framePixels / (2 * Math.tan((fov * Math.PI) / 360))
  }

  update(0)
  return { group, update, resize }
}

// 잡아당기기 정점 셰이더: 잡은 점(uGrab)에서 가까운 정점일수록 많이 uPull만큼 끌려오고(가우스),
// 바닥 쪽은 붙잡아 두며, 끌린 방향에 수직인 거리는 uPullThin만큼 줄여 늘어난 부분이 가늘어진다.
const PULL_GLSL = `
uniform vec3 uGrab;
uniform vec3 uPull;
uniform float uPullRadius;
uniform float uPullThin;
vec3 heroPull(vec3 p) {
  vec3 rel = p - uGrab;
  float w = exp(-dot(rel, rel) / (uPullRadius * uPullRadius)) * smoothstep(0.02, 0.5, p.y);
  float len = length(uPull);
  vec3 dir = len > 1e-5 ? uPull / len : vec3(0.0);
  vec3 across = rel - dot(rel, dir) * dir;
  return p + uPull * w - across * (w * uPullThin);
}`
// 끌린 모양에 맞춰 면 방향(노멀)도 다시 구한다: 정점 옆 두 점을 같이 옮겨 본 뒤 외적
const PULL_NORMAL = `
if (dot(uPull, uPull) > 1e-8) {
  vec3 heroT1 = normalize(abs(objectNormal.y) < 0.9 ? cross(objectNormal, vec3(0.0, 1.0, 0.0)) : cross(objectNormal, vec3(1.0, 0.0, 0.0)));
  vec3 heroT2 = cross(objectNormal, heroT1);
  vec3 heroP0 = heroPull(position);
  vec3 heroN = cross(heroPull(position + heroT1 * 0.01) - heroP0, heroPull(position + heroT2 * 0.01) - heroP0);
  if (dot(heroN, heroN) > 1e-12) objectNormal = normalize(heroN);
}
#include <defaultnormal_vertex>`

function pullable(material, uniforms, name) {
  const before = material.onBeforeCompile
  material.onBeforeCompile = (shader, renderer) => {
    before?.call(material, shader, renderer)
    Object.assign(shader.uniforms, uniforms)
    shader.vertexShader = shader.vertexShader
      .replace('#include <common>', `#include <common>\n${PULL_GLSL}`)
      .replace('#include <defaultnormal_vertex>', PULL_NORMAL)
      .replace(
        '#include <morphtarget_vertex>',
        '#include <morphtarget_vertex>\ntransformed = heroPull(transformed);',
      )
  }
  // 재질마다 다른 셰이더로 만들게 (껍질의 테두리 셰이더가 속살 · 눈에 섞이지 않게)
  material.customProgramCacheKey = () => `hero-pull-${name}`
}

// 빛 덩어리 셋: 캔버스 전체에 한 번 그리는 사각형. 찰떡 쪽(오른쪽)에 모여 각자 다른 길로 천천히 흐른다
// (26 · 34 · 43초에 한 바퀴). 3D를 못 쓰는 화면의 CSS 빛 덩어리와 같은 색 · 크기 · 자리.
const GLOW_VERTEX = `
void main() {
  gl_Position = vec4(position.xy, 0.0, 1.0);
}`
const GLOW_FRAGMENT = `
${VEIL}
uniform vec2 uBuffer;
uniform vec2 uView;
uniform float uTime;
uniform vec2 uShift;
vec4 heroBlob(vec4 acc, vec2 p, vec2 at, float width, vec3 color, float period, float phase) {
  float a = uTime / period * 6.2831853 + phase;
  vec2 size = vec2(width, width / 1.25);
  vec2 c = at * uView + vec2(sin(a) * 0.16, cos(a * 0.8 + 1.3) * 0.13) * size + uShift;
  float d = length((p - c) / (size * 0.5 * (1.0 + 0.07 * sin(a * 1.3))));
  float alpha = d < 0.55 ? mix(1.0, 0.58, d / 0.55) : mix(0.58, 0.0, clamp((d - 0.55) / 0.45, 0.0, 1.0));
  return vec4(acc.rgb * (1.0 - alpha) + color * alpha, acc.a * (1.0 - alpha) + alpha);
}
void main() {
  vec2 p = vec2(gl_FragCoord.x, uBuffer.y - gl_FragCoord.y) / uBuffer * uView;
  float width = max(0.44 * uView.x, 560.0);
  vec4 acc = vec4(0.0);
  acc = heroBlob(acc, p, vec2(0.68, 0.54), width, vec3(0.86, 0.95, 0.96), 26.0, 0.0);
  acc = heroBlob(acc, p, vec2(0.84, 0.3), width * 0.8, vec3(0.88, 0.93, 0.98), 34.0, 2.1);
  acc = heroBlob(acc, p, vec2(0.62, 0.78), width * 0.7, vec3(0.92, 0.9, 0.98), 43.0, 4.2);
  // 글 · 검색창 쪽 (지시 10-4): 검색창 아래 · 왼쪽 위로 옅은 둘
  acc = heroBlob(acc, p, vec2(0.3, 0.7), width * 0.85, vec3(0.89, 0.93, 0.98), 38.0, 1.2);
  acc = heroBlob(acc, p, vec2(0.1, 0.26), width * 0.7, vec3(0.88, 0.95, 0.96), 31.0, 3.3);
  // 히어로 ::before와 같은 곡선: 바닥 240px을 0까지 줄여 구역 끝에서 잘려 보이지 않게 한다 (BUG-1690)
  float fade = 1.0 - smoothstep(uView.y - 240.0, uView.y, p.y);
  gl_FragColor = acc * heroVeil(GUARD_GLOW) * fade; // 곱해진 색 (캔버스는 premultiplied)
}`

function createGlow(veil) {
  const material = new THREE.ShaderMaterial({
    vertexShader: GLOW_VERTEX,
    fragmentShader: GLOW_FRAGMENT,
    uniforms: {
      uBuffer: { value: new THREE.Vector2(1, 1) },
      uView: { value: new THREE.Vector2(1, 1) },
      uTime: { value: 0 },
      uShift: { value: new THREE.Vector2() },
      ...veil,
    },
    // 맨 먼저(불투명 목록 맨 앞) 비어 있는 캔버스에 그대로 쓴다: 섞기 · 깊이 없음
    depthTest: false,
    depthWrite: false,
  })
  const mesh = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), material)
  mesh.frustumCulled = false
  mesh.renderOrder = -10
  return {
    mesh,
    update(t, shiftX, shiftY) {
      material.uniforms.uTime.value = t
      material.uniforms.uShift.value.set(shiftX, shiftY)
    },
    resize(bufferSize, width, height) {
      material.uniforms.uBuffer.value.copy(bufferSize)
      material.uniforms.uView.value.set(width, height)
    },
  }
}

// 유리 껍질의 얇은 막: 블렌더처럼 가장자리(Layer Weight 0.4~0.62)에만 생기고, 두께는 자리마다 200~800nm로 물결친다
function glassShell(material) {
  const paper = { value: 0 }
  material.userData.heroPaper = paper
  material.onBeforeCompile = (shader) => {
    shader.uniforms.uHeroPaper = paper
    shader.vertexShader = shader.vertexShader
      .replace('#include <common>', '#include <common>\nvarying vec3 vHeroLocal;')
      .replace('#include <begin_vertex>', '#include <begin_vertex>\nvHeroLocal = position;')
    shader.fragmentShader = shader.fragmentShader
      .replace(
        '#include <common>',
        `#include <common>\nvarying vec3 vHeroLocal;\nconst vec3 RIM_TINT = vec3(${RIM_TINT.join(', ')});\nconst float RIM_RAINBOW = ${RIM_RAINBOW.toFixed(3)};\nuniform float uHeroPaper;`,
      )
      .replace(
        '#include <lights_physical_fragment>',
        `#include <lights_physical_fragment>
        float heroFacing = 1.0 - abs(dot(normalize(normal), normalize(vViewPosition)));
        float heroEdge = smoothstep(0.2, 0.75, heroFacing); // 가운데는 0(하얗게), 가장자리로 갈수록 진하게
        vec3 heroQ = vHeroLocal * 1.4;
        float heroWave = 0.5 + 0.25 * sin(heroQ.x * 2.3 + heroQ.y * 1.7) + 0.25 * sin(heroQ.z * 2.9 - heroQ.y * 2.1);
        material.iridescence *= heroEdge;
        material.iridescenceThickness = mix(250.0, 650.0, heroWave);`,
      )
      // 가장자리(속살 밖 유리만 지나는 곳)는 비친 빛이 유리 속을 길게 지나며 잿빛 · 푸른빛으로 어두워진다 (poster의 테두리)
      .replace(
        '#include <transmission_fragment>',
        `#include <transmission_fragment>
        float heroRim = smoothstep(0.3, 0.85, heroFacing);
        vec3 heroIri = 0.5 + 0.5 * cos(6.2832 * (heroWave * 1.3 + heroFacing * 0.9 + vec3(0.0, 0.33, 0.67)));
        totalDiffuse *= mix(vec3(1.0), RIM_TINT * mix(vec3(1.0), 0.75 + 0.5 * heroIri, RIM_RAINBOW * 4.0 * heroRim), heroRim * (1.0 - uHeroPaper));`,
      )
  }
}

// 블렌더 paper_mix (0 유리 → 1 흰 종이): 투과 · 무지갯빛을 줄이고 거칠게. 0을 넘나들면 셰이더를 다시 만들므로 아주 작게 남긴다
function paperLook(material, mix) {
  const m = Math.min(1, Math.max(0, mix))
  material.transmission = Math.max(0.001, 1 - m)
  material.iridescence = Math.max(0.001, 1 - m)
  material.roughness = 0.03 + 0.5 * m
  material.userData.heroPaper.value = m
}

// glb 뿌리 노드 extras의 프레임별 값 (export_glb_anim.py). 없거나 깨졌으면 null → 재질 값은 그대로 둔다
function readHeroFrames(model) {
  let raw = null
  model.traverse((obj) => {
    if (!raw && typeof obj.userData?.heroAnim === 'string') raw = obj.userData.heroAnim
  })
  if (!raw) return null
  try {
    const frames = JSON.parse(raw)
    // 판 위에 종이가 쌓인 정도 (보이는 종이 수 / 전체)
    const papers = frames.paperFade
    frames.stack = papers[0].map((_, i) => papers.reduce((sum, p) => sum + p[i], 0) / papers.length)
    return frames
  } catch {
    return null
  }
}

// 프레임 배열(1프레임부터)에서 소수 프레임 값을 직선으로 읽는다
function sampleFrames(list, frame) {
  const x = Math.min(Math.max(frame - 1, 0), list.length - 1)
  const i = Math.floor(x)
  const j = Math.min(i + 1, list.length - 1)
  return list[i] + (list[j] - list[i]) * (x - i)
}

// 장면 안의 형상 · 재질 · 그림을 모두 정리한다
function disposeScene(object) {
  object.traverse((obj) => {
    obj.geometry?.dispose?.()
    const list = Array.isArray(obj.material) ? obj.material : obj.material ? [obj.material] : []
    for (const material of list) {
      for (const value of Object.values(material)) {
        if (value && value.isTexture) value.dispose()
      }
      material.dispose()
    }
  })
}
