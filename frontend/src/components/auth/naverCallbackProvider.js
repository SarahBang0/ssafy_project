import { naverLink, naverLogin, naverSignup } from '@/api/auth'
import GoogleLoginButton from '@/components/auth/GoogleLoginButton.vue'
import NaverLoginButton from '@/components/auth/NaverLoginButton.vue'
import { NAVER_CALLBACK_PATH, takeNaverAuth } from '@/utils/naverAuth'

// 네이버 돌아오는 화면의 provider 설정값 (FR-USER-10.18). 공용 화면 OAuthCallback이 받는다 (항목 뜻은 그 파일 머리 주석).
export const NAVER_CALLBACK_PROVIDER = Object.freeze({
  key: 'naver',
  name: '네이버',
  codePrefix: 'NAVER',
  codeMessages: {
    NAVER_EMAIL_NOT_PROVIDED:
      '네이버 계정의 이메일을 받지 못했습니다. 이메일 제공에 동의해 주십시오',
  },
  callbackPath: NAVER_CALLBACK_PATH,
  // sessionStorage naverAuth에서 state · redirect를 한 번 꺼낸다
  takeAuth: () => takeNaverAuth(),
  // 네이버는 nonce가 없어 code와 state를 서버에 보낸다
  login: (code, saved) => naverLogin({ code, state: saved.state }),
  signup: (body) => naverSignup(body),
  // 개인 · 기업 대표 · 초대 코드 세 갈래 (FR-USER-07.15). naverSignup이 memberType · inviteCode를 보낸다
  memberTypes: true,
  link: (body) => naverLink(body),
  retryButton: { component: NaverLoginButton, label: '네이버로 다시 시도' },
  otherProviders: {
    GOOGLE: {
      title: '구글로 가입한 계정입니다',
      body: '구글로 로그인해 주십시오',
      button: { component: GoogleLoginButton, label: 'Google로 계속하기' },
    },
  },
})
