<script setup>
// 마이페이지 (FR-USER-05.7·05.8·05.9). 들어오면 내 정보(05.6 getMe)를 부르고 「내 정보」 카드에 넘긴다.
// 화면에 보이는 값은 응답이다. 스토어 member는 성공하면 응답으로 갱신만 하고 화면에서는 읽지 않는다.
// FR-USER-05.10 비밀번호 변경 카드는 자기 요청(changePassword)을 부른다. 회원 탈퇴는 05.11이 채운다.
// 두 카드는 내 정보 로딩·실패와 관계없다.
import { ref, shallowRef } from 'vue'

import { getMe } from '@/api/members'
import MyInfoCard from '@/components/mypage/MyInfoCard.vue'
import PasswordCard from '@/components/mypage/PasswordCard.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const otherCards = [{ key: 'withdraw', title: '회원 탈퇴' }]

// 'loading' | 'ready' | 'error'
const phase = ref('loading')
const me = shallowRef(null)
const retrying = ref(false)

// 이름 수정 성공(05.9): 카드가 올린 응답 member로 화면 값과 스토어를 바꾼다
function onUpdated(member) {
  me.value = member
  auth.setMember(member)
}

// 요청마다 올리는 번호. 마지막 요청의 응답만 반영한다.
let requestSeq = 0

async function load() {
  const seq = ++requestSeq
  try {
    const result = await getMe()
    if (seq !== requestSeq) return
    me.value = result
    auth.setMember(result)
    phase.value = 'ready'
  } catch (error) {
    if (seq !== requestSeq) return
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다 (FR-USER-02). 그 경우(로그인 상태가 빔)는
    // 오류 문구를 띄우지 않고, 다시 시도 중이던 401이면 실패 문구가 남지 않게 로딩으로 되돌린다.
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 인터셉터가 보내지 않는다. 이때는 일반 실패와 같이 보인다.
    phase.value = error?.status === 401 && !auth.isLoggedIn ? 'loading' : 'error'
  } finally {
    if (seq === requestSeq) retrying.value = false
  }
}

// 다시 부르는 동안은 버튼이 비활성이라 이벤트가 오지 않는다
function retry() {
  retrying.value = true
  load()
}

load()
</script>

<template>
  <v-container class="py-8">
    <h1 class="text-h5 font-weight-bold mb-6">마이페이지</h1>
    <v-row>
      <v-col cols="12" md="8" lg="6">
        <MyInfoCard
          :status="phase"
          :member="me"
          :retrying="retrying"
          @retry="retry"
          @updated="onUpdated"
        />
        <PasswordCard />
        <!-- 회원 탈퇴는 05.11이 채운다 -->
        <v-card
          v-for="card in otherCards"
          :key="card.key"
          :data-testid="`mypage-card-${card.key}`"
          variant="outlined"
          class="pa-6 mb-4"
        >
          <h2 class="text-h6 font-weight-bold">{{ card.title }}</h2>
        </v-card>
      </v-col>
    </v-row>
  </v-container>
</template>
