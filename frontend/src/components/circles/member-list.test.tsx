import { render, screen } from '@testing-library/react'
import type { Invitation } from '@/api/generated/model'
import { MemberList, type MemberListProps, rememberInvitation } from './member-list'

// Так приглашение приходит из listInvitations: бэкенд хранит только хеш, токена в ответе нет
const listed = (id: string, email: string): Invitation => ({
  id,
  circleId: '0b6e7c1e-0000-4000-8000-000000000001',
  role: 'CAREGIVER',
  status: 'PENDING',
  email,
  expiresAt: '2026-11-22T09:00:00Z',
  createdBy: { id: 'owner', name: 'Анна' },
  createdAt: '2026-11-15T09:00:00Z',
})

const props = (invitations: Invitation[]): MemberListProps => ({
  members: [],
  invitations,
  draftInvites: [],
  meId: 'owner',
  canManage: true,
  roles: {},
  draftNote: '',
  onRoleChange: () => {},
  onRemove: () => {},
  onRevoke: () => {},
  onDropDraft: () => {},
})

describe('MemberList — ссылка-приглашение', () => {
  it('без токена нет «Скопировать ссылку», только «Отозвать»', () => {
    render(<MemberList {...props([listed('inv-old', 'boris@example.com')])} />)

    expect(screen.getByText('boris@example.com')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Скопировать ссылку' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Отозвать' })).toBeInTheDocument()
  })

  it('у приглашения, созданного в этой вкладке, ссылку можно скопировать', async () => {
    rememberInvitation({ ...listed('inv-new', 'oleg@example.com'), token: 'tok123' })
    const writeText = vi.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true })

    render(<MemberList {...props([listed('inv-new', 'oleg@example.com')])} />)
    screen.getByRole('button', { name: 'Скопировать ссылку' }).click()

    expect(writeText).toHaveBeenCalledWith(`${window.location.origin}/invite/tok123`)
    expect(await screen.findByRole('button', { name: 'Скопировано' })).toBeInTheDocument()
  })
})
