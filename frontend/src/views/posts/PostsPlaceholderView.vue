<script setup>
// 커뮤니티 안쪽 화면 자리 (FR-BOARD-01.6, D-86 1절). 진짜 화면이 나올 때까지 제목과 안내 한 줄만 보인다.
// 자식 라우트 셋이 이 화면을 쓴다 (목록 /posts는 FR-BOARD-02.4가 PostListView로 바꿨다). 각 세부가 자기 자리를 진짜 화면으로 바꾼다:
//  - /posts/:postId (post-detail) → FR-BOARD-01.7 글 보기 (글을 불러온 뒤 CURRENT_POST_CATEGORY_KEY 함수로 분류를 알린다)
//  - /posts/new (post-new)     → FR-BOARD-01.9 글쓰기
//  - /posts/:postId/edit (post-edit) → FR-BOARD-01.10 글 수정
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import CommunityTitle from '@/components/community/CommunityTitle.vue'

const route = useRoute()
const title = computed(
  () =>
    ({ 'post-detail': '글 보기', 'post-new': '글쓰기', 'post-edit': '글 수정' })[route.name] ??
    '게시판',
)
</script>

<template>
  <div>
    <CommunityTitle :title="title" />
    <p class="text-body-2 text-grey-darken-1">준비 중인 화면이에요</p>
  </div>
</template>
