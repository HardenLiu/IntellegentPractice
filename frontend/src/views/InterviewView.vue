<template>
  <div class="page-container">
    <div class="page-header">
      <h1>面试题库</h1>
      <p>浏览分类题库，随机组卷模拟考试，提交后自动判分并回顾错题。</p>
    </div>

    <el-tabs v-model="activeTab">
      <!-- 题库浏览 -->
      <el-tab-pane label="题库浏览" name="browse">
        <div class="medops-card">
          <div class="filter-bar">
            <el-select v-model="browse.category" placeholder="全部分类" clearable style="width: 160px" @change="loadQuestions(1)">
              <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
            </el-select>
            <el-select v-model="browse.type" placeholder="全部题型" clearable style="width: 140px" @change="loadQuestions(1)">
              <el-option v-for="t in types" :key="t.value" :label="t.label" :value="t.value" />
            </el-select>
            <span class="text-muted">共 {{ browseTotal }} 题</span>
          </div>

          <div v-if="browseLoading" class="text-muted">加载中...</div>
          <div v-else class="question-list">
            <div v-for="(q, i) in browseQuestions" :key="q.id" class="question-item">
              <div class="question-item__head">
                <span class="question-item__idx">{{ i + 1 }}</span>
                <div>
                  <el-tag size="small" effect="plain">{{ typeLabel(q.type) }}</el-tag>
                  <el-tag size="small" type="info" effect="plain">{{ categoryLabel(q.category) }}</el-tag>
                </div>
              </div>
              <div class="question-item__text">{{ q.question }}</div>
              <div v-if="q.options" class="option-list">
                <div v-for="opt in parseOptions(q.options)" :key="opt.text" class="option-item">
                  <span v-if="opt.letter" class="mono option-letter">{{ opt.letter }}</span>
                  <span>{{ opt.text }}</span>
                </div>
              </div>
              <div class="text-muted answer-hidden">答案与解析仅在考试提交后展示</div>
            </div>
          </div>

          <div class="pager">
            <el-pagination
              v-model:current-page="browsePage"
              :page-size="browseSize"
              :total="browseTotal"
              layout="total, prev, pager, next"
              @current-change="loadQuestions"
            />
          </div>
        </div>
      </el-tab-pane>

      <!-- 模拟考试 -->
      <el-tab-pane label="模拟考试" name="exam">
        <!-- 开始考试 -->
        <div v-if="!examRecord" class="medops-card exam-start">
          <h3 class="medops-card__title">随机组卷</h3>
          <div class="exam-start__form">
            <el-select v-model="examCategory" placeholder="全部分类随机" clearable style="width: 200px">
              <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
            </el-select>
            <el-select v-model="examCount" style="width: 140px">
              <el-option label="5 题" :value="5" />
              <el-option label="10 题" :value="10" />
              <el-option label="20 题" :value="20" />
            </el-select>
            <el-button type="primary" :loading="starting" @click="startExam">开始考试</el-button>
          </div>
        </div>

        <!-- 答题中 -->
        <div v-else-if="!submitted" class="exam-paper">
          <div class="medops-card exam-info">
            <div class="flex-between">
              <div>
                <span class="text-muted">试卷类型：</span>
                <span>{{ categoryLabel(examRecord.examType) }}</span>
                <span class="text-muted" style="margin-left: 16px">共 {{ paper.length }} 题</span>
              </div>
              <el-button type="success" :loading="submitting" @click="submitExam">交卷</el-button>
            </div>
          </div>

          <div v-for="(q, i) in paper" :key="q.questionId" class="medops-card paper-question">
            <div class="paper-question__head">
              <span class="question-item__idx">{{ i + 1 }}</span>
              <el-tag size="small" effect="plain">{{ typeLabel(q.type) }}</el-tag>
            </div>
            <div class="paper-question__text">{{ q.question }}</div>

            <!-- 单选 / 判断 -->
            <el-radio-group
              v-if="q.type === 'SINGLE' || q.type === 'JUDGE'"
              v-model="answers[q.questionId]"
              class="answer-group"
            >
              <el-radio v-for="opt in parseOptions(q.options)" :key="opt.text" :value="opt.letter || opt.text" class="answer-option">
                <span v-if="opt.letter" class="mono option-letter">{{ opt.letter }}.</span>{{ opt.text }}
              </el-radio>
            </el-radio-group>

            <!-- 多选 -->
            <el-checkbox-group v-else-if="q.type === 'MULTIPLE'" v-model="multiAnswers[q.questionId]" class="answer-group">
              <el-checkbox v-for="opt in parseOptions(q.options)" :key="opt.text" :value="opt.letter" class="answer-option">
                <span class="mono option-letter">{{ opt.letter }}.</span>{{ opt.text }}
              </el-checkbox>
            </el-checkbox-group>

            <!-- 简答 / 场景 -->
            <el-input
              v-else
              v-model="answers[q.questionId]"
              type="textarea"
              :rows="3"
              placeholder="请输入你的答案"
            />
          </div>

          <div class="medops-card">
            <el-button type="success" size="large" style="width: 100%" :loading="submitting" @click="submitExam">提交试卷</el-button>
          </div>
        </div>

        <!-- 结果 -->
        <div v-else-if="examResult" class="medops-card">
          <div class="result-head">
            <div class="result-score" :class="examResult.exam.score >= examResult.exam.totalScore * 0.6 ? 'pass' : 'fail'">
              {{ examResult.exam.score }}
            </div>
            <div>
              <div class="result-title">得分 {{ examResult.exam.score }} / {{ examResult.exam.totalScore }}</div>
              <div class="text-muted">答对 {{ examResult.exam.correctCount }} / {{ examResult.exam.totalCount }} 题</div>
            </div>
          </div>
          <el-button style="margin-top: 16px" @click="resetExam">再考一次</el-button>

          <div v-for="(a, i) in examResult.answers" :key="a.questionId" class="review-item" :class="{ wrong: !a.correct }">
            <div class="review-item__head">
              <span class="question-item__idx">{{ i + 1 }}</span>
              <span class="review-mark">{{ a.correct ? '✓ 正确' : '✗ 错误' }}</span>
            </div>
            <div class="paper-question__text">{{ a.question }}</div>
            <div class="text-muted">你的答案：{{ a.userAnswer || '（未作答）' }}</div>
            <div class="text-accent">正确答案：{{ a.correctAnswer }}</div>
            <div v-if="a.analysis" class="review-analysis">{{ a.analysis }}</div>
          </div>
        </div>
      </el-tab-pane>

      <!-- 错题回顾 -->
      <el-tab-pane label="错题回顾" name="errors">
        <div class="medops-card">
          <el-empty v-if="errors.length === 0" description="暂无错题记录" />
          <div v-else class="question-list">
            <div v-for="(e, i) in errors" :key="e.id" class="question-item">
              <div class="question-item__head">
                <span class="question-item__idx">{{ i + 1 }}</span>
                <el-tag size="small" type="danger" effect="plain">{{ typeLabel(e.questionType) }}</el-tag>
              </div>
              <div class="text-muted">你的答案：{{ e.wrongAnswer || '（未作答）' }}</div>
              <div class="text-accent">正确答案：{{ e.correctAnswer }}</div>
              <div class="text-muted mono">{{ e.createdAt }}</div>
            </div>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  apiInterviewQuestions, apiStartExam, apiExamPaper, apiSubmitExam, apiErrorBook
} from '@/api/interview'
import type { InterviewQuestion, ExamRecord, PaperQuestion, ExamDetail, UserErrorRecord } from '@/types'

