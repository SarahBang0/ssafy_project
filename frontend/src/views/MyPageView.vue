<script setup>
// 마이페이지 (FR-USER-05.7). 카드 세 칸의 제목만 둔다. 카드 안은 05.8·05.10·05.11이 채운다.
const cards = [
  { key: 'profile', title: '내 정보' },
  { key: 'password', title: '비밀번호 변경' },
  { key: 'withdraw', title: '회원 탈퇴' },
]
</script>

<template>
  <v-container class="py-8">
    <h1 class="text-h5 font-weight-bold mb-6">마이페이지</h1>
    <v-row>
      <v-col cols="12" md="8" lg="6">
        <!-- 내 정보 카드 내용은 05.8, 비밀번호 변경은 05.10, 회원 탈퇴는 05.11이 채운다 -->
        <v-card
          v-for="card in cards"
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
