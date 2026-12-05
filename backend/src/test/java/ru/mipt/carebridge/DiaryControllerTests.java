package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.mipt.carebridge.controller.DiaryController;
import ru.mipt.carebridge.dto.DiaryEntryRequest;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.DiaryEntry;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.DiaryEntryRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.DiaryService;
import ru.mipt.carebridge.service.PermissionMatrix;
import ru.mipt.carebridge.service.RateLimitService;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DiaryController.class)
@Import({DiaryService.class, PermissionMatrix.class})
class DiaryControllerTests {
    private static final String EMAIL = "member@example.com";

    @Autowired MockMvc mvc;

    @MockitoBean DiaryEntryRepository entries;
    @MockitoBean CircleMemberRepository members;
    @MockitoBean UserRepository users;
    @MockitoBean AuthService authService;
    @MockitoBean RateLimitService rateLimitService;

    private final UUID circleId = UUID.randomUUID();
    private final User currentUser = new User();
    private final String path = "/api/v1/circles/" + circleId + "/diary";

    @BeforeEach
    void setUp() {
        currentUser.setId(UUID.randomUUID());
        currentUser.setName("Анна");
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(currentUser));
    }

    @Test
    void rejectsBothOutOfRangeBloodPressureFields() throws Exception {
        mvc.perform(post(path).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wellbeing":4,"vitals":{"systolic":300,"diastolic":200}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[*].field",
                        containsInAnyOrder("vitals.systolic", "vitals.diastolic")));
        verifyNoInteractions(entries);
    }

    @ParameterizedTest
    @EnumSource(CircleRole.class)
    void rejectsChangesToAnotherAuthorsEntry(CircleRole role) throws Exception {
        allow(role);
        UUID id = UUID.randomUUID();
        User otherAuthor = new User();
        otherAuthor.setId(UUID.randomUUID());
        DiaryEntry entry = new DiaryEntry(circleId, otherAuthor, Instant.now(),
                new DiaryEntryRequest("После визита", 4, null));
        findEntry(id, entry);

        mvc.perform(put(path + "/" + id).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"Изменённая запись","wellbeing":1}
                                """))
                .andExpect(status().isForbidden());

        assertEquals("После визита", entry.getText());
        assertEquals(4, entry.getWellbeing());
    }

    @Test
    void authorCanUpdateVitalsAndWellbeing() throws Exception {
        allow(CircleRole.CAREGIVER);
        UUID id = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-12-04T10:00:00Z");
        DiaryEntry entry = new DiaryEntry(circleId, currentUser, createdAt,
                new DiaryEntryRequest("После визита", 4, null));
        findEntry(id, entry);

        mvc.perform(put(path + "/" + id).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"После визита","wellbeing":5,"vitals":{"systolic":146,"diastolic":90,"pulse":80}}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author.id").value(currentUser.getId().toString()))
                .andExpect(jsonPath("$.createdAt").value(createdAt.toString()))
                .andExpect(jsonPath("$.kind").value("NOTE"))
                .andExpect(jsonPath("$.wellbeing").value(5))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andExpect(jsonPath("$.vitals.systolic").value(146));
    }

    @ParameterizedTest
    @CsvSource({"BAD,1", "OK,3", "GOOD,5"})
    void recordsWellbeingUnderRecipientsName(String mood, int wellbeing) throws Exception {
        allow(CircleRole.RECIPIENT);
        when(entries.save(any())).thenAnswer(call -> call.getArgument(0));

        mvc.perform(post(path + "/wellbeing").with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mood":"%s"}
                                """.formatted(mood)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("WELLBEING"))
                .andExpect(jsonPath("$.wellbeing").value(wellbeing))
                .andExpect(jsonPath("$.author.id").value(currentUser.getId().toString()))
                .andExpect(jsonPath("$.author.name").value(currentUser.getName()));
    }

    @Test
    void wellbeingEntryCannotBeEdited() throws Exception {
        allow(CircleRole.RECIPIENT);
        UUID id = UUID.randomUUID();
        findEntry(id, DiaryEntry.wellbeing(circleId, currentUser, Instant.now(), 5));

        mvc.perform(put(path + "/" + id).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"Правка"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerDeletesAnotherAuthorsNote() throws Exception {
        allow(CircleRole.OWNER);
        UUID id = UUID.randomUUID();
        DiaryEntry entry = new DiaryEntry(circleId, otherAuthor(), Instant.now(),
                new DiaryEntryRequest("После визита", null, null));
        findEntry(id, entry);

        mvc.perform(delete(path + "/" + id).with(user(EMAIL)).with(csrf()))
                .andExpect(status().isNoContent());
        verify(entries).delete(entry);
    }

    @ParameterizedTest
    @EnumSource(value = CircleRole.class, names = {"RELATIVE", "CAREGIVER"})
    void othersCannotDeleteAnotherAuthorsNote(CircleRole role) throws Exception {
        allow(role);
        UUID id = UUID.randomUUID();
        findEntry(id, new DiaryEntry(circleId, otherAuthor(), Instant.now(),
                new DiaryEntryRequest("После визита", null, null)));

        mvc.perform(delete(path + "/" + id).with(user(EMAIL)).with(csrf()))
                .andExpect(status().isForbidden());
        verify(entries, never()).delete(any(DiaryEntry.class));
    }

    @Test
    void rejectsBadCursor() throws Exception {
        allow(CircleRole.OWNER);
        mvc.perform(get(path).param("cursor", "не-курсор").with(user(EMAIL)))
                .andExpect(status().isBadRequest());
    }

    private User otherAuthor() {
        User author = new User();
        author.setId(UUID.randomUUID());
        author.setName("Олег");
        return author;
    }

    private void allow(CircleRole role) {
        CircleMember member = new CircleMember();
        member.setRole(role);
        when(members.findByCircleIdAndUserId(circleId, currentUser.getId())).thenReturn(Optional.of(member));
    }

    private void findEntry(UUID id, DiaryEntry entry) {
        when(entries.lockByIdAndCircleId(id, circleId)).thenReturn(Optional.of(id));
        when(entries.findByIdAndCircleId(id, circleId)).thenReturn(Optional.of(entry));
    }
}
