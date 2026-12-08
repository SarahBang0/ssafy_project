<script setup>
// 글 보기 화면 `/posts/:postId` (FR-BOARD-01.7). 주소의 글 번호가 유일한 출처다.
// 글 번호가 바뀌면 getPost로 다시 부르고, 늦게 온 앞 응답은 버린다.
// 본문은 글자로만 보이고 줄바꿈·공백이 그대로이며 http(s) 주소만 링크다 (01.8). 댓글은 BOARD-04.
// 「삭제」(내 글만, 01.11)는 확인 창을 열고, 「삭제」를 확인하면 deletePost를 한 번 보낸다. 보내는 동안 창은 busy다.
// 200·404(이미 지워짐)면 router.replace('/posts'), 403·그 밖의 실패는 창 안에 문구를 보이고 창은 열어 둔다.
// 보내는 중 화면을 떠났으면 응답이 와도 이동·상태 변경을 하지 않는다 (PostNewView와 같다).
import { computed, inject, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getCompanyCard } from '@/api/companyCards'
import { deletePost, getPost } from '@/api/posts'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import CompanyLink from '@/components/follow/CompanyLink.vue'
import FollowButton from '@/components/follow/FollowButton.vue'
import PostComments from '@/components/posts/PostComments.vue'
import { useAuthStore } from '@/stores/auth'
import { CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'
import { formatExactTime } from '@/utils/dateText'
import { splitContentLinks } from '@/utils/postContent'
import { POST_CATEGORIES } from '@/utils/postCategories'

const WITHDRAWN_NAME = '탈퇴한 회원'
const NOT_FOUND_STATUSES = [404, 400] // 400(아주 큰 번호 등)도 못 찾음과 같은 화면이다
const DELETE_FORBIDDEN_TEXT = '내가 쓴 글만 지울 수 있어요'
const DELETE_FAILED_TEXT = '지우지 못했어요. 잠시 후 다시 시도해 주세요'

const route = useRoute()
const router = useRouter()
// 커뮤니티 틀이 내려 주는 함수. 틀 밖에서 열면 없다.
const notifyCategory = inject(CURRENT_POST_CATEGORY_KEY, null)

// 'loading' | 'ready' | 'not-found' | 'error'
const phase = ref('loading')
const post = ref(null)
const retrying = ref(false)
const confirmingDelete = ref(false)
const deleting = ref(false)
const deleteError = ref('')

let unmounted = false
let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 반영한다

// FR-FOLLOW-01.7 팔로우 버튼 처음 상태: 글쓴이 회사 카드(GET /companies/{id}, 서버 01.9)의 following.
// 로그인했고 남의 회사일 때만 부르고, 답이 올 때까지 버튼을 그리지 않는다 (먼저 누른 상태를 늦은 답이 덮지 않게).
// 비로그인 · 실패면 「팔로우」로 시작한다.
const auth = useAuthStore()
const authorFollowing = ref(null) // null: 아직 모름
let followRequest = 0

function loadFollowing(body) {
  const requestId = ++followRequest
  const companyId = body.author?.companyId
  const needsCard =
    auth.isLoggedIn && !body.author?.withdrawn && companyId && companyId !== auth.member?.companyId
  if (!needsCard) {
    authorFollowing.value = false
    return
  }
  authorFollowing.value = null
  getCompanyCard(companyId).then(
    (card) => {
      if (requestId === followRequest) authorFollowing.value = card?.following === true
    },
    () => {
      if (requestId === followRequest) authorFollowing.value = false
    },
  )
}

function load(postId) {
  const requestId = ++latestRequest
  getPost(postId).then(
    (body) => {
      if (requestId !== latestRequest) return
      post.value = body
      loadFollowing(body)
      phase.value = 'ready'
      retrying.value = false
      notifyCategory?.(body.category)
    },
    (error) => {
      if (requestId !== latestRequest) return
      post.value = null
      phase.value = NOT_FOUND_STATUSES.includes(error?.status) ? 'not-found' : 'error'
      retrying.value = false
    },
  )
}

watch(
  () => route.params.postId,
  (postId) => {
    if (route.name !== 'post-detail') return // 다른 화면으로 떠나는 중
    retrying.value = false
    phase.value = 'loading'
    post.value = null
    load(postId)
  },
  { immediate: true },
)

function retry() {
  retrying.value = true
  load(route.params.postId)
}

const categoryLabel = computed(
  () => POST_CATEGORIES.find((item) => item.value === post.value?.category)?.label ?? '',
)
const authorName = computed(() =>
  post.value?.author.withdrawn ? WITHDRAWN_NAME : post.value?.author.companyName,
)
const contentParts = computed(() => splitContentLinks(post.value?.content))
const edited = computed(
  () => new Date(post.value.updatedAt).getTime() > new Date(post.value.createdAt).getTime(),
)

// 같은 사이트의 목록(/posts)에서 왔으면 뒤로 가고(보던 쪽·조건이 남는다), 아니면 /posts로 간다 (정한 것 15번).
function cameFromList() {
  const back = window.history.state?.back
  return typeof back === 'string' && back.split(/[?#]/)[0].replace(/\/$/, '') === '/posts'
}

onBeforeUnmount(() => {
  unmounted = true
})

async function onDelete() {
  if (deleting.value) return
  deleting.value = true
  deleteError.value = ''
  try {
    await deletePost(post.value.postId)
  } catch (failure) {
    if (unmounted) return
    // 이미 지워진 글(404)은 지운 것과 같아서 아래 이동으로 이어진다 (정한 것 13번)
    if (failure?.status !== 404) {
      deleting.value = false
      deleteError.value = failure?.status === 403 ? DELETE_FORBIDDEN_TEXT : DELETE_FAILED_TEXT
      return
    }
  }
  if (unmounted) return
  // 성공하면 이동할 때까지 막힘을 풀지 않는다
  await router.replace('/posts')
}

function onCancelDelete() {
  deleteError.value = ''
}

function goList() {
  if (cameFromList()) router.back()
  else router.push('/posts')
}
</script>

<template>
  <div class="post-detail-view">
    <CommunityTitle title="게시판" />

    <template v-if="phase === 'loading'">
      <div role="status">
        <span class="d-sr-only">글을 불러오는 중이에요</span>
      </div>
      <div class="post-detail-view__frame" aria-hidden="true">
        <v-skeleton-loader boilerplate type="heading" color="transparent" class="py-4" />
        <v-skeleton-loader boilerplate type="text" color="transparent" />
        <v-skeleton-loader boilerplate type="paragraph, paragraph" color="transparent" />
      </div>
    </template>

    <article v-else-if="phase === 'ready'">
      <div class="post-detail-view__frame">
        <h2 class="post-detail-view__title bg-grey-lighten-4 text-h6 font-weight-bold px-4 py-4">
          <span v-if="categoryLabel" class="text-grey-darken-1">[{{ categoryLabel }}]</span>
          {{ post.title }}
        </h2>
        <!-- FR-FOLLOW-01 회사명 → 회사 화면, 줄 오른쪽에 팔로우 (와이어프레임 D2) -->
        <div class="post-detail-view__meta-row d-flex flex-wrap align-center ga-2">
          <p class="post-detail-view__meta text-body-2 text-grey-darken-1 px-4 py-3">
            <span>작성</span>
            <span class="font-weight-bold text-grey-darken-4 ml-2">
              <CompanyLink v-if="!post.author.withdrawn" :author="post.author" />
              <template v-else>{{ authorName }}</template>
            </span>
            <span class="mx-3" aria-hidden="true">|</span>
            <span>작성일</span>
            <time :datetime="post.createdAt" class="ml-2">{{
              formatExactTime(post.createdAt)
            }}</time>
            <template v-if="edited">
              <span class="mx-3" aria-hidden="true">|</span>
              <span>수정됨</span>
            </template>
          </p>
          <FollowButton
            v-if="!post.author.withdrawn && post.author.companyId && authorFollowing !== null"
            class="ml-auto mr-3"
            :company-id="post.author.companyId"
            :company-name="post.author.companyName"
            :following="authorFollowing"
            small
          />
        </div>
        <!-- white-space: pre-wrap 안이라 조각 사이에 줄바꿈·들여쓰기를 두지 않는다 -->
        <div class="post-detail-view__content text-body-1 px-4 py-6">
          <template v-for="(part, index) in contentParts" :key="index"
            ><a
              v-if="part.type === 'link'"
              :href="part.value"
              target="_blank"
              rel="noopener noreferrer"
              >{{ part.value }}</a
            ><template v-else>{{ part.value }}</template></template
          >
        </div>
      </div>

      <div class="d-flex justify-space-between ga-2 mt-4">
        <v-btn variant="outlined" color="grey-darken-1" @click="goList">목록</v-btn>
        <div v-if="post.mine" class="d-flex ga-2">
          <v-btn variant="outlined" color="grey-darken-1" :to="`/posts/${post.postId}/edit`">
            수정
          </v-btn>
          <v-btn variant="outlined" color="grey-darken-1" @click="confirmingDelete = true">
            삭제
          </v-btn>
        </div>
      </div>
      <PostComments :post-id="post.postId" />
      <ConfirmDialog
        v-if="post.mine"
        v-model="confirmingDelete"
        title="글 삭제"
        message="지우면 되돌릴 수 없어요. 댓글도 함께 지워져요"
        confirm-text="삭제"
        :busy="deleting"
        :error="deleteError"
        @confirm="onDelete"
        @cancel="onCancelDelete"
      />
    </article>

    <div v-else-if="phase === 'not-found'" class="text-center py-12">
      <p class="text-h6 mb-6">글을 찾을 수 없어요</p>
      <!-- exact: /posts는 커뮤니티 틀의 빈 경로 자식이라, 없으면 /posts/0에서도 「지금 화면」(aria-current)으로 잡힌다 -->
      <v-btn to="/posts" exact color="grey-darken-4">목록</v-btn>
    </div>

    <div v-else class="text-center py-12">
      <div role="alert">
        <p class="text-h6 mb-6">글을 불러오지 못했어요</p>
      </div>
      <v-btn color="grey-darken-4" :disabled="retrying" :loading="retrying" @click="retry">
        다시 시도
      </v-btn>
    </div>
  </div>
</template>

<style scoped>
.post-detail-view {
  min-width: 0;
}

.post-detail-view__frame {
  border-top: 2px solid #212121;
  border-bottom: 1px solid #eeeeee;
}

.post-detail-view__title {
  min-width: 0;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.post-detail-view__meta-row {
  border-bottom: 1px solid #eeeeee;
}

.post-detail-view__content {
  min-width: 0;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
</style>
