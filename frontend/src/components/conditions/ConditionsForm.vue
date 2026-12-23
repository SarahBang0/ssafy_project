<script setup>
// FR-USER-04.9·04.10·04.11 내 조건 폼. 불러온 조건의 6키(관심·제외 키워드, 예산 최소·최대 글자, 분류, 협상)를
// 자기 상태로 복사해 각 칸에 넘긴다. 저장(04.11)은 이 폼이 모은 값으로 한다:
// 검사(남은 글자 → 예산 다시 읽기, 오류는 모두 보이고 첫 오류 칸에 포커스) → saveConditions 한 번 → 성공하면 /recommended.
// FR-MATCH-01.22 박스 모드(inBox): 맞춤 조건 줄의 펼침 박스 안에서 쓴다. 테두리 없이 PC는 두 칸,
// 버튼은 「취소」·「저장하고 다시 보기」, 성공하면 이동 대신 saved(보낸 6키)를 올린다.
// FR-MYPAGE-01.30: 기본 모드도 cancelable이면 저장 버튼 바로 왼쪽에 같은 「취소」를 둔다. 상자 모양(흰 카드 + 옅은 선)과 협상 체크 모양은 이 폼이 정한다.
// FR-MATCH-02.6 M4(1.5차): 「제안서로 평가하는 공고만 보기」(FR-MYPAGE-01.30에서 바꾼 이름)는 토글 칩(01.35 G4)이다. 박스 모드에서는 누르는 즉시
// 저장된 조건(props.conditions)에 협상 값만 바꿔 저장하고 applied(보낸 6키)를 올려 목록에 반영한다. 다른 칸의 고치던 값은 저장하지 않고 남긴다.
// 실패하면 칩을 되돌리고 폼 오류 한 줄을 보인다. 기본 모드(회사 맞춤 조건 화면)는 지금처럼 저장 버튼으로 함께 저장한다.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'
import { VCol, VRow } from 'vuetify/components'

import { saveConditions } from '@/api/companies'
import BudgetField from '@/components/conditions/BudgetField.vue'
import CategoryField from '@/components/conditions/CategoryField.vue'
import KeywordField from '@/components/conditions/KeywordField.vue'
import UiToggleChip from '@/components/ui/UiToggleChip.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { CONDITIONS_SAVED_TOAST, hasLeftover } from '@/utils/conditionForm'

const props = defineProps({
  // 불러온 조건 (6키 객체)
  conditions: { type: Object, required: true },
  // 분류 선택지 (toCategoryItems 결과)와 불러오기 상태 (조건과 따로 부른다)
  categoryItems: { type: Array, default: () => [] },
  categoriesLoading: { type: Boolean, default: false },
  categoriesFailed: { type: Boolean, default: false },
  categoriesRetrying: { type: Boolean, default: false },
  // 박스 모드 (FR-MATCH-01.22)
  inBox: { type: Boolean, default: false },
  // 기본 모드에서도 「취소」를 둘지 (FR-MYPAGE-01.30). 박스 모드는 늘 있다
  cancelable: { type: Boolean, default: false },
})

const emit = defineEmits(['retry-categories', 'saved', 'cancel', 'applied'])

const router = useRouter()
const toast = useToastStore()
const auth = useAuthStore()
const { smAndDown } = useDisplay()

const LEFTOVER_ERROR = 'Enter를 눌러 키워드를 추가해 주십시오'
const FORBIDDEN_ERROR = '대표만 수정할 수 있습니다'
const INVALID_ERROR = '입력한 내용을 다시 확인해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

// 예산 칸 처음 글자: 숫자는 쉼표 없이, null은 빈 칸
const toText = (value) => (value == null ? '' : String(value))

const includeKeywords = ref([...(props.conditions.includeKeywords ?? [])])
const excludeKeywords = ref([...(props.conditions.excludeKeywords ?? [])])
const budgetMin = ref(toText(props.conditions.budgetMin))
const budgetMax = ref(toText(props.conditions.budgetMax))
const categories = ref([...(props.conditions.categories ?? [])])
const negotiationOnly = ref(props.conditions.negotiationOnly === true)

