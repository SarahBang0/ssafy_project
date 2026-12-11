import { googleLink, googleLogin, googleSignup } from '@/api/auth'
import GoogleLoginButton from '@/components/auth/GoogleLoginButton.vue'
import NaverLoginButton from '@/components/auth/NaverLoginButton.vue'
import { GOOGLE_CALLBACK_PATH, takeGoogleAuth } from '@/utils/googleAuth'

// 구글 돌아오는 화면의 provider 설정값 (FR-USER-10.19). 공용 화면 OAuthCallback이 받는다 (항목 뜻은 그 파일 머리 주석).
// 10.8 · 10.16의 구글 화면 동작 · 문구 · 요소 id를 그대로 둔다.
export const GOOGLE_CALLBACK_PROVIDER = Object.freeze({
  key: 'google',
  name: '구글',
  codePrefix: 'GOOGLE',
  codeMessages: { GOOGLE_EMAIL_NOT_VERIFIED: '구글 계정의 이메일을 확인할 수 없습니다' },
  callbackPath: GOOGLE_CALLBACK_PATH,
  // sessionStorage googleAuth에서 state · nonce · redirect를 한 번 꺼낸다
  takeAuth: () => takeGoogleAuth(),
  // 구글은 state를 화면이 비교하고, 서버에는 code와 nonce를 보낸다 (정한 것 13번)
  login: (code, saved) => googleLogin({ code, nonce: saved.nonce }),
  signup: (body) => googleSignup(body),
  // 개인 · 기업 대표 · 초대 코드 세 갈래 (FR-USER-07.14). googleSignup이 memberType · inviteCode를 보낸다
  memberTypes: true,
  link: (body) => googleLink(body),
  retryButton: { component: GoogleLoginButton, label: 'Google로 다시 시도' },
  // NAVER 안내의 「네이버로 계속하기」는 10.18의 GOOGLE 안내 버튼과 짝이다 (FR-USER-10.21)
  otherProviders: {
    NAVER: {
      title: '네이버로 가입한 계정입니다',
      body: '네이버로 로그인해 주십시오',
      button: { component: NaverLoginButton, label: '네이버로 계속하기' },
    },
  },
})
