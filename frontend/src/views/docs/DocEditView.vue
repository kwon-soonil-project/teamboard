<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, Clock } from '@element-plus/icons-vue'
import MemberAvatars from '@/components/common/MemberAvatars.vue'
import { docs, memberById } from '@/mocks/sample'

// 예시 데이터로 채운 화면입니다. 문서 기능에서 공동 편집기(Tiptap)로 바꿉니다.
const route = useRoute()
const doc = computed(() => docs.find((d) => d.id === Number(route.params.docId)) ?? docs[0]!)
const base = computed(() => `/projects/${route.params.projectId}/docs`)

const comments = [
  { id: 1, authorId: 3, text: '3번 알림 기준은 교수님이 정하게 하면 어떨까요?', at: '12-07 22:01' },
  { id: 2, authorId: 1, text: '좋아요. 설정 화면에 넣을게요.', at: '12-07 22:15' },
]
</script>

<template>
  <div class="doc">
    <div class="doc__bar">
      <el-button text :icon="ArrowLeft" @click="$router.push(base)">문서 목록</el-button>
      <div class="doc__bar-right">
        <span class="muted">지금 보는 사람</span>
        <MemberAvatars :ids="[1, 3]" />
        <el-button :icon="Clock" @click="$router.push(`${base}/${doc.id}/history`)"
          >버전 기록</el-button
        >
        <el-button type="primary">버전 저장</el-button>
      </div>
    </div>

    <div class="doc__layout">
      <el-card shadow="never" class="doc__paper">
        <div class="doc__meta">
          <el-tag size="small">{{ doc.category }}</el-tag>
          <span class="muted"
            >{{ memberById(doc.authorId)?.name }} · 마지막 수정 {{ doc.updatedAt }}</span
          >
        </div>
        <h1 class="doc__title">{{ doc.title }}</h1>
        <article class="doc__body">
          <h2>1. 배경</h2>
          <p>출석 확인에 수업마다 5분 이상이 걸리고, 대리 출석을 막기 어렵다.</p>
          <h2>2. 목표</h2>
          <ul>
            <li>강의실 비콘과 QR로 <b>10초 안에</b> 출석 확인</li>
            <li>교수용 대시보드에서 출석률 한눈에 보기</li>
          </ul>
          <h2>3. 주요 기능</h2>
          <ol>
            <li>학생 앱: 출석 체크, 내 출석 현황</li>
            <li>교수 웹: 수업 개설, 출석부 내보내기</li>
            <li>알림: 결석 3회 이상이면 학생에게 알림</li>
          </ol>
          <h2>4. 일정</h2>
          <table>
            <thead>
              <tr>
                <th>단계</th>
                <th>기간</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>기획</td>
                <td>11/24 ~ 12/5</td>
              </tr>
              <tr>
                <td>개발</td>
                <td>12/8 ~ 1/9</td>
              </tr>
              <tr>
                <td>테스트</td>
                <td>1/12 ~ 1/23</td>
              </tr>
            </tbody>
          </table>
        </article>
      </el-card>

      <el-card shadow="never" class="doc__comments">
        <template #header>댓글 {{ comments.length }}</template>
        <div v-for="c in comments" :key="c.id" class="comment">
          <MemberAvatars :ids="[c.authorId]" :size="28" />
          <div>
            <div>
              <b>{{ memberById(c.authorId)?.name }}</b> <span class="muted">{{ c.at }}</span>
            </div>
            <div>{{ c.text }}</div>
          </div>
        </div>
        <el-input type="textarea" :rows="2" placeholder="댓글 쓰기" />
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.doc__bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--tb-space-4);
}
.doc__bar-right {
  display: flex;
  align-items: center;
  gap: var(--tb-space-3);
}
.doc__layout {
  display: grid;
  grid-template-columns: 1fr 280px;
  gap: var(--tb-space-4);
  align-items: start;
}
.doc__paper {
  padding: var(--tb-space-4) var(--tb-space-6);
}
.doc__meta {
  display: flex;
  align-items: center;
  gap: var(--tb-space-2);
}
.doc__title {
  margin: var(--tb-space-3) 0 var(--tb-space-4);
  font-size: 28px;
}
.doc__body {
  line-height: 1.75;
}
.doc__body h2 {
  margin: var(--tb-space-6) 0 var(--tb-space-2);
  font-size: 18px;
}
.doc__body table {
  border-collapse: collapse;
}
.doc__body th,
.doc__body td {
  border: 1px solid var(--el-border-color);
  padding: var(--tb-space-1) var(--tb-space-4);
}
.doc__body th {
  background: var(--el-fill-color-light);
}
.comment {
  display: flex;
  gap: var(--tb-space-2);
  margin-bottom: var(--tb-space-4);
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
</style>
