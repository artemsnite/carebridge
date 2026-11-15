import unittest
from unittest.mock import AsyncMock, Mock

from aiohttp import web
from aiohttp.test_utils import TestClient, TestServer

from main import INTERNAL_TOKEN, send_message_handler


class TelegramEndpointTests(unittest.IsolatedAsyncioTestCase):

    async def asyncSetUp(self):
        app = web.Application()
        app.router.add_post("/internal/messages", send_message_handler)
        self.client = TestClient(TestServer(app))
        await self.client.start_server()

    async def asyncTearDown(self):
        await self.client.close()

    async def test_rejects_invalid_token(self):
        response = await self.client.post(
            "/internal/messages",
            json={"chatId": 1, "text": "test"},
            headers={"X-Internal-Token": "invalid-test-token"},
        )
        self.assertEqual(response.status, 401)

    async def test_rejects_missing_token(self):
        response = await self.client.post(
            "/internal/messages",
            json={"chatId": 1, "text": "test"},
        )
        self.assertEqual(response.status, 401)

    async def test_sends_message_with_valid_token(self):
        mock_bot = Mock()
        mock_bot.send_message = AsyncMock()

        app = web.Application()
        app["bot"] = mock_bot
        app.router.add_post("/internal/messages", send_message_handler)

        async with TestClient(TestServer(app)) as client:
            response = await client.post(
                "/internal/messages",
                json={"chatId": 12345, "text": "Тестовое сообщение"},
                headers={"X-Internal-Token": INTERNAL_TOKEN},
            )

            self.assertEqual(response.status, 202)
            mock_bot.send_message.assert_awaited_once_with(
                chat_id=12345,
                text="Тестовое сообщение",
            )


if __name__ == "__main__":
    unittest.main()