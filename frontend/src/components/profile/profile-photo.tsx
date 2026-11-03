import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { getGetMeQueryKey, useDeleteMyPhoto, useUploadMyPhoto } from '@/api/generated'
import type { UserProfile } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button, Monogram } from '@/components/core'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { Upload04Icon } from '@/components/icons/bulk/upload-04'

const MAX_SIZE = 5 * 1024 * 1024

/**
 * Фото профиля (AUTH-05): JPEG или PNG до 5 МБ. Сервер кладёт его в хранилище и отвечает профилем
 * с новой подписанной ссылкой — кладём профиль в кеш, фото сразу обновляется и в боковой панели.
 */
export function ProfilePhoto({ me }: { me: UserProfile }) {
  const queryClient = useQueryClient()
  const input = useRef<HTMLInputElement>(null)
  const upload = useUploadMyPhoto({
    mutation: { onSuccess: (profile) => queryClient.setQueryData(getGetMeQueryKey(), profile) },
  })
  const remove = useDeleteMyPhoto({
    mutation: { onSuccess: () => queryClient.invalidateQueries({ queryKey: getGetMeQueryKey() }) },
  })

  // Те же проверки, что на сервере (413, 415): не гоняем заведомо неподходящий файл
  const [localError, setLocalError] = useState<string>()
  const pick = (file: File | undefined) => {
    if (!file) return
    upload.reset()
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      setLocalError('Подойдёт фото в формате JPEG или PNG')
    } else if (file.size > MAX_SIZE) {
      setLocalError('Фото больше 5 МБ — выберите поменьше')
    } else {
      setLocalError(undefined)
      upload.mutate({ data: { file } })
    }
  }

  const error =
    localError ??
    (upload.isError
      ? readProblem(upload.error).message
      : remove.isError
        ? readProblem(remove.error).message
        : undefined)

  return (
    <div className="flex flex-wrap items-center gap-5 px-(--gutter) py-4">
      <Monogram name={me.name} src={me.photoUrl} size="lg" />
      <div className="flex flex-col gap-2">
        <div className="flex flex-wrap gap-2.5">
          <Button
            variant="secondary"
            size="sm"
            icon={Upload04Icon}
            loading={upload.isPending}
            onClick={() => input.current?.click()}
          >
            {me.photoUrl ? 'Заменить фото' : 'Загрузить фото'}
          </Button>
          {me.photoUrl && (
            <Button
              variant="quiet"
              size="sm"
              icon={Delete02Icon}
              loading={remove.isPending}
              onClick={() => remove.mutate()}
            >
              Удалить
            </Button>
          )}
        </div>
        <p className="text-sm text-ink-2">
          JPEG или PNG до 5 МБ. Фото видят участники ваших кругов.
        </p>
        {error && (
          <p role="alert" className="text-sm font-semibold text-clay">
            {error}
          </p>
        )}
      </div>
      <input
        ref={input}
        type="file"
        accept="image/jpeg,image/png"
        className="sr-only"
        tabIndex={-1}
        aria-hidden
        onChange={(event) => {
          pick(event.target.files?.[0])
          event.target.value = ''
        }}
      />
    </div>
  )
}
