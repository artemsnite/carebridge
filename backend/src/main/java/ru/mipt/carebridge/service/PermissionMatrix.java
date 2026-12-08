package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.exception.CircleAccessDeniedException;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Единственный источник прав участника круга.
 *
 * <p>Проверка сначала устанавливает членство, чтобы чужой круг всегда выглядел
 * как отсутствующий, и только потом проверяет роль.
 */
@Service
public class PermissionMatrix {

    public enum Section {
        CIRCLE,
        MEMBERS,
        SOS,
        INVITATION,
        CONSENT,
        MEDICATION,
        DIARY,
        FEED
    }

    public enum Action {
        READ,
        CREATE,
        UPDATE,
        DELETE,
        LEAVE,
        CANCEL,
        RESOLVE,
        RECORD_WELLBEING
    }

    private static final Map<Section, Map<Action, Set<CircleRole>>> PERMISSIONS =
            permissions();

    private final CircleMemberRepository circleMemberRepository;

    public PermissionMatrix(CircleMemberRepository circleMemberRepository) {
        this.circleMemberRepository = circleMemberRepository;
    }

    public CircleRole require(
            UUID circleId,
            UUID userId,
            Section section,
            Action action
    ) {
        CircleMember member = circleMemberRepository
                .findByCircleIdAndUserId(circleId, userId)
                .orElseThrow(CircleNotFoundException::new);

        if (!isAllowed(member.getRole(), section, action)) {
            throw new CircleAccessDeniedException();
        }

        return member.getRole();
    }

    public static boolean isAllowed(
            CircleRole role,
            Section section,
            Action action
    ) {
        return PERMISSIONS
                .getOrDefault(section, Map.of())
                .getOrDefault(action, Set.of())
                .contains(role);
    }

    private static Map<Section, Map<Action, Set<CircleRole>>> permissions() {
        EnumMap<Section, Map<Action, Set<CircleRole>>> permissions =
                new EnumMap<>(Section.class);
        EnumSet<CircleRole> allRoles = EnumSet.allOf(CircleRole.class);
        EnumMap<Action, Set<CircleRole>> circle =
                new EnumMap<>(Action.class);
        circle.put(Action.READ, EnumSet.copyOf(allRoles));
        circle.put(
               Action.UPDATE,
               EnumSet.of(
                       CircleRole.OWNER,
                       CircleRole.RELATIVE
               )
        );
        circle.put(Action.DELETE, EnumSet.of(CircleRole.OWNER));
        circle.put(Action.LEAVE, EnumSet.copyOf(allRoles));

        permissions.put(Section.CIRCLE, Map.copyOf(circle));

        EnumMap<Action, Set<CircleRole>> members =
                new EnumMap<>(Action.class);
        members.put(Action.UPDATE, EnumSet.of(CircleRole.OWNER));
        permissions.put(Section.MEMBERS, Map.copyOf(members));

        EnumMap<Action, Set<CircleRole>> sos =
                new EnumMap<>(Action.class);
        sos.put(Action.READ, EnumSet.copyOf(allRoles));
        sos.put(Action.CREATE, EnumSet.copyOf(allRoles));
        sos.put(Action.CANCEL, EnumSet.copyOf(allRoles));
        sos.put(
                Action.RESOLVE,
                EnumSet.of(
                        CircleRole.OWNER,
                        CircleRole.RELATIVE,
                        CircleRole.CAREGIVER
                )
        );
        permissions.put(Section.SOS, Map.copyOf(sos));

        EnumMap<Action, Set<CircleRole>> invitations = new EnumMap<>(Action.class);

        invitations.put(Action.READ, EnumSet.of(CircleRole.OWNER));
        invitations.put(Action.CREATE, EnumSet.of(CircleRole.OWNER));
        invitations.put(Action.DELETE, EnumSet.of(CircleRole.OWNER));

        permissions.put(Section.INVITATION, Map.copyOf(invitations));

        EnumMap<Action, Set<CircleRole>> consent =
                new EnumMap<>(Action.class);

        consent.put(Action.READ, EnumSet.copyOf(allRoles));
        consent.put(Action.UPDATE, EnumSet.of(CircleRole.OWNER));

        permissions.put(Section.CONSENT, Map.copyOf(consent));

        Set<CircleRole> medicationEditors = EnumSet.of(CircleRole.OWNER, CircleRole.RELATIVE);
        permissions.put(Section.MEDICATION, Map.of(
                Action.READ, allRoles,
                Action.CREATE, medicationEditors,
                Action.UPDATE, medicationEditors,
                Action.DELETE, medicationEditors
        ));

        permissions.put(Section.DIARY, Map.of(
                Action.READ, allRoles,
                Action.CREATE, EnumSet.of(CircleRole.OWNER, CircleRole.RELATIVE, CircleRole.CAREGIVER),
                // править может только автор, удалять — автор или владелец: проверяет DiaryService
                Action.UPDATE, allRoles,
                Action.DELETE, allRoles,
                Action.RECORD_WELLBEING, EnumSet.of(CircleRole.RECIPIENT)
        ));

        permissions.put(Section.FEED, Map.of(Action.READ, allRoles));

        return Map.copyOf(permissions);
    }
}
