<script setup>
import { Pencil } from '@lucide/vue'
import { ref, watch } from 'vue'

import { saveBidMemo, savePreSpecMemo } from '@/api/watches'
import { useAuthStore } from '@/stores/auth'

// 찜한 공고의 메모 줄 (FR-WATCH-02.2). 보기 줄 ↔ 편집 칸을 오간다.
// kind: 'BID' | 'PRE_SPEC', number: 공고 번호, memo: 서버가 준 메모(없으면 null)
const props = defineProps({
  kind: { type: String, required: true },
  number: { type: String, required: true },
  memo: { type: String, default: null },
  // FR-MYPAGE-01.22 카드 아래 줄용: 보기 줄이 「메모: 」 없이 한 줄 글(없으면 「메모 없음」 연회색) + 작은 「수정」이다
  compact: { type: Boolean, default: false },
})
const emit = defineEmits(['saved', 'unwatched', 'editing'])

const MAX_LENGTH = 2000
const MESSAGES = {
  failed: '메모를 저장하지 못했습니다',
  tooLong: '2000자까지 쓸 수 있습니다',
  unwatched: '찜이 해제된 공고입니다',
}

// 서버 02.1의 공백 정리(Java String.strip, Character.isWhitespace)와 같은 범위.
// JS trim과 달리 NBSP(0xA0)·0x2007·0x202F·0xFEFF는 지우지 않고, 0x1C~0x1F는 지운다.
function isServerWhitespace(code) {
  return (
    (code >= 0x09 && code <= 0x0d) ||
    (code >= 0x1c && code <= 0x20) ||
    code === 0x1680 ||
    (code >= 0x2000 && code <= 0x2006) ||
    (code >= 0x2008 && code <= 0x200a) ||
    code === 0x2028 ||
    code === 0x2029 ||
    code === 0x205f ||
    code === 0x3000
  )
}

// 글자 수는 앞뒤 공백을 지운 뒤 코드포인트로 센다
function countTrimmed(text) {
  const chars = [...text]
  let from = 0
  let to = chars.length
  while (from < to && isServerWhitespace(chars[from].codePointAt(0))) from++
  while (to > from && isServerWhitespace(chars[to - 1].codePointAt(0))) to--
  return to - from
}

const auth = useAuthStore()
const current = ref(props.memo)
const editing = ref(false)
const draft = ref('')
const saving = ref(false)
const message = ref('')

// 부모가 메모를 바꾸면 보기 값도 따라간다 (편집 중에는 쓰던 글자를 지키려고 건드리지 않고, 바뀌었다는 것만 적어 둔다)
let changedWhileEditing = false
watch(
  () => props.memo,
  (value) => {
    if (editing.value) changedWhileEditing = true
    else current.value = value
  },
)

// 카드가 편집 칸을 아래 줄 전체 폭으로 펼칠 수 있게 편집 시작 · 끝을 알린다 (FR-MYPAGE-01.22)
watch(editing, (value) => emit('editing', value))

function startEdit() {
  draft.value = current.value ?? ''
  message.value = ''
  changedWhileEditing = false
  editing.value = true
}

function cancel() {
  // 편집 중에 부모 값이 바뀌었으면 취소 뒤에는 그 값이 보인다 (옛 값이 아니라)
  if (changedWhileEditing) current.value = props.memo
  changedWhileEditing = false
  editing.value = false
  message.value = ''
}

function onInput(value) {
  draft.value = value ?? ''
  message.value = ''
}

