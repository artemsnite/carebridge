import unittest
from unittest.mock import AsyncMock, Mock, patch

from aiohttp import web
from aiohttp.test_utils import TestClient, TestServer

from http_messages import BOT_KEY, INTERNAL_TOKEN_KEY, send_message_handler


TEST_TOKEN = "unit-test-only-token"


class TelegramEndpointTests(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.bot = Mock()
        self.bot.send_message = AsyncMock()
        app = web.Application()
        app[BOT_KEY] = self.bot
        app[INTERNAL_TOKEN_KEY] = TEST_TOKEN
        app.router.add_post("/internal/messages", send_message_handler)
        self.client = TestClient(TestServer(app))
        await self.client.start_server()

    async def asyncTearDown(self):
        await self.client.close()

    async def post_message(self, body, token=TEST_TOKEN):
        return await self.client.post(
            "/internal/messages", json=body, headers={"X-Internal-Token": token}
        )

    async def test_rejects_invalid_token(self):
        response = await self.post_message(
            {"chatId": 1, "text": "test"}, token="wrong-token"
        )
        self.assertEqual(response.status, 401)
        self.bot.send_message.assert_not_awaited()

    async def test_rejects_missing_token(self):
        response = await self.client.post(
            "/internal/messages", json={"chatId": 1, "text": "test"}
        )
        self.assertEqual(response.status, 401)
        self.bot.send_message.assert_not_awaited()

    async def test_sends_medication_reminder_without_changes(self):
        text = "Маме пора принять Метформин.\nОтметьте приём в CareBridge."
        response = await self.post_message({"chatId": 12345, "text": text})
        self.assertEqual(response.status, 202)
        self.bot.send_message.assert_awaited_once_with(chat_id=12345, text=text)

    async def test_sends_medication_escalation_without_changes(self):
        text = "Мама не отметила Метформин. Далее напишем Олегу."
        response = await self.post_message({"chatId": 12345, "text": text})
        self.assertEqual(response.status, 202)
        self.bot.send_message.assert_awaited_once_with(chat_id=12345, text=text)

    async def test_sends_sos_without_changes(self):
        text = "Сигнал SOS: Галина Ивановна\nАдрес: ул. Примерная, д. 1"
        response = await self.post_message({"chatId": -10012345, "text": text})
        self.assertEqual(response.status, 202)
        self.bot.send_message.assert_awaited_once_with(chat_id=-10012345, text=text)

    async def test_sends_repeat_sos_without_changes(self):
        text = "Повторное напоминание о SOS. Пока никто не ответил «Еду»."
        response = await self.post_message({"chatId": 45, "text": text})
        self.assertEqual(response.status, 202)
        self.bot.send_message.assert_awaited_once_with(chat_id=45, text=text)

    async def test_rejects_invalid_payload_without_sending(self):
        invalid = [
            {"chatId": 45, "text": ""},
            {"chatId": 45, "text": 42},
            {"chatId": 45, "text": "x" * 4097},
            {"chatId": 0, "text": "hello"},
            {"chatId": True, "text": "hello"},
            {"chatId": 1.5, "text": "hello"},
            {"chatId": 45},
            {"chatId": 45, "template": "SOS_ALERT", "parameters": {}},
            {"chatId": 45, "text": "hi", "template": "SOS_ALERT"},
            ["not", "an", "object"],
        ]
        for payload in invalid:
            with self.subTest(payload=repr(payload)[:120]):
                response = await self.post_message(payload)
                self.assertEqual(response.status, 400)
        self.bot.send_message.assert_not_awaited()

    async def test_bot_failure_returns_502(self):
        self.bot.send_message.side_effect = RuntimeError("Telegram unavailable")
        with patch("http_messages.LOGGER.exception"):
            response = await self.post_message({"chatId": 45, "text": "hello"})
        self.assertEqual(response.status, 502)
        self.bot.send_message.assert_awaited_once()

    async def test_rejects_missing_server_token(self):
        app = web.Application()
        app[BOT_KEY] = self.bot
        app[INTERNAL_TOKEN_KEY] = ""
        app.router.add_post("/internal/messages", send_message_handler)
        async with TestClient(TestServer(app)) as client:
            response = await client.post(
                "/internal/messages", json={"chatId": 45, "text": "hello"}
            )
            self.assertEqual(response.status, 401)
        self.bot.send_message.assert_not_awaited()


if __name__ == "__main__":
    unittest.main()
