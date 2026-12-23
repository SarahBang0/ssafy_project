<script setup>
// FR-PLAN-01.11: 왼편 「포기 (보드에서 빼기)」는 give-up(card)만 올린다. 확인 창·요청은 부모 몫이고, 요청 중(givingUp)은 버튼 loading, 실패 문구(giveUpMessage)는 액션 위에 보인다.
// FR-PLAN-02.9: 목록 아래 입력 줄(직접 항목 추가)과 항목마다 삭제 버튼. 추가·삭제 성공은 total-change(watchId, 전체 증감, 완료 증감)로 알린다.
// FR-PLAN-02.8 카드 대화상자. 머리는 card(보드 items의 최신 카드)로 바로 그리고, 체크리스트는 열 때마다 불러온다.
// 보드 카드의 n/m은 이 컴포넌트가 직접 고치지 않고 이벤트로 알린다: counts(watchId, done, total) 불러온 값, done-change(watchId, delta) 체크 증감.
// 부모가 modelValue로 열고 닫고, card는 부모가 watchId로 찾은 최신 카드를 준다. 닫히면 연 요소(카드 본체)로 포커스를 돌려준다 (ConfirmDialog와 같다).
import { computed, nextTick, ref, useId, watch } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import { usePlanChecklist } from '@/composables/usePlanChecklist'
import { cardMetaLine, stateChips } from '@/utils/planCardText'
import { CHECKLIST_CARD_NOT_FOUND, CHECKLIST_LOAD_FAILED } from '@/utils/planMessage'
import { Trash2, X } from '@lucide/vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  card: { type: Object, default: null },
  now: { type: Date, default: () => new Date() },
  givingUp: { type: Boolean, default: false },
  giveUpMessage: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue', 'counts', 'done-change', 'total-change', 'give-up'])

const titleId = useId()

const {
  items,
  loading,
  error,
  messages,
  adding,
  addMessage,
  open,
  retry,
  toggle,
  add,
  clearAddMessage,
  remove,
  isPending,
} = usePlanChecklist({
  onCounts: (watchId, done, total) => emit('counts', watchId, done, total),
  onDoneChange: (watchId, delta) => emit('done-change', watchId, delta),
  onTotalChange: (watchId, deltaTotal, deltaDone) =>
    emit('total-change', watchId, deltaTotal, deltaDone),
})

const draft = ref('')
const inputRef = ref(null)
const showAdd = computed(() => !loading.value && !error.value)

const isBid = computed(() => props.card?.targetType === 'BID')
const chips = computed(() => (props.card ? stateChips(props.card) : []))
const metaLine = computed(() => (props.card ? cardMetaLine(props.card, props.now) : ''))
const showDetail = computed(() => isBid.value && Boolean(props.card?.bidNoticeNo))
const notFound = computed(() => error.value?.status === 404)

let opener = null

// 열릴 때마다 불러온다. 포커스가 옮겨 가기 전(watch는 화면 갱신 전에 돈다)에 열기 전 요소를 기억한다.
watch(
  () => props.modelValue,
  async (isOpen, wasOpen) => {
    if (isOpen && !wasOpen) {
      opener = document.activeElement
      draft.value = ''
      if (props.card) open(props.card.watchId)
    } else if (!isOpen && wasOpen) {
      const target = opener
      opener = null
      await nextTick()
      if (target && target.isConnected) target.focus()
    }
  },
)

if (props.modelValue && props.card) open(props.card.watchId)

// 추가: 한글 조합 중 Enter(조합을 끝내는 키)는 무시한다. 성공하면 입력창을 비우고 포커스를 둔다 (버튼으로 눌러도).
// 응답 전에 창을 닫았으면 포커스를 옮기지 않는다: 연 요소로 돌아간 포커스를 사라지는 입력창이 가져가면 안 된다 (#421 리뷰).
// draft는 다시 열 때 비운다.
async function submit() {
  if (adding.value) return
  const added = await add(draft.value)
  if (!added || !props.modelValue) return
  draft.value = ''
  await nextTick()
  inputRef.value?.focus()
}

