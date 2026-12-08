<script setup>
import { useDisplay } from 'vuetify'
import { useRoute } from 'vue-router'

import { showsWriteButton } from '@/utils/communityLayout'

// FR-BOARD-01.6 커뮤니티 안쪽 화면의 제목 줄 (D-86 3절). 제목은 안쪽 화면이 글자로 정하고 h1은 여기서 하나만 그린다.
// md 미만에서는 LNB가 없으므로, 글쓰기 버튼을 보일 화면(목록·글 보기)에서 제목 줄 오른쪽에 「글쓰기」를 둔다.
defineProps({
  title: { type: String, required: true },
})

const route = useRoute()
const { mdAndUp } = useDisplay()
</script>

<template>
  <div class="d-flex align-center justify-space-between ga-2 mb-4">
    <h1 class="community-title">{{ title }}</h1>
    <v-btn
      v-if="!mdAndUp && showsWriteButton(route.name)"
      to="/posts/new"
      color="grey-darken-4"
      prepend-icon="mdi-pencil"
      class="flex-0-0"
    >
      글쓰기
    </v-btn>
  </div>
</template>

<style scoped>
.community-title {
  min-width: 0;
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
