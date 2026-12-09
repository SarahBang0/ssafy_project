// 홈 히어로 찰떡 3D 장면 (FR-BID-01.26, D-98). HomeHeroVisual.vue가 import()로만 부른다:
// 이 파일과 three · 모델은 3D를 쓸 수 있는 화면(960px 이상 · 움직임 줄이기 아님 · WebGL)에서만 내려받는다.
// 3D 그림 자체는 테스트하지 않는다 (D-98 4). 모델은 블렌더 hero.blend 2초 자세에서 내보낸 glb.
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js'

const MODEL_SRC = '/hero/hero-mochi.glb'

// 마우스 쪽으로 돌리는 최대 각도(라디안)와 따라가는 빠르기(1초에 남은 거리의 몇 배를 줄이나)
const MAX_YAW = (15 * Math.PI) / 180
const MAX_PITCH = (8 * Math.PI) / 180
const MAX_ROLL = (5 * Math.PI) / 180
const FOLLOW_RATE = 5
const RETURN_RATE = 1.2
const BREATH_PERIOD = 5 // 초

// three 장면을 host 안에 만들고 정리 함수를 돌려준다. 어느 단계에서든 실패하면 throw → 부른 쪽이 영상으로.
// host: 캔버스를 넣을 칸, area: 마우스를 듣는 히어로 영역, isCancelled: 그사이 컴포넌트가 사라졌는지,
// onLost: 그리는 중 WebGL 문맥을 잃었을 때(정리는 여기서 끝낸 뒤 부른다).
export async function startHeroScene({ host, area, isCancelled = () => false, onLost = () => {} }) {
  const gltf = await new GLTFLoader().loadAsync(MODEL_SRC)
  if (isCancelled()) {
    disposeScene(gltf.scene)
    return null
  }

  let renderer
  try {
    renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true })
  } catch (error) {
    disposeScene(gltf.scene)
    throw error
  }
  renderer.setClearColor(0x000000, 0)
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2))
  renderer.toneMapping = THREE.NeutralToneMapping
  renderer.toneMappingExposure = 1.0
  const canvas = renderer.domElement
  canvas.setAttribute('aria-hidden', 'true')
  canvas.className = 'hero-visual__canvas'

  const scene = new THREE.Scene()
  const pmrem = new THREE.PMREMGenerator(renderer)
  const envTexture = pmrem.fromScene(new RoomEnvironment(), 0.04).texture
  scene.environment = envTexture

  // 블렌더 카메라와 같은 각도 (블렌더 Z 위 → three Y 위: (x, y, z) → (x, z, -y)).
  // 블렌더는 50mm · 센서 폭 36mm를 가로에 맞춘다 → 16:9에서 세로 화각 22.9도.
  const camera = new THREE.PerspectiveCamera(22.9, 16 / 9, 0.1, 50)
  camera.position.set(0, 2.793, 8.999)
  camera.rotation.set(-(Math.PI / 2 - 1.3614), 0, 0)

  // 빛: 왼쪽 위 키 · 오른쪽 채움 · 뒤 테두리 + 부드러운 하늘빛 (블렌더 위치 그대로, 세기는 화면 보고 맞춤)
  const key = new THREE.DirectionalLight(0xffffff, 1.6)
  key.position.set(-5.5, 7, 4.5)
  const fill = new THREE.DirectionalLight(0xf4fbfc, 0.5)
  fill.position.set(6, 3.2, 3.5)
  const rim = new THREE.DirectionalLight(0xe6f6f8, 1.0)
  rim.position.set(0.5, 7.5, -5.5)
  scene.add(key, fill, rim, new THREE.HemisphereLight(0xffffff, 0xd9eff1, 0.6))

  const materials = {
    // 투명한 껍질: 정면은 거의 비치고 가장자리로 갈수록 회색 · 무지개빛이 짙어진다 (아래 rimShell)
    Chaltteok: new THREE.MeshPhysicalMaterial({
      color: 0x7f8990,
      specularIntensity: 0.55,
      roughness: 0.06,
      transparent: true,
      opacity: 0.06,
      depthWrite: false,
      iridescence: 0.35,
      iridescenceIOR: 1.3,
      iridescenceThicknessRange: [250, 420],
      envMapIntensity: 1.4,
    }),
    Flesh: new THREE.MeshPhysicalMaterial({
      color: 0xfbfaf8,
      roughness: 0.32,
      clearcoat: 0.6,
      clearcoatRoughness: 0.12,
      envMapIntensity: 0.9,
    }),
    Eye: new THREE.MeshStandardMaterial({ color: 0x0b0b0c, roughness: 0.12 }),
  }
  rimShell(materials.Chaltteok)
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
    } else {
      obj.material = materials[obj.name] ?? materials.Flesh
    }
  })
  for (const obj of unused) {
    obj.geometry.dispose()
    obj.removeFromParent()
  }
  // 모델 원점은 바닥 가운데. 그 점을 기준으로 돌린다.
  const pivot = new THREE.Group()
  pivot.add(model)
  scene.add(pivot)

  // 바닥 그림자: 키 빛 반대쪽(오른쪽 뒤)으로 번지는 옅은 타원
  const shadowCanvas = document.createElement('canvas')
  shadowCanvas.width = shadowCanvas.height = 128
  const ctx = shadowCanvas.getContext('2d')
  const grad = ctx.createRadialGradient(64, 64, 0, 64, 64, 64)
  grad.addColorStop(0, 'rgba(60, 66, 72, 0.6)')
  grad.addColorStop(0.5, 'rgba(60, 66, 72, 0.3)')
  grad.addColorStop(1, 'rgba(60, 66, 72, 0)')
  ctx.fillStyle = grad
  ctx.fillRect(0, 0, 128, 128)
  const shadowTexture = new THREE.CanvasTexture(shadowCanvas)
  const shadow = new THREE.Mesh(
    new THREE.PlaneGeometry(3.8, 2.2),
    new THREE.MeshBasicMaterial({ map: shadowTexture, transparent: true, depthWrite: false }),
  )
  // 블렌더 해(왼쪽 위 뒤)에서 오른쪽 앞으로 길게 떨어지는 그림자
  shadow.rotation.set(-Math.PI / 2, 0, -0.45)
  shadow.position.set(0.7, 0.002, 0.35)
  // 바닥에 닿는 곳의 짙은 그림자
  const contact = new THREE.Mesh(
    new THREE.PlaneGeometry(2.3, 2.3),
    new THREE.MeshBasicMaterial({
      map: shadowTexture,
      transparent: true,
      opacity: 0.45,
      depthWrite: false,
    }),
  )
  contact.rotation.x = -Math.PI / 2
  contact.position.y = 0.003
  scene.add(shadow, contact)

  host.appendChild(canvas)

  // 크기 맞추기
  function resize() {
    const w = host.clientWidth
    const h = host.clientHeight
    if (!w || !h) return
    renderer.setSize(w, h, false)
    camera.aspect = w / h
    camera.updateProjectionMatrix()
  }
  resize()
  const resizeObserver =
    typeof window.ResizeObserver === 'function' ? new window.ResizeObserver(resize) : null
  resizeObserver?.observe(host)
  if (!resizeObserver) window.addEventListener('resize', resize)

  // 마우스: 히어로 영역 안에서 포인터 쪽으로 돌리고 기울인다
  const zone = area ?? host
  const target = { yaw: 0, pitch: 0, roll: 0 }
  const current = { yaw: 0, pitch: 0, roll: 0 }
  let pointerInside = false
  function onPointerMove(event) {
    if (event.pointerType && event.pointerType !== 'mouse' && event.pointerType !== 'pen') return
    const box = host.getBoundingClientRect()
    const areaBox = zone.getBoundingClientRect()
    const cx = box.left + box.width / 2
    const cy = box.top + box.height / 2
    const nx = Math.max(-1, Math.min(1, (event.clientX - cx) / (areaBox.width / 2 || 1)))
    const ny = Math.max(-1, Math.min(1, (event.clientY - cy) / (areaBox.height / 2 || 1)))
    target.yaw = nx * MAX_YAW
    target.pitch = ny * MAX_PITCH
    target.roll = -nx * MAX_ROLL
    pointerInside = true
  }
  function onPointerLeave() {
    target.yaw = target.pitch = target.roll = 0
    pointerInside = false
  }
  zone.addEventListener('pointermove', onPointerMove)
  zone.addEventListener('pointerleave', onPointerLeave)

  // 그리기: 화면 안이고 탭이 보일 때만
  let frame = 0
  let last = 0
  let visible = true
  const startedAt = performance.now()
  function tick(now) {
    frame = window.requestAnimationFrame(tick)
    const dt = Math.min((now - (last || now)) / 1000, 0.05)
    last = now
    const rate = pointerInside ? FOLLOW_RATE : RETURN_RATE
    const k = 1 - Math.exp(-rate * dt)
    for (const axis of ['yaw', 'pitch', 'roll']) {
      current[axis] += (target[axis] - current[axis]) * k
    }
    pivot.rotation.set(current.pitch, current.yaw, current.roll, 'YXZ')
    // 아주 느린 숨쉬기: 높이 ±1.2%, 폭은 반대로 조금
    const breath = Math.sin(((now - startedAt) / 1000 / BREATH_PERIOD) * Math.PI * 2)
    pivot.scale.set(1 - breath * 0.006, 1 + breath * 0.012, 1 - breath * 0.006)
    renderer.render(scene, camera)
  }
  function updateLoop() {
    const run = visible && !document.hidden
    if (run && !frame) {
      last = 0
      frame = window.requestAnimationFrame(tick)
    } else if (!run && frame) {
      window.cancelAnimationFrame(frame)
      frame = 0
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
    if (frame) window.cancelAnimationFrame(frame)
    frame = 0
    viewObserver?.disconnect()
    resizeObserver?.disconnect()
    if (!resizeObserver) window.removeEventListener('resize', resize)
    document.removeEventListener('visibilitychange', updateLoop)
    zone.removeEventListener('pointermove', onPointerMove)
    zone.removeEventListener('pointerleave', onPointerLeave)
    canvas.removeEventListener('webglcontextlost', onContextLost)
    disposeScene(scene)
    Object.values(materials).forEach((m) => m.dispose())
    shadowTexture.dispose()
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

// 껍질 가장자리일수록 덜 비치게 (보는 방향과 면이 비스듬할수록 불투명) 셰이더 한 줄을 더한다
function rimShell(material) {
  material.onBeforeCompile = (shader) => {
    shader.fragmentShader = shader.fragmentShader.replace(
      '#include <opaque_fragment>',
      `float heroRim = pow(1.0 - clamp(dot(normalize(normal), normalize(vViewPosition)), 0.0, 1.0), 2.2);
      diffuseColor.a = mix(diffuseColor.a, 0.92, heroRim);
      // 밝은 반사(창 모양 하이라이트)는 비침과 상관없이 보이게
      float heroSpec = smoothstep(0.9, 1.15, max(max(outgoingLight.r, outgoingLight.g), outgoingLight.b));
      diffuseColor.a = max(diffuseColor.a, heroSpec);
      #include <opaque_fragment>`,
    )
  }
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
