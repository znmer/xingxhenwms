<template>
  <div class="ai-helper-redirect">
    <a-spin size="large" />
    <p class="tip">正在打开「WMS 智能助手」…</p>
    <p class="sub">
      没有自动跳转？点
      <a @click="go">这里</a>
    </p>
  </div>
</template>

<script setup lang="ts">
  import { onMounted } from 'vue';

  /**
   * 这个页面原本是 JeecgBoot 自带的演示页：
   *   <iframe src="http://192.168.101.65:88/chatbot/13YNLaTjyqEi1ZB4">
   * 那是作者内网的 chatbot 服务，换到任何别的环境都打不开，
   * 所以菜单「AI大模型 > AI助手」点进去永远是白屏。
   *
   * 现在改成跳转到本项目自研的 WMS 智能助手（/assistant，独立路由，已在 staticRouter 注册）。
   * 用整页跳转而不是内嵌组件，是因为 /assistant 自带 LAYOUT 侧边栏，
   * 嵌进来会出现两套框架；整页跳过去高度和布局才是对的。
   */
  function go() {
    window.location.replace('/assistant');
  }

  onMounted(() => {
    go();
  });
</script>

<style lang="less" scoped>
  .ai-helper-redirect {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 12px;
    padding: 140px 0;
    color: #666;

    .tip {
      margin: 0;
      font-size: 14px;
    }

    .sub {
      margin: 0;
      font-size: 12px;
      color: #999;
    }
  }
</style>
