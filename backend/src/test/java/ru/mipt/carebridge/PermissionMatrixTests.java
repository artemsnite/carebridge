package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.exception.CircleAccessDeniedException;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionMatrixTests {

    @Mock
    private CircleMemberRepository circleMemberRepository;

    private PermissionMatrix matrix;
    private final UUID circleId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        matrix = new PermissionMatrix(circleMemberRepository);
    }

    @ParameterizedTest(name = "{0} × {1} × {2} = {3}")
    @MethodSource("permissionCells")
    void evaluatesEveryMatrixCell(
            CircleRole role,
            PermissionMatrix.Section section,
            PermissionMatrix.Action action,
            boolean expected
    ) {
        assertEquals(
                expected,
                PermissionMatrix.isAllowed(role, section, action)
        );
    }

    @ParameterizedTest
    @MethodSource("allowedSosRoles")
    void memberWithPermissionIsAllowed(CircleRole role) {
        CircleMember member = new CircleMember();
        member.setRole(role);
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, userId))
                .thenReturn(Optional.of(member));

        assertDoesNotThrow(() -> matrix.require(
                circleId,
                userId,
                PermissionMatrix.Section.SOS,
                PermissionMatrix.Action.READ
        ));
    }

    @org.junit.jupiter.api.Test
    void nonMemberGetsNotFound() {
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, userId))
                .thenReturn(Optional.empty());

        assertThrows(
                CircleNotFoundException.class,
                () -> matrix.require(
                        circleId,
                        userId,
                        PermissionMatrix.Section.SOS,
                        PermissionMatrix.Action.READ
                )
        );
    }

    @org.junit.jupiter.api.Test
    void memberWithoutPermissionGetsForbidden() {
        CircleMember member = new CircleMember();
        member.setRole(CircleRole.RECIPIENT);
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, userId))
                .thenReturn(Optional.of(member));

        assertThrows(
                CircleAccessDeniedException.class,
                () -> matrix.require(
                        circleId,
                        userId,
                        PermissionMatrix.Section.SOS,
                        PermissionMatrix.Action.RESOLVE
                )
        );
    }

    private static Stream<Arguments> allowedSosRoles() {
        return EnumSet.allOf(CircleRole.class).stream().map(Arguments::of);
    }

    private static Stream<Arguments> permissionCells() {
        return EnumSet.allOf(CircleRole.class).stream().flatMap(role ->
                EnumSet.allOf(PermissionMatrix.Section.class).stream()
                        .flatMap(section ->
                                EnumSet.allOf(PermissionMatrix.Action.class)
                                        .stream()
                                        .map(action -> Arguments.of(
                                                role,
                                                section,
                                                action,
                                                expected(role, section, action)
                                        ))
                        )
        );
    }

    private static boolean expected(
            CircleRole role,
            PermissionMatrix.Section section,
            PermissionMatrix.Action action
    ) {
        if (section == PermissionMatrix.Section.CIRCLE) {
            return action == PermissionMatrix.Action.READ
                    || (action == PermissionMatrix.Action.UPDATE
                    && (role == CircleRole.OWNER
                    || role == CircleRole.RELATIVE))
                    || (action == PermissionMatrix.Action.DELETE
                    && role == CircleRole.OWNER)
                    || action == PermissionMatrix.Action.LEAVE;
        }

        if (section == PermissionMatrix.Section.MEMBERS) {
            return role == CircleRole.OWNER
                    && action == PermissionMatrix.Action.UPDATE;
        }

        if (section == PermissionMatrix.Section.SOS) {
            return action == PermissionMatrix.Action.READ
                    || action == PermissionMatrix.Action.CREATE
                    || action == PermissionMatrix.Action.CANCEL
                    || (action == PermissionMatrix.Action.RESOLVE
                    && role != CircleRole.RECIPIENT);
        }

        if (section == PermissionMatrix.Section.INVITATION) {
            return role == CircleRole.OWNER
                    && (action == PermissionMatrix.Action.READ
                    || action == PermissionMatrix.Action.CREATE
                    || action == PermissionMatrix.Action.DELETE);
        }

        if (section == PermissionMatrix.Section.CONSENT) {
            return action == PermissionMatrix.Action.READ
                    || (action == PermissionMatrix.Action.UPDATE
                    && role == CircleRole.OWNER);
        }

        if (section == PermissionMatrix.Section.MEDICATION) {
            return action == PermissionMatrix.Action.READ
                    || (EnumSet.of(PermissionMatrix.Action.CREATE, PermissionMatrix.Action.UPDATE,
                                  PermissionMatrix.Action.DELETE).contains(action)
                    && (role == CircleRole.OWNER || role == CircleRole.RELATIVE));
        }

        if (section == PermissionMatrix.Section.FEED) {
            return action == PermissionMatrix.Action.READ;
        }

        if (section == PermissionMatrix.Section.DIARY) {
            return switch (action) {
                case READ, UPDATE, DELETE -> true; // автор и владелец — проверяет DiaryService
                case CREATE -> role != CircleRole.RECIPIENT;
                case RECORD_WELLBEING -> role == CircleRole.RECIPIENT;
                default -> false;
            };
        }

        return false;
    }
}