async function save() {
  if (saving.value) return
  if (countTrimmed(draft.value) > MAX_LENGTH) {
    message.value = MESSAGES.tooLong
    return
  }
  saving.value = true
  message.value = ''
  try {
    const call = props.kind === 'PRE_SPEC' ? savePreSpecMemo : saveBidMemo
    // 입력값은 가공하지 않고 그대로 보낸다 (공백 정리는 서버)
    const saved = await call(props.number, draft.value)
    current.value = saved.memo ?? null
    changedWhileEditing = false
    editing.value = false
    emit('saved', current.value)
  } catch (error) {
    if (error?.status === 404 && error.code === 'WATCH_NOT_FOUND') {
      message.value = MESSAGES.unwatched
      emit('unwatched')
    } else if (error?.status === 401 && !auth.isLoggedIn) {
      // 재발급 실패로 로그인이 비워졌다. 로그인 화면으로 가므로 문구는 없다.
      message.value = ''
    } else {
      message.value = MESSAGES.failed
    }
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div
    :class="[
      compact ? 'd-flex flex-column ga-1 watch-memo--compact' : 'watch-memo--card ui-card',
      { 'watch-memo--editing': editing },
    ]"
  >
    <template v-if="compact">
      <div v-if="!editing" class="d-flex align-center ga-2">
        <p
          class="flex-grow-1 watch-memo-compact-text"
          :class="{ 'watch-memo-compact-text--empty': !current }"
          :title="current || undefined"
          @click="startEdit"
        >
          <span v-if="current" class="d-sr-only">메모: </span>{{ current || '메모 없음' }}
        </p>
        <v-btn size="small" variant="text" class="watch-memo-edit--compact" @click="startEdit"
          ><v-icon
            :icon="Pencil"
            size="16"
            class="mr-1 watch-memo-edit__icon"
            aria-hidden="true"
          />수정</v-btn
        >
      </div>
      <template v-else>
        <v-textarea
          :model-value="draft"
          aria-label="메모"
          rows="2"
          auto-grow
          hide-details
          density="compact"
          variant="outlined"
          :disabled="saving"
          @update:model-value="onInput"
        />
        <p v-if="message" class="text-body-2 text-error text-break" role="alert">{{ message }}</p>
        <div class="d-flex justify-end ga-2">
          <v-btn size="small" variant="text" :disabled="saving" @click="cancel">취소</v-btn>
          <v-btn size="small" color="primary" variant="flat" :loading="saving" @click="save"
            >저장</v-btn
          >
        </div>
      </template>
    </template>

    <!-- FR-BID-01.66 2차-5: 상세 화면(공고 · 사전규격)은 흰 상자 한 줄. 「메모」 배지(3차-2) · 내용 또는 입력칸 · 버튼 -->
    <template v-else>
      <span class="watch-memo__label text-caption">메모</span>
      <template v-if="!editing">
        <p
          class="watch-memo-text"
          :class="{ 'watch-memo-text--empty': !current }"
          v-text="current || '메모 없음'"
        />
        <div class="watch-memo__actions">
          <!-- FR-BID-01.66 3차-3: 찜 카드의 「수정」과 같은 모양 · 색이라 같은 클래스를 쓴다 -->
          <v-btn size="small" variant="text" class="watch-memo-edit--compact" @click="startEdit"
            ><v-icon
              :icon="Pencil"
              size="16"
              class="mr-1 watch-memo-edit__icon"
              aria-hidden="true"
            />수정</v-btn
          >
        </div>
      </template>
      <template v-else>
        <div class="watch-memo__field">
          <v-textarea
            :model-value="draft"
            aria-label="메모"
            rows="1"
            auto-grow
            hide-details
            density="compact"
            variant="outlined"
            :disabled="saving"
            @update:model-value="onInput"
          />
          <p v-if="message" class="text-body-2 text-error text-break mt-1" role="alert">
            {{ message }}
          </p>
        </div>
        <div class="watch-memo__actions">
          <v-btn size="small" variant="text" :disabled="saving" @click="cancel">취소</v-btn>
          <v-btn size="small" color="primary" variant="flat" :loading="saving" @click="save"
            >저장</v-btn
          >
        </div>
      </template>
    </template>
  </div>
</template>

<style scoped>
/* FR-BID-01.66 2차-5: 아래 카드들과 좌우 끝이 맞는 흰 상자(.ui-card). 여백은 기관 카드(.bid-agency)와 같다.
   이름표 · 내용 · 버튼은 첫 줄(40px)에 맞추고, 긴 메모는 가운데 칸에서 아래로 늘어난다 */
.watch-memo--card {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: start;
  column-gap: 16px;
  padding: 18px 24px;
}

.watch-memo-text {
  padding-block: 8px;
  line-height: 24px;
}

/* 3차-2: 맞춤 조건 줄의 「관심」 · 「분류」 배지(ConditionBadges.vue .condition-badges__name)와 같은 모양.
   위 여백 8px + 높이 24px이라 첫 줄 글자 · 입력칸 첫 줄과 세로 가운데가 같다 */
.watch-memo__label {
  display: inline-flex;
  align-items: center;
  height: 24px;
  margin-top: 8px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
  background: var(--teal-50);
  color: var(--accent-deep);
  font-weight: 500;
  white-space: nowrap;
}

.watch-memo__field {
  min-width: 0;
}

/* 3차-1: 이 칸만 흰 바탕 + 연한 회색 테두리. 초점(청록) · 오류 테두리는 전역 규칙 그대로다.
   전역의 「마우스 올림 때 테두리 투명」(tokens.css)보다 앞서도록 .watch-memo__field까지 적는다 */
.watch-memo--card .watch-memo__field :deep(.v-field.v-field--variant-outlined) {
  background: var(--white);
}

.watch-memo--card
  .watch-memo__field
  :deep(.v-field--variant-outlined:not(.v-field--focused):not(.v-field--error) .v-field__outline) {
  --v-field-border-opacity: 1;
  color: var(--line);
}

.watch-memo__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 40px;
}