const categories = [
  { value: 'LINUX', label: 'Linux' },
  { value: 'NETWORK', label: '网络' },
  { value: 'MYSQL', label: '数据库' },
  { value: 'JAVA', label: 'Java' },
  { value: 'DOCKER', label: 'Docker' },
  { value: 'MEDICAL', label: '智慧医疗' },
  { value: 'SECURITY', label: '安全' }
]

const types = [
  { value: 'SINGLE', label: '单选' },
  { value: 'MULTIPLE', label: '多选' },
  { value: 'JUDGE', label: '判断' },
  { value: 'SHORT', label: '简答' },
  { value: 'SCENARIO', label: '场景' }
]

const activeTab = ref('browse')

// 题库浏览
const browse = reactive({ category: '', type: '' })
const browseQuestions = ref<InterviewQuestion[]>([])
const browseLoading = ref(false)
const browsePage = ref(1)
const browseSize = 10
const browseTotal = ref(0)

// 考试
const examCategory = ref('')
const examCount = ref(10)
const starting = ref(false)
const submitting = ref(false)
const examRecord = ref<ExamRecord | null>(null)
const paper = ref<PaperQuestion[]>([])
const answers = reactive<Record<number, string>>({})
const multiAnswers = reactive<Record<number, string[]>>({})
const submitted = ref(false)
const examResult = ref<ExamDetail | null>(null)

// 错题
const errors = ref<UserErrorRecord[]>([])

onMounted(async () => {
  await loadQuestions(1)
  errors.value = await apiErrorBook()
})

