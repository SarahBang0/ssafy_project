import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getNotificationSettings, updateNotificationSetting } from '../notifications'

// FR-NOTI-04.5 알림 설정 API 모듈 (watches.spec.js 방식)
const originalAdapter = http.defaults.adapter
let captured

function fakeResponse(status, data) {
  http.defaults.adapter = (config) => {
    captured = config
    const response = { data, status, statusText: '', headers: {}, config, request: {} }
    if (config.validateStatus(status)) return Promise.resolve(response)
    return Promise.reject(
      new AxiosError(
        `Request failed with status code ${status}`,
        'ERR_BAD_RESPONSE',
        config,
        {},
        response,
      ),
    )
  }
}

describe('api/notifications 알림 설정 (FR-NOTI-04.5)', () => {
  beforeEach(() => {
    captured = undefined
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('getNotificationSettings는 GET /notifications/settings를 보내고 data를 돌려준다', async () => {
    const data = { items: [{ type: 'MATCH_NEW', enabled: false }] }
    fakeResponse(200, { success: true, data, error: null })

    const result = await getNotificationSettings()

    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/notifications/settings')
    expect(result).toEqual(data)
  })

  it('updateNotificationSetting은 PUT /notifications/settings/{type}에 { enabled }를 보낸다', async () => {
    const data = { type: 'WATCH_CHANGED', enabled: false }
    fakeResponse(200, { success: true, data, error: null })

    const result = await updateNotificationSetting('WATCH_CHANGED', false)

    expect(captured.method).toBe('put')
    expect(captured.url).toBe('/notifications/settings/WATCH_CHANGED')
    expect(JSON.parse(captured.data)).toEqual({ enabled: false })
    expect(result).toEqual(data)
  })

  it.each([
    ['getNotificationSettings', () => getNotificationSettings()],
    ['updateNotificationSetting', () => updateNotificationSetting('MATCH_NEW', true)],
  ])('%s는 실패하면 ApiError를 던진다', async (_name, call) => {
    fakeResponse(400, {
      success: false,
      data: null,
      error: { code: 'INVALID_INPUT', message: '서버 메시지' },
    })

    await expect(call()).rejects.toBeInstanceOf(ApiError)
    await expect(call()).rejects.toMatchObject({ code: 'INVALID_INPUT', status: 400 })
  })
})
