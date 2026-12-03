<script setup>
// 공통 검색창 (홈 FR-BID-01.9 · 검색 FR-BID-02.11 공유). 라우터를 모른다: 이동은 쓰는 쪽이 한다.
// 검색하면 앞뒤 공백을 지운 검색어(빈 값이면 '')를 search 이벤트로 한 번 올린다 (BID.md FR-BID-01 정한 것 25번).
const MAX_LENGTH = 100 // BID.md FR-BID-02 정한 것 48번

const text = defineModel({ type: String, default: '' })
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
  <v-text-field
    v-model="text"
    placeholder="공고명으로 검색 (예: 시스템 구축)"
    aria-label="공고명 검색"
    :maxlength="MAX_LENGTH"
    type="text"
    variant="outlined"
    rounded="pill"
    bg-color="white"
    density="comfortable"
    hide-details
    autocomplete="off"
    @keydown.enter="onEnter"
  >
    <template #append-inner>
      <v-btn type="button" color="grey-darken-4" rounded="pill" @click="submit">검색</v-btn>
    </template>
  </v-text-field>
</template>
