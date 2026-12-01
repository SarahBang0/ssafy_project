<script setup>
// FR-USER-05.8 마이페이지 「내 정보」 카드 (불러오기 상태 + 표시)
// 불러오기(getMe)는 MyPageView가 하고, 이 카드는 상태와 응답 값을 받아 그리기만 한다.
// 「정보 수정」 버튼 동작은 05.9가 붙인다.
import { computed } from 'vue'

import RetryNotice from '@/components/RetryNotice.vue'
import { formatRole } from '@/utils/roleText'

const props = defineProps({
  // 'loading' | 'ready' | 'error'
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'ready', 'error'].includes(value),
  },
  // 응답으로 받은 내 정보. status가 'ready'일 때만 쓴다.
  member: { type: Object, default: null },
  // 다시 부르는 중인가. status가 'error'일 때만 뜻이 있다.
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const ROW_COUNT = 4

// 네 줄: 글자 → 값. member가 비어 있어도 깨지지 않는다.
const rows = computed(() => [
  { key: 'name', label: '이름', value: props.member?.name },
  { key: 'email', label: '이메일', value: props.member?.email },
  { key: 'company', label: '회사', value: props.member?.companyName },
  { key: 'role', label: '역할', value: formatRole(props.member?.role) },
])
</script>

<template>
  <v-card data-testid="mypage-card-profile" variant="outlined" class="my-info-card pa-6 mb-4">
    <!-- 제목 줄: 제목 왼쪽, 「정보 수정」 오른쪽 (360px에서도 한 줄). 버튼은 불러온 뒤에만 보인다 -->
    <div class="d-flex align-center justify-space-between ga-2">
      <h2 class="text-h6 font-weight-bold">내 정보</h2>
      <v-btn
        v-if="status === 'ready'"
        class="flex-shrink-0"
        color="grey-darken-4"
        variant="outlined"
        rounded="pill"
      >
        정보 수정
      </v-btn>
    </div>

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
    <div v-if="status === 'loading'" class="mt-4" role="status">
      <span class="d-sr-only">내 정보를 불러오는 중이에요</span>
      <div aria-hidden="true">
        <v-skeleton-loader v-for="n in ROW_COUNT" :key="n" boilerplate type="text" />
      </div>
    </div>

    <RetryNotice
      v-else-if="status === 'error'"
      message="내 정보를 불러오지 못했어요"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <template v-else>
      <dl class="my-info-card__list mt-4">
        <template v-for="(row, index) in rows" :key="row.key">
          <v-row
            tag="div"
            no-gutters
            class="py-3"
            :class="{ 'border-t': index > 0 }"
            :data-testid="`my-info-row-${row.key}`"
          >
            <v-col
              tag="dt"
              cols="12"
              sm="3"
              class="my-info-card__col text-body-2 text-medium-emphasis"
            >
              {{ row.label }}
            </v-col>
            <v-col tag="dd" cols="12" sm="9" class="my-info-card__col text-body-1 text-break">
              {{ row.value }}
            </v-col>
          </v-row>
        </template>
      </dl>
    </template>
  </v-card>
</template>

<style scoped>
.my-info-card__col {
  min-width: 0;
}
</style>
