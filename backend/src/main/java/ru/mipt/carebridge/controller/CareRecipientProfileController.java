package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.*;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.service.CareRecipientProfileService;
import ru.mipt.carebridge.service.CircleService;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}")
public class CareRecipientProfileController {
    private final CareRecipientProfileService service;
    private final CircleService circles;
    public CareRecipientProfileController(CareRecipientProfileService service, CircleService circles) {
        this.service = service; this.circles = circles;
    }
    @GetMapping("/medical-card")
    public MedicalCardResponse getCard(@PathVariable UUID circleId, Authentication a) {
        return service.getCard(circleId, a.getName());
    }
    @PutMapping("/medical-card")
    public MedicalCardResponse updateCard(@PathVariable UUID circleId, @Valid @RequestBody MedicalCardRequest r, Authentication a) {
        return service.updateCard(circleId, a.getName(), r);
    }
    @GetMapping("/contacts")
    public List<ContactResponse> contacts(@PathVariable UUID circleId, Authentication a) {
        return service.listContacts(circleId, a.getName());
    }
    @PostMapping("/contacts")
    public ResponseEntity<ContactResponse> create(@PathVariable UUID circleId, @Valid @RequestBody ContactRequest r, Authentication a) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createContact(circleId, a.getName(), r));
    }
    @PutMapping("/contacts/{contactId}")
    public ContactResponse update(@PathVariable UUID circleId, @PathVariable UUID contactId, @Valid @RequestBody ContactRequest r, Authentication a) {
        return service.updateContact(circleId, contactId, a.getName(), r);
    }
    @DeleteMapping("/contacts/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID circleId, @PathVariable UUID contactId, Authentication a) {
        service.deleteContact(circleId, contactId, a.getName());
    }
    @PutMapping(value = "/care-recipient/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Object uploadPhoto(@PathVariable UUID circleId, @RequestPart("file") MultipartFile file, Authentication a) {
        Circle circle = service.updatePhoto(circleId, a.getName(), file);
        return circles.getCircle(circleId, a.getName());
    }
    @DeleteMapping("/care-recipient/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable UUID circleId, Authentication a) {
        service.deletePhoto(circleId, a.getName());
    }
}
