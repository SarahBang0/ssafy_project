<script setup>
// 고치기 화면 `/posts/:postId/edit` (FR-BOARD-01.10). 로그인이 필요하다 (비로그인은 라우터 가드가 /login?redirect=…로 보낸다).
// 들어오면 getPost를 한 번 부르고, 받은 뒤에 입력 표(PostForm)를 그린다 (받는 동안은 자리 표시).
// 상태: loading → ready | not-found(404·400, 01.7과 같다) | error(그 밖, 「다시 시도」) | not-mine(mine이 false).
// 저장은 글쓰기(PostNewView)와 같다: 보내는 동안 막고, 실패하면 입력이 남고, 성공하면 router.replace로 그 글로 간다.
// 저장 403·404는 폼 위에 이 화면의 문구와 버튼을 보이고, 그 밖의 실패(400·5xx·네트워크)는 PostForm이 보인다.
// 보내는 동안 다른 화면으로 떠났으면 응답이 와도 이동하지 않는다.
import { inject, onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getPost, updatePost } from '@/api/posts'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import PostForm from '@/components/posts/PostForm.vue'
import { CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'

const NOT_FOUND_STATUSES = [404, 400] // 400(아주 큰 번호 등)도 못 찾음과 같은 화면이다

const route = useRoute()
const router = useRouter()
const postId = route.params.postId
const postPath = `/posts/${postId}`
// 커뮤니티 틀이 내려 주는 함수. 글 보기와 같이, 글을 받은 뒤 그 글의 분류를 알려 LNB 지금 항목을 보인다 (FR-BOARD-01.15 2번). 틀 밖에서 열면 없다.
const notifyCategory = inject(CURRENT_POST_CATEGORY_KEY, null)

// 'loading' | 'ready' | 'not-found' | 'error' | 'not-mine'
const phase = ref('loading')
const initial = ref(null) // 불러온 { category, title, content }
const retrying = ref(false)

const submitting = ref(false)
const saveError = ref(null) // 저장 실패 (ApiError)
const confirmingCancel = ref(false)

let unmounted = false

onBeforeUnmount(() => {
  unmounted = true
})

function load() {
  getPost(postId).then(
    (body) => {
      if (unmounted) return
      retrying.value = false
      notifyCategory?.(body.category)
      if (!body.mine) {
        phase.value = 'not-mine'
        return
      }
      initial.value = {
        category: body.category,
        title: body.title,
        content: body.content,
        bid: body.bid ?? null, // FR-BOARD-03.4: 글의 bid로 「관련 공고」를 채운다
      }
      phase.value = 'ready'
    },
    (error) => {
      if (unmounted) return
      retrying.value = false
      phase.value = NOT_FOUND_STATUSES.includes(error?.status) ? 'not-found' : 'error'
    },
  )
}
load()

function retry() {
  retrying.value = true
  load()
}

async function onSubmit(payload) {
  if (submitting.value) return
  submitting.value = true
  saveError.value = null
  try {
    await updatePost(postId, payload)
    if (unmounted) return
    // 성공하면 이동할 때까지 막힘을 풀지 않는다
    await router.replace(postPath)
  } catch (failure) {
    if (unmounted) return
    submitting.value = false
    saveError.value = failure
  }
}

// 403·404(글)는 이 화면이 폼 위에 보이므로 PostForm에는 넘기지 않는다 (「잠시 후 다시 시도」가 겹치지 않게).
// FR-BOARD-03.4: 404 BID_NOT_FOUND(없는 공고)는 글이 지워진 것이 아니라서 PostForm이 관련 공고 줄 아래에 보인다.
function isBidNotFound(failure) {
  return failure?.status === 404 && failure?.code === 'BID_NOT_FOUND'
}

function formErrorOf(failure) {
  if (isBidNotFound(failure)) return failure
  return [403, 404].includes(failure?.status) ? null : failure
}

// 바뀐 내용이 있으면 확인 창을 띄우고, 없으면 바로 그 글로 간다 (정한 것 14번)
function onCancel(changed) {
  if (changed) confirmingCancel.value = true
  else router.replace(postPath)
}

function leave() {
  confirmingCancel.value = false
  router.replace(postPath)
}
</script>

<template>
  <div class="post-edit-view">
    <CommunityTitle title="글 수정" />

    <template v-if="phase === 'loading'">
      <div role="status">
        <span class="d-sr-only">글을 불러오는 중입니다</span>
      </div>
      <div class="post-edit-view__frame" aria-hidden="true">
        <v-skeleton-loader boilerplate type="heading" color="transparent" class="py-4" />
        <v-skeleton-loader boilerplate type="text" color="transparent" />
        <v-skeleton-loader boilerplate type="paragraph, paragraph" color="transparent" />
      </div>
    </template>

    <template v-else-if="phase === 'ready'">
      <div v-if="saveError?.status === 403" role="alert" class="text-center mb-6">
        <p class="text-body-1 mb-3">내가 쓴 글만 고칠 수 있습니다</p>
        <v-btn :to="postPath" exact variant="outlined" color="grey-darken-1">글로 돌아가기</v-btn>
      </div>
      <div
        v-else-if="saveError?.status === 404 && !isBidNotFound(saveError)"
        role="alert"
        class="text-center mb-6"
      >
        <p class="text-body-1 mb-3">이미 지워진 글입니다</p>
        <v-btn to="/posts" exact variant="outlined" color="grey-darken-1">목록으로</v-btn>
      </div>
      <PostForm
        :initial="initial"
        submit-label="저장"
        :submitting="submitting"
        :error="formErrorOf(saveError)"
        @submit="onSubmit"
        @cancel="onCancel"
      />
    </template>

    <div v-else-if="phase === 'not-mine'" class="text-center py-12">
      <p class="text-h6 mb-6">내가 쓴 글만 고칠 수 있습니다</p>
      <v-btn :to="postPath" exact variant="outlined" color="grey-darken-1">글로 돌아가기</v-btn>
    </div>

    <div v-else-if="phase === 'not-found'" class="text-center py-12">
      <p class="text-h6 mb-6">글을 찾을 수 없습니다</p>
      <v-btn to="/posts" exact variant="outlined" color="grey-darken-1">목록</v-btn>
    </div>

    <div v-else class="text-center py-12">
      <div role="alert">
        <p class="text-h6 mb-6">글을 불러오지 못했습니다</p>
      </div>
      <v-btn color="grey-darken-4" :disabled="retrying" :loading="retrying" @click="retry">
        다시 시도
      </v-btn>
    </div>

    <ConfirmDialog
      v-model="confirmingCancel"
      title="쓰던 내용이 사라집니다"
      message="나가면 지금까지 쓴 내용을 되찾을 수 없습니다"
      @confirm="leave"
    />
  </div>
</template>

<style scoped>
.post-edit-view {
  min-width: 0;
}

.post-edit-view__frame {
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}
</style>
