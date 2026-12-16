<script setup>
// 글 입력 표 (FR-BOARD-01.9, 와이어프레임 23): 분류 · 제목 · 내용 + 검사 + 「취소」·「등록」(고치기는 「저장」, FR-BOARD-01.10).
// 부모와 주고받는 방식 (단순하게):
//  - props `initial`({ category, title, content }): 처음 값. 마운트 때 칸에 채우고 「바뀐 내용」을 비교하는 기준이다. 글쓰기는 빈 값이다 (고치기는 글을 받은 뒤에 이 표를 그린다).
//  - props `submitLabel`: 제출 버튼 글자 (기본 「등록」).
//  - props `submitting`: 부모가 요청을 보내는 동안 true. 제출·「취소」가 막힌다 (보내는 중에 떠나면 글이 뒤에 생긴다).
//  - props `error`: 부모가 요청이 실패하면 그 ApiError를 내려 준다 (새 시도를 시작할 때 null로 되돌린다).
//    서버 400이 맞는 칸의 문구면 그 칸 아래에, 맞는 칸이 없는 400은 폼 위에 서버 문구 그대로, 그 밖(5xx·네트워크)은 「잠시 후 다시 시도해 주세요」를 보인다.
//  - emit `submit`({ category, title, content }): 검사를 통과했을 때만. 제목은 입력 그대로다.
//  - emit `cancel`(changed): 「취소」를 눌렀다. changed는 세 칸 중 하나라도 처음 값(initial)과 다른지 (글쓰기는 빈 값과 다른 것, 공백만 쳐도 채운 것).
// FR-BOARD-03.4: 제목과 내용 사이에 「관련 공고」 줄(PostBidPicker). initial.bid(글의 bid, 없으면 null)로 채우고,
//   submit에는 늘 bidNo(고른 공고번호, 없으면 null)를 담는다. 「관련 공고」를 바꿔도 changed다.
//   부모의 error가 404 BID_NOT_FOUND면 입력을 남기고 관련 공고 줄 아래에 BID_NOT_FOUND_MESSAGE를 보인다 (공고를 다시 고르면 사라진다).
import { nextTick, reactive, ref, watch } from 'vue'

import PostBidPicker from '@/components/posts/PostBidPicker.vue'
import { POST_CATEGORIES } from '@/utils/postCategories'
import {
  CONTENT_MAX_LENGTH,
  TRY_LATER_MESSAGE,
  countChars,
  fieldErrorFromServer,
  firstInvalidField,
  validatePost,
} from '@/utils/postForm'

const BID_NOT_FOUND_MESSAGE = '공고를 찾을 수 없습니다. 다시 선택해 주십시오'

const props = defineProps({
  initial: {
    type: Object,
    default: () => ({ category: null, title: '', content: '', bid: null }),
  },
  submitLabel: { type: String, default: '등록' },
  submitting: { type: Boolean, default: false },
  error: { type: Object, default: null },
})
const emit = defineEmits(['submit', 'cancel'])

const values = reactive({
  category: props.initial.category,
  title: props.initial.title,
  content: props.initial.content,
})
const bid = ref(props.initial.bid?.bidNoticeNo ? props.initial.bid : null)
const bidError = ref('')
const bidPicker = ref(null)
const errors = reactive({ category: '', title: '', content: '' })
const formError = ref('')
const inputs = { category: ref(null), title: ref(null), content: ref(null) }

const contentLength = () => countChars(values.content)

function focusField(field) {
  nextTick(() => inputs[field].value?.focus())
}

function onInput(field, value) {
  values[field] = value ?? (field === 'category' ? null : '')
  errors[field] = ''
}

function onSubmit() {
  const found = validatePost(values)
  for (const field of Object.keys(errors)) errors[field] = found[field] ?? ''
  formError.value = ''
  const first = firstInvalidField(found)
  if (first) {
    focusField(first)
    return
  }
  bidError.value = ''
  emit('submit', {
    category: values.category,
    title: values.title,
    content: values.content,
    bidNo: bid.value?.bidNoticeNo ?? null,
  })
}

