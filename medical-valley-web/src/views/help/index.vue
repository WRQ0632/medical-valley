<script setup lang="ts">
import { ArrowLeft } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'

const router = useRouter()

const faqs = [
  {
    category: '入驻申请',
    items: [
      {
        question: '如何申请入驻园区？',
        answer: '点击"企业入驻服务平台"下的"申请入驻"，填写企业基本信息、行业类别、联系人资料后提交即可。园区管理人员将在1-3个工作日内审核。',
      },
      {
        question: '入驻申请需要准备哪些材料？',
        answer: '一般需要提供：企业营业执照、法人身份证、企业简介、预计入驻人数、所需办公面积等基本信息。具体材料要求可在申请页面查看。',
      },
      {
        question: '申请进度如何查询？',
        answer: '登录企业入驻服务平台后，在"我的申请"页面可实时查看审核状态，包括材料审核、现场考察、合同签订等各阶段进度。',
      },
      {
        question: '入驻审批需要多长时间？',
        answer: '一般情况下，材料齐全后1-3个工作日完成初审核，现场考察后1-2个工作日出具审批结果。具体时间视企业情况而定。',
      },
    ],
  },
  {
    category: '合同与费用',
    items: [
      {
        question: '合同签订流程是怎样的？',
        answer: '申请获批后，园区将与贵司联系确认租赁条款，双方达成一致后签署正式合同。合同签署后请按照约定缴纳相关费用。',
      },
      {
        question: '园区费用如何缴纳？',
        answer: '园区费用包含租金、物业费等，具体缴纳方式和时间请参照合同约定。一般支持转账支付，请保留好缴费凭证。',
      },
    ],
  },
  {
    category: '报修与服务',
    items: [
      {
        question: '如何提交报修申请？',
        answer: '登录企业入驻服务平台，进入"报修服务"页面，选择报修类型（水电、安防、空调等），描述问题详情后提交。物业将在第一时间处理。',
      },
      {
        question: '报修服务响应时间是多久？',
        answer: '一般紧急报修（如漏水、断电等）将在2小时内响应处理；常规报修将在24小时内响应。具体处理时间视问题复杂程度而定。',
      },
    ],
  },
  {
    category: '账号与登录',
    items: [
      {
        question: '企业账号如何注册？',
        answer: '在企业入驻服务平台登录页面，点击"没有账号？去注册"，填写企业信息和管理员账号信息即可完成注册。',
      },
      {
        question: '忘记密码怎么办？',
        answer: '请联系园区管理人员重置密码，或通过企业管理员账号在系统中修改。',
      },
    ],
  },
]

const contactInfo = {
  phone: '400-888-8888',
  email: 'service@medical-valley.com',
  address: '医疗智谷产业园 A栋 1楼 物业服务中心',
  hours: '工作日 9:00-18:00',
}
</script>

<template>
  <div class="help-page">
    <div class="help-page__bg"></div>

    <header class="help-header">
      <router-link to="/portal" class="back-link">
        <el-icon :size="16"><ArrowLeft /></el-icon>
        <span>返回门户</span>
      </router-link>
    </header>

    <main class="help-main">
      <div class="help-content">
        <h1>帮助中心</h1>
        <p class="help-subtitle">解决您在使用过程中遇到的问题</p>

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
          <h2>联系我们</h2>
          <div class="contact-cards">
            <div class="contact-card">
              <div class="contact-card__icon">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                  <path d="M22 16.92v3a2 2 0 01-2.18 2 19.79 19.79 0 01-8.63-3.07 19.5 19.5 0 01-6-6 19.79 19.79 0 01-3.07-8.67A2 2 0 014.11 2h3a2 2 0 012 1.72 12.84 12.84 0 00.7 2.81 2 2 0 01-.45 2.11L8.09 9.91a16 16 0 006 6l1.27-1.27a2 2 0 012.11-.45 12.84 12.84 0 002.81.7A2 2 0 0122 16.92z" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
              </div>
              <div class="contact-card__info">
                <span class="contact-card__label">联系电话</span>
                <span class="contact-card__value">{{ contactInfo.phone }}</span>
              </div>
            </div>

            <div class="contact-card">
              <div class="contact-card__icon">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                  <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                  <polyline points="22,6 12,13 2,6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
              </div>
              <div class="contact-card__info">
                <span class="contact-card__label">电子邮箱</span>
                <span class="contact-card__value">{{ contactInfo.email }}</span>
              </div>
            </div>

            <div class="contact-card">
              <div class="contact-card__icon">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                  <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0118 0z" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                  <circle cx="12" cy="10" r="3" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
              </div>
              <div class="contact-card__info">
                <span class="contact-card__label">服务地址</span>
                <span class="contact-card__value">{{ contactInfo.address }}</span>
              </div>
            </div>

            <div class="contact-card">
              <div class="contact-card__icon">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                  <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                  <polyline points="12 6 12 12 16 14" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
              </div>
              <div class="contact-card__info">
                <span class="contact-card__label">服务时间</span>
                <span class="contact-card__value">{{ contactInfo.hours }}</span>
              </div>
            </div>
          </div>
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
