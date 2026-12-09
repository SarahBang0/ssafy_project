// 우리 앱 밖 주소(구글 로그인 화면)로 이동한다. 테스트가 이 모듈을 가짜로 바꿔 이동할 주소를 확인한다 (FR-USER-10.7).
export function goExternal(url) {
  window.location.assign(url)
}
