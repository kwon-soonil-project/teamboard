<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { agentsApi, type Agent, type AgentApiKey } from '@/api/agents'
import { errorMessage } from '@/api/http'

// 팀 설정 > AI 에이전트. 동작 확인용 최소 화면이고, 디자인은 화면 작업 때 다듬습니다.
const props = defineProps<{ teamId: number }>()
const emit = defineEmits<{ changed: [] }>()

const agents = ref<Agent[]>([])
const form = reactive({ name: '', description: '' })
const keysOf = ref<Agent | null>(null)
const keys = ref<AgentApiKey[]>([])
const keyForm = reactive({ name: '', expiresInDays: undefined as number | undefined })
const issued = ref<string | null>(null)

const mcpBaseUrl = import.meta.env.VITE_API_BASE_URL || window.location.origin

async function run(fn: () => Promise<unknown>, done?: string) {
  try {
    await fn()
    if (done) ElMessage.success(done)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

async function load() {
  await run(async () => {
    agents.value = await agentsApi.list(props.teamId)
  })
}

function create() {
  // 이름 없이 누르면 아무 반응이 없어 고장처럼 보여서 안내합니다.
  if (!form.name.trim()) {
    ElMessage.warning('에이전트 이름을 먼저 입력해 주세요.')
    return
  }
  run(async () => {
    await agentsApi.create(props.teamId, {
      name: form.name,
      description: form.description || undefined,
    })
    form.name = ''
    form.description = ''
    await load()
    emit('changed')
  }, '에이전트를 추가했어요. 키를 발급하고 프로젝트에 넣어 주세요.')
}

function toggle(a: Agent) {
  run(async () => {
    await agentsApi.update(props.teamId, a.id, {
      status: a.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE',
    })
    await load()
  })
}

function remove(a: Agent) {
  run(async () => {
    await ElMessageBox.confirm(`${a.name}을(를) 팀에서 뺄까요? 키가 모두 끊기고 되돌릴 수 없어요.`)
    await agentsApi.remove(props.teamId, a.id)
    await load()
    emit('changed')
  })
}

async function openKeys(a: Agent) {
  keysOf.value = a
  issued.value = null
  keyForm.name = ''
  await run(async () => {
    keys.value = await agentsApi.keys(props.teamId, a.id)
  })
}

function issueKey() {
  const a = keysOf.value
  if (!a || !keyForm.name.trim()) return
  run(async () => {
    const r = await agentsApi.issueKey(props.teamId, a.id, {
      name: keyForm.name,
      expiresInDays: keyForm.expiresInDays,
    })
    issued.value = r.apiKey
    keyForm.name = ''
    keys.value = await agentsApi.keys(props.teamId, a.id)
    await load()
  })
}

function revokeKey(k: AgentApiKey) {
  const a = keysOf.value
  if (!a) return
  run(async () => {
    await ElMessageBox.confirm(
      `"${k.name}" 키를 끊을까요? 이 키를 쓰는 에이전트는 바로 접속이 막혀요.`,
    )
    await agentsApi.revokeKey(props.teamId, a.id, k.id)
    keys.value = await agentsApi.keys(props.teamId, a.id)
    await load()
  })
}

function mcpCommand(key: string) {
  return `claude mcp add teamboard -e TEAMBOARD_URL=${mcpBaseUrl} -e TEAMBOARD_API_KEY=${key} -- node <teamboard 경로>/mcp/src/index.ts`
}

async function copy(text: string) {
  await navigator.clipboard?.writeText(text).catch(() => undefined)
  ElMessage.success('복사했어요')
}

function time(v: string | null) {
  return v ? v.slice(0, 16).replace('T', ' ') : '-'
}

watch(() => props.teamId, load, { immediate: true })
</script>

<template>
  <el-card shadow="never" data-test="team-agents">
    <template #header>AI 에이전트</template>
    <p class="hint">
      AI 에이전트를 팀원으로 추가하고 API 키를 발급하면, 에이전트가 MCP 서버로 작업·회의·문서를 다룰
      수 있어요. 프로젝트에는 프로젝트 설정의 멤버 추가에서 편집자나 뷰어로 넣어 주세요.
    </p>

    <el-form inline @submit.prevent="create">
      <el-form-item>
        <el-input
          v-model="form.name"
          placeholder="이름 (예: 리뷰 봇)"
          maxlength="50"
          style="width: 180px"
        />
      </el-form-item>
      <el-form-item>
        <el-input
          v-model="form.description"
          placeholder="하는 일 (선택)"
          maxlength="300"
          style="width: 260px"
        />
      </el-form-item>
      <el-button type="primary" data-test="create-agent" @click="create">에이전트 추가</el-button>
    </el-form>

    <el-table :data="agents" empty-text="아직 에이전트가 없어요">
      <el-table-column label="이름">
        <template #default="{ row }">
          <el-tag size="small" type="info" class="ai-badge">AI</el-tag>
          {{ row.name }}
          <div v-if="row.description" class="sub">{{ row.description }}</div>
        </template>
      </el-table-column>
      <el-table-column label="상태" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'warning'" size="small">
            {{ row.status === 'ACTIVE' ? '켜짐' : '꺼짐' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="키" width="70" prop="activeKeyCount" />
      <el-table-column label="마지막 사용" width="150">
        <template #default="{ row }">{{ time(row.lastUsedAt) }}</template>
      </el-table-column>
      <el-table-column width="230">
        <template #default="{ row }">
          <el-button size="small" @click="openKeys(row as Agent)">키 관리</el-button>
          <el-button size="small" @click="toggle(row as Agent)">
            {{ row.status === 'ACTIVE' ? '끄기' : '켜기' }}
          </el-button>
          <el-button size="small" type="danger" plain @click="remove(row as Agent)">빼기</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      :model-value="keysOf !== null"
      :title="`${keysOf?.name ?? ''} API 키`"
      width="640px"
      @close="keysOf = null"
    >
      <el-alert v-if="issued" type="success" :closable="false" class="issued">
        <template #title>키를 발급했어요. 이 창을 닫으면 다시 볼 수 없어요.</template>
        <code class="key">{{ issued }}</code>
        <div class="actions">
          <el-button size="small" @click="copy(issued)">키 복사</el-button>
          <el-button size="small" @click="copy(mcpCommand(issued))"
            >Claude Code 연결 명령 복사</el-button
          >
        </div>
      </el-alert>

      <el-form inline @submit.prevent="issueKey">
        <el-form-item>
          <el-input
            v-model="keyForm.name"
            placeholder="키 이름 (예: 내 노트북 Claude)"
            maxlength="100"
          />
        </el-form-item>
        <el-form-item>
          <el-input-number
            v-model="keyForm.expiresInDays"
            :min="1"
            :max="3650"
            placeholder="만료 일수(없음)"
          />
        </el-form-item>
        <el-button type="primary" @click="issueKey">키 발급</el-button>
      </el-form>

      <el-table :data="keys" empty-text="발급한 키가 없어요">
        <el-table-column prop="name" label="이름" />
        <el-table-column label="앞부분" width="140">
          <template #default="{ row }"
            ><code>tb_agent_{{ row.prefix }}</code></template
          >
        </el-table-column>
        <el-table-column label="마지막 사용" width="140">
          <template #default="{ row }">{{ time(row.lastUsedAt) }}</template>
        </el-table-column>
        <el-table-column width="90">
          <template #default="{ row }">
            <el-button
              v-if="row.active"
              size="small"
              type="danger"
              plain
              @click="revokeKey(row as AgentApiKey)"
            >
              끊기
            </el-button>
            <span v-else class="sub">{{ row.revokedAt ? '끊김' : '만료' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.hint,
.sub {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.ai-badge {
  margin-right: 4px;
}
.issued {
  margin-bottom: 12px;
}
.key {
  display: block;
  word-break: break-all;
  margin: 6px 0;
}
.actions {
  display: flex;
  gap: 8px;
}
</style>
