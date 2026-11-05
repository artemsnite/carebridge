import { useQueryClient } from '@tanstack/react-query'
import { getGetMeQueryKey, useDeleteMyPhoto, useUploadMyPhoto } from '@/api/generated'
import type { UserProfile } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { PhotoPicker } from '@/components/forms'

/**
 * Фото профиля (AUTH-05). Сервер кладёт его в хранилище и отвечает профилем с новой подписанной
 * ссылкой — кладём профиль в кеш, и фото сразу обновляется в боковой панели.
 */
export function ProfilePhoto({ me }: { me: UserProfile }) {
  const queryClient = useQueryClient()
  const upload = useUploadMyPhoto({
    mutation: { onSuccess: (profile) => queryClient.setQueryData(getGetMeQueryKey(), profile) },
  })
  const remove = useDeleteMyPhoto({
    mutation: { onSuccess: () => queryClient.invalidateQueries({ queryKey: getGetMeQueryKey() }) },
  })
  const failed = upload.error ?? remove.error

  return (
    <PhotoPicker
      name={me.name}
      photoUrl={me.photoUrl}
      hint="Фото видят участники ваших кругов."
      uploading={upload.isPending}
      removing={remove.isPending}
      error={failed ? readProblem(failed).message : undefined}
      onUpload={(file) => upload.mutate({ data: { file } })}
      onRemove={() => remove.mutate()}
    />
  )
}
