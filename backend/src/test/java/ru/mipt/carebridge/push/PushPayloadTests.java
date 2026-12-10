package ru.mipt.carebridge.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Тело push совпадает с `PushPayload` из контракта: заголовок, текст, адрес по нажатию и тег */
class PushPayloadTests {
    private final ObjectMapper json = new ObjectMapper();
    private final PushDeliveryService service = new PushDeliveryService(null, null, json);
    private final UUID circle = UUID.randomUUID();
    private final UUID target = UUID.randomUUID();

    private PushDeliveryService.Pending pending(String type, String body, UUID intake, UUID alert, UUID event, UUID task) {
        return new PushDeliveryService.Pending(UUID.randomUUID(), UUID.randomUUID(), "Заголовок", body, 0,
                "key:1", type, circle, intake, alert, event, task);
    }

    @Test
    void payloadFollowsContract() throws Exception {
        JsonNode node = json.readTree(service.payload(pending("SOS_ALERT", "Текст", null, target, null, null)));
        assertEquals("Заголовок", node.get("title").asText());
        assertEquals("Текст", node.get("body").asText());
        assertEquals("/circles/" + circle + "/today?alert=" + target, node.get("url").asText());
        assertEquals("key:1", node.get("tag").asText());
        assertEquals("SOS_ALERT", node.get("type").asText());
    }

    @Test
    void emptyBodyIsOmitted() throws Exception {
        JsonNode node = json.readTree(service.payload(pending("MEMBER_JOINED", " ", null, null, null, null)));
        assertFalse(node.has("body"));
        assertEquals("/circles/" + circle + "/settings", node.get("url").asText());
    }

    @Test
    void eventAndTaskOpenTheirPages() {
        assertEquals("/circles/" + circle + "/calendar/" + target,
                PushDeliveryService.url(pending("EVENT_REMINDER", null, null, null, target, null)));
        assertEquals("/circles/" + circle + "/tasks/" + target,
                PushDeliveryService.url(pending("TASK_ASSIGNED", null, null, null, null, target)));
        assertEquals("/circles/" + circle + "/today?intake=" + target,
                PushDeliveryService.url(pending("INTAKE_ESCALATION", null, target, null, null, null)));
    }
}
