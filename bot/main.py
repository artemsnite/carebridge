import asyncio
import logging
import os

from aiogram import Bot, Dispatcher
from aiogram.filters import CommandStart
from aiogram.types import Message
from urllib.parse import quote, urlsplit, urlunsplit

from aiogram.client.session.aiohttp import AiohttpSession
from aiohttp import ClientSession
from dotenv import load_dotenv

load_dotenv()

logging.basicConfig(level=logging.INFO)

TOKEN = os.getenv("BOT_TOKEN")

if not TOKEN:
    raise RuntimeError("Не найден BOT_TOKEN в файле .env")

dp = Dispatcher()


@dp.message(CommandStart())
async def start_handler(message: Message):
    await message.answer(
        "Привет! Я CareBridge Bot!"
    )


@dp.message()
async def echo_handler(message: Message):
    if message.text:
        await message.answer(f"Ты написал(а): {message.text}")


class ProxySession(AiohttpSession):
    def __init__(self, proxy_url: str, **kwargs):
        super().__init__(**kwargs)
        self._proxy_url = proxy_url

    async def create_session(self) -> ClientSession:
        if self._should_reset_connector:
            await self.close()
        if self._session is None or self._session.closed:
            self._session = ClientSession(
                connector=self._connector_type(**self._connector_init),
                proxy=self._proxy_url,
            )
            self._should_reset_connector = False
        return self._session


def build_proxy_url() -> str | None:
    proxy_url = os.getenv("PROXY_URL")
    user = os.getenv("PROXY_USER")
    if not proxy_url or not user:
        return proxy_url
    parts = urlsplit(proxy_url)
    password = quote(os.getenv("PROXY_PASSWORD", ""), safe="")
    netloc = f"{quote(user, safe='')}:{password}@{parts.netloc}"
    return urlunsplit(parts._replace(netloc=netloc))


async def main():
    proxy_url = build_proxy_url()
    session = ProxySession(proxy_url) if proxy_url else None
    bot = Bot(token=TOKEN, session=session)
    try:
        print("CareBridge Bot запущен!")
        await dp.start_polling(bot)
    finally:
        await bot.session.close()


if __name__ == "__main__":
    asyncio.run(main())