const includeField = ref(null)
const excludeField = ref(null)
const budgetField = ref(null)

// 칸 배치: 기본 모드는 폭 960 이상에서 CSS grid 두 칸, 미만은 한 줄에 하나(여백 mb-6, FR-MYPAGE-01.37). 박스 모드는 v-row·v-col 두 칸.
// <component :is>에 'v-row' 글자를 주면 앱(vite-plugin-vuetify autoImport)에서 풀리지 않아 컴포넌트를 직접 넘긴다.
const rowTag = computed(() => (props.inBox ? VRow : 'div'))
const colTag = computed(() => (props.inBox ? VCol : 'div'))
const colProps = computed(() => (props.inBox ? { cols: 12, md: 6 } : {}))
const fieldClass = computed(() => (props.inBox ? 'mb-2' : 'mb-6'))

const saving = ref(false)
// 박스 모드에서 협상 칩을 눌러 바로 저장하는 중
const applying = ref(false)
const busy = computed(() => saving.value || applying.value)
const formError = ref('')
let unmounted = false

// 칸을 고치면(칩 추가·삭제, 예산, 분류, 체크) 폼 오류를 지운다
watch([includeKeywords, excludeKeywords, budgetMin, budgetMax, categories, negotiationOnly], () => {
  formError.value = ''
})

onBeforeUnmount(() => {
  unmounted = true
})

// 폼 오류 문구 (서버 message는 쓰지 않는다)
function failureMessage(error) {
  if (error?.status === 403 && error?.code === 'FORBIDDEN') return FORBIDDEN_ERROR
  if (error?.status === 400 && error?.code === 'INVALID_INPUT') return INVALID_ERROR
  return TRY_LATER
}

// 박스 모드 협상 칩: 저장된 조건에 협상 값만 바꿔 바로 저장한다
async function applyNegotiation(value) {
  if (!props.inBox || busy.value) return
  const before = !value
  const payload = {
    includeKeywords: [...(props.conditions.includeKeywords ?? [])],
    excludeKeywords: [...(props.conditions.excludeKeywords ?? [])],
    budgetMin: props.conditions.budgetMin ?? null,
    budgetMax: props.conditions.budgetMax ?? null,
    categories: [...(props.conditions.categories ?? [])],
    negotiationOnly: value,
  }
  applying.value = true
  try {
    await saveConditions(payload)
  } catch (error) {
    if (unmounted) return
    applying.value = false
    negotiationOnly.value = before
    if (error?.status === 401 && !auth.isLoggedIn) return
    // 칩을 되돌린 변경이 폼 오류를 지우므로, 그 뒤에 문구를 둔다
    await nextTick()
    formError.value = failureMessage(error)
    return
  }
  if (unmounted) return
  applying.value = false
  emit('applied', payload)
}

async function save() {
  if (busy.value) return
  formError.value = ''

  // 검사: 오류는 모두 동시에 보이고, 화면 순서(관심 → 제외 → 예산 최소 → 예산 최대)의 첫 오류 칸에 포커스한다
  const includeLeft = hasLeftover(includeField.value?.draft)
  const excludeLeft = hasLeftover(excludeField.value?.draft)
  if (includeLeft) includeField.value.showError(LEFTOVER_ERROR)
  if (excludeLeft) excludeField.value.showError(LEFTOVER_ERROR)
  const budget = budgetField.value.validate()
  const { errors } = budget

  if (includeLeft) return includeField.value.focus()
  if (excludeLeft) return excludeField.value.focus()
  if (errors.budgetMin || errors.range) return budgetField.value.focus('min')
  if (errors.budgetMax) return budgetField.value.focus('max')

  const payload = {
    includeKeywords: [...includeKeywords.value],
    excludeKeywords: [...excludeKeywords.value],
    budgetMin: budget.budgetMin,
    budgetMax: budget.budgetMax,
    categories: [...categories.value],
    negotiationOnly: negotiationOnly.value,
  }
  saving.value = true
  try {
    await saveConditions(payload)
  } catch (error) {
    if (unmounted) return
    saving.value = false
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다. 그 경우(로그인 상태가 빔)는 문구를 띄우지 않는다.
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 일반 실패와 같이 보인다.
    if (error?.status === 401 && !auth.isLoggedIn) return
    formError.value = failureMessage(error)
    return
  }
  // 요청 중에 화면을 떠났으면 이동·이벤트 없이 끝낸다 (저장은 그대로 됐다)
  if (unmounted) return
  saving.value = false
  // FR-BID-01.64 4-1: 맞춤 조건 화면 저장은 토스트를 띄우고 이동한다 (토스트는 이동 뒤에도 남는다). 박스 저장은 ConditionsBar가 띄운다
  if (props.inBox) emit('saved', payload)
  else {
    toast.show(CONDITIONS_SAVED_TOAST)
    router.push('/recommended')
  }
}

