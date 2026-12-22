<script setup>
import { Search } from '@lucide/vue'

// 공통 검색창 (홈 FR-BID-01.9 · 검색 FR-BID-02.11 공유). 라우터를 모른다: 이동은 쓰는 쪽이 한다.
// 모양은 디자인 시안 v2 377:4160 (FR-BID-02.23): 입력 칸(안쪽 오른쪽 돋보기 그림) + 옆에 검정 「검색」 버튼.
// hero(FR-BID-01.20 A5, 두 홈 히어로): 입력 칸 안 돋보기 없음 · 글자 17px · 입력 칸과 「검색」 버튼의 높이가 같다.
// hero가 아니면(공고 검색 · 커뮤니티 목록 · 헤더 검색) 흰 상자 안에서 보이도록 G2 회색 칸이다: 바탕 --field-bg · 테두리 없음 · 모서리 6 · 누르면 청록 1px (FR-BID-02.28 X4).
// 검색하면 앞뒤 공백을 지운 검색어(빈 값이면 '')를 search 이벤트로 한 번 올린다 (BID.md FR-BID-01 정한 것 25번).
const MAX_LENGTH = 100 // BID.md FR-BID-02 정한 것 48번

const text = defineModel({ type: String, default: '' })
// 글자는 쓰는 쪽이 바꿀 수 있다. 기본값은 공고 검색용 글자 (게시판 목록 FR-BOARD-02.4가 다른 글자를 넣는다).
defineProps({
  placeholder: { type: String, default: '공고명으로 검색 (예: 시스템 구축)' },
  ariaLabel: { type: String, default: '공고명 검색' },
  hero: { type: Boolean, default: false },
})
const emit = defineEmits(['search'])

function submit() {
  emit('search', text.value.trim())
}

// 한글 조합 중 Enter는 글자를 확정하는 키라 검색으로 보지 않는다.
// Safari는 이 Enter에서 isComposing이 false이고 keyCode가 229로 와서 둘 다 본다 (PlanCardDialog·LicenseField와 같은 기준, BUG-573).
function onEnter(event) {
  if (event.isComposing || event.keyCode === 229) return
  submit()
}
</script>

<template>
  <div class="search-box" :class="{ 'search-box--hero': hero }">
    <v-text-field
      v-model="text"
      :placeholder="placeholder"
      :aria-label="ariaLabel"
      :maxlength="MAX_LENGTH"
      type="text"
      variant="outlined"
      :bg-color="hero ? 'white' : undefined"
      density="comfortable"
      hide-details
      autocomplete="off"
      class="search-box__field"
      @keydown.enter="onEnter"
    >
      <template v-if="!hero" #append-inner>
        <v-icon :icon="Search" size="20" class="search-box__icon" aria-hidden="true" />
      </template>
    </v-text-field>
    <v-btn type="button" color="grey-darken-4" class="search-box__btn" @click="submit">검색</v-btn>
  </div>
</template>

<style scoped>
.search-box {
  display: flex;
  align-items: center;
  gap: 10px;
}

.search-box__field {
  flex: 1 1 0;
  min-width: 0;
}

/* 히어로가 아닌 칸 높이는 옆 「검색」 버튼과 같은 --ctl-h (1440 이상 48 · 미만 40, FR-BID-02.28 X4).
   Vuetify 기본 높이 48과 위아래 안쪽 여백이 남아 1280 · 360에서 칸만 8px 컸으므로 조건 칸(.ui-field)처럼 여백을 0으로 덮는다 */
.search-box:not(.search-box--hero) .search-box__field {
  --v-input-control-height: var(--ctl-h);
  --v-field-padding-top: 0px;
  --v-field-padding-bottom: 0px;
}

.search-box:not(.search-box--hero) .search-box__field :deep(.v-field) {
  --v-field-input-padding-top: 0px;
  --v-field-input-padding-bottom: 0px;
}

.search-box:not(.search-box--hero) .search-box__field :deep(.v-field__input) {
  min-height: var(--ctl-h);
}

/* G2 회색 칸(바탕 · 테두리 · 청록 테두리는 vuetify-theme.css의 outlined 칸 규칙): 모서리 6. 높이는 「검색」 버튼과 같은 --ctl-h (density comfortable) */
.search-box__field :deep(.v-field) {
  border-radius: var(--radius-md);
}

.search-box--hero .search-box__field :deep(.v-field) {
  border-radius: var(--radius-sm);
}

.search-box__icon {
  color: var(--ink);
  opacity: 1;
}

.search-box__btn {
  flex: 0 0 auto;
  height: var(--ctl-h) !important;
  padding-inline: 24px;
  font-size: var(--fs-body);
}

/* 히어로: 입력 칸과 버튼이 같은 높이(--search-h)이고 위아래 끝선이 맞는다. 입력 글자 · 안내(placeholder)는 17px */
.search-box--hero {
  --search-h: 48px;
  align-items: stretch;
}

.search-box--hero .search-box__field {
  --v-input-control-height: var(--search-h);
}

.search-box--hero .search-box__field :deep(.v-field),
.search-box--hero .search-box__field :deep(.v-field__input) {
  font-size: var(--fs-hero-input);
}

/* 글자가 커져도 입력 칸이 --search-h보다 커지지 않게 줄 높이를 줄인다 (17px × 1.35 + 위아래 여백 24 < 48) */
.search-box--hero .search-box__field :deep(input) {
  line-height: 1.35;
}

.search-box--hero .search-box__btn {
  height: var(--search-h) !important;
}
</style>
