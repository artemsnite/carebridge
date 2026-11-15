package ru.mipt.carebridge.exception;

public class TelegramLinkCodeInvalidException extends RuntimeException {
    public TelegramLinkCodeInvalidException() {
        super("Код привязки Telegram недействителен, истёк или уже использован");
    }
}