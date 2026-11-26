import hmac
import logging

from aiohttp import web


LOGGER = logging.getLogger(__name__)
BOT_KEY = web.AppKey("bot", object)
INTERNAL_TOKEN_KEY = web.AppKey("internal_token", str)


def _read_request(data: object) -> tuple[int, str]:
    if not isinstance(data, dict) or "template" in data or "parameters" in data:
        raise ValueError("Invalid request")

    chat_id = data.get("chatId")
    if isinstance(chat_id, bool) or not isinstance(chat_id, (int, str)):
        raise ValueError("Invalid chatId")

    try:
        parsed_id = int(chat_id)
    except ValueError as exc:
        raise ValueError("Invalid chatId") from exc

    text = data.get("text")
    if parsed_id == 0 or not isinstance(text, str) or not text.strip() or len(text) > 4096:
        raise ValueError("Invalid message")

    return parsed_id, text


async def send_message_handler(request: web.Request) -> web.Response:
    expected_token = request.app.get(INTERNAL_TOKEN_KEY, "")
    supplied_token = request.headers.get("X-Internal-Token", "")
    if not expected_token or not hmac.compare_digest(supplied_token, expected_token):
        raise web.HTTPUnauthorized()

    try:
        data = await request.json()
        chat_id, text = _read_request(data)
    except (ValueError, TypeError, KeyError):
        raise web.HTTPBadRequest(text="Invalid request") from None

    bot = request.app[BOT_KEY]
    try:
        await bot.send_message(chat_id=chat_id, text=text)
    except Exception:
        LOGGER.exception("Telegram send failed")
        raise web.HTTPBadGateway() from None

    return web.Response(status=202)