function onBidChange(next) {
  bid.value = next
  bidError.value = ''
}

function onCancel() {
  const changed =
    values.category !== props.initial.category ||
    values.title !== props.initial.title ||
    values.content !== props.initial.content ||
    (bid.value?.bidNoticeNo ?? null) !== (props.initial.bid?.bidNoticeNo ?? null)
  emit('cancel', changed)
}

watch(
  () => props.error,
  (error) => {
    if (!error) return
    if (error.status === 404 && error.code === 'BID_NOT_FOUND') {
      bidError.value = BID_NOT_FOUND_MESSAGE
      nextTick(() => bidPicker.value?.focus())
      return
    }
    const hit = fieldErrorFromServer(error)
    if (hit) {
      errors[hit.field] = hit.text
      focusField(hit.field)
    } else {
      formError.value = error.status === 400 ? error.message : TRY_LATER_MESSAGE
    }
  },
)
</script>

<template>
  <form class="post-form post-form--paper" novalidate @submit.prevent="onSubmit">
    <p v-if="formError" role="alert" class="text-body-2 text-error mb-3">{{ formError }}</p>

    <div class="post-form__table">
      <div class="post-form__row">
        <label for="post-category" class="post-form__name">* 분류</label>
        <div class="post-form__field">
          <v-select
            id="post-category"
            :ref="inputs.category"
            :model-value="values.category"
            :items="POST_CATEGORIES"
            item-title="label"
            item-value="value"
            placeholder="분류를 선택해 주십시오"
            persistent-placeholder
            variant="outlined"
            density="comfortable"
            hide-details
            class="post-form__category"
            :error="Boolean(errors.category)"
            :aria-invalid="Boolean(errors.category)"
            :aria-describedby="errors.category ? 'post-category-error' : undefined"
            @update:model-value="onInput('category', $event)"
          />
          <p
            v-if="errors.category"
            id="post-category-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.category }}
          </p>
        </div>
      </div>

      <div class="post-form__row">
        <label for="post-title" class="post-form__name">* 제목</label>
        <div class="post-form__field">
          <v-text-field
            id="post-title"
            :ref="inputs.title"
            :model-value="values.title"
            placeholder="제목을 입력해 주십시오"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(errors.title)"
            :aria-invalid="Boolean(errors.title)"
            :aria-describedby="errors.title ? 'post-title-error' : undefined"
            @update:model-value="onInput('title', $event)"
          />
          <p v-if="errors.title" id="post-title-error" class="text-caption text-error mt-1 mb-0">
            {{ errors.title }}
          </p>
        </div>
      </div>

      <!-- FR-BOARD-03.4 (시안 377:7243): 제목과 내용 사이 「관련 공고」 줄 -->
      <div class="post-form__row" data-testid="post-bid-row">
        <!-- FR-BOARD-03.6: 고른 뒤에는 검색 칸이 없어 for를 떼고, 고른 공고 묶음이 이 이름표를 aria-labelledby로 가리킨다 -->
        <label id="post-bid-label" :for="bid ? undefined : 'post-bid'" class="post-form__name"
          >관련 공고</label
        >
        <div class="post-form__field">
          <PostBidPicker
            ref="bidPicker"
            :model-value="bid"
            labelledby="post-bid-label"
            :error="bidError"
            @update:model-value="onBidChange"
          />
        </div>
      </div>

      <div class="post-form__row">
        <label for="post-content" class="post-form__name">* 내용</label>
        <div class="post-form__field">
          <v-textarea
            id="post-content"
            :ref="inputs.content"
            :model-value="values.content"
            placeholder="내용을 입력해 주십시오"
            variant="outlined"
            rows="10"
            no-resize
            hide-details
            :error="Boolean(errors.content)"
            :aria-invalid="Boolean(errors.content)"
            :aria-describedby="errors.content ? 'post-content-error' : undefined"
            @update:model-value="onInput('content', $event)"
          />
          <p
            v-if="errors.content"
            id="post-content-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.content }}
          </p>
          <div class="d-flex justify-space-between ga-2 text-caption text-grey-darken-1 mt-1">
            <span>글에는 회사명이 함께 보입니다</span>
            <span data-testid="post-content-count">
              <span :class="contentLength() > CONTENT_MAX_LENGTH ? 'text-error' : ''">{{
                contentLength().toLocaleString('en-US')
              }}</span>
              / {{ CONTENT_MAX_LENGTH.toLocaleString('en-US') }}
            </span>
          </div>
        </div>
      </div>
    </div>

    <div class="d-flex justify-center ga-2 mt-6">
      <v-btn
        type="button"
        variant="outlined"
        color="grey-darken-4"
        class="post-form__button"
        :disabled="submitting"
        @click="onCancel"
        >취소</v-btn
      >
      <v-btn
        type="submit"
        variant="flat"
        color="grey-darken-4"
        class="post-form__button"
        :loading="submitting"
        :disabled="submitting"
      >
        {{ submitLabel }}
      </v-btn>
    </div>
  </form>
