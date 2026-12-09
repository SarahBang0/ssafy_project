// 홈 히어로 찰떡 3D 장면 (FR-BID-01.26, D-98). HomeHeroVisual.vue가 import()로만 부른다:
// 이 파일과 three · 모델은 3D를 쓸 수 있는 화면(960px 이상 · 움직임 줄이기 아님 · WebGL)에서만 내려받는다.
// 3D 그림 자체는 테스트하지 않는다 (D-98 4). 모델은 블렌더 hero.blend 1.7초 자세에서 내보낸 glb로,
// 모양 변형 6개(Basis · Squash · Cube · Plate · Slab · Blob)를 morph target으로 담았다. 움직임은 Squash만 쓴다
// (블렌더 숨쉬기와 같은 식: 1당 높이 -3%, 폭 +1.5%. 속살 · 눈도 같은 Squash를 갖고 있어 함께 눌린다).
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
const BREATH_SQUASH = 0.4 // 숨쉬기 Squash 폭 (±1.2% 높이)
const SQUASH_PER_UNIT = 0.03 // Squash 1 = 높이 3%

// 쫀득한 움직임 (스프링: 진동수 Hz, 감쇠비 ζ). ζ가 작을수록 더 출렁인다.
const STRETCH_MAX = 0.08 // 움직이는 방향으로 늘어나는 최대 비율
const STRETCH_GAIN = 0.55 // 고개 돌리는 빠르기(1초에 최대 회전의 몇 배) → 늘어남
const STRETCH_SPRING = { hz: 2.0, zeta: 0.42 }
const PRESS_DEPTH = 0.15 // 누르면 납작해지는 높이 비율
const PRESS_SPRING = { hz: 6.0, zeta: 0.9 } // 누를 때: 빠르게 눌리고 거의 안 튐
const BOUNCE_SPRING = { hz: 2.4, zeta: 0.22 } // 뗄 때: 두세 번 출렁이고 멈춤
const HOVER_KICK = -0.42 // 찰떡 위에 올렸을 때 Squash 속도(살짝 눌렸다 부풂)
const HOVER_SPRING = { hz: 2.6, zeta: 0.35 }
const LIFT_KICK = 1.1 // 뗄 때 튀어 오르는 속도(m/s) → 약 6cm(찰떡 키의 4%)
const LIFT_SPRING = { hz: 2.2, zeta: 0.5 }
const SHIFT_MAX = 0.1 // 마우스 쪽으로 몸이 옮겨 가는 거리(m). 뒤 프리즘은 이보다 적게 움직인다
const PRISM_SHIFT = 0.008 // 뒤 프리즘이 움직이는 거리(칸 폭 비율) — 찰떡(약 0.015)보다 적게

// 감쇠 스프링 한 단계 (반암시적 오일러). s = { x, v }
function springStep(s, target, { hz, zeta }, dt) {
  const w = 2 * Math.PI * hz
  const a = -w * w * (s.x - target) - 2 * zeta * w * s.v
  s.v += a * dt
  s.x += s.v * dt
}

