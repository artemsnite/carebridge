package ru.mipt.carebridge.push;

import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Security;

@Component
public class VapidWebPushSender implements WebPushSender {
    private final String publicKey;
    private final String privateKey;
    private final String subject;

    public VapidWebPushSender(@Value("${push.vapid.public-key:}") String publicKey,
                              @Value("${push.vapid.private-key:}") String privateKey,
                              @Value("${push.vapid.subject:mailto:admin@carebridge.local}") String subject) {
        this.publicKey = publicKey;
        this.privateKey = privateKey;
        this.subject = subject;
    }

    @Override
    public int send(String endpoint, String p256dh, String auth, String message) throws Exception {
        if (publicKey.isBlank() || privateKey.isBlank()) {
            throw new IllegalStateException("VAPID не настроен");
        }
        if (Security.getProvider("BC") == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        PushService service = new PushService()
                .setPublicKey(publicKey)
                .setPrivateKey(privateKey)
                .setSubject(subject);
        Notification notification = new Notification(endpoint, p256dh, auth, message);
        // RFC 8291 (aes128gcm): по умолчанию библиотека шлёт черновой aesgcm, и FCM отвечает 403
        return service.send(notification, Encoding.AES128GCM).getStatusLine().getStatusCode();
    }
}
