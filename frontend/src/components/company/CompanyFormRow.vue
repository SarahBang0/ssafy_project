<script setup>
// FR-MYPAGE-01.29 회사 프로필 수정 한 줄: 넓은 화면은 왼쪽 이름 · 오른쪽 입력칸, 600 미만은 이름 아래 입력칸.
// 칸 폭은 들어갈 내용 길이로 정한다 (사업자번호 short, 회사명 · 업종 · 품목 medium, 면허 wide). 오류 · 안내 글은 이 폭에 갇히지 않는다.
defineProps({
  size: {
    type: String,
    default: 'medium',
    validator: (v) => ['short', 'medium', 'wide', 'full'].includes(v),
  },
  // 자격 검사용 정보 안의 줄: 좁은 화면에서 간격이 더 촘촘하다
  compact: { type: Boolean, default: false },
})
</script>

<template>
  <div
    class="company-form-row"
    :class="[`company-form-row--${size}`, { 'company-form-row--compact': compact }]"
  >
    <div class="company-form-row__name"><slot name="name" /></div>
    <div class="company-form-row__field"><slot /></div>
  </div>
</template>

<style scoped>
.company-form-row + .company-form-row {
  margin-top: 24px;
}

.company-form-row--compact + .company-form-row--compact {
  margin-top: 12px;
}

.company-form-row__name {
  margin-bottom: 8px;
}

.company-form-row--compact .company-form-row__name {
  margin-bottom: 4px;
}

.company-form-row__field {
  min-width: 0;
}

@media (min-width: 600px) {
  .company-form-row {
    display: grid;
    grid-template-columns: 152px minmax(0, 1fr);
    column-gap: 16px;
    padding: 14px 0;
  }

  .company-form-row + .company-form-row,
  .company-form-row--compact + .company-form-row--compact {
    margin-top: 0;
    border-top: 1px solid var(--line);
  }

  .company-form-row:first-child {
    padding-top: 0;
  }

  /* 이름은 오른쪽 첫 칸의 가운데 높이에 맞춘다 (v-text-field · v-select의 실제 높이는 폭과 관계없이 48) */
  .company-form-row__name,
  .company-form-row--compact .company-form-row__name {
    display: flex;
    align-items: center;
    align-self: start;
    min-height: 48px;
    margin-bottom: 0;
  }

  .company-form-row:has(.ui-radio-group) .company-form-row__name {
    min-height: 32px;
  }

  .company-form-row--short .company-form-row__field :deep(.v-input) {
    max-width: 180px;
  }

  .company-form-row--medium .company-form-row__field :deep(.v-input) {
    max-width: 360px;
  }

  .company-form-row--wide .company-form-row__field :deep(.v-input) {
    max-width: 560px;
  }
}
</style>
