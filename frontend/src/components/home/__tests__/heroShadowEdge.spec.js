// BUG-1602: 홈 히어로 3D 바닥 그림자 판 가장자리가 0이 아니라 판 경계가 선으로 보였다.
// 그림 가장자리 띠에서 투명도를 0으로 줄이는 처리가 있는지 본다 (3D 그림 자체는 보지 않는다, D-98 4).
import { describe, it, expect } from 'vitest'
import * as THREE from 'three'
import { SHADOW_FADE_BAND, shadowEdgeFade, createShadowMaterial } from '../heroScene.js'

describe('BUG-1602 히어로 바닥 그림자 가장자리 페이드', () => {
  it('판의 네 가장자리(0 · 1)에서 투명도 배율은 0이다', () => {
    expect(shadowEdgeFade(0, 0.5)).toBe(0)
    expect(shadowEdgeFade(1, 0.5)).toBe(0)
    expect(shadowEdgeFade(0.5, 0)).toBe(0)
    expect(shadowEdgeFade(0.5, 1)).toBe(0)
    expect(shadowEdgeFade(0, 0)).toBe(0)
  })

  it('가운데와 가장자리 띠 안쪽은 1배라 그림자 모양 · 진하기가 그대로다', () => {
    expect(shadowEdgeFade(0.5, 0.5)).toBe(1)
    expect(shadowEdgeFade(SHADOW_FADE_BAND, 0.5)).toBe(1)
    expect(shadowEdgeFade(1 - SHADOW_FADE_BAND, 0.3)).toBe(1)
    expect(shadowEdgeFade(0.4, 0.7)).toBe(1)
  })

  it('띠는 판의 15~20%이고, 띠 안에서는 바깥으로 갈수록 줄어든다', () => {
    expect(SHADOW_FADE_BAND).toBeGreaterThanOrEqual(0.15)
    expect(SHADOW_FADE_BAND).toBeLessThanOrEqual(0.2)
    const a = shadowEdgeFade(SHADOW_FADE_BAND * 0.75, 0.5)
    const b = shadowEdgeFade(SHADOW_FADE_BAND * 0.5, 0.5)
    const c = shadowEdgeFade(SHADOW_FADE_BAND * 0.25, 0.5)
    expect(a).toBeLessThan(1)
    expect(b).toBeLessThan(a)
    expect(c).toBeLessThan(b)
    expect(c).toBeGreaterThan(0)
  })

  it('그림자 머티리얼은 그림을 쓰면서 셰이더에 가장자리 페이드를 끼운다', () => {
    const texture = new THREE.Texture()
    const material = createShadowMaterial(texture)
    expect(material.map).toBe(texture)
    expect(material.depthWrite).toBe(false)
    expect(typeof material.onBeforeCompile).toBe('function')
    const shader = { fragmentShader: 'void main() {\n#include <map_fragment>\n}' }
    material.onBeforeCompile(shader)
    expect(shader.fragmentShader).toContain('#include <map_fragment>')
    expect(shader.fragmentShader).toContain('smoothstep(0.0')
    expect(shader.fragmentShader).toContain('diffuseColor.a *=')
    expect(shader.fragmentShader).toContain(String(SHADOW_FADE_BAND))
  })
})