async function loadQuestions(p: number) {
  browsePage.value = p
  browseLoading.value = true
  try {
    const res = await apiInterviewQuestions({
      category: browse.category || undefined,
      type: browse.type || undefined,
      page: p,
      size: browseSize
    })
    browseQuestions.value = res.records
    browseTotal.value = res.total
  } finally {
    browseLoading.value = false
  }
}

async function startExam() {
  starting.value = true
  try {
    examRecord.value = await apiStartExam(examCategory.value || undefined, examCount.value)
    paper.value = await apiExamPaper(examRecord.value.id)
    Object.keys(answers).forEach((k) => delete answers[Number(k)])
    Object.keys(multiAnswers).forEach((k) => delete multiAnswers[Number(k)])
    submitted.value = false
    examResult.value = null
    ElMessage.success(`已生成试卷，共 ${paper.value.length} 题`)
  } finally {
    starting.value = false
  }
}

async function submitExam() {
  if (!examRecord.value) return
  submitting.value = true
  try {
    const list = paper.value.map((q) => {
      let ans = answers[q.questionId] || ''
      if (q.type === 'MULTIPLE') {
        ans = (multiAnswers[q.questionId] || []).sort().join(',')
      }
      return { questionId: q.questionId, answer: ans }
    })
    examResult.value = await apiSubmitExam(examRecord.value.id, list)
    submitted.value = true
    errors.value = await apiErrorBook()
    ElMessage.success('交卷成功')
  } finally {
    submitting.value = false
  }
}

function resetExam() {
  examRecord.value = null
  paper.value = []
  submitted.value = false
  examResult.value = null
}

function parseOptions(options: string | null): { letter: string; text: string }[] {
  if (!options) return []
  try {
    const arr: string[] = JSON.parse(options)
    return arr.map((s) => {
      const m = s.match(/^([A-Z])[.、．]\s*(.*)$/)
      if (m) return { letter: m[1], text: m[2] }
      return { letter: '', text: s }
    })
  } catch {
    return options.split('\n').map((s) => ({ letter: '', text: s.trim() }))
  }
}

function typeLabel(t: string) {
  return types.find((x) => x.value === t)?.label ?? t
}

function categoryLabel(c: string) {
  if (c === 'RANDOM') return '随机'
  return categories.find((x) => x.value === c)?.label ?? c
}
</script>

<style scoped>
.filter-bar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 14px;
}

.question-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.question-item {
  padding: 12px;
  border: 1px solid var(--medops-border);
  border-radius: 6px;
  background: var(--medops-panel-2);
}

.question-item__head {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 6px;
}

.question-item__idx {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--medops-accent-dim);
  color: var(--medops-accent);
  font-size: 13px;
  font-weight: 600;
  flex-shrink: 0;
}

.question-item__text {
  font-size: 14px;
  color: var(--medops-text);
  line-height: 1.6;
  margin: 6px 0;
}

.option-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.option-item {
  font-size: 13px;
  color: var(--medops-text-muted);
}

.option-letter {
  display: inline-block;
  min-width: 18px;
  color: var(--medops-accent);
  margin-right: 4px;
}

.answer-hidden {
  font-size: 12px;
  margin-top: 8px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.exam-start__form {
  display: flex;
  gap: 12px;
}

.exam-paper {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.exam-info {
  position: sticky;
  top: 0;
  z-index: 10;
}

.paper-question__head {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}

.paper-question__text {
  font-size: 15px;
  color: var(--medops-text);
  line-height: 1.6;
  margin-bottom: 10px;
}

.answer-group {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

.answer-option {
  height: auto;
  white-space: normal;
  line-height: 1.6;
}

.result-head {
  display: flex;
  align-items: center;
  gap: 18px;
}

.result-score {
  font-size: 48px;
  font-weight: 700;
  min-width: 90px;
  text-align: center;
}

.result-score.pass {
  color: #2dd4a8;
}

.result-score.fail {
  color: #f0a54c;
}

.result-title {
  font-size: 16px;
  font-weight: 600;
}

.review-item {
  margin-top: 14px;
  padding: 12px;
  border: 1px solid var(--medops-border);
  border-radius: 6px;
}

.review-item.wrong {
  border-color: var(--medops-danger);
}

.review-item__head {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 6px;
}

.review-mark {
  font-weight: 600;
}

.review-analysis {
  margin-top: 6px;
  padding: 8px;
  background: var(--medops-panel-2);
  border-radius: 4px;
  font-size: 13px;
  color: var(--medops-text-muted);
  line-height: 1.6;
}
</style>
