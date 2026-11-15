package ru.mipt.carebridge.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TelegramBotClient {

    private final RestClient restClient;
    private final String internalToken;

    public TelegramBotClient(
            RestClient.Builder builder,
            @Value("${telegram.bot.internal-url}") String botUrl,
            @Value("${internal.api.token}") String internalToken
    ) {
        this.restClient = builder
                .baseUrl(botUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
        this.internalToken = internalToken;
    }

    public void sendMessage(Long chatId, String text) {
        restClient.post()
                .uri("/internal/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new SendMessageRequest(chatId, text))
                .retrieve()
                .toBodilessEntity();
    }

    private record SendMessageRequest(Long chatId, String text) {
    }
}