</template>

<style scoped>
.post-form__table {
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.post-form__row {
  display: grid;
  grid-template-columns: 140px minmax(0, 1fr);
  border-bottom: 1px solid var(--line);
}

.post-form__row:last-child {
  border-bottom: 0;
}

/* 디자인 시안 v2 D3 (FR-BOARD-02.7): 이름 칸은 회색(--bg) 바탕, 버튼은 넓게 */
.post-form__name {
  padding: 20px 16px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  background: var(--bg);
}

.post-form__button {
  min-width: 90px !important;
  height: var(--ctl-h) !important;
  font-size: var(--fs-body);
}

.post-form__field {
  min-width: 0;
  padding: 10px 16px;
}

.post-form__category {
  max-width: 240px;
}

/* FR-BOARD-01.15 1번 (3차 검수 Z7-1): 글쓰기 · 글 수정 폼의 입력 칸(분류 · 제목 · 내용 · 관련 공고 찾기)만 흰 바탕 + 1px --border + 모서리 6.
   사이트 공통 G2(회색 바탕 · 테두리 없음, vuetify-theme.css · tokens.css)는 그대로 두고 이 폼 안에서만 덮는다. 마우스를 올려도 테두리 색은 그대로,
   초점이면 청록(--accent-deep) 1px(Vuetify는 초점이면 2px). 오류 칸은 공통 규칙의 빨강 그대로(아래 규칙은 오류 칸을 빼 둔다).
   특이도: 공통의 올림 규칙(클래스 6개)보다 높게 :hover를 따로 적고, 초점 색은 공통의 !important에 !important로 맞선다. */
.post-form--paper :deep(.v-field.v-field--variant-outlined) {
  background: var(--white);
}

.post-form--paper :deep(.v-field--variant-outlined:not(.v-field--error) .v-field__outline) {
  --v-field-border-opacity: 1;
  --v-field-border-width: 1px;
  color: var(--border);
}

.post-form--paper
  :deep(
    .v-field--variant-outlined:not(.v-field--focused):not(.v-field--error):hover .v-field__outline
  ) {
  --v-field-border-opacity: 1;
  color: var(--border);
}

.post-form--paper
  :deep(.v-field--variant-outlined.v-field--focused:not(.v-field--error) .v-field__outline) {
  --v-field-border-width: 1px;
  color: var(--accent-deep) !important;
}

.post-form--paper :deep(.post-bid-picker__search) {
  border-color: var(--border);
  background: var(--white);
}

.post-form--paper :deep(.post-bid-picker__search:focus-within) {
  border-color: var(--accent-deep);
}

/* 360px(xs)에서는 이름 칸이 입력 위로 쌓인다 */
@media (max-width: 599.98px) {
  .post-form__row {
    grid-template-columns: minmax(0, 1fr);
  }

  .post-form__name {
    padding: 12px 16px;
  }

  .post-form__category {
    max-width: none;
  }
}
</style>
