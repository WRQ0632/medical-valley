<script setup lang="ts">
import {
  ElIcon,
} from 'element-plus'

import { ArrowLeft } from '@element-plus/icons-vue'

const faqs = [
  {
    category: '入驻申请',
    items: [
      { question: '申请入驻', answer: '注册并登录，在入驻申请页提交。' },
      { question: '填写申请', answer: '填写企业名称、联系人和电话。其他信息按页面提示填写。' },
      { question: '申请进度', answer: '在入驻申请页查看状态和审核备注。' },
      { question: '审核时间', answer: '具体时间请向园区管理人员确认。' },
    ],
  },
  {
    category: '合同费用',
    items: [
      { question: '合同签署', answer: '签约事宜请联系园区管理人员。' },
      { question: '费用缴纳', answer: '请按合同约定办理缴费。' },
    ],
  },
  {
    category: '设施报修',
    items: [
      { question: '提交报修', answer: '选择报修类型，填写问题和电话。' },
      { question: '处理时间', answer: '具体时间请向园区管理人员确认。在设施报修页查看处理状态。' },
    ],
  },
  {
    category: '账号登录',
    items: [
      { question: '注册账号', answer: '在企业登录页选择注册账号。' },
      { question: '找回密码', answer: '请联系园区管理人员重置密码。仍可登录时，在企业资料页修改密码。' },
    ],
  },
]

</script>

<template>
  <div class="help-page">
    <div class="help-page__bg"></div>

    <header class="help-header">
      <router-link to="/portal" class="back-link">
        <el-icon :size="16"><ArrowLeft /></el-icon>
        <span>返回首页</span>
      </router-link>
    </header>

    <main class="help-main">
      <div class="help-content">
        <h1>使用帮助</h1>
        <p class="help-subtitle">查看操作说明和常见问题</p>

        <section class="faq-section">
          <div v-for="category in faqs" :key="category.category" class="faq-category">
            <h2>{{ category.category }}</h2>
            <div class="faq-list">
              <div v-for="item in category.items" :key="item.question" class="faq-item">
                <h3>{{ item.question }}</h3>
                <p>{{ item.answer }}</p>
              </div>
            </div>
          </div>
        </section>

        <section class="contact-section">
          <h2>联系园区</h2>
          <p class="contact-unconfigured">请向园区管理人员获取联系方式。</p>
        </section>
      </div>
    </main>

    <footer class="help-footer">
      <p>© 2026 医疗智谷产业园综合管理平台</p>
    </footer>
  </div>
</template>

<style scoped>
.help-page {
  position: relative;
  min-height: 100vh;
  background:
    radial-gradient(ellipse 80% 50% at 50% 0%, rgba(59, 130, 246, 0.08) 0%, transparent 50%),
    linear-gradient(180deg, #f7f9fc 0%, #eff4f9 100%);
  overflow-y: auto;
}

.help-page__bg {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(135deg, rgba(255, 255, 255, 0.9) 0%, rgba(255, 255, 255, 0.5) 100%);
  pointer-events: none;
}

.help-header {
  position: sticky;
  top: 0;
  z-index: 10;
  padding: 20px 40px;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(8px);
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: #64748b;
  font-size: 14px;
  text-decoration: none;
  transition: color 0.2s ease;
}

.back-link:hover {
  color: #3b82f6;
}

.help-main {
  position: relative;
  z-index: 1;
  max-width: 900px;
  margin: 0 auto;
  padding: 0 40px 40px;
}

.help-content h1 {
  margin: 0;
  font-size: 32px;
  font-weight: 700;
  color: #0f172a;
  text-align: center;
}

.help-subtitle {
  margin: 8px 0 0;
  font-size: 15px;
  color: #64748b;
  text-align: center;
}

.faq-section {
  margin-top: 40px;
}

.faq-category {
  margin-bottom: 32px;
}

.faq-category h2 {
  margin: 0 0 16px;
  font-size: 18px;
  font-weight: 600;
  color: #1e293b;
  padding-bottom: 8px;
  border-bottom: 2px solid #e2e8f0;
}

.faq-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.faq-item {
  padding: 16px 20px;
  background: rgba(255, 255, 255, 0.8);
  border: 1px solid rgba(148, 163, 184, 0.15);
  border-radius: 12px;
  transition: box-shadow 0.2s ease;
}

.faq-item:hover {
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.06);
}

.faq-item h3 {
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 600;
  color: #1e293b;
}

.faq-item p {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
  color: #475569;
}

.contact-section {
  margin-top: 48px;
  padding-top: 32px;
  border-top: 1px solid #e2e8f0;
}

.contact-section h2 {
  margin: 0 0 20px;
  font-size: 18px;
  font-weight: 600;
  color: #1e293b;
  text-align: center;
}

.contact-cards {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 16px;
}

.contact-unconfigured {
  margin: 0;
  padding: 18px 20px;
  border: 1px solid #dbeafe;
  border-radius: 12px;
  background: #eff6ff;
  color: #475569;
  text-align: center;
}

.contact-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
  background: rgba(255, 255, 255, 0.8);
  border: 1px solid rgba(148, 163, 184, 0.15);
  border-radius: 12px;
}

.contact-card__icon {
  width: 48px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(59, 130, 246, 0.1) 0%, rgba(59, 130, 246, 0.05) 100%);
  color: #3b82f6;
  flex-shrink: 0;
}

.contact-card__info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.contact-card__label {
  font-size: 12px;
  color: #64748b;
}

.contact-card__value {
  font-size: 14px;
  font-weight: 500;
  color: #1e293b;
}

.help-footer {
  position: relative;
  z-index: 1;
  padding: 24px;
  text-align: center;
}

.help-footer p {
  margin: 0;
  font-size: 12px;
  color: #94a3b8;
}

@media (max-width: 768px) {
  .help-header {
    padding: 16px 20px;
  }

  .help-main {
    padding: 0 20px 20px;
  }

  .help-content h1 {
    font-size: 26px;
  }

  .contact-cards {
    grid-template-columns: 1fr;
  }
}
</style>
