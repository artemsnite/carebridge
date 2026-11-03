import { useQueryClient } from '@tanstack/react-query'
import {
  getGetCircleQueryKey,
  getListCirclesQueryKey,
  useDeleteCareRecipientPhoto,
  useUploadCareRecipientPhoto,
} from '@/api/generated'
import type { Circle } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { PhotoPicker } from '@/components/forms'

/** Фото подопечного (PROFILE-01). Загружается сразу, без «Сохранить»: сервер отвечает кругом с новой ссылкой. */
export function CareRecipientPhoto({ circle, readOnly }: { circle: Circle; readOnly: boolean }) {
  const queryClient = useQueryClient()
  const refresh = () => queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })
  const upload = useUploadCareRecipientPhoto({
    mutation: {
      onSuccess: (updated) => {
        queryClient.setQueryData(getGetCircleQueryKey(circle.id), updated)
        refresh()
      },
    },
  })
  const remove = useDeleteCareRecipientPhoto({
    mutation: {
      onSuccess: () => {
        queryClient.invalidateQueries({ queryKey: getGetCircleQueryKey(circle.id) })
        refresh()
      },
    },
  })
  const failed = upload.error ?? remove.error

  return (
    <PhotoPicker
      name={circle.careRecipientName}
      photoUrl={circle.careRecipientPhotoUrl}
      hint="Фото видят все в круге и на экране тревоги."
      readOnly={readOnly}
      uploading={upload.isPending}
      removing={remove.isPending}
      error={failed ? readProblem(failed).message : undefined}
      onUpload={(file) => upload.mutate({ circleId: circle.id, data: { file } })}
      onRemove={() => remove.mutate({ circleId: circle.id })}
    />
  )
}
