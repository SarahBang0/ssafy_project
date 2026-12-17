<script setup>
// 글쓰기 화면 `/posts/new` (FR-BOARD-01.9). 로그인이 필요하다 (비로그인은 라우터 가드가 /login?redirect=/posts/new로 보낸다).
// 검사·입력 표는 PostForm이 하고, 이 화면은 보내기·성공 이동·취소 확인 창을 맡는다.
// 보내는 동안 다시 보내지 않고, 실패하면 입력이 남는다 (오류는 PostForm이 보인다). 성공하면 router.replace로 그 글로 간다.
// 보내는 동안 다른 화면으로 떠났으면 응답이 와도 그 글로 끌고 가지 않는다 (#699 리뷰, CompanyProfileForm과 같다).
// FR-BOARD-01.16: 주소의 분류(`?category=`, 목록의 「글쓰기」가 넘김)가 맞는 값이면 분류 칸 처음 값으로 넣는다. 처음 값이라 취소 때 바뀐 것으로 치지 않는다.
import { onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { createPost } from '@/api/posts'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import PostForm from '@/components/posts/PostForm.vue'
import { categoryFromQuery } from '@/utils/postCategories'

const router = useRouter()
const route = useRoute()
const initial = {
  category: categoryFromQuery(route.query.category),
  title: '',
  content: '',
  bid: null,
}

const submitting = ref(false)
const error = ref(null)
const confirmingCancel = ref(false)

let unmounted = false

onBeforeUnmount(() => {
  unmounted = true
})

async function onSubmit(payload) {
  if (submitting.value) return
  submitting.value = true
  error.value = null
  try {
    const post = await createPost(payload)
    if (unmounted) return
    // 성공하면 이동할 때까지 막힘을 풀지 않는다
    await router.replace(`/posts/${post.postId}`)
  } catch (failure) {
    if (unmounted) return
    submitting.value = false
    error.value = failure
  }
}

// 바뀐 내용이 있으면 확인 창을 띄우고, 없으면 바로 목록으로 간다 (정한 것 14번)
function onCancel(changed) {
  if (changed) confirmingCancel.value = true
  else router.push('/posts')
}

function leave() {
  confirmingCancel.value = false
  router.push('/posts')
}
</script>

<template>
  <div class="post-new-view">
    <CommunityTitle title="글쓰기" />
    <PostForm
      :initial="initial"
      :submitting="submitting"
      :error="error"
      @submit="onSubmit"
      @cancel="onCancel"
    />
    <ConfirmDialog
      v-model="confirmingCancel"
      title="쓰던 내용이 사라집니다"
      message="나가면 지금까지 쓴 내용을 되찾을 수 없습니다"
      @confirm="leave"
    />
  </div>
</template>

<style scoped>
.post-new-view {
  min-width: 0;
}
</style>
