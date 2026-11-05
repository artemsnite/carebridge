import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StaleNotice } from './query-states'

const updatedAt = new Date(2026, 9, 23, 12, 58).getTime()

describe('StaleNotice', () => {
  it('не показывается, пока обновление проходит', () => {
    const { container } = render(
      <StaleNotice
        query={{
          isError: false,
          isFetching: false,
          data: [],
          dataUpdatedAt: updatedAt,
          refetch: vi.fn(),
        }}
      />,
    )
    expect(container).toBeEmptyDOMElement()
  })

  it('при ошибке показывает время сохранённых данных и повторяет запрос', async () => {
    const refetch = vi.fn()
    render(
      <StaleNotice
        query={{ isError: true, isFetching: false, data: [], dataUpdatedAt: updatedAt, refetch }}
      />,
    )

    expect(screen.getByRole('alert')).toHaveTextContent('Не обновилось')
    expect(screen.getByRole('alert')).toHaveTextContent('Показаны данные на 12:58')
    await userEvent.click(screen.getByRole('button', { name: 'Повторить' }))
    expect(refetch).toHaveBeenCalledOnce()
  })
})
