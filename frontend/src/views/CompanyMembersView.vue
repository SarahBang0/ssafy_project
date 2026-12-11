<script setup>
// FR-USER-07.22 우리 회사 › 회사 구성원 `/company/members`. 서버 07.19 GET /companies/me/members를 한 번 불러
// 이름 · 역할 · 가입일을 서버가 준 순서(대표 먼저 → 가입 시각 → id) 그대로 보인다. 이메일은 서버가 주지 않는다.
// 왼쪽 메뉴와 본문 여백은 묶음 틀(SectionShell, meta.section 'company')이 준다.
// 개인 회원이 주소로 들어오면 화면은 열고, 서버가 403이면 「기업 회원만 볼 수 있습니다」를 보인다 (07.10과 같은 처리).
// 401로 로그인 상태가 비면(인터셉터가 로그인으로 보냄) 문구를 띄우지 않는다.
// FR-USER-07.23: 맨 위에 초대 코드 카드(07.10)를 둔다. 카드가 스스로 기업 대표에게만 그리고 부른다 (구성원은 API도 안 부름).
import { onMounted, ref } from 'vue'

import { getCompanyMembers } from '@/api/companies'
import InviteCodeCard from '@/components/company/InviteCodeCard.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { useAuthStore } from '@/stores/auth'
import { formatExactDate } from '@/utils/dateText'
import { formatRole } from '@/utils/roleText'

const auth = useAuthStore()

// 'loading' | 'ready' | 'error' | 'forbidden'
const phase = ref('loading')
const members = ref([])
const retrying = ref(false)
let seq = 0

async function load() {
  const mine = ++seq
  try {
    const result = await getCompanyMembers()
    if (mine !== seq) return
    members.value = Array.isArray(result) ? result : []
    phase.value = 'ready'
  } catch (error) {
    if (mine !== seq) return
    if (error?.status === 403) phase.value = 'forbidden'
    else phase.value = error?.status === 401 && !auth.isLoggedIn ? 'loading' : 'error'
  } finally {
    if (mine === seq) retrying.value = false
  }
}

function retry() {
  retrying.value = true
  load()
}

onMounted(load)
</script>

<template>
  <div class="members">
    <h1 class="text-h5 font-weight-bold mb-3">회사 구성원</h1>
    <InviteCodeCard />

    <RetryNotice
      v-if="phase === 'error'"
      message="구성원 목록을 불러오지 못했습니다"
      :retrying="retrying"
      @retry="retry"
    />
    <UiEmpty v-else-if="phase === 'forbidden'" message="기업 회원만 볼 수 있습니다" />
    <div v-else-if="phase === 'loading'" role="status">
      <span class="d-sr-only">목록을 불러오는 중입니다</span>
    </div>
    <ul v-else class="ui-list" data-testid="member-list">
      <li v-for="member in members" :key="member.id" class="members__row">
        <span class="members__name font-weight-bold">{{ member.name }}</span>
        <!-- 낭독기가 이름 · 역할 · 가입일을 붙여 읽지 않게 사이에 공백 글자를 둔다 (flex라 화면 간격은 gap이 정한다) -->
        {{ ' ' }}
        <span class="members__meta text-caption ui-sub">
          <span>{{ formatRole(member.role) }}</span>
          {{ ' ' }}
          <span>{{ formatExactDate(member.joinedAt) }} 가입</span>
        </span>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.members__row {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 16px;
  padding: 14px 4px;
}

.members__name {
  min-width: 0;
  overflow-wrap: anywhere;
}

.members__meta {
  display: flex;
  gap: 12px;
}
</style>
