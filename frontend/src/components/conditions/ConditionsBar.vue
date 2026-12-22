<script setup>
// FR-MATCH-01.23 맞춤 조건 줄: 저장한 조건 배지(01.21) + 「조건 바꾸기」 버튼 + 펼침 박스(01.22 폼 박스 모드).
// 화면에 붙이는 것(맞춤 공고·요약)과 목록 다시 부르기는 부모 몫이다 (01.24·01.25). 이 줄은 조건을 부르지 않고 props로 받는다.
// 분류 선택지(getCategories)만 처음 열 때 이 줄이 부른다 (정한 것 46번).
import { computed, nextTick, ref, shallowRef, useId } from 'vue'

import { getCategories } from '@/api/categories'
import ConditionBadges from '@/components/conditions/ConditionBadges.vue'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { CONDITIONS_SAVED_TOAST } from '@/utils/conditionForm'
import { toCategoryItems } from '@/utils/categoryItems'
import { isEmptyConditions } from '@/utils/recommendedQuery'
import { ChevronDown, ChevronUp, Pencil, X } from '@lucide/vue'

const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // GET /companies/me/conditions 응답 6키. 불러오기 전·실패면 null.
  conditions: { type: Object, default: null },
  retrying: { type: Boolean, default: false },
  // 「맞춤 조건」 제목: 'always'는 늘 보이고 'mobile'은 md 이상에서 숨긴다
  heading: {
    type: String,
    default: 'always',
    validator: (value) => ['always', 'mobile'].includes(value),
  },
  // 흐리게 보일 배지 종류 (ConditionBadges에 그대로 넘긴다)
  dimmedKinds: { type: Array, default: () => [] },
  // 입찰 현황: 흰 카드 한 줄 — 제목 다음 조건 묶음(맞춤 공고 줄과 같은 모양, FR-BID-01.64 3번), 넘치면 다음 줄,
  // 「조건 바꾸기」는 오른쪽 끝 (디자이너 검수 2차 FR-MYPAGE-01.15. 01.12의 미색 상자 · 세로 표를 바꿈)
  boxed: { type: Boolean, default: false },
})

const emit = defineEmits(['retry', 'saved'])

const auth = useAuthStore()
const toast = useToastStore()

// 한 화면에 이 줄이 둘 와도(예: PC·모바일 자리) id가 겹치지 않게 한다
const uid = useId()
const boxId = `conditions-bar-box-${uid}`
const titleId = `conditions-bar-title-${uid}`

const showing = computed(() => props.status === 'ready' && props.conditions !== null)
const empty = computed(() => showing.value && isEmptyConditions(props.conditions))
const isOwner = computed(() => auth.member?.role === 'OWNER')

const open = ref(false)
const toggleButton = ref(null)
const form = ref(null)

// 박스를 닫고 포커스를 줄의 버튼으로 돌린다. 같은 버튼 하나로 「조건 정하기」·「조건 바꾸기」 글자만 바뀐다.
async function closeBox() {
  open.value = false
  await nextTick()
  toggleButton.value?.$el?.focus()
}

// 저장 중에는 ×·Esc·버튼으로 닫지 않는다 (저장 요청은 폼 안에 있다)
const saving = computed(() => form.value?.saving === true)

function closeUnlessSaving() {
  if (!saving.value) closeBox()
}

// 분류 선택지: 'idle' | 'loading' | 'ready' | 'error'. 처음 열 때 부르고, 성공하면 다시 부르지 않는다.
const categoryPhase = ref('idle')
const categoryItems = shallowRef([])
const categoriesRetrying = ref(false)
let categorySeq = 0

async function loadCategories() {
  const seq = ++categorySeq
  categoryPhase.value = 'loading'
  try {
    const result = await getCategories()
    if (seq !== categorySeq) return
    categoryItems.value = toCategoryItems(result?.groups)
    categoryPhase.value = 'ready'
  } catch {
    if (seq !== categorySeq) return
    categoryPhase.value = 'error'
  } finally {
    if (seq === categorySeq) categoriesRetrying.value = false
  }
}

// 다시 부르는 동안은 버튼이 비활성이라 이벤트가 오지 않는다
function retryCategories() {
  categoriesRetrying.value = true
  loadCategories()
}

async function openBox() {
  open.value = true
  if (categoryPhase.value === 'idle' || categoryPhase.value === 'error') loadCategories()
  await nextTick()
  form.value?.focus()
}

