import { createFileRoute } from '@tanstack/react-router'

export const Route = createFileRoute('/')({
  component: HomePage,
})

function HomePage() {
  return (
    <main className="mx-auto flex max-w-xl flex-col gap-2 p-6">
      <h1 className="text-2xl font-semibold">CareBridge</h1>
      <p className="text-muted-foreground">
        Каркас приложения. Экраны появляются по мере выполнения спринтов.
      </p>
    </main>
  )
}
