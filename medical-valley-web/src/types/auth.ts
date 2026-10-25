/**
 * 认证类型定义模块
 * 定义用户信息和认证会话相关的类型
 */

/**
 * 用户信息结构
 */
export interface UserInfo {
  passwordChangeRequired?: boolean
  name: string       // 用户姓名
  role: string       // 用户角色
  avatar?: string    // 用户头像（可选）
}

/**
 * 认证会话结构
 * 包含令牌和用户信息的组合
 */
export interface AuthSession {
  token: string | null   // 认证令牌
  user: UserInfo | null   // 用户信息
}

/**
 * 登录请求载荷
 */
export interface LoginPayload {
  username: string   // 用户名
  password: string   // 密码
}