function onEnter(event) {
  if (event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  submit()
}

function close() {
  emit('update:modelValue', false)
}

// 요청 중인 항목을 다시 누르면 브라우저가 체크 모양만 바꾸지 못하게 막는다 (바뀐 값이 없어서 화면이 다시 그려지지 않기 때문)
function guardClick(event, itemId) {
  if (isPending(itemId)) event.preventDefault()
}
</script>

<template>
  <v-dialog
    :model-value="modelValue"
    max-width="560"
    scrollable
    :aria-labelledby="titleId"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <v-card v-if="card">
      <div class="d-flex align-start justify-space-between ga-2 px-6 pt-5 pb-2">
        <h2 :id="titleId" class="text-h6 font-weight-bold text-break" data-testid="dialog-title">
          {{ card.title }}
        </h2>
        <v-btn
          icon
          aria-label="닫기"
          variant="text"
          size="small"
          density="comfortable"
          @click="close"
        >
          <v-icon :icon="X" size="20" aria-hidden="true" />
        </v-btn>
      </div>
      <div class="d-flex flex-wrap align-center ga-2 px-6 pb-3">
        <v-chip
          v-for="chip in chips"
          :key="chip"
          data-testid="dialog-chip"
          size="x-small"
          label
          color="error"
          variant="outlined"
        >
          {{ chip }}
        </v-chip>
        <DdayChip
          v-if="!card.canceled"
          :close-at="card.closeAt"
          :now="now"
          :prefix="isBid ? '' : '의견 '"
        />
        <span class="text-body-2 text-medium-emphasis text-break" data-testid="dialog-meta">
          {{ metaLine }}
        </span>
      </div>

      <v-card-text class="pt-0">
        <template v-if="loading">
          <div role="status">
            <span class="d-sr-only">체크리스트를 불러오는 중입니다</span>
          </div>
          <div aria-hidden="true" data-testid="checklist-skeleton">
            <v-skeleton-loader
              v-for="n in 3"
              :key="n"
              boilerplate
              type="list-item"
              color="transparent"
            />
          </div>
        </template>

        <p
          v-else-if="notFound"
          class="text-body-1 text-center py-6"
          role="alert"
          data-testid="checklist-not-found"
        >
          {{ CHECKLIST_CARD_NOT_FOUND }}
        </p>
        <RetryNotice v-else-if="error" :message="CHECKLIST_LOAD_FAILED" @retry="retry" />

        <p v-else-if="items.length === 0" class="text-body-2 text-medium-emphasis py-4">
          체크리스트 없음
        </p>

        <ul v-else class="checklist pa-0" data-testid="checklist">
          <li v-for="item in items" :key="item.itemId" data-testid="checklist-item">
            <div class="d-flex align-center ga-1">
              <v-checkbox
                class="checklist__check"
                :model-value="item.done"
                :label="item.title"
                hide-details
                density="compact"
                @click="guardClick($event, item.itemId)"
                @update:model-value="(value) => toggle(item.itemId, Boolean(value))"
              />
              <v-btn
                class="flex-shrink-0"
                icon
                variant="text"
                size="small"
                :aria-label="`${item.title} 삭제`"
                @click="remove(item.itemId)"
              >
                <v-icon :icon="Trash2" size="20" aria-hidden="true" />
              </v-btn>
            </div>
            <p
              class="text-caption text-error checklist__message"
              aria-live="polite"
              data-testid="checklist-message"
            >
              {{ messages[item.itemId] ?? '' }}
            </p>
          </li>
        </ul>

        <div v-if="showAdd" class="mt-3" data-testid="checklist-add">
          <div class="d-flex align-start ga-2">
            <v-text-field
              ref="inputRef"
              v-model="draft"
              class="checklist__input"
              placeholder="직접 항목 추가"
              aria-label="직접 항목 추가"
              variant="outlined"
              density="compact"
              hide-details
              :readonly="adding"
              @input="clearAddMessage"
              @keydown.enter="onEnter"
            />
            <v-btn
              class="flex-shrink-0"
              color="primary"
              variant="tonal"
              :loading="adding"
              :disabled="adding"
              @click="submit"
            >
              추가
            </v-btn>
          </div>
          <p
            class="text-caption text-error mt-1 mb-0"
            aria-live="polite"
            data-testid="checklist-add-message"
          >
            {{ addMessage }}
          </p>
        </div>
      </v-card-text>

      <p class="text-caption text-error px-6 mb-1" aria-live="polite" data-testid="give-up-message">
        {{ giveUpMessage }}
      </p>
      <v-card-actions class="px-6 pb-4 flex-wrap">
        <v-btn color="error" variant="text" :loading="givingUp" @click="emit('give-up', card)">
          포기 (보드에서 빼기)
        </v-btn>
        <v-spacer />
        <v-btn v-if="showDetail" variant="text" :to="`/bids/${card.bidNoticeNo}`">
          공고 상세 보기 →
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<style scoped>
.checklist {
  list-style: none;
}
.checklist__check {
  flex: 1 1 0;
  min-width: 0;
}
/* FR-MYPAGE-01.35 체크박스: Lucide SquareCheck · Square 그대로, 크기 20. 고르면 청록으로 채우고 흰 체크, 안 고르면 가는 회색 테두리 */
.checklist__check :deep(.v-selection-control__input > .v-icon) {
  color: var(--mute);
  font-size: 20px;
  opacity: 1;
}
.checklist__check :deep(.v-selection-control__input > .v-icon > svg) {
  stroke-width: 1.75;
}
.checklist__check :deep(.v-selection-control--dirty .v-selection-control__input > .v-icon) {
  color: var(--accent-strong);
}
.checklist__check :deep(.v-selection-control--dirty .v-icon > svg > rect) {
  fill: currentColor;
}
.checklist__check :deep(.v-selection-control--dirty .v-icon > svg > path) {
  stroke: var(--white);
}
.checklist__input {
  flex: 1 1 0;
  min-width: 0;
}
.checklist__message {
  min-height: 0;
  margin-left: 40px;
}
:deep(.v-label) {
  white-space: normal;
  overflow-wrap: anywhere;
}
</style>
