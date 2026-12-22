import { computed } from 'vue'
import { useDisplay } from 'vuetify'

// FR-REVIEW-06.6 9: 헤더의 돋보기 · 알림 · 계정 창은 헤더 아래 끝에서 12px 떨어진다. v-menu의 offset은 버튼(48px) 아래 끝이 기준이라
// 버튼 아래에 남는 헤더 높이를 더한다. 헤더 높이는 1440px 이상 88, 미만 73 (tokens.css --header-h와 같은 값, D-95 2절)
const BUTTON_SIZE = 48
const GAP = 12

export function useHeaderPop() {
  const { width } = useDisplay()
  const headerHeight = computed(() => (width.value >= 1440 ? 88 : 73))
  const popOffset = computed(() => (headerHeight.value - BUTTON_SIZE) / 2 + GAP)
  return { headerHeight, popOffset }
}