function toggle() {
  if (open.value) closeUnlessSaving()
  else openBox()
}

function onKeydownEsc(event) {
  // 분류 선택 목록이 열려 있으면 Esc는 그 목록만 닫는다
  // 잡는 단계(capture)에서 본다. 마우스로 연 목록은 포커스가 칸에 남아, Vuetify가 칸에서 먼저 목록을 닫으면 올라오는 단계에서는 이미 "false"다 (#618 리뷰)
  if (event.target?.getAttribute?.('aria-expanded') === 'true') return
  closeUnlessSaving()
}

// FR-BID-01.64 4-1: 저장 안내는 글자 대신 토스트로 띄운다 (협상 칩 즉시 저장 applied에는 없다)
function onSaved(payload) {
  toast.show(CONDITIONS_SAVED_TOAST)
  emit('saved', payload)
  closeBox()
}
</script>

<template>
  <div
    class="conditions-bar"
    :class="{ 'conditions-bar--boxed': boxed }"
    data-testid="conditions-bar"
  >
    <!-- PC: [제목][배지 …][버튼 오른쪽] 한 줄. md 미만: [제목 … 버튼] 한 줄 + 아래 배지 (CSS order) -->
    <div
      class="conditions-bar__head d-flex flex-wrap align-center ga-2"
      :class="{ 'conditions-bar__head--badges': showing && !empty }"
    >
      <h2
        class="conditions-bar__title text-subtitle-1 font-weight-bold"
        :class="{ 'd-md-none': heading === 'mobile' }"
      >
        맞춤 조건
      </h2>
      <div class="conditions-bar__content">
        <div v-if="status === 'loading'" role="status">
          <span class="d-sr-only">맞춤 조건을 불러오는 중입니다</span>
          <div class="d-flex ga-2" aria-hidden="true">
            <v-skeleton-loader
              v-for="n in 3"
              :key="n"
              boilerplate
              type="chip"
              color="transparent"
            />
          </div>
        </div>
        <RetryNotice
          v-else-if="status === 'error'"
          message="맞춤 조건을 불러오지 못했습니다"
          :retrying="retrying"
          @retry="emit('retry')"
        />
        <template v-else-if="showing">
          <span v-if="empty" class="text-body-2 text-medium-emphasis"
            >아직 맞춤 조건이 없습니다</span
          >
          <ConditionBadges v-else :conditions="conditions" :dimmed-kinds="dimmedKinds" />
        </template>
      </div>
      <div v-if="showing" class="conditions-bar__action">
        <UiButton
          v-if="isOwner"
          ref="toggleButton"
          data-testid="conditions-toggle"
          variant="line"
          small
          :aria-expanded="open ? 'true' : 'false'"
          :aria-controls="boxId"
          :aria-disabled="saving ? 'true' : undefined"
          :class="{ 'conditions-bar__toggle--saving': saving }"
          @click="toggle"
        >
          <!-- FR-BID-01.64 바뀜 4: 맞춤 공고 줄(boxed 아님)은 청록 글자 앞에 연필 -->
          <v-icon v-if="!boxed" :icon="Pencil" size="16" class="mr-1" aria-hidden="true" />
          {{ empty ? '조건 정하기' : '조건 바꾸기' }}
          <v-icon
            :icon="open ? ChevronUp : ChevronDown"
            size="20"
            class="ml-1"
            aria-hidden="true"
          />
        </UiButton>
        <span v-else class="text-body-2 text-medium-emphasis">조건은 대표만 바꿀 수 있습니다</span>
      </div>
    </div>

    <!-- 박스는 열 때마다 새로 그린다: 폼이 그때의 조건으로 시작하고 고치던 입력은 남지 않는다 -->
    <div
      v-if="open && showing"
      :id="boxId"
      role="region"
      :aria-labelledby="titleId"
      class="conditions-bar__box"
      data-testid="conditions-box"
      @keydown.esc.capture="onKeydownEsc"
    >
      <div class="d-flex align-start justify-space-between ga-2">
        <p :id="titleId" class="text-subtitle-1 font-weight-bold mb-0">맞춤 조건 바꾸기</p>
        <v-btn
          icon
          variant="text"
          size="small"
          aria-label="닫기"
          data-testid="conditions-close"
          @click="closeUnlessSaving"
        >
          <v-icon :icon="X" size="20" aria-hidden="true" />
        </v-btn>
      </div>
      <p class="text-caption text-medium-emphasis mb-4">
        저장하면 아래 목록이 바로 바뀝니다. 회사 조건은 대표만 바꿀 수 있습니다
      </p>
      <ConditionsForm
        ref="form"
        in-box
        :conditions="conditions"
        :category-items="categoryItems"
        :categories-loading="categoryPhase === 'loading'"
        :categories-failed="categoryPhase === 'error'"
        :categories-retrying="categoriesRetrying"
        @retry-categories="retryCategories"
        @saved="onSaved"
        @applied="emit('saved', $event)"
        @cancel="closeUnlessSaving"
      />
    </div>
  </div>
