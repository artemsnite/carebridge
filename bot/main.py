import asyncio
import logging
import os
from urllib.parse import quote, urlsplit, urlunsplit

import aiohttp
from aiohttp import web
from aiogram import Bot, Dispatcher
from aiogram.client.session.aiohttp import AiohttpSession
from aiogram.filters import CommandStart
from aiogram.types import Message
from dotenv import load_dotenv

from http_messages import BOT_KEY, INTERNAL_TOKEN_KEY, send_message_handler

load_dotenv()
logging.basicConfig(level=logging.INFO)

TOKEN = os.getenv("BOT_TOKEN")
INTERNAL_TOKEN = os.getenv("INTERNAL_API_TOKEN", "")
BACKEND_URL = os.getenv("BACKEND_URL", "http://backend:8080")
BOT_PORT = int(os.getenv("BOT_PORT", "8000"))

if not TOKEN:
    raise RuntimeError("Не найден BOT_TOKEN в .env")

if not INTERNAL_TOKEN:
    raise RuntimeError("Не найден INTERNAL_API_TOKEN")

dp = Dispatcher()


class ProxySession(AiohttpSession):
    def __init__(self, proxy_url: str, **kwargs):
        super().__init__(**kwargs)
        self._proxy_url = proxy_url

    async def create_session(self) -> aiohttp.ClientSession:
        if self._should_reset_connector:
            await self.close()
        if self._session is None or self._session.closed:
            self._session = aiohttp.ClientSession(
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


@dp.message(CommandStart())
async def start_handler(message: Message):
    parts = (message.text or "").split(maxsplit=1)

    if len(parts) < 2 or not parts[1].strip():
        await message.answer(
            "Чтобы привязать Telegram, откройте ссылку из своего профиля CareBridge."
        )
        return

    code = parts[1].strip()

    payload = {
        "code": code,
        "telegramUserId": message.from_user.id,
        "chatId": message.chat.id,
        "username": message.from_user.username,
    }

    timeout = aiohttp.ClientTimeout(total=5)

    try:
        async with aiohttp.ClientSession(timeout=timeout) as session:
            async with session.post(
                f"{BACKEND_URL}/internal/telegram/link",
                json=payload,
                headers={"X-Internal-Token": INTERNAL_TOKEN},
            ) as response:
                if response.status in (200, 204):
                    return
                if response.status == 404:
                    await message.answer(
                        "Код недействителен или срок его действия истёк. "
                        "Получите новый код в профиле CareBridge."
                    )
                    return
                if response.status == 409:
                    await message.answer(
                        "Этот Telegram-аккаунт или профиль уже привязан."
                    )
                    return

                logging.error(
                    "Backend rejected Telegram link with status %s",
                    response.status,
                )
                await message.answer(
                    "Не удалось привязать Telegram. Попробуйте позже."
                )

    except (aiohttp.ClientError, asyncio.TimeoutError):
        logging.exception("Не удалось связаться с backend")
        await message.answer(
            "Сервис временно недоступен. Попробуйте позже."
        )


async def main():
    proxy_url = build_proxy_url()
    session = ProxySession(proxy_url) if proxy_url else None
    bot = Bot(token=TOKEN, session=session)

    app = web.Application()
    app[BOT_KEY] = bot
    app[INTERNAL_TOKEN_KEY] = INTERNAL_TOKEN
    app.router.add_post("/internal/messages", send_message_handler)

    runner = web.AppRunner(app)
    await runner.setup()

    site = web.TCPSite(runner, "0.0.0.0", BOT_PORT)
    await site.start()

    logging.info("Внутренний HTTP endpoint бота запущен на порту %s", BOT_PORT)

    try:
        await dp.start_polling(bot)
    finally:
        await runner.cleanup()
        await bot.session.close()


if __name__ == "__main__":
    asyncio.run(main())