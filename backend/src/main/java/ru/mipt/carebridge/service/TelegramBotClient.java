package ru.mipt.carebridge.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Component
public class TelegramBotClient {

    private final RestClient restClient;

    public TelegramBotClient(
            RestClient.Builder builder,
            @Value("${telegram.bot.internal-url}") String botUrl,
            @Value("${internal.api.token}") String internalToken
    ) {
        // The internal HTTP contract requires a five-second connection and response timeout.
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = builder
                .requestFactory(requestFactory)
                .baseUrl(botUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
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