</template>

<style scoped>
.conditions-bar__title {
  order: 1;
  flex: 1 1 auto;
}
.conditions-bar__action {
  order: 2;
}
.conditions-bar__content {
  order: 3;
  flex: 1 1 100%;
  min-width: 0;
}
/* 저장 중에는 토글로 닫히지 않는다: 포커스를 잃지 않게 disabled 대신 aria-disabled + 클릭 무시 */
.conditions-bar__toggle--saving {
  opacity: 0.5;
}
/* 박스(FR-MYPAGE-01.30): 맞춤 공고 · 입찰 현황 · 맞춤 조건 수정 화면이 같은 모양이다. 흰 바탕 + 옅은 선 한 겹, 모서리 6.
   입력 칸은 공통 --field-bg, 칩 색은 각 칸의 기본값, 협상 체크 모양은 ConditionsForm이 정한다 */
.conditions-bar__box {
  width: 100%;
  margin-top: 16px;
  padding: 20px 24px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--white);
}
/* 「조건 바꾸기」: 회색 바탕 없이 청록 글자 + 연필. 마우스 올림 · 펼침이면 민트 바탕 */
.conditions-bar:not(.conditions-bar--boxed) .conditions-bar__action .ui-btn--line {
  background: transparent !important;
  color: var(--accent-deep) !important;
  font-weight: 700;
}
.conditions-bar:not(.conditions-bar--boxed) .conditions-bar__action .ui-btn--line:hover,
.conditions-bar:not(.conditions-bar--boxed)
  .conditions-bar__action
  .ui-btn--line[aria-expanded='true'] {
  background: var(--teal-50) !important;
}
@media (max-width: 599.98px) {
  .conditions-bar__box {
    padding: 16px;
  }
}
/* 입찰 현황 카드: 흰 바탕 · 카드 그림자. 배치는 맞춤 공고 줄과 같다(960 이상 [제목][묶음 …][버튼] 한 줄, 미만은 [제목 … 버튼] + 아래 묶음) */
.conditions-bar--boxed .conditions-bar__head {
  column-gap: 20px !important;
  padding: 14px 20px;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}
/* FR-MYPAGE-01.21 Z4-5: 입찰 현황 카드의 「조건 바꾸기」만 흰 바탕 · 1px --border 테두리 · 모서리 4, 마우스 올림 --bg (다른 화면은 회색 line 그대로) */
.conditions-bar--boxed .conditions-bar__action .ui-btn--line {
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white) !important;
}
.conditions-bar--boxed .conditions-bar__action .ui-btn--line:hover {
  background: var(--bg) !important;
}
@media (min-width: 960px) {
  .conditions-bar__title {
    flex: 0 0 auto;
  }
  .conditions-bar__content {
    order: 2;
    flex: 1 1 0;
  }
  .conditions-bar__action {
    order: 3;
  }
  /* FR-MYPAGE-01.32 3-1: 배지가 여러 줄이어도 제목 · 「조건 바꾸기」는 첫 줄에 고정. 첫 줄 높이 28px(제목 글줄 · 작은 버튼)에
     맞춰 배지(24px)는 위아래 2px 여백이다. 한 줄이면 가운데 정렬 때와 같다. !important는 align-center 유틸을 이기기 위한 것 */
  .conditions-bar__head--badges {
    align-items: flex-start !important;
  }
  .conditions-bar__head--badges .conditions-bar__title,
  .conditions-bar__head--badges .conditions-bar__action {
    display: flex;
    align-items: center;
    min-height: 28px;
  }
  .conditions-bar__head--badges .conditions-bar__content {
    padding-block: 2px;
  }
}
</style>
