export interface UserInfo {
  name: string
  role: string
  avatar?: string
}

export interface AuthSession {
  token: string | null
  user: UserInfo | null
}

export interface LoginPayload {
  username: string
  password: string
}
