<script setup>
// 공통 검색창 (홈 FR-BID-01.9 · 검색 FR-BID-02.11 공유). 라우터를 모른다: 이동은 쓰는 쪽이 한다.
// 모양은 디자인 시안 v2 377:4160 (FR-BID-02.23): 입력 칸(안쪽 오른쪽 돋보기 그림) + 옆에 검정 「검색」 버튼.
// 검색하면 앞뒤 공백을 지운 검색어(빈 값이면 '')를 search 이벤트로 한 번 올린다 (BID.md FR-BID-01 정한 것 25번).
const MAX_LENGTH = 100 // BID.md FR-BID-02 정한 것 48번

const text = defineModel({ type: String, default: '' })
// 글자는 쓰는 쪽이 바꿀 수 있다. 기본값은 공고 검색용 글자 (게시판 목록 FR-BOARD-02.4가 다른 글자를 넣는다).
defineProps({
  placeholder: { type: String, default: '공고명으로 검색 (예: 시스템 구축)' },
  ariaLabel: { type: String, default: '공고명 검색' },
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
  <div class="search-box">
    <v-text-field
      v-model="text"
      :placeholder="placeholder"
      :aria-label="ariaLabel"
      :maxlength="MAX_LENGTH"
      type="text"
      variant="outlined"
      bg-color="white"
      density="comfortable"
      hide-details
      autocomplete="off"
      class="search-box__field"
      @keydown.enter="onEnter"
    >
      <template #append-inner>
        <v-icon icon="mdi-magnify" class="search-box__icon" aria-hidden="true" />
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

.search-box__field :deep(.v-field) {
  border-radius: var(--radius-sm);
}

.search-box__icon {
  color: var(--sub);
  opacity: 1;
}

.search-box__btn {
  flex: 0 0 auto;
  height: var(--ctl-h) !important;
  padding-inline: 24px;
  font-size: var(--fs-body);
}
</style>