// three 장면을 host 안에 만들고 정리 함수를 돌려준다. 어느 단계에서든 실패하면 throw → 부른 쪽이 영상으로.
// host: 캔버스를 넣을 칸, area: 마우스를 듣는 히어로 영역, isCancelled: 그사이 컴포넌트가 사라졌는지,
// onLost: 그리는 중 WebGL 문맥을 잃었을 때(정리는 여기서 끝낸 뒤 부른다).
// prism: 뒤 프리즘 층(있으면 마우스에 따라 찰떡보다 적게 옮긴다).
export async function startHeroScene({
  host,
  area,
  prism = null,
  isCancelled = () => false,
  onLost = () => {},
}) {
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
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5))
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
  // Squash morph를 가진 메시들 (껍질 · 속살 · 눈)
  const squashers = []
  model.traverse((obj) => {
    const index = obj.morphTargetDictionary?.Squash
    // 모양 변형은 모두 0(Basis 돔)에서 시작한다
    if (obj.isMesh && obj.morphTargetInfluences) obj.morphTargetInfluences.fill(0)
    if (obj.isMesh && index !== undefined) squashers.push({ mesh: obj, index })
  })
  // 모델 원점은 바닥 가운데. pivot: 돌리기 · 옮기기, body: 바닥 기준 늘리기 · 기울이기(행렬)
  const pivot = new THREE.Group()
  const body = new THREE.Group()
  body.matrixAutoUpdate = false
  body.add(model)
  pivot.add(body)
  scene.add(pivot)
  // 찰떡 위에 포인터가 있는지 (껍질에 광선을 쏴서 본다)
  const shell = model.getObjectByName('Chaltteok')
  const raycaster = new THREE.Raycaster()
  const ndc = new THREE.Vector2()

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
  let overMochi = false
  let pressed = false
  // 스프링 상태: 늘어남(가로 · 세로), 눌림(Squash 높이 비율, +면 납작), 튀어 오름(m)
  const stretchX = { x: 0, v: 0 }
  const stretchY = { x: 0, v: 0 }
  const squash = { x: 0, v: 0 }
  const lift = { x: 0, v: 0 }
  let squashSpring = HOVER_SPRING

  function hitMochi(event) {
    if (!shell) return false
    const box = host.getBoundingClientRect()
    if (!box.width || !box.height) return false
    ndc.set(
      ((event.clientX - box.left) / box.width) * 2 - 1,
      -((event.clientY - box.top) / box.height) * 2 + 1,
    )
    raycaster.setFromCamera(ndc, camera)
    return raycaster.intersectObject(shell, false).length > 0
  }
  function onPointerMove(event) {
    const isMouse =
      !event.pointerType || event.pointerType === 'mouse' || event.pointerType === 'pen'
    if (!isMouse) return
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
    const over = hitMochi(event)
    if (over && !overMochi && !pressed) {
      // 올리면 살짝 눌렸다 부푼다
      squashSpring = HOVER_SPRING
      squash.v += -HOVER_KICK
    }
    overMochi = over
  }
  function onPointerLeave() {
    target.yaw = target.pitch = target.roll = 0
    pointerInside = false
    overMochi = false
  }
  function onPointerDown(event) {
    if (event.button !== undefined && event.button !== 0) return
    if (!hitMochi(event)) return
    pressed = true
    squashSpring = PRESS_SPRING
  }
  function onPointerUp() {
    if (!pressed) return
    pressed = false
    // 떼면 튀어 오르며 두세 번 출렁이고 멈춘다
    squashSpring = BOUNCE_SPRING
    lift.v += LIFT_KICK
  }
  zone.addEventListener('pointermove', onPointerMove)
  zone.addEventListener('pointerleave', onPointerLeave)
  zone.addEventListener('pointerdown', onPointerDown)
  window.addEventListener('pointerup', onPointerUp)
  window.addEventListener('pointercancel', onPointerUp)

  // 그리기: 화면 안이고 탭이 보일 때만
  let frame = 0
  let last = 0
  let visible = true
  const startedAt = performance.now()
  const deform = new THREE.Matrix4()
  let prismX = ''
  function tick(now) {
    frame = window.requestAnimationFrame(tick)
    const dt = Math.min((now - (last || now)) / 1000, 0.05)
    last = now
    const rate = pointerInside ? FOLLOW_RATE : RETURN_RATE
    const k = 1 - Math.exp(-rate * dt)
    const before = { yaw: current.yaw, pitch: current.pitch }
    for (const axis of ['yaw', 'pitch', 'roll']) {
      current[axis] += (target[axis] - current[axis]) * k
    }
    // 고개가 도는 빠르기만큼 그 방향으로 늘어나고, 멈추면 스프링처럼 살짝 넘쳐 돌아온다
    const speedX = dt > 0 ? (current.yaw - before.yaw) / MAX_YAW / dt : 0
    const speedY = dt > 0 ? (current.pitch - before.pitch) / MAX_PITCH / dt : 0
    const clampS = (v) => Math.max(-STRETCH_MAX, Math.min(STRETCH_MAX, v))
    springStep(stretchX, clampS(speedX * STRETCH_GAIN * STRETCH_MAX), STRETCH_SPRING, dt)
    springStep(stretchY, clampS(-speedY * STRETCH_GAIN * STRETCH_MAX), STRETCH_SPRING, dt)
    springStep(squash, pressed ? PRESS_DEPTH : 0, squashSpring, dt)
    springStep(lift, 0, LIFT_SPRING, dt)
    if (lift.x < 0) {
      lift.x = 0
      lift.v = Math.max(0, lift.v)
    }

    const sx = clampS(stretchX.x)
    const sy = clampS(stretchY.x)
    // 바닥 기준: 가로로 움직이면 윗부분이 그쪽으로 기울며 늘어나고, 세로로 움직이면 키가 늘거나 준다
    const wide = 1 + Math.abs(sx) * 0.5
    const tall = (1 + sy) / Math.sqrt(wide)
    const thin = 1 / Math.sqrt(1 + sy)
    deform.set(wide * thin, sx * 1.1, 0, 0, 0, tall, 0, 0, 0, 0, thin, 0, 0, 0, 0, 1)
    body.matrix.copy(deform)
    body.matrixWorldNeedsUpdate = true

    // 눌림 + 숨쉬기 → Squash morph (속살 · 눈도 같이)
    const breath = Math.sin(((now - startedAt) / 1000 / BREATH_PERIOD) * Math.PI * 2)
    const influence = squash.x / SQUASH_PER_UNIT + breath * BREATH_SQUASH
    for (const { mesh, index } of squashers) mesh.morphTargetInfluences[index] = influence

    const lean = current.yaw / MAX_YAW
    pivot.rotation.set(current.pitch, current.yaw, current.roll, 'YXZ')
    pivot.position.set(lean * SHIFT_MAX, lift.x, 0)
    // 튀어 오르면 닿는 그림자가 옅어지고, 눌리면 조금 넓어진다
    contact.material.opacity = 0.45 * Math.max(0.3, 1 - lift.x * 5)
    contact.scale.setScalar(1 + Math.max(0, squash.x) * 0.6)
    contact.position.x = lean * SHIFT_MAX
    shadow.position.x = 0.7 + lean * SHIFT_MAX
    if (prism) {
      const box = host.clientWidth
      const next = `translate3d(${(lean * PRISM_SHIFT * box).toFixed(1)}px, ${(
        (current.pitch / MAX_PITCH) *
        PRISM_SHIFT *
        0.5 *
        box
      ).toFixed(1)}px, 0)`
      if (next !== prismX) {
        prism.style.transform = next
        prismX = next
      }
    }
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
    zone.removeEventListener('pointerdown', onPointerDown)
    window.removeEventListener('pointerup', onPointerUp)
    window.removeEventListener('pointercancel', onPointerUp)
    if (prism) prism.style.transform = ''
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