// 박스가 열 때 부른다: 관심 키워드 칸에 포커스
function focus() {
  includeField.value?.focus()
}

// saving: 맞춤 조건 줄의 박스가 저장 중에는 ×·Esc를 막으려고 읽는다 (FR-MATCH-01.23). 협상 칩을 바로 저장하는 중도 같다
defineExpose({ focus, saving: busy })
</script>

<template>
  <v-card
    :variant="inBox ? 'flat' : 'outlined'"
    class="conditions-form"
    :class="inBox ? 'conditions-form__card--in-box pa-0' : 'conditions-form__card--page'"
  >
    <!--
      저장은 버튼 클릭과 예산 칸 Enter(@enter)만 부른다. 브라우저의 폼 제출(제출 버튼 + 칸 Enter)은 쓰지 않는다.
      맥 크롬 한글 입력기는 조합 중 Enter를 키 누름 없이 Enter 글자로만 보내기도 해서, 키워드 칸이 Enter를 막아도 폼이 제출됐다.
    -->
    <form novalidate @submit.prevent>
      <!-- 관심 · 제외 / 예산 · 분류 두 칸 (DOM 순서 = 화면 순서). 박스 모드는 v-row, 기본 모드는 폭 960 이상에서 CSS grid (FR-MYPAGE-01.37) -->
      <component :is="rowTag" :class="{ 'conditions-form__fields': !inBox }">
        <component :is="colTag" v-bind="colProps">
          <KeywordField
            ref="includeField"
            v-model="includeKeywords"
            :readonly="saving"
            :class="fieldClass"
            label="관심 키워드"
            kind="include"
            input-id="conditions-include-keyword"
            :other-list="excludeKeywords"
          />
        </component>
        <component :is="colTag" v-bind="colProps">
          <KeywordField
            ref="excludeField"
            v-model="excludeKeywords"
            :readonly="saving"
            :class="fieldClass"
            label="제외 키워드"
            kind="exclude"
            input-id="conditions-exclude-keyword"
            :other-list="includeKeywords"
          />
        </component>
        <component :is="colTag" v-bind="colProps">
          <BudgetField
            ref="budgetField"
            :readonly="saving"
            v-model:min="budgetMin"
            v-model:max="budgetMax"
            :class="fieldClass"
            id-base="conditions-budget"
            @enter="save"
          />
        </component>
        <component :is="colTag" v-bind="colProps">
          <CategoryField
            v-model="categories"
            :disabled="saving"
            :class="fieldClass"
            input-id="conditions-category"
            :items="categoryItems"
            :loading="categoriesLoading"
            :failed="categoriesFailed"
            :retrying="categoriesRetrying"
            @retry="$emit('retry-categories')"
          />
        </component>
      </component>
      <!-- 폭 960 이상: 체크박스는 왼쪽 끝, 「취소」 · 저장은 오른쪽 끝에 한 줄 (FR-MYPAGE-01.37). 미만은 위아래로 쌓인다 -->
      <div class="conditions-form__footer">
        <div class="conditions-form__negotiation">
          <UiToggleChip
            v-model="negotiationOnly"
            label="제안서로 평가하는 공고만 보기"
            input-id="conditions-negotiation"
            :disabled="busy"
            @update:model-value="applyNegotiation"
          />
          <!-- FR-MATCH-02.7 R4: 박스 모드는 누르는 즉시 저장되므로 그렇다고 알린다. 저장 버튼으로 함께 저장하는 기본 모드(회사 맞춤 조건 화면)에는 없다 -->
          <span v-if="inBox" class="conditions-form__apply-note">바로 적용됩니다</span>
        </div>
        <!-- 폼 오류: 폭 960 이상은 체크박스 · 버튼 줄 위 한 줄(CSS order), 미만은 체크박스와 버튼 사이 -->
        <p v-if="formError" role="alert" class="conditions-form__error text-body-2 text-error">
          {{ formError }}
        </p>
        <div
          class="conditions-form__actions d-flex justify-end"
          :class="{ 'ga-3': inBox || cancelable }"
        >
          <!-- 「취소」: 저장 중에는 막고, 누를 때 입력 칸이 blur되지 않게 같은 mousedown 처리.
               좁은 화면에서는 글자 폭이고 저장 버튼이 나머지를 채운다 -->
          <v-btn
            v-if="inBox || cancelable"
            type="button"
            variant="outlined"
            size="large"
            :disabled="busy"
            @mousedown.prevent
            @click="emit('cancel')"
          >
            취소
          </v-btn>
          <!-- mousedown 기본 동작을 막아 누를 때 입력 칸이 blur되지 않게 한다.
               blur로 예산 오류 줄이 생기면 버튼이 밀려 손을 뗄 때 클릭이 사라진다 (#471 리뷰).
               검사는 save()가 blur 없이도 다시 하고, 키보드로 누르는 것은 그대로다 -->
          <v-btn
            type="button"
            color="grey-darken-4"
            size="large"
            :block="smAndDown && !inBox && !cancelable"
            :style="(inBox || cancelable) && smAndDown ? 'flex: 1 1 0' : undefined"
            :loading="saving"
            :disabled="applying"
            @mousedown.prevent
            @click="save"
          >
            {{ inBox ? '저장하고 다시 보기' : '저장하고 맞춤 공고 보기' }}
          </v-btn>
        </div>
      </div>
    </form>
  </v-card>
</template>

<style scoped>
/* FR-MATCH-01.27: 박스 안 폼은 바깥 판 바탕을 그대로 보이게 한다 (v-card 흰 바탕이 안쪽 상자로 보였다) */
.conditions-form__card--in-box {
  background: transparent;
}
/* FR-MYPAGE-01.30: 맞춤 조건 수정 화면의 카드도 「조건 바꾸기」 상자(ConditionsBar)와 같은 흰 바탕 · 1px --line · 모서리 · 여백 */
.conditions-form__card--page {
  padding: 20px 24px;
  background: var(--white);
}
/* FR-MYPAGE-01.37: 기본 모드 입력칸 두 칸. 줄 사이는 칸의 mb-6이 맡는다. 칩이 많아도 칸 폭이 밀리지 않게 minmax(0, 1fr) */
@media (min-width: 960px) {
  .conditions-form__fields {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    column-gap: 24px;
    align-items: start;
  }
}
/* 협상(FR-BID-01.64 바뀜 4, FR-MYPAGE-01.30에서 세 곳 모두): 채운 칩 대신 체크박스 모양(18px 네모 + 글자).
   켜지면 네모가 청록으로 차고 흰 ✓, 글자는 청록 */
.conditions-form :deep(.ui-toggle-chip),
.conditions-form :deep(.ui-toggle-chip:hover) {
  gap: 8px;
  padding: 0 4px 0 0;
  background: transparent;
  color: var(--ink);
}
.conditions-form :deep(.ui-toggle-chip::before) {
  content: '';
  flex: none;
  box-sizing: border-box;
  width: 18px;
  height: 18px;
  border: 1.5px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  transition:
    background-color 0.16s ease,
    border-color 0.16s ease;
}
.conditions-form :deep(.ui-toggle-chip:hover::before) {
  border-color: var(--accent);
}
.conditions-form :deep(.ui-toggle-chip--on),
.conditions-form :deep(.ui-toggle-chip--on:hover) {
  color: var(--accent-deep);
}
.conditions-form :deep(.ui-toggle-chip--on::before) {
  border-color: var(--accent-deep);
  background: var(--accent-deep);
}
.conditions-form :deep(.ui-toggle-chip__check) {
  position: absolute;
  top: 50%;
  left: 1px;
  margin: 0;
  color: var(--white);
  transform: translateY(-50%);
}
@media (prefers-reduced-motion: reduce) {
  .conditions-form :deep(.ui-toggle-chip),
  .conditions-form :deep(.ui-toggle-chip::before) {
    transition: none;
  }
}
@media (max-width: 599.98px) {
  .conditions-form__card--page {
    padding: 16px;
  }
}
.conditions-form__negotiation {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
}
/* FR-MATCH-02.7 R4: 협상 칩 옆 작은 회색 글 */
.conditions-form__apply-note {
  font-size: var(--fs-meta);
  color: var(--sub);
}
/* 좁은 화면: 체크 글자 바로 아래, 글자의 왼쪽 끝(네모 18 + 간격 8)에 맞춘다 (FR-MYPAGE-01.30 2차) */
@media (max-width: 599.98px) {
  .conditions-form__negotiation {
    display: block;
  }
  .conditions-form__apply-note {
    display: block;
    margin: -8px 0 0 26px;
  }
  /* 초점 선이 끌어올린 글을 가로지르지 않게 네모에만 두른다 */
  .conditions-form :deep(.ui-toggle-chip:has(.ui-toggle-chip__input:focus-visible)) {
    outline: none;
  }
  .conditions-form :deep(.ui-toggle-chip:has(.ui-toggle-chip__input:focus-visible)::before) {
    outline: 2px solid var(--accent-strong);
    outline-offset: 2px;
  }
}
.conditions-form__error {
  margin: 16px 0 0;
}
.conditions-form__actions {
  margin-top: 24px;
}
/* FR-MYPAGE-01.37: 폭 960 이상은 체크박스(왼쪽 끝)와 버튼(오른쪽 끝)이 한 줄, 폼 오류는 그 위 한 줄.
   위 칩에서 버튼까지 수정 화면은 32px(칸의 mb-6 + 8), 상자는 24px(칸의 mb-2 + 16) */
@media (min-width: 960px) {
  .conditions-form__footer {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    margin-top: 8px;
  }
  .conditions-form__card--in-box .conditions-form__footer {
    margin-top: 16px;
  }
  .conditions-form__negotiation,
  .conditions-form__actions {
    margin-top: 0;
  }
  .conditions-form__error {
    order: -1;
    flex: 0 0 100%;
    margin-top: 0;
  }
}
/* 폭 960~1023의 상자는 한 줄에 자리가 모자라 「바로 적용됩니다」를 600 미만처럼 체크 글자 바로 아래에 둔다 */
@media (min-width: 960px) and (max-width: 1023.98px) {
  /* 두 줄(약 53px)이 버튼(44px)보다 높아도 줄 높이가 버튼 높이로 남아 위 간격이 벌어지지 않게 한다 */
  .conditions-form__card--in-box .conditions-form__negotiation {
    display: block;
    margin-block: -5px;
  }
  .conditions-form__apply-note {
    display: block;
    margin: -8px 0 0 26px;
  }
  .conditions-form__card--in-box :deep(.ui-toggle-chip:has(.ui-toggle-chip__input:focus-visible)) {
    outline: none;
  }
  .conditions-form__card--in-box
    :deep(.ui-toggle-chip:has(.ui-toggle-chip__input:focus-visible)::before) {
    outline: 2px solid var(--accent-strong);
    outline-offset: 2px;
  }
}
</style>
