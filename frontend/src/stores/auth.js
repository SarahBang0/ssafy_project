import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'

import { logout as requestLogout, refresh } from '@/api/auth'
import { getMyMemberType } from '@/api/members'

// 인증 스토어 (FR-USER-02.6). Access 토큰은 메모리에만 둔다 (브라우저 저장소 사용 금지).
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref(null)
  const member = ref(null)
  // 재발급 실패로 로그인 화면에 보냈다는 표시. 「다시 로그인해 주세요」 문구는 로그인 화면(FR-USER-02.9)이 띄운다.
  const sessionExpired = ref(false)
  const isLoggedIn = computed(() => Boolean(accessToken.value))
  // 앱 시작 복구가 진행 중인지 (FR-USER-02.10). 헤더가 복구가 끝나기 전에는 로그인 관련 항목을 그리지 않는 데 쓴다.
  const isRestoring = ref(false)
  // 회원 종류 'PERSONAL' | 'COMPANY' (FR-USER-07.8). 로그인 · 복원 뒤 내 정보를 한 번 더 불러 채운다 (startMemberTypeSync).
  // 받기 전에는 null이라 개인/기업에 따라 바뀌는 글자는 자리만 잡는다 (07.11). 불러오기가 실패하면 서버 기본값 COMPANY로 본다.
  const memberType = ref(null)
  // 회원 종류를 부른 회원 id와 요청 번호. 같은 회원의 401 재발급(setLogin)은 다시 부르지 않고, 늦은 응답은 버린다.
  let memberTypeOf = null
  let memberTypeSeq = 0

  // 진행 중·끝난 복구 Promise. state에 두지 않아 devtools 직렬화에 섞이지 않고, 스토어마다 따로 기억된다.
  let restoring = null
  // 진행 중인 로그아웃 Promise. 끝나면 비워서 다음 로그아웃이 다시 API를 부를 수 있게 한다.
  let loggingOut = null

  function setLogin(result) {
    accessToken.value = result.accessToken
    member.value = result.member
    sessionExpired.value = false
  }

  // 로그인한 회원(id)이 바뀔 때마다 회원 종류를 한 번 부른다. 이메일 · 구글 로그인, 가입, 새로고침 복원이 모두 setLogin을 거친다.
  // 같은 회원의 401 재발급은 id가 같아 다시 부르지 않는다. 앱 시작(main.js)에서 한 번만 켠다:
  // 컴포넌트 테스트가 로그인 상태를 만들 때마다 조회가 늘지 않게 하려는 것이다.
  let syncing = false
  function startMemberTypeSync() {
    if (syncing) return
    syncing = true
    watch(
      () => (accessToken.value ? (member.value?.id ?? null) : null),
      (id) => {
        if (id === null || id === memberTypeOf) return
        memberTypeOf = id
        memberType.value = null
        loadMemberType()
      },
      { immediate: true },
    )
  }

  async function loadMemberType() {
    const seq = ++memberTypeSeq
    let value
    try {
      value = await getMyMemberType()
    } catch {
      value = null
    }
    if (seq !== memberTypeSeq) return
    memberType.value = value === 'PERSONAL' ? 'PERSONAL' : 'COMPANY'
  }

  // 내 정보 조회 결과로 member만 바꾼다 (FR-USER-05.8). Access·로그인 상태는 건드리지 않는다.
  // 이름 수정 응답에는 memberType이 없어 값을 그대로 두고, 내 정보 응답처럼 있으면 바꾼다 (FR-USER-07.8).
  function setMember(value) {
    member.value = value
    if (value?.memberType === 'PERSONAL' || value?.memberType === 'COMPANY') {
      memberTypeSeq += 1
      memberType.value = value.memberType
    }
  }

  function clear() {
    accessToken.value = null
    member.value = null
    memberType.value = null
    memberTypeOf = null
    memberTypeSeq += 1
  }

  // 앱 시작 때 한 번만 재발급을 부르고, 다시 부르면 그 재발급이 끝나기를 기다린다 (Pinia가 반환 Promise를
  // 호출마다 감싸서 같은 객체는 아니다). 실패해도 거부하지 않고 비로그인으로 둔다.
  function restore() {
    if (!restoring) {
      isRestoring.value = true
      restoring = refresh()
        .then(setLogin)
        .catch(clear)
        .finally(() => {
          isRestoring.value = false
        })
    }
    return restoring
  }

  // 로그아웃 (FR-USER-02.10). API 성공·실패와 관계없이 스토어를 비우고, 거부하지 않는다.
  // 진행 중에 다시 부르면 같은 요청이 끝나기를 기다린다 (요청은 한 번).
  function logout() {
    if (!loggingOut) {
      loggingOut = requestLogout()
        .catch(() => {})
        .finally(() => {
          clear()
          loggingOut = null
        })
    }
    return loggingOut
  }

  return {
    accessToken,
    member,
    memberType,
    sessionExpired,
    isLoggedIn,
    isRestoring,
    setLogin,
    setMember,
    clear,
    restore,
    logout,
    startMemberTypeSync,
  }
})
