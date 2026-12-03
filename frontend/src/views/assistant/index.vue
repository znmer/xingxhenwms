<template>
  <div class="assistant">
    <!-- 左侧：能力面板（语义层统计 / 身份 / 示例） -->
    <aside class="side">
      <div class="brand">
        <span class="dot"></span>
        <div>
          <div class="brand-title">WMS 智能助手</div>
          <div class="brand-sub">问数 · SOP 问答 · 多步任务</div>
        </div>
      </div>

      <div class="panel">
        <div class="panel-title">当前身份</div>
        <a-select v-model:value="principal" size="small" style="width: 100%" @change="onPrincipalChange">
          <a-select-option v-for="p in principals" :key="p.key" :value="p.key">
            {{ p.name }}
          </a-select-option>
        </a-select>
        <div class="hint">{{ currentPrincipalNote }}</div>
      </div>

      <div class="panel">
        <div class="panel-title">链路</div>
        <a-radio-group v-model:value="mode" size="small" button-style="solid">
          <a-radio-button value="auto">自动</a-radio-button>
          <a-radio-button value="query">查数</a-radio-button>
          <a-radio-button value="rag">SOP</a-radio-button>
          <a-radio-button value="agent">多步</a-radio-button>
        </a-radio-group>
      </div>

      <div class="panel">
        <div class="panel-title">
          语义层覆盖
          <a class="link" @click="loadStats">刷新</a>
        </div>
        <div class="stats" v-if="stats">
          <div class="stat"><b>{{ stats.tables }}</b><span>业务表</span></div>
          <div class="stat"><b>{{ stats.columns }}</b><span>字段</span></div>
          <div class="stat"><b>{{ stats.joins }}</b><span>关联</span></div>
          <div class="stat"><b>{{ stats.metrics }}</b><span>口径</span></div>
        </div>
        <div class="hint" v-if="stats">
          共 {{ formatNum(stats.total_rows) }} 行业务数据；已登记 {{ stats.unsupported_topics.length }} 类不支持的问题。
        </div>
      </div>

      <div class="panel grow">
        <div class="panel-title">试试这些</div>
        <div class="samples">
          <div v-for="s in samples" :key="s" class="sample" @click="ask(s)">{{ s }}</div>
        </div>
        <div class="panel-title" style="margin-top: 12px">写入确认</div>
        <div class="hint">
          写操作默认关闭。开启后（AI_ALLOW_WRITE=true）助手只会**先给出待执行内容**，需要你点确认才会落库。
        </div>
      </div>
    </aside>

    <!-- 右侧：对话区 -->
    <main class="main">
      <div class="messages" ref="scrollRef">
        <div v-if="!messages.length" class="empty">
          <div class="empty-title">问点什么吧</div>
          <div class="empty-sub">
            查数会走只读库并做 AST 校验；SOP 问题会附原文出处；多步任务会一步步调用工具。
          </div>
        </div>

        <div v-for="m in messages" :key="m.id" class="msg" :class="m.role">
          <div v-if="m.role === 'user'" class="bubble user-bubble">{{ m.text }}</div>

          <div v-else class="card">
            <div class="card-head">
              <a-tag :color="modeColor(m.result?.mode)" v-if="m.result?.mode">{{ modeLabel(m.result.mode) }}</a-tag>
              <a-tag v-if="m.result?.degraded" color="orange">已降级模板</a-tag>
              <a-tag v-if="m.result?.refusal" color="red">已拦截/拒答</a-tag>
              <span class="spacer"></span>
              <span class="lat" v-if="m.result?.latency?.total">{{ m.result.latency.total }} ms</span>
            </div>

            <!-- 阶段推进 -->
            <div class="stages" v-if="m.loading || (m.stages && m.stages.length)">
              <span v-for="(s, i) in m.stages" :key="i" class="stage" :class="{ bad: !s.ok }">
                {{ stageLabel(s.name) }}<i v-if="s.attempt > 1">#{{ s.attempt }}</i> · {{ s.ms }}ms
              </span>
            </div>

            <div v-if="m.error" class="err">{{ m.error }}</div>

            <div v-if="m.text" class="answer" v-html="render(m.text)"></div>

            <!-- 结果表 -->
            <div v-if="tableData(m).rows.length" class="table-wrap">
              <a-table
                size="small"
                :columns="tableData(m).columns"
                :data-source="tableData(m).rows"
                :pagination="tableData(m).rows.length > 10 ? { pageSize: 10, size: 'small' } : false"
                :scroll="{ x: 'max-content' }"
                bordered
              />
            </div>

            <!-- 引用 -->
            <div v-if="m.result?.citations?.length" class="cites">
              <div class="sub-title">原文出处</div>
              <div v-for="c in m.result.citations" :key="c.index" class="cite" :class="{ dim: !c.cited }">
                <span class="cite-idx">[{{ c.index }}]</span>
                <span class="cite-path">{{ c.doc }} · {{ c.path }}</span>
                <span class="cite-score">{{ c.score }}</span>
                <div class="cite-snip">{{ c.snippet }}</div>
              </div>
            </div>

            <!-- Agent 步骤 -->
            <div v-if="m.result?.steps?.length" class="steps">
              <div class="sub-title">执行轨迹</div>
              <div v-for="s in m.result.steps" :key="s.idx" class="step" :class="{ bad: !s.ok }">
                <div class="step-line">
                  <b>#{{ s.idx }}</b>
                  <a-tag v-if="s.action && s.action !== 'final'" color="blue">{{ s.action }}</a-tag>
                  <span class="step-thought">{{ s.thought }}</span>
                </div>
                <pre v-if="s.observation" class="step-obs">{{ s.observation }}</pre>
                <div v-if="s.error" class="step-err">{{ s.error }}</div>
              </div>
            </div>

            <!-- 写操作确认 -->
            <div v-if="m.pending" class="confirm">
              <div class="sub-title">需要你确认</div>
              <pre class="step-obs">{{ m.pending.preview }}</pre>
              <a-space>
                <a-button size="small" type="primary" :loading="m.confirming" @click="confirmAction(m)">
                  确认执行
                </a-button>
                <a-button size="small" @click="m.pending = null">取消</a-button>
              </a-space>
            </div>
            <div v-if="m.confirmResult" class="confirm-ok">{{ m.confirmResult }}</div>

            <!-- 底部操作 -->
            <div class="card-foot" v-if="!m.loading && m.result">
              <a class="link" @click="m.showSql = !m.showSql">{{ m.showSql ? '收起 SQL' : '查看 SQL' }}</a>
              <a class="link" v-if="m.result.trace_id" @click="openTrace(m.result.trace_id)">执行详情</a>
              <span class="spacer"></span>
              <a-tooltip title="回答正确">
                <span class="fb" :class="{ on: m.feedback === 'up' }" @click="sendFeedback(m, 'up')">👍</span>
              </a-tooltip>
              <a-tooltip title="回答有问题">
                <span class="fb" :class="{ on: m.feedback === 'down' }" @click="feedbackDown(m)">👎</span>
              </a-tooltip>
            </div>
            <pre v-if="m.showSql && m.result?.sql" class="sql">{{ m.result.sql }}</pre>
          </div>
        </div>
      </div>

      <div class="composer">
        <a-textarea
          v-model:value="input"
          :auto-size="{ minRows: 1, maxRows: 4 }"
          placeholder="例如：各货主本周出库件数排名 / 分配失败后系统会做什么 / 哪些 SKU 缺货需要补货"
          @press-enter="onEnter"
        />
        <a-button type="primary" :loading="loading" @click="ask(input)">发送</a-button>
      </div>
    </main>

    <!-- Trace 抽屉 -->
    <a-drawer v-model:open="traceOpen" title="执行详情" width="520" placement="right">
      <div v-if="trace">
        <p class="hint">问题：{{ trace.question }}</p>
        <p class="hint">总耗时：{{ trace.total_ms }} ms ｜ 身份：{{ trace.principal }}</p>
        <div v-for="(s, i) in trace.steps" :key="i" class="trace-step" :class="{ bad: !s.ok }">
          <div class="step-line">
            <b>{{ s.name }}</b>
            <span class="spacer"></span>
            <span class="lat">{{ s.latency_ms }}ms</span>
          </div>
          <pre class="step-obs">{{ pretty(s.detail) }}</pre>
          <div v-if="s.error" class="step-err">{{ s.error }}</div>
        </div>
        <div v-if="trace.sql">
          <div class="sub-title">最终 SQL</div>
          <pre class="sql">{{ trace.sql }}</pre>
        </div>
      </div>
    </a-drawer>

    <!-- 踩的归因 -->
    <a-modal v-model:open="downOpen" title="哪里不对？" @ok="submitDown" ok-text="提交">
      <a-radio-group v-model:value="downReason" style="display: flex; flex-direction: column; gap: 8px">
        <a-radio value="wrong_number">数字不对</a-radio>
        <a-radio value="wrong_table">查错了表/口径</a-radio>
        <a-radio value="wrong_scope">理解错问题</a-radio>
        <a-radio value="made_up">像是编的（没有依据）</a-radio>
        <a-radio value="slow">太慢了</a-radio>
      </a-radio-group>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
  import { computed, nextTick, onMounted, reactive, ref } from 'vue';
  import { message } from 'ant-design-vue';

  const API = '/ai-api';

  interface Stage { name: string; attempt: number; ok: boolean; ms: number; detail?: any; error?: string }
  interface Msg {
    id: number;
    role: 'user' | 'assistant';
    text: string;
    stages: Stage[];
    result?: any;
    loading?: boolean;
    error?: string;
    showSql?: boolean;
    feedback?: string;
    pending?: any;
    confirming?: boolean;
    confirmResult?: string;
  }

  const messages = ref<Msg[]>([]);
  const input = ref('');
  const loading = ref(false);
  const mode = ref('auto');
  const principal = ref('admin');
  const principals = ref<any[]>([]);
  const stats = ref<any>(null);
  const scrollRef = ref<HTMLElement | null>(null);
  const traceOpen = ref(false);
  const trace = ref<any>(null);
  const downOpen = ref(false);
  const downReason = ref('wrong_number');
  let downTarget: Msg | null = null;
  let seq = 0;

  const samples = [
    '现在可用库存有多少件',
    '各货主本周出库件数排名',
    '哪些 SKU 可用库存低于 20 件，需要补多少',
    '分配失败后系统会做什么',
    '近 30 天每天的发货单量',
    '库存对不上怎么查',
  ];

  const currentPrincipalNote = computed(() => {
    const p = principals.value.find((x) => x.key === principal.value);
    return p?.note || '';
  });

  const STAGE_LABEL: Record<string, string> = {
    guard: '意图守卫',
    retrieve: 'Schema 检索',
    scope_precheck: '权限预检',
    generate: '生成 SQL',
    validate: 'AST 校验',
    scope: '权限注入',
    execute: '执行',
    answer: '组织回答',
    degrade: '降级',
    plan: '规划',
    tool: '工具',
  };

  function stageLabel(n: string) {
    return STAGE_LABEL[n] || n;
  }
  function modeLabel(m: string) {
    return { query: '查数', rag: 'SOP 问答', agent: '多步任务' }[m] || m;
  }
  function modeColor(m: string) {
    return { query: 'blue', rag: 'green', agent: 'purple' }[m] || 'default';
  }
  function formatNum(n: number) {
    return (n || 0).toLocaleString();
  }
  function pretty(o: any) {
    try {
      return JSON.stringify(o, null, 2);
    } catch {
      return String(o);
    }
  }
  function render(text: string) {
    if (!text) return '';
    return text
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/\n/g, '<br/>')
      .replace(/\[(\d{1,2})\]/g, '<span class="cite-inline">[$1]</span>')
      .replace(/\*\*(.+?)\*\*/g, '<b>$1</b>');
  }

  function tableData(m: Msg) {
    const t = m.result?.table;
    if (!t || !t.columns || !t.rows) return { columns: [], rows: [] };
    const columns = t.columns.map((c: string, i: number) => ({
      title: c,
      dataIndex: `c${i}`,
      key: `c${i}`,
      ellipsis: true,
    }));
    const rows = t.rows.map((r: any[], i: number) => {
      const o: any = { key: i };
      r.forEach((v, j) => (o[`c${j}`] = v));
      return o;
    });
    return { columns, rows };
  }

  async function loadStats() {
    try {
      const r = await fetch(`${API}/ai/stats`);
      stats.value = await r.json();
    } catch (e) {
      /* 服务未启动时静默 */
    }
  }
  async function loadPrincipals() {
    try {
      const r = await fetch(`${API}/ai/principals`);
      principals.value = await r.json();
      if (!principals.value.find((p) => p.key === principal.value) && principals.value.length) {
        principal.value = principals.value[0].key;
      }
    } catch (e) {
      /* ignore */
    }
  }

  function onPrincipalChange() {
    messages.value = [];
    message.info('已切换身份，会话已重置');
  }

  function scrollBottom() {
    nextTick(() => {
      const el = scrollRef.value;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }

  function onEnter(e: KeyboardEvent) {
    if (e.shiftKey) return;
    e.preventDefault();
    ask(input.value);
  }

  function ask(q: string) {
    const question = (q || '').trim();
    if (!question || loading.value) return;
    input.value = '';
    loading.value = true;

    messages.value.push({ id: ++seq, role: 'user', text: question, stages: [] });
    const target = reactive<Msg>({ id: ++seq, role: 'assistant', text: '', stages: [], loading: true });
    messages.value.push(target as Msg);
    scrollBottom();

    const url = `${API}/ai/chat/stream?q=${encodeURIComponent(question)}&principal=${principal.value}&mode=${mode.value}`;
    const es = new EventSource(url);

    es.addEventListener('stage', (ev: any) => {
      try {
        target.stages.push(JSON.parse(ev.data));
        scrollBottom();
      } catch (e) {}
    });

    es.addEventListener('result', (ev: any) => {
      try {
        const data = JSON.parse(ev.data);
        target.result = data;
        target.text = data.answer || '';
        target.loading = false;
        if (data.pending_action) target.pending = data.pending_action;
        loading.value = false;
        scrollBottom();
      } catch (e) {}
    });

    es.addEventListener('error', (ev: any) => {
      if (ev?.data) {
        try {
          target.error = JSON.parse(ev.data).message;
        } catch (e) {
          target.error = '服务异常';
        }
      }
      target.loading = false;
      loading.value = false;
    });

    es.addEventListener('done', () => {
      es.close();
      target.loading = false;
      loading.value = false;
      scrollBottom();
    });

    // 兜底：60s 未结束就断开，避免 EventSource 无限重连
    setTimeout(() => {
      if (target.loading) {
        es.close();
        target.loading = false;
        loading.value = false;
        if (!target.text) target.error = '请求超时，请稍后重试（或检查 AI 服务是否已启动）';
      }
    }, 60000);
  }

  async function confirmAction(m: Msg) {
    if (!m.pending?.token) return;
    m.confirming = true;
    try {
      const r = await fetch(`${API}/ai/agent/confirm`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token: m.pending.token }),
      });
      const d = await r.json();
      m.confirmResult = d.ok ? `✅ ${d.message}` : `❌ ${d.message}`;
      if (d.ok) m.pending = null;
    } catch (e: any) {
      m.confirmResult = `❌ 执行失败：${e.message}`;
    } finally {
      m.confirming = false;
    }
  }

  async function openTrace(id: string) {
    traceOpen.value = true;
    trace.value = null;
    try {
      const r = await fetch(`${API}/ai/trace/${id}`);
      trace.value = await r.json();
    } catch (e) {
      trace.value = { question: '', steps: [], total_ms: 0 };
    }
  }

  async function sendFeedback(m: Msg, verdict: 'up' | 'down', reason = '') {
    m.feedback = verdict;
    try {
      await fetch(`${API}/ai/feedback`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          verdict,
          reason,
          trace_id: m.result?.trace_id,
          question: messages.value[messages.value.indexOf(m) - 1]?.text,
          sql: m.result?.sql,
          mode: m.result?.mode,
        }),
      });
      message.success('已记录，感谢反馈');
    } catch (e) {
      /* ignore */
    }
  }

  function feedbackDown(m: Msg) {
    downTarget = m;
    downOpen.value = true;
  }

  function submitDown() {
    if (downTarget) sendFeedback(downTarget, 'down', downReason.value);
    downOpen.value = false;
  }

  onMounted(() => {
    loadStats();
    loadPrincipals();
  });
