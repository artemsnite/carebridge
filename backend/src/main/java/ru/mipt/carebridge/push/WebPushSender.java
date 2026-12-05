package ru.mipt.carebridge.push;

public interface WebPushSender {
    int send(String endpoint, String p256dh, String auth, String message) throws Exception;
}