/* 「수정」 글자 끝을 상자 안쪽 끝(위 기관 카드의 「펼치기」)에 맞춘다: 글자 버튼 좌우 여백 8px만큼 */
.watch-memo--card:not(.watch-memo--editing) .watch-memo__actions {
  margin-right: -8px;
}

/* 카드 아래 줄(FR-MYPAGE-01.22): 한 줄 글 + 줄임표. 메모 있으면 --ink, 없으면 --mute */
/* BUG-1743: 메모 글을 눌러도 편집이 열린다. 카드 전체를 덮는 제목 링크(::after) 위에 둔다 */
.watch-memo-compact-text {
  position: relative;
  z-index: 1;
  min-width: 0;
  cursor: pointer;
  overflow: hidden;
  color: var(--ink);
  font-size: var(--fs-small);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.watch-memo-compact-text--empty {
  color: var(--mute);
}

/* 카드 전체를 덮는 제목 링크 위에 두어 이 단추만 자기 동작을 한다 */
.watch-memo-edit--compact.v-btn {
  position: relative;
  z-index: 1;
  min-width: 0;
  padding: 0 8px;
  /* 평소 회색, 마우스 · 키보드 포커스에 진하게 (BUG-1743, 예진 요청). 연필 아이콘 색은 아래 따로 */
  color: var(--sub);
  font-size: var(--fs-small);
}

.watch-memo-edit--compact.v-btn:hover,
.watch-memo-edit--compact.v-btn:focus-visible {
  color: var(--ink);
}

/* 아이콘은 글자가 회색이어도 늘 본문 글자색 (아이콘 규칙 FR-MYPAGE-01.26 · 01.28, BUG-1743) */
.watch-memo-edit__icon {
  color: var(--ink);
}

.watch-memo--compact.watch-memo--editing {
  position: relative;
  z-index: 1;
}

.watch-memo-text {
  min-width: 0;
  color: var(--ink);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.watch-memo-text--empty {
  color: var(--sub);
}

/* 좁으면 고칠 때 버튼은 입력칸 아래 오른쪽 */
@media (max-width: 599.98px) {
  .watch-memo--card {
    column-gap: 12px;
    padding: 14px 16px;
  }

  .watch-memo--card .watch-memo__field {
    grid-column: 2 / -1;
  }

  .watch-memo--card.watch-memo--editing .watch-memo__actions {
    grid-column: 1 / -1;
    justify-content: flex-end;
    margin-top: 8px;
  }
}
</style>
