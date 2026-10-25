import { createFileRoute, redirect } from '@tanstack/react-router'

/** Главная — это тетрадь круга. Куда именно вести, решает `/circles` (а без входа — `/login`). */
export const Route = createFileRoute('/')({
  beforeLoad: () => {
    throw redirect({ to: '/circles', replace: true })
  },
})
