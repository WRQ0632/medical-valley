import { requestData, ApiError } from '@/api/http'
import type { AiScope, KnowledgeSource } from './ai'

export interface KnowledgeDocument {
  id: number
  title: string
  category: string
  version: string
  visibility: 'public' | 'internal'
  status: 'draft' | 'published' | 'disabled'
  filename: string
  fileSize: number
  chunkCount: number
  createdAt: string
  updatedAt: string
}
export interface KnowledgeMetadata {
  title: string
  category: string
  version: string
  visibility: KnowledgeDocument['visibility']
}
export interface KnowledgePreview {
  document: KnowledgeDocument
  chunks: { id: number; documentId: number; ordinal: number; location: string; content: string }[]
}
export interface SourcePreview {
  title: string
  version: string
  sections: { location: string; text: string }[]
}
export interface IndexStatus {
  // disabled：AI 未启用或 mock 演示模式，不建立索引（与 unconfigured「未配置向量模型」区分）
  state: 'pending' | 'building' | 'ready' | 'unconfigured' | 'failed' | 'disabled'
  message: string
  updatedAt: string
  chunkCount: number
}
const base = '/api/ai/knowledge/documents'
export const listKnowledge = (page: number, pageSize = 20) =>
  requestData<{ records: KnowledgeDocument[]; total: number }>(`${base}?page=${page}&pageSize=${pageSize}`)
export const previewKnowledge = (id: number) => requestData<KnowledgePreview>(`${base}/${id}`)
export const uploadKnowledge = (file: File, metadata: KnowledgeMetadata) => {
  const body = new FormData()
  body.append('file', file)
  body.append('metadata', new Blob([JSON.stringify(metadata)], { type: 'application/json' }))
  return requestData<KnowledgeDocument>(base, { method: 'POST', body })
}
export const updateKnowledge = (id: number, metadata: KnowledgeMetadata) =>
  requestData<KnowledgeDocument>(`${base}/${id}`, { method: 'PUT', body: JSON.stringify(metadata) })
export const publishKnowledge = (id: number) => requestData<KnowledgeDocument>(`${base}/${id}/publish`, { method: 'POST' })
export const disableKnowledge = (id: number) => requestData<KnowledgeDocument>(`${base}/${id}/disable`, { method: 'POST' })
export const deleteKnowledge = (id: number) => requestData<null>(`${base}/${id}`, { method: 'DELETE' })
export const getIndexStatus = () => requestData<IndexStatus>(`${base}/index-status`)
export const rebuildKnowledge = () => requestData<null>(`${base}/reindex`, { method: 'POST' })
export const getKnowledgeSource = (source: KnowledgeSource, scope: AiScope) => {
  const prefix = scope === 'park' ? '/api/ai' : '/api/settlement/ai'
  return requestData<SourcePreview>(`${prefix}/knowledge/sources/${encodeURIComponent(source.kind)}/${encodeURIComponent(source.id)}`, {
    tokenKey: scope === 'park' ? 'park-token' : 'settlement-token',
  })
}
export const downloadKnowledge = async (document: KnowledgeDocument) => {
  const baseUrl = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'
  const response = await fetch(`${baseUrl}${base}/${document.id}/download`, {
    headers: { Authorization: `Bearer ${localStorage.getItem('park-token') ?? ''}` },
  })
  if (!response.ok) throw new ApiError('下载失败，请检查登录状态', response.status)
  const url = URL.createObjectURL(await response.blob())
  const link = window.document.createElement('a')
  link.href = url
  link.download = document.filename
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
