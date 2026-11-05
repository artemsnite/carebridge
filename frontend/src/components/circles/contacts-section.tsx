import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import {
  getListCircleContactsQueryKey,
  useCreateCircleContact,
  useDeleteCircleContact,
  useListCircleContacts,
  useUpdateCircleContact,
} from '@/api/generated'
import type { Contact, ContactRequest } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button, IconButton } from '@/components/core'
import { Dialog, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { Input } from '@/components/forms'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { SectionRule } from '@/components/navigation'
import { CONTACT_KIND_LABELS } from './care-labels'
import { type ContactInput, type ContactValues, contactSchema } from './schemas'

const row = 'flex items-start gap-3 border-b border-rule px-(--gutter) py-3'

/**
 * Контакты вокруг подопечного (PROFILE-03): врач, поликлиника, соседи, экстренные.
 * Каждый контакт сохраняется сразу — это не черновик круга, а отдельная запись.
 * Менять могут владелец и родственник; остальные видят список и звонят по ссылке.
 */
export function ContactsSection({ circleId, canEdit }: { circleId: string; canEdit: boolean }) {
  const queryClient = useQueryClient()
  const contacts = useListCircleContacts(circleId)
  // id редактируемого контакта, 'new' — форма добавления
  const [editing, setEditing] = useState<string>()
  const [deleting, setDeleting] = useState<Contact>()

  const refresh = () =>
    queryClient.invalidateQueries({ queryKey: getListCircleContactsQueryKey(circleId) })
  const remove = useDeleteCircleContact({
    mutation: {
      onSuccess: () => {
        setDeleting(undefined)
        refresh()
      },
    },
  })

  const list = contacts.data ?? []

  return (
    <>
      <SectionRule label={`Контакты · ${list.length}`} />
      <StaleNotice query={contacts} />
      {contacts.isPending && <SkeletonList rows={2} />}
      {contacts.isError && contacts.data === undefined && (
        <LoadError onRetry={() => contacts.refetch()} retrying={contacts.isFetching} />
      )}
      {contacts.isSuccess && list.length === 0 && editing !== 'new' && (
        <p className="px-(--gutter) py-3 text-base text-ink-2">
          {canEdit
            ? 'Запишите врача, поликлинику и соседей — их увидят все в круге, в том числе при тревоге.'
            : 'Контактов пока нет.'}
        </p>
      )}

      <div className="flex flex-col border-t border-rule empty:border-0">
        {list.map((contact) =>
          editing === contact.id ? (
            <ContactForm
              key={contact.id}
              circleId={circleId}
              contact={contact}
              onDone={() => {
                setEditing(undefined)
                refresh()
              }}
            />
          ) : (
            <div key={contact.id} className={row}>
              <div className="flex min-w-0 flex-1 flex-col gap-0.5 text-sm text-ink-2 [overflow-wrap:anywhere]">
                <span className="cb-eyebrow">{CONTACT_KIND_LABELS[contact.kind]}</span>
                <b className="text-base font-semibold text-ink">{contact.name}</b>
                {contact.phone && (
                  <a href={`tel:${contact.phone}`} className="self-start font-semibold">
                    {contact.phone}
                  </a>
                )}
                {contact.address && <span>{contact.address}</span>}
                {contact.note && <span className="italic">{contact.note}</span>}
              </div>
              {canEdit && (
                <div className="flex flex-none items-center">
                  <Button variant="quiet" size="sm" onClick={() => setEditing(contact.id)}>
                    Изменить
                  </Button>
                  <IconButton
                    icon={Delete02Icon}
                    label={`Удалить контакт: ${contact.name}`}
                    onClick={() => setDeleting(contact)}
                  />
                </div>
              )}
            </div>
          ),
        )}
        {editing === 'new' && (
          <ContactForm
            circleId={circleId}
            onDone={() => {
              setEditing(undefined)
              refresh()
            }}
          />
        )}
      </div>

      {canEdit && editing === undefined && (
        <div className="px-(--gutter) pt-4 pb-7">
          <Button variant="secondary" icon={PlusSignIcon} onClick={() => setEditing('new')}>
            Добавить контакт
          </Button>
        </div>
      )}

      <Dialog
        open={deleting !== undefined}
        onClose={() => setDeleting(undefined)}
        title="Удалить контакт?"
        text={deleting && `${deleting.name} пропадёт из тетради у всех в круге.`}
        actions={
          <>
            <Button
              variant="danger"
              block
              loading={remove.isPending}
              onClick={() => deleting && remove.mutate({ circleId, contactId: deleting.id })}
            >
              Удалить контакт
            </Button>
            <Button variant="secondary" block onClick={() => setDeleting(undefined)}>
              Не сейчас
            </Button>
            {remove.isError && (
              <p role="alert" className="text-sm font-semibold text-clay">
                {readProblem(remove.error).message}
              </p>
            )}
          </>
        }
      />
    </>
  )
}

/** Добавление (`contact` не передан) или правка контакта — полосой в списке, поля в рамках. */
function ContactForm({
  circleId,
  contact,
  onDone,
}: {
  circleId: string
  contact?: Contact
  onDone: () => void
}) {
  const id = useId()
  const create = useCreateCircleContact()
  const update = useUpdateCircleContact()
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<ContactInput, unknown, ContactValues>({
    resolver: zodResolver(contactSchema),
    defaultValues: {
      kind: contact?.kind ?? 'DOCTOR',
      name: contact?.name ?? '',
      phone: contact?.phone ?? '',
      address: contact?.address ?? '',
      note: contact?.note ?? '',
    },
  })

  const onSubmit = handleSubmit((values) => {
    // Контакт сохраняется целиком: пустые поля не шлём — сервер их сотрёт
    const data: ContactRequest = {
      kind: values.kind,
      name: values.name,
      ...(values.phone && { phone: values.phone }),
      ...(values.address && { address: values.address }),
      ...(values.note && { note: values.note }),
    }
    const options = {
      onSuccess: onDone,
      onError: (error: unknown) =>
        applyServerErrors(error, setError, ['kind', 'name', 'phone', 'address', 'note']),
    }
    if (contact) update.mutate({ circleId, contactId: contact.id, data }, options)
    else create.mutate({ circleId, data }, options)
  })

  return (
    <form
      onSubmit={onSubmit}
      noValidate
      aria-label={contact ? `Контакт: ${contact.name}` : 'Новый контакт'}
      className="grid max-w-[800px] grid-cols-1 gap-x-6 gap-y-4 border-b border-rule bg-band px-(--gutter) py-5 md:grid-cols-2"
    >
      <div className="cb-field">
        <label className="cb-field__label" htmlFor={`${id}-kind`}>
          Кто это
        </label>
        <div className="cb-field__control">
          <select id={`${id}-kind`} className="cb-field__input" {...register('kind')}>
            {Object.entries(CONTACT_KIND_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </div>
      </div>
      <Input
        label="Имя или название"
        placeholder="Смирнова Елена Павловна, терапевт"
        error={errors.name?.message}
        {...register('name')}
      />
      <Input
        label="Телефон"
        type="tel"
        placeholder="+7"
        error={errors.phone?.message}
        {...register('phone')}
      />
      <Input
        label="Адрес"
        placeholder="Поликлиника № 134, каб. 210"
        error={errors.address?.message}
        {...register('address')}
      />
      <Input
        label="Заметка"
        placeholder="Приём по вторникам и четвергам"
        className="md:col-span-2"
        error={errors.note?.message}
        {...register('note')}
      />
      <div className="flex flex-wrap items-center gap-3 md:col-span-2">
        <Button type="submit" loading={create.isPending || update.isPending}>
          {contact ? 'Сохранить контакт' : 'Добавить'}
        </Button>
        <Button variant="quiet" onClick={onDone}>
          Отмена
        </Button>
        {errors.root?.server && (
          <p role="alert" className="text-sm font-semibold text-clay">
            {errors.root.server.message}
          </p>
        )}
      </div>
    </form>
  )
}