</script>

<style lang="less" scoped>
  @border: #e5e7eb;
  @muted: #6b7280;

  .assistant {
    display: flex;
    height: calc(100vh - 130px);
    min-height: 560px;
    background: #f7f8fa;
    border-radius: 8px;
    overflow: hidden;
  }

  .side {
    width: 260px;
    flex: 0 0 260px;
    background: #fff;
    border-right: 1px solid @border;
    padding: 16px;
    display: flex;
    flex-direction: column;
    gap: 14px;
    overflow-y: auto;
  }

  .brand {
    display: flex;
    gap: 10px;
    align-items: center;
    .dot {
      width: 10px;
      height: 10px;
      border-radius: 50%;
      background: #1677ff;
      box-shadow: 0 0 0 4px rgba(22, 119, 255, 0.12);
    }
    .brand-title {
      font-weight: 600;
      font-size: 15px;
    }
    .brand-sub {
      color: @muted;
      font-size: 12px;
    }
  }

  .panel {
    .panel-title {
      font-size: 12px;
      color: @muted;
      margin-bottom: 6px;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    &.grow {
      flex: 1;
    }
  }

  .hint {
    font-size: 12px;
    color: @muted;
    line-height: 1.6;
    margin-top: 6px;
  }

  .stats {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
    .stat {
      background: #f5f7fa;
      border-radius: 6px;
      padding: 8px;
      text-align: center;
      b {
        display: block;
        font-size: 16px;
        color: #111827;
      }
      span {
        font-size: 11px;
        color: @muted;
      }
    }
  }

  .samples {
    display: flex;
    flex-direction: column;
    gap: 6px;
    .sample {
      font-size: 12px;
      padding: 6px 8px;
      border: 1px solid @border;
      border-radius: 6px;
      cursor: pointer;
      color: #374151;
      transition: all 0.15s;
      &:hover {
        border-color: #1677ff;
        color: #1677ff;
      }
    }
  }

  .main {
    flex: 1;
    display: flex;
    flex-direction: column;
    min-width: 0;
  }

  .messages {
    flex: 1;
    overflow-y: auto;
    padding: 20px 24px;
  }

  .empty {
    margin-top: 18%;
    text-align: center;
    .empty-title {
      font-size: 18px;
      font-weight: 600;
      color: #111827;
    }
    .empty-sub {
      margin-top: 8px;
      color: @muted;
      font-size: 13px;
    }
  }

  .msg {
    margin-bottom: 16px;
    display: flex;
    &.user {
      justify-content: flex-end;
    }
    &.assistant {
      justify-content: flex-start;
    }
  }

  .user-bubble {
    background: #1677ff;
    color: #fff;
    padding: 9px 14px;
    border-radius: 10px 10px 2px 10px;
    max-width: 70%;
    font-size: 13px;
    line-height: 1.6;
    white-space: pre-wrap;
  }

  .card {
    background: #fff;
    border: 1px solid @border;
    border-radius: 10px;
    padding: 12px 14px;
    max-width: 92%;
    width: 100%;
    box-shadow: 0 1px 2px rgba(16, 24, 40, 0.04);
  }

  .card-head {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 6px;
  }

  .spacer {
    flex: 1;
  }

  .lat {
    font-size: 11px;
    color: @muted;
    font-variant-numeric: tabular-nums;
  }

  .stages {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-bottom: 8px;
  }

  .stage {
    font-size: 11px;
    background: #eef4ff;
    color: #1d4ed8;
    border-radius: 4px;
    padding: 2px 6px;
    &.bad {
      background: #fef2f2;
      color: #b91c1c;
    }
  }

  .answer {
    font-size: 13px;
    line-height: 1.75;
    color: #111827;
    :deep(.cite-inline) {
      color: #1d4ed8;
      font-size: 11px;
      vertical-align: super;
    }
  }

  .err {
    color: #b91c1c;
    background: #fef2f2;
    border-radius: 6px;
    padding: 8px 10px;
    font-size: 12px;
  }

  .table-wrap {
    margin-top: 10px;
    :deep(.ant-table) {
      font-size: 12px;
    }
  }

  .sub-title {
    font-size: 12px;
    color: @muted;
    margin: 12px 0 6px;
  }

  .cites .cite {
    border-left: 2px solid #dbeafe;
    padding: 4px 0 4px 8px;
    margin-bottom: 6px;
    font-size: 12px;
    &.dim {
      opacity: 0.5;
    }
    .cite-idx {
      color: #1d4ed8;
      font-weight: 600;
      margin-right: 4px;
    }
    .cite-path {
      color: #374151;
    }
    .cite-score {
      float: right;
      color: @muted;
      font-variant-numeric: tabular-nums;
    }
    .cite-snip {
      color: @muted;
      margin-top: 2px;
      line-height: 1.5;
    }
  }

  .steps .step {
    border: 1px dashed @border;
    border-radius: 6px;
    padding: 6px 8px;
    margin-bottom: 6px;
    &.bad {
      border-color: #fecaca;
      background: #fff7f7;
    }
  }

  .step-line {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 12px;
  }

  .step-thought {
    color: #374151;
    font-size: 12px;
  }

  .step-obs {
    background: #f8fafc;
    border-radius: 4px;
    padding: 6px 8px;
    font-size: 11px;
    line-height: 1.5;
    color: #334155;
    margin: 6px 0 0;
    white-space: pre-wrap;
    word-break: break-all;
    max-height: 180px;
    overflow: auto;
  }

  .step-err {
    color: #b91c1c;
    font-size: 11px;
    margin-top: 4px;
  }

  .confirm {
    margin-top: 10px;
    background: #fffbeb;
    border: 1px solid #fde68a;
    border-radius: 6px;
    padding: 10px;
  }

  .confirm-ok {
    margin-top: 8px;
    font-size: 12px;
    color: #065f46;
  }

  .card-foot {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-top: 10px;
    padding-top: 8px;
    border-top: 1px dashed @border;
    font-size: 12px;
  }

  .link {
    color: #1677ff;
    cursor: pointer;
    &:hover {
      text-decoration: underline;
    }
  }

  .fb {
    cursor: pointer;
    filter: grayscale(1);
    opacity: 0.6;
    &.on {
      filter: none;
      opacity: 1;
    }
  }

  .sql {
    margin-top: 8px;
    background: #0f172a;
    color: #e2e8f0;
    border-radius: 6px;
    padding: 10px;
    font-size: 11.5px;
    line-height: 1.6;
    overflow-x: auto;
    white-space: pre-wrap;
  }

  .composer {
    display: flex;
    gap: 8px;
    padding: 12px 24px;
    background: #fff;
    border-top: 1px solid @border;
    align-items: flex-end;
  }

  .trace-step {
    border-bottom: 1px dashed @border;
    padding-bottom: 8px;
    margin-bottom: 8px;
    &.bad {
      background: #fff7f7;
    }
  }
</style>
